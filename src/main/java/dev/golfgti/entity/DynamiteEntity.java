package dev.golfgti.entity;

import java.util.ArrayList;
import java.util.List;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Dynamite;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Trauma;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;

/**
 * A stick of dynamite out of the hand, its fuse burning: it flies, turns over, comes off what it strikes and lies
 * where it stops until the fuse is gone. Then the ground goes, and whatever stood near is dealt with by how near.
 */
public class DynamiteEntity extends ProjectileEntity {
	private static final TrackedData<Integer> FUSE = DataTracker.registerData(DynamiteEntity.class, TrackedDataHandlerRegistry.INTEGER);

	/** How far over it has turned, in degrees, for whoever draws it. */
	public float spin;
	public float prevSpin;

	public DynamiteEntity(EntityType<? extends DynamiteEntity> type, World world) {
		super(type, world);
	}

	public DynamiteEntity(World world, LivingEntity thrower, int fuse) {
		this(GolfGti.DYNAMITE_STICK, world);
		setOwner(thrower);
		this.dataTracker.set(FUSE, fuse);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(FUSE, Dynamite.FUSE_TICKS);
	}

	public int fuse() {
		return this.dataTracker.get(FUSE);
	}

	@Override
	protected double getGravity() {
		return 0.045;
	}

	@Override
	public void tick() {
		super.tick();
		World world = getWorld();
		if (!world.isClient) {
			int fuse = fuse() - 1;
			if (fuse <= 0) {
				explode((ServerWorld) world);
				return;
			}
			this.dataTracker.set(FUSE, fuse);
			if (this.age % 9 == 1) {
				world.playSound(null, getX(), getY(), getZ(), GolfGti.DYNAMITE_FUSE, SoundCategory.NEUTRAL, 0.8f, 0.95f + this.random.nextFloat() * 0.1f);
			}
		}
		applyGravity();
		Vec3d before = getVelocity();
		if (isTouchingWater()) {
			before = before.multiply(0.8);
		}
		if (!world.isClient && before.lengthSquared() > 0.01) {
			EntityHitResult met = ProjectileUtil.getEntityCollision(world, this, getPos(), getPos().add(before), getBoundingBox().stretch(before).expand(0.5), this::canHit);
			if (met != null) {
				// It is a stick of paper and sawdust: it drops off whoever it strikes
				before = new Vec3d(before.x * -0.15, Math.min(before.y, 0.0), before.z * -0.15);
				world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_WOOD_HIT, SoundCategory.NEUTRAL, 0.4f, 1.4f);
			}
		}
		setVelocity(before);
		boolean flying = !isOnGround();
		move(MovementType.SELF, before);
		Vec3d after = getVelocity();
		double x = after.x;
		double y = after.y;
		double z = after.z;
		// What it struck has taken that part of its speed: some of it comes back the other way
		if (this.horizontalCollision) {
			x = after.x == 0 ? -before.x * 0.4 : x;
			z = after.z == 0 ? -before.z * 0.4 : z;
		}
		if (this.verticalCollision) {
			y = Math.abs(before.y) > 0.2 ? -before.y * 0.35 : 0;
			if (flying && before.y < -0.2 && !world.isClient) {
				world.playSound(null, getX(), getY(), getZ(), SoundEvents.BLOCK_WOOD_STEP, SoundCategory.NEUTRAL, 0.5f, 1.3f);
			}
		}
		double drag = isOnGround() ? 0.6 : 0.99;
		setVelocity(x * drag, y, z * drag);

		if (world.isClient) {
			this.prevSpin = this.spin;
			double speed = getVelocity().horizontalLength();
			if (isOnGround() && speed < 0.05) {
				// It comes to rest lying down
				float flat = Math.round((this.spin - 90f) / 180f) * 180f + 90f;
				this.spin += (flat - this.spin) * 0.5f;
			} else {
				this.spin += (float) (18.0 + speed * 40.0);
			}
			sparks(world, getPos().add(0, 0.2, 0), this.random);
		}
	}

	/** The fuse spitting: sparks thrown off it and a thread of smoke. */
	public static void sparks(World world, Vec3d at, Random random) {
		for (int i = 0; i < 2; i++) {
			world.addParticle(GolfGti.SPARK, at.x, at.y, at.z, random.nextGaussian() * 0.05, 0.04 + random.nextFloat() * 0.08, random.nextGaussian() * 0.05);
		}
		if (random.nextInt(3) == 0) {
			world.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0, 0.03, 0);
		}
	}

	private record Near(LivingEntity body, Vec3d centre, float closeness) {
	}

	private void explode(ServerWorld world) {
		Vec3d at = getPos().add(0, 0.15, 0);
		discard();
		// Who stood where is taken before the blast throws them about
		List<Near> near = new ArrayList<>();
		for (LivingEntity body : world.getEntitiesByClass(LivingEntity.class, Box.of(at, Dynamite.REACH * 2, Dynamite.REACH * 2, Dynamite.REACH * 2), body -> body.isAlive() && !body.isSpectator())) {
			Vec3d centre = body.getPos().add(0, body.getHeight() * 0.5, 0);
			float closeness = Dynamite.closeness(centre.distanceTo(at), Explosion.getExposure(at, body));
			if (closeness > 0f) {
				near.add(new Near(body, centre, closeness));
			}
		}
		world.createExplosion(this, at.x, at.y, at.z, Dynamite.POWER, false, World.ExplosionSourceType.TNT);
		// The game's own report is the crack; this is the weight under it, and it carries
		world.playSound(null, at.x, at.y, at.z, GolfGti.DYNAMITE_BLAST, SoundCategory.BLOCKS, 1f, 1f);
		world.spawnParticles(GolfGti.FLASH, at.x, at.y + 0.6, at.z, 1, 0, 0, 0, 0);
		world.spawnParticles(GolfGti.FIREBALL, at.x, at.y + 0.7, at.z, 9, 0.8, 0.5, 0.8, 0.06);
		world.spawnParticles(GolfGti.FLAME, at.x, at.y + 0.6, at.z, 22, 1.1, 0.7, 1.1, 0.12);
		world.spawnParticles(GolfGti.SPARK, at.x, at.y + 0.6, at.z, 36, 0.7, 0.5, 0.7, 0.3);
		world.spawnParticles(GolfGti.DUST, at.x, at.y + 0.4, at.z, 26, 1.8, 0.4, 1.8, 0.05);
		world.spawnParticles(GolfGti.SMOKE_DARK, at.x, at.y + 1.2, at.z, 18, 1.0, 0.8, 1.0, 0.05);
		world.spawnParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x, at.y + 1.0, at.z, 6, 0.6, 0.4, 0.6, 0.01);
		for (Near one : near) {
			tear(world, one, at);
		}
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, Box.of(at, 64, 32, 64), LivingEntity::isAlive)) {
			Trauma.frighten(villager);
		}
	}

	/** What the blast leaves of one body that stood near it. */
	private static void tear(ServerWorld world, Near one, Vec3d at) {
		LivingEntity body = one.body();
		Dynamite.Fate fate = Dynamite.fate(one.closeness());
		if (fate == Dynamite.Fate.WHOLE) {
			return;
		}
		Random random = world.random;
		Vec3d away = one.centre().subtract(at);
		away = away.lengthSquared() < 1e-4 ? new Vec3d(0, 1, 0) : away.normalize();
		Vec3d thrown = new Vec3d(away.x * (0.25 + one.closeness() * 0.6), 0.25 + one.closeness() * 0.35, away.z * (0.25 + one.closeness() * 0.6));
		float harm = one.closeness() * 30f;
		int[] limbs = {CorpseEntity.ARM_R, CorpseEntity.ARM_L, CorpseEntity.LEG_R, CorpseEntity.LEG_L};
		int every = CorpseEntity.HEAD | Trauma.ARMS | Trauma.LEGS;
		CorpseEntity.bleed(world, one.centre(), harm);
		if (body.isDead()) {
			int off = 0;
			int shattered = 0;
			float violence = 12f;
			if (fate == Dynamite.Fate.IN_PIECES) {
				off = shattered = every;
				violence = 34f;
				ShotgunItem.burst(world, one.centre(), away);
				ShotgunItem.burst(world, one.centre().add(0, body.getHeight() * 0.3, 0), away);
			} else if (fate == Dynamite.Fate.TORN) {
				for (int i = 0; i < 3; i++) {
					int limb = limbs[random.nextInt(limbs.length)];
					off |= limb;
					if (random.nextBoolean()) {
						shattered |= limb;
					}
				}
				violence = 19.5f;
				ShotgunItem.burst(world, one.centre(), away);
			} else {
				off = limbs[random.nextInt(limbs.length)];
				violence = 15f;
			}
			Trauma.tear(body, every | Trauma.TORSO, off | Trauma.TORSO);
			CorpseEntity.leave(body, thrown, 1f, violence, off, shattered);
			CorpseEntity.splash(world, one.centre().x + away.x * 1.5, body.getY(), one.centre().z + away.z * 1.5, 0.4f);
			return;
		}
		// It lived: what was towards the blast is laid open, and from nearer some of it is gone
		int open = Trauma.TORSO;
		int count = fate == Dynamite.Fate.MAIMED ? 0 : fate == Dynamite.Fate.TORN ? 1 : 2;
		for (int i = 0; i < count; i++) {
			int limb = limbs[random.nextInt(limbs.length)];
			if (random.nextBoolean() ? Trauma.shatter(body, limb, thrown) : Trauma.sever(body, limb, thrown)) {
				open |= limb;
			}
		}
		Trauma.tear(body, every | Trauma.TORSO, open);
		Wounds.open(body, harm);
		Trauma.breakBone(body, random.nextBoolean(), Math.max(6f, harm * 0.5f));
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("Fuse", fuse());
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.dataTracker.set(FUSE, nbt.contains("Fuse") ? nbt.getInt("Fuse") : Dynamite.FUSE_TICKS);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 96 * 96;
	}

	public float spin(float tickDelta) {
		return MathHelper.lerp(tickDelta, this.prevSpin, this.spin);
	}

	/** The blast of one stick does not snuff out the next, nor set it off: each has its own fuse. */
	@Override
	public boolean isImmuneToExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public boolean canHit() {
		return false;
	}

	@Override
	protected boolean canHit(Entity entity) {
		return super.canHit(entity) && entity instanceof LivingEntity;
	}
}
