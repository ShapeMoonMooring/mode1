package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.WitchEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

/**
 * Whoever a vehicle kills does not vanish in a puff of smoke: the body is thrown down the road with the speed the
 * blow gave it, tumbles, slides to rest and lies there in its blood. A body that comes down on a bonnet or a roof
 * rides there until the car turns or brakes from under it; one that lies in the road is run over by whatever comes
 * next, flatter each time, and the blade of a bulldozer shoves it along. It lies for ten minutes, or until someone
 * clears it away with a blow.
 *
 * <p>A bumper that meets a body in the road knocks it on ahead; only the wheel that actually passes over it crushes
 * it, and what that wheel bears on comes off or bursts. Bodies and pieces shoulder one another aside instead of
 * lying in one spot. Blood stays wet for a while: tyres that roll through it carry it off, each for itself.
 */
public class CorpseEntity extends Entity {
	/** The creature as it was saved when it died, by which each client draws it. Empty for a player. */
	private static final TrackedData<NbtCompound> BODY = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.NBT_COMPOUND);
	private static final TrackedData<Optional<UUID>> PLAYER = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.OPTIONAL_UUID);
	private static final TrackedData<String> PLAYER_NAME = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.STRING);
	/** How far it has been flattened (0 to 1), and how much blood it has left on the ground (0 to 1). */
	private static final TrackedData<Float> SQUASH = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Float> BLOOD = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** The height of the vehicle's surface it lies on, above the vehicle's own position; negative on the ground. */
	private static final TrackedData<Float> RIDES = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.FLOAT);

	/** Which part of a body this is by itself (0 for the body), and which parts the body has lost. */
	private static final TrackedData<Integer> PIECE = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> MISSING = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** How wet its blood still is, in tenths, for how it is drawn. */
	/** The vehicle whose boot it is being lifted into, by its id; 0 when it is not. */
	private static final TrackedData<Integer> STOW = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> WETNESS = DataTracker.registerData(CorpseEntity.class, TrackedDataHandlerRegistry.INTEGER);
	public static final int HEAD = 1;
	public static final int ARM_R = 2;
	public static final int ARM_L = 4;
	public static final int LEG_R = 8;
	public static final int LEG_L = 16;
	/** No part in particular: a piece of flesh. */
	public static final int CHUNK = 32;
	/** Under this the body carries where it was shot while it lived, as {@code Trauma.TORN} has it. */
	public static final String TORN = "GolfTorn";
	/** Under these it carries the id it had alive, and that it had been stripped. */
	public static final String WHO = "GolfWho";
	public static final String BARE = "GolfBare";
	/** The scraps a limb that is blown apart leaves, in place of the limb. */
	private static final int SHREDS = 3;
	/** What is left on the road when the body is gone. */
	public static final int STAIN = 64;

	private static final int LIFETIME = 12000;
	/** For this long a body is fresh enough to draw the dead to it and to frighten the living. */
	private static final int FRESH = 6000;
	/** How long a splash on the road lasts, where no body lay. */
	private static final int SPLASH_LIFETIME = 4800;
	private static final float BLOOD_RED = 0.42f;
	/** No more pieces are made of a body where this many already lie about. */
	private static final int CROWD = 48;
	private static final EntityDimensions LIMB = EntityDimensions.fixed(0.4f, 0.22f);
	private static final EntityDimensions SCRAP = EntityDimensions.fixed(0.22f, 0.14f);
	private static final EntityDimensions FLAT = EntityDimensions.fixed(0.8f, 0.06f);

	private double weight = 80;
	private int crushedAt = -100;
	private int crushedBy = -1;
	private int struckAt = -100;
	/** Ticks for which its blood is still wet enough to come off on a tyre. */
	private int wet;
	private int lerpSteps;
	private double lerpX;
	private double lerpY;
	private double lerpZ;
	private float lerpYaw;
	/** Ticks it takes to lift a body into a boot. */
	public static final int STOW_TIME = 16;
	private int stowTicks;
	private Vec3d stowFrom;
	/** Client: how far it is into being hauled (0 lying, 1 hauled), and how far along the heaving of it. */
	public float drag;
	public float prevDrag;
	public float dragPhase;
	public float prevDragPhase;
	public boolean dragByHand;
	/** Client: the tumbling of a body in flight, and the creature it is drawn as. */
	public float tumble;
	public float prevTumble;
	public Object drawn;
	/** Client: the ground under its pool, as it was last looked up. */
	public Object pooled;

	public CorpseEntity(EntityType<? extends CorpseEntity> type, World world) {
		super(type, world);
	}

	/** Leaves the body of someone a vehicle has just killed, moving as the blow sent them. */
	public static CorpseEntity leave(LivingEntity dead, Vec3d velocity, float blood, float violence) {
		return leave(dead, velocity, blood, violence, 0);
	}

	/** What it takes to draw a creature, as it is saved; null for one that is not saved at all. */
	private static NbtCompound drawn(LivingEntity body) {
		NbtCompound saved = new NbtCompound();
		if (!body.saveSelfNbt(saved)) {
			return null;
		}
		for (String key : new String[] {"UUID", "Brain", "Attributes", "Offers", "Passengers", "Inventory", "Items", "leash", "Leash", "Gossips",
				"active_effects", "Motion", "Pos", "Rotation", "SleepingX", "SleepingY", "SleepingZ", "fabric:attachments"}) {
			saved.remove(key);
		}
		// Who it was, which a villager's looks are told from, and whether it had been stripped
		saved.putUuid(WHO, body.getUuid());
		if (dev.golfgti.village.Holdup.bare(body)) {
			saved.putBoolean(BARE, true);
		}
		// Where it was shot goes with it, to be shown on what is left
		int torn = dev.golfgti.combat.Trauma.torn(body);
		if (torn != 0) {
			saved.putInt(TORN, torn);
		}
		saved.putShort("DeathTime", (short) 0);
		saved.putShort("HurtTime", (short) 0);
		saved.putFloat("Health", 0f);
		return saved;
	}

	/** A limb cut off someone who goes on living: it lies where it falls like any other piece. */
	public static void shedFrom(LivingEntity alive, int part, Vec3d velocity) {
		shedFrom(alive, part, velocity, true);
	}

	/** The same, of a limb that did not come off in one piece: what is left of it is thrown about. */
	public static void shredFrom(LivingEntity alive, int part, Vec3d velocity) {
		shedFrom(alive, part, velocity, false);
	}

	private static void shedFrom(LivingEntity alive, int part, Vec3d velocity, boolean whole) {
		if (!(alive.getWorld() instanceof ServerWorld world)) {
			return;
		}
		CorpseEntity owner = new CorpseEntity(MachineryRegistry.CORPSE, world);
		if (alive instanceof PlayerEntity player) {
			owner.dataTracker.set(PLAYER, Optional.of(player.getUuid()));
			owner.dataTracker.set(PLAYER_NAME, player.getGameProfile().getName());
		} else {
			NbtCompound saved = drawn(alive);
			if (saved == null) {
				return;
			}
			owner.dataTracker.set(BODY, saved);
		}
		// Never spawned itself: it only lends the piece what it is a piece of
		Vec3d from = alive.getPos().add(0, alive.getHeight() * ((part & (LEG_R | LEG_L)) != 0 ? 0.25 : 0.6), 0);
		if (whole) {
			owner.shed(world, from, part, velocity, 0.35);
			return;
		}
		for (int i = 0; i < SHREDS; i++) {
			owner.shed(world, from, CHUNK, velocity, 0.7);
		}
	}

	/** The same, of someone a weapon has killed: {@code cut} is what the blow itself took off. */
	public static CorpseEntity leave(LivingEntity dead, Vec3d velocity, float blood, float violence, int cut) {
		return leave(dead, velocity, blood, violence, cut, 0);
	}

	/** The same; of what the blow took off, the parts in {@code shattered} are in pieces and not to be found whole. */
	public static CorpseEntity leave(LivingEntity dead, Vec3d velocity, float blood, float violence, int cut, int shattered) {
		if (!(dead.getWorld() instanceof ServerWorld world) || dead.getWidth() > 4f) {
			return null;
		}
		CorpseEntity corpse = new CorpseEntity(MachineryRegistry.CORPSE, world);
		if (dead instanceof PlayerEntity player) {
			corpse.dataTracker.set(PLAYER, Optional.of(player.getUuid()));
			corpse.dataTracker.set(PLAYER_NAME, player.getGameProfile().getName());
		} else {
			NbtCompound saved = drawn(dead);
			if (saved == null) {
				return null;
			}
			corpse.dataTracker.set(BODY, saved);
			// The creature itself dies unseen, so that what it drops and the experience it gives are as ever
			dead.setInvisible(true);
		}
		// From some 70 km/h a body does not stay in one piece, and at 100 it loses most of what can come off
		int torn = cut == ARM_L && (dead instanceof MerchantEntity || dead instanceof WitchEntity) ? ARM_R : cut;
		int chunks = 0;
		if (dead.isBaby()) {
			torn = 0;
		}
		if (!dead.isBaby() && !(dead instanceof PlayerEntity player && player.isCreative())) {
			int[] limbs = dead instanceof MerchantEntity || dead instanceof WitchEntity ? new int[] {HEAD, ARM_R, LEG_R, LEG_L} : new int[] {HEAD, ARM_R, ARM_L, LEG_R, LEG_L};
			int count = violence >= 27f ? 2 + world.random.nextInt(3) : violence >= 20f ? 1 + world.random.nextInt(2) : 0;
			for (int i = 0; i < count; i++) {
				torn |= limbs[world.random.nextInt(limbs.length)];
			}
			chunks = MathHelper.clamp((int) ((violence - 14f) / 5f), 0, 4);
		}
		// What it had lost while it lived is missing from the body, and lies wherever it fell then
		int gone = dev.golfgti.combat.Trauma.lost(dead) & ~HEAD;
		torn &= ~gone;
		corpse.weight = Impact.bodyMass(dead.getWidth(), dead.getHeight(), 0);
		corpse.dataTracker.set(MISSING, torn | gone);
		corpse.dataTracker.set(BLOOD, MathHelper.clamp(blood + (torn != 0 ? 0.3f : 0f), 0.2f, 1f));
		corpse.refreshPositionAndAngles(dead.getX(), dead.getY(), dead.getZ(), dead.getYaw(), 0f);
		corpse.setVelocity(velocity);
		corpse.wet = 2400;
		world.spawnEntity(corpse);
		Vec3d from = dead.getPos().add(0, dead.getHeight() * 0.5, 0);
		for (int part = HEAD; part <= LEG_L; part <<= 1) {
			if ((torn & part) == 0) {
				continue;
			}
			Vec3d where = part == HEAD ? from.add(0, dead.getHeight() * 0.35, 0) : from;
			if ((shattered & part) == 0) {
				corpse.shed(world, where, part, velocity, 0.5);
				continue;
			}
			for (int i = 0; i < SHREDS; i++) {
				corpse.shed(world, where, CHUNK, velocity, 0.7);
			}
		}
		for (int i = 0; i < chunks; i++) {
			corpse.shed(world, from, CHUNK, velocity, 0.5);
		}
		if (torn != 0) {
			bleed(world, dead.getPos().add(0, dead.getHeight() * 0.6, 0), 10);
			world.playSound(null, dead.getX(), dead.getY(), dead.getZ(), GolfGti.GORE_SPLAT, dead.getSoundCategory(), 1f, 0.8f);
		}
		Drag.passOn(dead, corpse);
		return corpse;
	}

	/** What is torn off flies on by itself, a little apart from the rest, scattered by as much as {@code scatter}. */
	private void shed(ServerWorld world, Vec3d from, int part, Vec3d velocity, double scatter) {
		if (world.getEntitiesByClass(CorpseEntity.class, Box.of(from, 12, 6, 12), other -> other.piece() != STAIN).size() >= CROWD) {
			return;
		}
		CorpseEntity piece = new CorpseEntity(MachineryRegistry.CORPSE, world);
		piece.dataTracker.set(BODY, body().copy());
		piece.dataTracker.set(PLAYER, player());
		piece.dataTracker.set(PLAYER_NAME, playerName());
		piece.dataTracker.set(PIECE, part);
		piece.dataTracker.set(BLOOD, part == CHUNK ? 0.15f : 0.3f);
		piece.weight = part == CHUNK ? 2 : 7;
		piece.wet = 900;
		piece.refreshPositionAndAngles(from.x, from.y, from.z, world.random.nextFloat() * 360f, 0f);
		double keep = 0.6 + world.random.nextDouble() * 0.6;
		piece.setVelocity(velocity.x * keep + (world.random.nextDouble() - 0.5) * scatter, Math.max(0, velocity.y) + 0.15 + world.random.nextDouble() * 0.7 * scatter,
				velocity.z * keep + (world.random.nextDouble() - 0.5) * scatter);
		world.spawnEntity(piece);
	}

	/**
	 * Blood left on the ground where nobody lies: where someone was hit, where a body came down, where flesh burst
	 * under a wheel. A splash that lands on another runs together with it.
	 */
	public static void splash(World at, double x, double y, double z, float blood) {
		if (!(at instanceof ServerWorld world) || blood <= 0.02f) {
			return;
		}
		for (CorpseEntity near : world.getEntitiesByClass(CorpseEntity.class, new Box(x - 0.7, y - 0.5, z - 0.7, x + 0.7, y + 0.5, z + 0.7), other -> other.piece() == STAIN)) {
			near.dataTracker.set(BLOOD, Math.min(1f, near.blood() + blood * 0.5f));
			near.wet = Math.max(near.wet, 600);
			near.age = Math.min(near.age, LIFETIME - SPLASH_LIFETIME);
			return;
		}
		CorpseEntity stain = new CorpseEntity(MachineryRegistry.CORPSE, world);
		stain.dataTracker.set(PIECE, STAIN);
		stain.dataTracker.set(BLOOD, Math.min(1f, blood));
		stain.wet = 600;
		stain.age = LIFETIME - SPLASH_LIFETIME;
		stain.refreshPositionAndAngles(x, y, z, world.random.nextFloat() * 360f, 0f);
		world.spawnEntity(stain);
	}

	/** Blood where someone was hit: the harder, the more of it. */
	public static void bleed(World at, Vec3d where, double amount) {
		if (!(at instanceof ServerWorld world) || amount <= 0) {
			return;
		}
		int drops = MathHelper.clamp((int) (amount * 6), 2, 60);
		world.spawnParticles(GolfGti.BLOOD, where.x, where.y, where.z, drops, 0.2, 0.2, 0.2, 0.16);
		world.spawnParticles(new DustParticleEffect(new Vector3f(BLOOD_RED, 0f, 0f), 1.4f), where.x, where.y, where.z, drops / 4 + 1, 0.3, 0.3, 0.3, 0.02);
	}

	public NbtCompound body() {
		return this.dataTracker.get(BODY);
	}

	public Optional<UUID> player() {
		return this.dataTracker.get(PLAYER);
	}

	public String playerName() {
		return this.dataTracker.get(PLAYER_NAME);
	}

	public int piece() {
		return this.dataTracker.get(PIECE);
	}

	/** How wet its blood still is, 0 to 1. */
	public float wetness() {
		return this.dataTracker.get(WETNESS) / 10f;
	}

	public int missing() {
		return this.dataTracker.get(MISSING);
	}

	public float squash() {
		return this.dataTracker.get(SQUASH);
	}

	public float blood() {
		return this.dataTracker.get(BLOOD);
	}

	/** Whether it lies on the ground, where its blood runs out round it, and not on a vehicle or in the air. */
	public boolean onRoad() {
		return piece() == STAIN || isOnGround() && this.dataTracker.get(RIDES) < 0f;
	}

	/** How far its blood has run out round it on the ground, in blocks from its middle. */
	public float pool(float tickDelta) {
		int piece = piece();
		if (piece == STAIN) {
			return blood() * 1.25f + squash() * 0.5f;
		}
		return blood() * (0.35f + 0.9f * Math.min(1f, (this.age + tickDelta) / 300f)) + squash() * (piece == 0 ? 0.5f : 0.15f);
	}

	/** Half its width as it lies, for what passes over it. */
	private double reach() {
		int piece = piece();
		return piece == 0 ? 0.4 : piece == CHUNK ? 0.1 : 0.2;
	}

	@Override
	public EntityDimensions getDimensions(EntityPose pose) {
		int piece = piece();
		return piece == 0 ? super.getDimensions(pose) : piece == STAIN ? FLAT : piece == CHUNK ? SCRAP : LIMB;
	}

	@Override
	public void onTrackedDataSet(TrackedData<?> data) {
		super.onTrackedDataSet(data);
		if (PIECE.equals(data)) {
			calculateDimensions();
		}
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(BODY, new NbtCompound());
		builder.add(PLAYER, Optional.empty());
		builder.add(PLAYER_NAME, "");
		builder.add(SQUASH, 0f);
		builder.add(BLOOD, 0.5f);
		builder.add(RIDES, -1f);
		builder.add(PIECE, 0);
		builder.add(MISSING, 0);
		builder.add(WETNESS, 10);
		builder.add(STOW, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			if (this.lerpSteps > 0) {
				double t = 1.0 / this.lerpSteps;
				setPosition(MathHelper.lerp(t, getX(), this.lerpX), MathHelper.lerp(t, getY(), this.lerpY), MathHelper.lerp(t, getZ(), this.lerpZ));
				setYaw(getYaw() + MathHelper.wrapDegrees(this.lerpYaw - getYaw()) * (float) t);
				this.lerpSteps--;
			}
			Entity holder = getWorld().getEntityById(getAttachedOrElse(Drag.ROPED_TO, 0));
			int into = stowing();
			boolean hauled = holder != null || into != 0;
			this.prevDrag = this.drag;
			this.prevDragPhase = this.dragPhase;
			this.drag += MathHelper.clamp((hauled ? 1f : 0f) - this.drag, -0.1f, 0.15f);
			if (holder != null) {
				this.dragByHand = holder instanceof PlayerEntity;
			}
			if (into != 0) {
				if (this.stowTicks++ == 0 && getWorld().getEntityById(into) instanceof GolfEntity car) {
					car.bootOpenedAt = car.age;
				}
			} else {
				this.stowTicks = 0;
			}
			double dx = getX() - this.prevX;
			double dy = getY() - this.prevY;
			double dz = getZ() - this.prevZ;
			float moved = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			this.prevTumble = this.tumble;
			// Thrown, it turns over and over; lying on a car that drives on, or at rest, it does not
			if (hauled) {
				// Each heave of it is a step of whoever hauls it; behind a car it rattles along
				this.dragPhase += Math.min((float) Math.sqrt(dx * dx + dz * dz) * 2.2f, 0.45f);
			}
			if (moved > 0.08f && this.dataTracker.get(RIDES) < 0f && !hauled) {
				this.tumble += 8f + moved * 30f;
			} else {
				float rest = Math.round(this.tumble / 360f) * 360f;
				this.tumble += MathHelper.clamp(rest - this.tumble, -25f, 25f);
			}
			return;
		}
		if (this.wet > 0) {
			this.wet -= getWorld().hasRain(getBlockPos().up()) ? 5 : 1;
		}
		int wetness = MathHelper.clamp((this.wet + 59) / 60, 0, 10);
		if (wetness != this.dataTracker.get(WETNESS)) {
			this.dataTracker.set(WETNESS, wetness);
		}
		if (piece() == STAIN) {
			stain();
			return;
		}
		if (stowing() != 0 && stowStep()) {
			return;
		}
		if (this.age > (piece() == CHUNK ? LIFETIME / 5 : LIFETIME) && !dev.golfgti.crime.Message.keeps(this, this.age)) {
			fade();
			return;
		}
		if (piece() == 0 && this.age % 40 == 7 && this.age < FRESH) {
			draw();
		}
		// Where something was torn off, it goes on bleeding for a while
		if (this.age < 160 && this.age % 6 == 0 && (missing() != 0 || piece() != 0 && piece() != CHUNK)) {
			bleed(getWorld(), getPos().add(0, 0.25, 0), 1);
		}
		GolfEntity under = null;
		double top = 0;
		for (GolfEntity car : getWorld().getEntitiesByClass(GolfEntity.class, getBoundingBox().expand(9.0, 3.0, 9.0), Entity::isAlive)) {
			double yaw = Math.toRadians(car.getYaw());
			double fx = -Math.sin(yaw);
			double fz = Math.cos(yaw);
			double along = (getX() - car.getX()) * fx + (getZ() - car.getZ()) * fz;
			double across = (getX() - car.getX()) * fz - (getZ() - car.getZ()) * fx;
			if (along > car.outlineNose() || along < car.outlineTail()) {
				continue;
			}
			double[] slice = car.sliceAt(along);
			if (Math.abs(across) > slice[2]) {
				continue;
			}
			double feet = getY() - car.getY();
			if (feet >= slice[3] - 0.7 && feet <= slice[3] + 0.6) {
				// Come down on the bonnet, the roof or the load
				under = car;
				top = slice[3];
			} else if (feet < 0.5 && isOnGround() && this.age > 4) {
				beneath(car, across, along);
				if (isRemoved()) {
					return;
				}
			}
		}
		if (onRoad()) {
			wetTyres();
		}
		Vec3d velocity = getVelocity();
		if (under != null && velocity.y <= 0.05) {
			// It lies on the car and is carried, held by no more than its own weight on the paint
			double carX = under.stepX();
			double carZ = under.stepZ();
			double vx = velocity.x + MathHelper.clamp(carX - velocity.x, -0.02, 0.02);
			double vz = velocity.z + MathHelper.clamp(carZ - velocity.z, -0.02, 0.02);
			setVelocity(vx, 0, vz);
			setPosition(getX() + vx, under.getY() + top, getZ() + vz);
			setOnGround(true);
			this.dataTracker.set(RIDES, (float) top);
			// It bleeds onto the car it lies on
			if (this.age < 300 && this.age % 10 == 0 && piece() != CHUNK) {
				under.addBlood(GolfEntity.BLOOD_TOP, 0.03f);
			}
			return;
		}
		this.dataTracker.set(RIDES, -1f);
		Vec3d wanted = new Vec3d(velocity.x, velocity.y - 0.07, velocity.z);
		if (isTouchingWater()) {
			wanted = new Vec3d(wanted.x * 0.8, Math.max(wanted.y, -0.04), wanted.z * 0.8);
		}
		setVelocity(wanted);
		Vec3d free = OutlineSweep.limitLoose(this, wanted);
		move(MovementType.SELF, free);
		Vec3d after = getVelocity();
		// A body does not bounce: what it hits takes nearly all its speed, and it leaves some of itself there
		boolean struck = free.x != wanted.x || free.z != wanted.z || after.x == 0 && wanted.x != 0 || after.z == 0 && wanted.z != 0;
		double vx = free.x != wanted.x || after.x == 0 && wanted.x != 0 ? -wanted.x * 0.12 : after.x;
		double vz = free.z != wanted.z || after.z == 0 && wanted.z != 0 ? -wanted.z * 0.12 : after.z;
		double vy = after.y;
		double speed = Math.sqrt(wanted.x * wanted.x + wanted.z * wanted.z);
		if (struck && speed > 0.25) {
			bleed(getWorld(), getPos().add(0, 0.4, 0), speed * 8);
			playSound(GolfGti.BODY_HIT, 0.7f, 0.8f);
		}
		if (isOnGround()) {
			if (wanted.y < -0.3) {
				// Landing
				bleed(getWorld(), getPos().add(0, 0.2, 0), -wanted.y * 6);
				playSound(piece() == 0 ? GolfGti.BODY_HIT : GolfGti.GORE_SPLAT, 0.7f, 0.85f);
				splash(getWorld(), getX(), getY(), getZ(), (float) Math.min(0.45, -wanted.y * 0.5) * (piece() == 0 ? 1f : 0.5f));
			}
			vy = wanted.y < -0.35 ? -wanted.y * 0.18 : 0;
			vx *= 0.74;
			vz *= 0.74;
			// Sliding, it leaves a smear behind it
			if (speed > 0.12 && this.age % 2 == 0 && getWorld() instanceof ServerWorld world) {
				world.spawnParticles(new DustParticleEffect(new Vector3f(BLOOD_RED, 0f, 0f), 1.2f), getX(), getY() + 0.1, getZ(), 2, 0.15, 0.02, 0.15, 0);
				if (this.age % 4 == 0 && piece() != CHUNK) {
					splash(world, getX(), getY(), getZ(), 0.12f);
				}
			}
		} else {
			vx *= 0.985;
			vz *= 0.985;
		}
		setVelocity(Math.abs(vx) < 0.003 ? 0 : vx, vy, Math.abs(vz) < 0.003 ? 0 : vz);
		jostle();
	}

	/** Bodies and pieces do not lie in one another: what meets is slowed and what overlaps is eased apart. */
	private void jostle() {
		for (CorpseEntity other : getWorld().getEntitiesByClass(CorpseEntity.class, getBoundingBox(), other -> other != this && other.piece() != STAIN && other.isAlive())) {
			double dx = other.getX() - getX();
			double dz = other.getZ() - getZ();
			double apart = Math.sqrt(dx * dx + dz * dz);
			double room = (getWidth() + other.getWidth()) * 0.4;
			if (apart >= room) {
				continue;
			}
			double overlap = room - apart;
			if (apart < 1.0e-3) {
				// One on top of the other: any way out will do, but each must pick the opposite one
				float way = (getId() < other.getId() ? 0f : 180f) + (getId() ^ other.getId()) % 90;
				dx = MathHelper.cos(way * MathHelper.RADIANS_PER_DEGREE);
				dz = MathHelper.sin(way * MathHelper.RADIANS_PER_DEGREE);
				apart = 1;
			}
			double nx = dx / apart;
			double nz = dz / apart;
			double mine = other.weight / (this.weight + other.weight);
			Vec3d own = getVelocity();
			Vec3d theirs = other.getVelocity();
			// Flesh on flesh: most of the speed they meet with is shared out by weight, and none of it comes back
			double closing = Math.max(0, (own.x - theirs.x) * nx + (own.z - theirs.z) * nz) * 0.6;
			double ease = Math.min(0.02, overlap * 0.06);
			double push = closing + ease;
			setVelocity(own.x - nx * push * mine, own.y, own.z - nz * push * mine);
			other.setVelocity(theirs.x + nx * push * (1 - mine), theirs.y, theirs.z + nz * push * (1 - mine));
		}
	}

	/** Tyres that roll through the blood while it is wet carry it off, each wheel for itself. */
	private void wetTyres() {
		float spread = pool(0f);
		if (this.wet <= 0 || spread < 0.1f) {
			return;
		}
		float gives = 0.12f * Math.min(1f, blood() + 0.2f) * Math.min(1f, this.wet / 400f);
		for (GolfEntity car : getWorld().getEntitiesByClass(GolfEntity.class, getBoundingBox().expand(spread + 6.0, 1.0, spread + 6.0), Entity::isAlive)) {
			double carX = car.stepX();
			double carZ = car.stepZ();
			if (carX * carX + carZ * carZ < 0.0004 || Math.abs(car.getY() - getY()) > 0.8) {
				continue;
			}
			double yaw = Math.toRadians(car.getYaw());
			double fx = -Math.sin(yaw);
			double fz = Math.cos(yaw);
			double along = (getX() - car.getX()) * fx + (getZ() - car.getZ()) * fz;
			double across = (getX() - car.getX()) * fz - (getZ() - car.getZ()) * fx;
			for (int wheel = 0; wheel < 4; wheel++) {
				if (car.isWheelLost(wheel)) {
					continue;
				}
				double side = across - car.wheelAcross(wheel);
				// A crawler's track lies on the ground from one end to the other
				double fore = car.spec.tracked ? Math.max(0, Math.abs(along) - car.spec.wheelbase / 2) : along - car.wheelAlong(wheel);
				double near = spread + Impact.TREAD;
				if (side * side + fore * fore < near * near) {
					car.addTyreBlood(wheel, gives);
					if (carX * carX + carZ * carZ > 0.04) {
						// At speed it is thrown up into the arch as well
						car.addBlood(GolfEntity.BLOOD_SILLS, gives * 0.5f);
					}
				}
			}
		}
	}

	public int stowing() {
		return this.dataTracker.get(STOW);
	}

	/** How far it is into the boot, from 0 on the ground to 1 inside. */
	public float stowProgress(float tickDelta) {
		return stowing() == 0 ? 0f : Math.min(1f, (this.stowTicks + tickDelta) / STOW_TIME);
	}

	/** Lifted off the ground and into this vehicle's boot. */
	void stowInto(GolfEntity car) {
		this.stowFrom = getPos();
		this.stowTicks = 0;
		this.dataTracker.set(STOW, car.getId());
	}

	/** One tick of the lift: up off the ground, over the sill and down into the boot. False once there is no boot to go into. */
	private boolean stowStep() {
		if (!(getWorld().getEntityById(stowing()) instanceof GolfEntity car) || car.isRemoved() || this.stowFrom == null) {
			this.dataTracker.set(STOW, 0);
			return false;
		}
		this.stowTicks++;
		float t = Math.min(1f, this.stowTicks / (float) STOW_TIME);
		float eased = t * t * (3f - 2f * t);
		Vec3d to = Drag.bootPoint(car);
		setPosition(MathHelper.lerp(eased, this.stowFrom.x, to.x), MathHelper.lerp(eased, this.stowFrom.y, to.y) + MathHelper.sin(MathHelper.PI * t) * 0.4, MathHelper.lerp(eased, this.stowFrom.z, to.z));
		setVelocity(Vec3d.ZERO);
		setOnGround(false);
		// It goes in across the car, whichever way round is nearer
		float across = MathHelper.wrapDegrees(car.getYaw() - getYaw());
		if (Math.abs(across) > 90f) {
			across = MathHelper.wrapDegrees(across + 180f);
		}
		setYaw(getYaw() + MathHelper.clamp(across, -14f, 14f));
		if (this.stowTicks >= STOW_TIME) {
			this.dataTracker.set(STOW, 0);
			Drag.stowed(this, car);
		}
		return true;
	}

	/** Turned, a little each tick, to lie along the way it is pulled: head first by the arm, feet first on a rope. */
	void turnAlong(double dx, double dz, boolean headFirst) {
		float wanted = (float) Math.toDegrees(headFirst ? Math.atan2(-dz, -dx) : Math.atan2(dz, dx));
		setYaw(getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(wanted - getYaw()), -16f, 16f));
	}

	/** When the body goes, its blood stays on the road. */
	private void fade() {
		if (piece() == 0 && isOnGround() && this.dataTracker.get(RIDES) < 0f) {
			this.dataTracker.set(PIECE, STAIN);
			this.age = 0;
			this.wet = Math.max(this.wet, 1200);
			setVelocity(Vec3d.ZERO);
		} else {
			discard();
		}
	}

	/** A stain dries where it is; rain washes it away, and while it is fresh, tyres that cross it carry some of it off. */
	private void stain() {
		if (getWorld().hasRain(getBlockPos().up())) {
			this.age += 9;
		}
		if (this.age > LIFETIME) {
			discard();
			return;
		}
		wetTyres();
	}

	/**
	 * A vehicle is over the body: the blade shoves it along, a bumper that reaches it knocks it on, the wheel that
	 * passes over it flattens it, and a low floor drags it.
	 */
	private void beneath(GolfEntity car, double across, double along) {
		double carX = car.stepX();
		double carZ = car.stepZ();
		double moving = Math.sqrt(carX * carX + carZ * carZ);
		if (moving < 0.04) {
			return;
		}
		if (car.smash.isBladeDown()) {
			setVelocity(carX * 1.02, getVelocity().y, carZ * 1.02);
			return;
		}
		int piece = piece();
		double yaw = Math.toRadians(car.getYaw());
		double forward = -Math.sin(yaw) * carX + Math.cos(yaw) * carZ;
		// How far it is behind the end of the car that leads
		double behind = forward >= 0 ? car.outlineNose() - along : along - car.outlineTail();
		double stands = getHeight() * (1f - 0.82f * squash());
		if (piece == 0 && moving >= 0.15 && behind < 0.5 + moving && stands > car.spec.wheelRadius * 0.55 && this.age - this.struckAt > 30) {
			struck(car, carX, carZ, moving, forward >= 0);
			return;
		}
		int wheel;
		if (car.spec.tracked) {
			wheel = Math.abs(across) > car.spec.track - 0.6 ? across > 0 ? 0 : 1 : -1;
		} else {
			wheel = Impact.wheelOver(across, along, car.spec.track, car.spec.frontAxle, car.spec.rearAxle, reach(), moving);
		}
		if (wheel >= 0 && car.isWheelLost(wheel)) {
			wheel = -1;
		}
		if (wheel < 0) {
			if (car.spec.wheelRadius < 0.45f && piece == 0) {
				// Caught under a low car and dragged a little way
				setVelocity(carX * 0.5, getVelocity().y, carZ * 0.5);
			}
			return;
		}
		// One wheel bears on it once as it passes; the one behind it on the same side does so again
		if (this.age - this.crushedAt < (wheel == this.crushedBy ? 14 : 2)) {
			return;
		}
		this.crushedAt = this.age;
		this.crushedBy = wheel;
		this.wet = Math.max(this.wet, 1200);
		ServerWorld world = (ServerWorld) getWorld();
		// What is squeezed out goes sideways, away from under the tyre
		double out = across >= car.wheelAcross(wheel) ? 1 : -1;
		Vec3d spurt = new Vec3d(carX * 0.3 + Math.cos(yaw) * out * 0.12, 0, carZ * 0.3 + Math.sin(yaw) * out * 0.12);
		float press = (float) MathHelper.clamp(car.effectiveMass() / 6000, 0.12, 1.0);
		if (piece == CHUNK) {
			// Flesh bursts and is gone
			car.addTyreBlood(wheel, 0.12f);
			bleed(world, getPos().add(0, 0.1, 0), 2);
			playSound(GolfGti.GORE_SPLAT, 0.8f, 1.2f);
			splash(world, getX(), getY(), getZ(), 0.18f);
			discard();
			return;
		}
		car.addTyreBlood(wheel, piece == 0 ? 0.45f : 0.25f);
		car.addBlood(GolfEntity.BLOOD_SILLS, piece == 0 ? 0.15f : 0.06f);
		float was = squash();
		float now = Math.min(1f, was + (piece == 0 ? press : Math.max(0.5f, press)));
		this.dataTracker.set(SQUASH, now);
		this.dataTracker.set(BLOOD, Math.min(1f, blood() + 0.25f));
		bleed(world, getPos().add(0, 0.2, 0), 3 + now * 8);
		playSound(GolfGti.BODY_CRUSH, 1f, 0.9f + this.random.nextFloat() * 0.2f);
		// The car feels the bump by how much the body weighs against it
		double drag = Math.min(0.6, this.weight / car.effectiveMass() * moving * 20);
		car.crash.shove(-carX / moving * drag, -carZ / moving * drag, 0f);
		if (piece != 0) {
			if (now >= 1f) {
				// A limb gone over twice is no longer one
				shed(world, getPos().add(0, 0.1, 0), CHUNK, spurt, 0.25);
				splash(world, getX(), getY(), getZ(), 0.25f);
				playSound(GolfGti.GORE_SPLAT, 1f, 0.8f);
				discard();
				return;
			}
			setVelocity(carX * 0.25, 0, carZ * 0.25);
			return;
		}
		boolean whole = tears();
		if (whole && this.random.nextFloat() < MathHelper.clamp(car.effectiveMass() / 2500, 0.3, 1.0)) {
			// What the wheel bears on comes away from the rest
			sever(world, spurt, 1);
			shed(world, getPos().add(0, 0.15, 0), CHUNK, spurt, 0.3);
		}
		if (now >= 1f && was < 1f) {
			// Nothing left that holds together
			playSound(GolfGti.BODY_CRUSH, 1f, 0.7f);
			bleed(world, getPos().add(0, 0.3, 0), 10);
			if (whole) {
				sever(world, spurt, 5);
				for (int i = 0, scraps = 2 + this.random.nextInt(3); i < scraps; i++) {
					shed(world, getPos().add(0, 0.15, 0), CHUNK, spurt, 0.5);
				}
			}
			for (int i = 0, bones = 1 + this.random.nextInt(2); i < bones; i++) {
				ItemEntity bone = new ItemEntity(world, getX(), getY() + 0.3, getZ(), new ItemStack(Items.BONE));
				bone.setVelocity(carX * 0.6 + (this.random.nextDouble() - 0.5) * 0.3, 0.25 + this.random.nextDouble() * 0.15, carZ * 0.6 + (this.random.nextDouble() - 0.5) * 0.3);
				bone.setPickupDelay(40);
				world.spawnEntity(bone);
			}
		}
		setVelocity(carX * 0.25, 0, carZ * 0.25);
	}

	/** Whether it is of a kind that comes apart: the young are left in one piece. */
	private boolean tears() {
		NbtCompound body = body();
		return player().isPresent() || !body.isEmpty() && !body.getBoolean("IsBaby") && body.getInt("Age") >= 0;
	}

	/** Villagers and witches keep their arms folded in one part, which goes as the right one. */
	private boolean foldedArms() {
		String kind = body().getString("id");
		return kind.equals("minecraft:villager") || kind.equals("minecraft:wandering_trader") || kind.equals("minecraft:witch");
	}

	/** Takes up to this many of the limbs the body still has off it, to lie beside it. */
	private void sever(ServerWorld world, Vec3d velocity, int limbs) {
		int missing = missing();
		for (int part = HEAD; part <= LEG_L && limbs > 0; part <<= 1) {
			// Tried from a different limb each time, so that it is not always the head
			int pick = HEAD << (Integer.numberOfTrailingZeros(part) + this.age) % 5;
			if ((missing & pick) == 0 && !(pick == ARM_L && foldedArms())) {
				missing |= pick;
				limbs--;
				shed(world, getPos().add(0, 0.15, 0), pick, velocity, 0.2);
			}
		}
		this.dataTracker.set(MISSING, missing);
	}

	/**
	 * The end of a moving vehicle meets the body where it lies: it is knocked on ahead and up, turning over again,
	 * and the vehicle catches it up and goes over it.
	 */
	private void struck(GolfEntity car, double carX, double carZ, double moving, boolean nose) {
		this.struckAt = this.age;
		this.wet = Math.max(this.wet, 600);
		double share = Impact.share(this.weight, car.effectiveMass());
		double keep = (0.75 + this.random.nextDouble() * 0.35) * Math.min(1.0, share * 1.6);
		setVelocity(carX * keep + (this.random.nextDouble() - 0.5) * 0.08, 0.08 + Math.min(0.12, moving * 0.15), carZ * keep + (this.random.nextDouble() - 0.5) * 0.08);
		setOnGround(false);
		this.dataTracker.set(SQUASH, Math.min(0.6f, squash() + 0.08f));
		bleed(getWorld(), getPos().add(0, 0.3, 0), 2 + moving * 10);
		playSound(GolfGti.BODY_HIT, 0.9f, 0.85f);
		car.addBlood(nose ? GolfEntity.BLOOD_NOSE : GolfEntity.BLOOD_TAIL, (float) Math.min(0.2, moving * 0.25));
		double loss = (1 - share) * moving * 20 * 0.5;
		if (loss > 0.2) {
			car.crash.shove(-carX / moving * loss, -carZ / moving * loss, 0f);
		}
		// From some 60 km/h the blow takes a limb off it
		if (moving >= 0.85 && getWorld() instanceof ServerWorld world && tears()) {
			sever(world, getVelocity(), 1);
		}
	}

	@Override
	public boolean canHit() {
		return !isRemoved() && piece() != STAIN;
	}

	@Override
	public boolean isAttackable() {
		return true;
	}

	/** A body in the open is seen and smelt: villagers who catch sight of it take fright, and zombies with nothing better to do come to it. */
	private void draw() {
		World world = getWorld();
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, getBoundingBox().expand(10, 4, 10), v -> v.isAlive() && v.squaredDistanceTo(this) < 100)) {
			dev.golfgti.combat.Trauma.frighten(villager);
		}
		for (ZombieEntity zombie : world.getEntitiesByClass(ZombieEntity.class, getBoundingBox().expand(24, 8, 24), z -> z.isAlive() && z.getTarget() == null)) {
			if (zombie.squaredDistanceTo(this) > 4 && (zombie.getNavigation().isIdle() || this.age % 200 == 7)) {
				zombie.getNavigation().startMovingTo(getX(), getY(), getZ(), 1.0);
			}
		}
	}

	/** A blow from a player clears it away. */
	@Override
	public boolean damage(DamageSource source, float amount) {
		if (getWorld().isClient || isRemoved() || piece() == STAIN || !(source.getAttacker() instanceof PlayerEntity)) {
			return false;
		}
		bleed(getWorld(), getPos().add(0, 0.3, 0), 2);
		playSound(GolfGti.GORE_SPLAT, 0.7f, 1f);
		fade();
		return true;
	}

	@Override
	public Box getVisibilityBoundingBox() {
		return getBoundingBox().expand(2.5);
	}

	@Override
	public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
		this.lerpX = x;
		this.lerpY = y;
		this.lerpZ = z;
		this.lerpYaw = yaw;
		this.lerpSteps = Math.max(interpolationSteps, 3);
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		this.dataTracker.set(BODY, nbt.getCompound("Body"));
		this.dataTracker.set(PLAYER, nbt.containsUuid("Player") ? Optional.of(nbt.getUuid("Player")) : Optional.empty());
		this.dataTracker.set(PLAYER_NAME, nbt.getString("PlayerName"));
		this.dataTracker.set(SQUASH, nbt.getFloat("Squash"));
		this.dataTracker.set(BLOOD, nbt.getFloat("Blood"));
		this.dataTracker.set(PIECE, nbt.getInt("Piece"));
		this.dataTracker.set(MISSING, nbt.getInt("Missing"));
		this.weight = nbt.contains("Weight") ? nbt.getDouble("Weight") : 80;
		this.age = nbt.getInt("Age");
		this.wet = nbt.getInt("Wet");
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		nbt.put("Body", body());
		player().ifPresent(uuid -> nbt.putUuid("Player", uuid));
		nbt.putString("PlayerName", playerName());
		nbt.putFloat("Squash", squash());
		nbt.putFloat("Blood", blood());
		nbt.putInt("Piece", piece());
		nbt.putInt("Missing", missing());
		nbt.putDouble("Weight", this.weight);
		nbt.putInt("Age", this.age);
		nbt.putInt("Wet", this.wet);
	}
}
