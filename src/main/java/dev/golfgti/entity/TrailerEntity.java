package dev.golfgti.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import dev.golfgti.block.CustomsWorkbenchBlock;
import dev.golfgti.tuning.Tuning;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A two-wheeled car trailer. Its position is that of its axle. Hitched to a vehicle with a tow hitch it follows with
 * articulated kinematics, forwards or in reverse; a car brought up behind it is winched up the ramps and held on the
 * deck until it is let down again.
 */
public class TrailerEntity extends Entity implements dev.golfgti.tuning.Tunable {
	/** Axle to hitch, along the drawbar. */
	public static final double DRAWBAR = 3.9;
	/** Deck extents from the axle, and its height above the ground. */
	public static final double DECK_FRONT = 2.4;
	public static final double DECK_REAR = -3.4;
	public static final double DECK_HEIGHT = 0.7;
	public static final double HALF_WIDTH = 1.2;
	public static final int STATE_EMPTY = 0;
	public static final int STATE_LOADED = 1;
	public static final int STATE_WINCHING = 2;
	private static final int WINCH_TICKS = 40;
	private static final double TRAILER_KG = 650;

	private static final TrackedData<Integer> STATE = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Boolean> HITCHED = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	/** The workshop's fittings, packed as a car's are, and the colour of the paintwork; white leaves it as galvanised. */
	private static final TrackedData<Long> MODS = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.LONG);
	private static final TrackedData<Integer> COLOR = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** The tractor and the car on the deck by their network ids, so that each client can keep them together itself; -1 for none. */
	private static final TrackedData<Integer> TRACTOR_ID = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> CARRIED_ID = DataTracker.registerData(TrailerEntity.class, TrackedDataHandlerRegistry.INTEGER);
	public static final int BARE_COLOR = 0xFFFFFF;
	/** How far round the trailer folds against its tractor, in degrees, before the drawbar meets the tail. */
	private static final float MAX_BEND = 55f;

	private UUID tractor;
	private int tractorLost;
	private UUID carried;
	private int carriedLost;
	private int winch;
	private boolean unloading;
	private Vec3d winchFrom = Vec3d.ZERO;
	private float winchYaw;
	/** Who stood on the deck last tick, and where. */
	private Map<Entity, Vec3d> aboard = new HashMap<>();

	private int lerpSteps;
	private double lerpX;
	private double lerpY;
	private double lerpZ;
	private double lerpYaw;
	/** Client: wheel turning, and how far the ramps are up (0 down, 1 up). */
	public float wheelSpin;
	public float prevWheelSpin;
	public float ramp;
	public float prevRamp;
	private Vec3d lastPos = Vec3d.ZERO;
	/** Server: blocks per second over the last tick. */
	private double speed;
	private Vec3d lastServerPos;
	/** Client: fittings shown while the order sheet is open. */
	private boolean previewing;
	private long previewMods;
	private int previewColor = -1;

	public TrailerEntity(EntityType<? extends TrailerEntity> type, World world) {
		super(type, world);
	}

	/** Whether this vehicle has a hitch the trailer will go on. */
	public static boolean canTow(VehicleSpec spec) {
		return switch (spec.id) {
			case "pickup", "crew_pickup", "box_truck", "dump_truck" -> true;
			default -> false;
		};
	}

	public boolean carries(GolfEntity car) {
		return car.getUuid().equals(this.carried);
	}

	public int state() {
		return this.dataTracker.get(STATE);
	}

	public boolean isHitched() {
		return this.dataTracker.get(HITCHED);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(STATE, STATE_EMPTY);
		builder.add(HITCHED, false);
		builder.add(MODS, 0L);
		builder.add(COLOR, BARE_COLOR);
		builder.add(TRACTOR_ID, -1);
		builder.add(CARRIED_ID, -1);
	}

	// ------------------------------------------------------------------ geometry

	private Vec3d toWorld(double x, double y, double z) {
		return new Vec3d(x, y, z).rotateY((float) -Math.toRadians(getYaw())).add(getPos());
	}

	private Vec3d hitchPoint() {
		return toWorld(0, 0.6, DRAWBAR);
	}

	private static Vec3d tractorHitch(GolfEntity tractor) {
		return tractor.bodyToWorld(0, 0.6, tractor.spec.tail - 0.15);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		World world = getWorld();
		GolfEntity car = null;
		if (world.isClient) {
			car = isHitched() && world.getEntityById(this.dataTracker.get(TRACTOR_ID)) instanceof GolfEntity found && !found.isRemoved() ? found : null;
			clientTick(car);
		} else if (world instanceof ServerWorld server) {
			car = tickTractor(server);
			tickCarried(server);
			Vec3d here = getPos();
			this.speed = this.lastServerPos == null ? 0 : Math.hypot(here.x - this.lastServerPos.x, here.z - this.lastServerPos.z) * 20;
			this.lastServerPos = here;
		}
		if (car != null) {
			// The tractor draws the trailer after it at the end of its own tick, on both sides, so that the two are
			// never a tick's travel apart
			car.trailer = this;
			return;
		}
		Vec3d from = getPos();
		if (!world.isClient) {
			// Parked: it settles on the ground and stays there
			move(MovementType.SELF, new Vec3d(0, isOnGround() ? -0.05 : -0.3, 0));
		}
		deck(from, getYaw());
	}

	private void clientTick(GolfEntity tractor) {
		if (tractor != null) {
			// Behind a tractor it is placed from the tractor; what the server says only corrects a heading gone astray.
			// The axle goes round with it, or the next step would turn the trailer straight back to where it was
			if (this.lerpSteps > 0 && Math.abs(MathHelper.wrapDegrees((float) this.lerpYaw - getYaw())) > 35f) {
				setYaw((float) this.lerpYaw);
				seat(tractor);
			}
			this.lerpSteps = 0;
		} else if (this.lerpSteps > 0) {
			lerpPosAndRotation(this.lerpSteps, this.lerpX, this.lerpY, this.lerpZ, this.lerpYaw, 0);
			this.lerpSteps--;
		}
		this.prevWheelSpin = this.wheelSpin;
		this.prevRamp = this.ramp;
		Vec3d now = getPos();
		Vec3d step = now.subtract(this.lastPos);
		this.lastPos = now;
		double yaw = Math.toRadians(getYaw());
		double along = step.x * -Math.sin(yaw) + step.z * Math.cos(yaw);
		if (step.lengthSquared() < 25) {
			this.wheelSpin += (float) (along / 0.42);
		}
		float target = state() == STATE_LOADED ? 1f : 0f;
		this.ramp += MathHelper.clamp(target - this.ramp, -0.05f, 0.05f);
	}

	/** Finds the tractor and lays the trailer's weight on it. */
	private GolfEntity tickTractor(ServerWorld server) {
		if (this.tractor == null) {
			this.dataTracker.set(TRACTOR_ID, -1);
			return null;
		}
		if (!(server.getEntity(this.tractor) instanceof GolfEntity car) || car.isRemoved()) {
			this.dataTracker.set(TRACTOR_ID, -1);
			if (++this.tractorLost > 200) {
				unhitch(null);
			}
			return null;
		}
		this.tractorLost = 0;
		this.dataTracker.set(TRACTOR_ID, car.getId());
		car.machinery.addTowed(TRAILER_KG + (this.carried != null && server.getEntity(this.carried) instanceof GolfEntity on ? on.spec.mass : 0));
		return car;
	}

	/**
	 * Follows the tractor, which calls this once it has moved: the axle runs along the trailer's own heading, so the
	 * hitch pulls it into line behind. The coupling is rigid. A trailer that cannot follow, against a wall or
	 * another vehicle, holds its tractor, and one folded round as far as it goes is dragged sideways on its tyres.
	 * Returns false if this is no longer that vehicle's trailer.
	 */
	boolean followBehind(GolfEntity car) {
		World world = getWorld();
		if (isRemoved() || !isHitched() || this.dataTracker.get(TRACTOR_ID) != car.getId()) {
			return false;
		}
		Vec3d from = getPos();
		float yawFrom = getYaw();
		Vec3d hitch = tractorHitch(car);
		double yaw = Math.toRadians(getYaw());
		double hx = -Math.sin(yaw);
		double hz = Math.cos(yaw);
		double rx = getX() - hitch.x;
		double rz = getZ() - hitch.z;
		double along = rx * hx + rz * hz;
		double disc = along * along - (rx * rx + rz * rz - DRAWBAR * DRAWBAR);
		double s = -along;
		if (disc >= 0) {
			double root = Math.sqrt(disc);
			s = Math.abs(root - along) < Math.abs(-root - along) ? root - along : -root - along;
		}
		s = MathHelper.clamp(s, -4.0, 4.0);
		move(MovementType.SELF, limitByBlocks(limitByTraffic(new Vec3d(hx * s, 0, hz * s))));
		move(MovementType.SELF, new Vec3d(0, isOnGround() ? -0.05 : -0.3, 0));
		double dx = hitch.x - getX();
		double dz = hitch.z - getZ();
		double gap = Math.sqrt(dx * dx + dz * dz);
		if (gap > DRAWBAR + 6.0) {
			// The tractor has been taken somewhere else altogether
			if (!world.isClient) {
				unhitch(null);
			}
			return false;
		}
		float heading = gap > 1.0e-3 ? (float) Math.toDegrees(Math.atan2(-dx, dz)) : getYaw();
		float bend = MathHelper.wrapDegrees(heading - car.getYaw());
		boolean folded = Math.abs(bend) > MAX_BEND;
		if (folded) {
			heading = car.getYaw() + MathHelper.clamp(bend, -MAX_BEND, MAX_BEND);
		}
		boolean drives = car.isLogicalSideForUpdatingMovement();
		// Its ends swing as it turns, and a wall stops that as it stops the trailer going into it
		boolean wasClear = drives && clearOfBlocks();
		setYaw(heading);
		if (wasClear && !clearOfBlocks()) {
			heading = yawFrom;
			setYaw(heading);
		}
		double turned = Math.toRadians(heading);
		if (folded && drives) {
			// Dragged round sideways on its tyres, but not through a wall
			Vec3d drag = limitByBlocks(new Vec3d(hitch.x + Math.sin(turned) * DRAWBAR - getX(), 0, hitch.z - Math.cos(turned) * DRAWBAR - getZ()));
			setPosition(getX() + drag.x, getY(), getZ() + drag.z);
			car.speed *= 0.9f;
		}
		// How far the coupling is from the ball it sits on
		double ex = getX() - Math.sin(turned) * DRAWBAR - hitch.x;
		double ez = getZ() + Math.cos(turned) * DRAWBAR - hitch.z;
		double off = Math.sqrt(ex * ex + ez * ez);
		if (off > 0.02 && drives) {
			// The trailer is stopped by something: the tractor goes no further than the drawbar lets it, and loses the
			// speed it had against it, or it would stand there with its wheels turning
			car.setPosition(car.getX() + ex, car.getY(), car.getZ() + ez);
			Vec3d going = car.getVelocity();
			double against = (going.x * ex + going.z * ez) / off;
			if (against < 0) {
				car.setVelocity(going.x - ex / off * against, going.y, going.z - ez / off * against);
				car.speed *= 0.5f;
			}
		} else if (off > 0.02) {
			seat(car);
		}
		if (!world.isClient) {
			this.velocityDirty = true;
			if (from.squaredDistanceTo(getPos()) > 1.0e-6) {
				this.velocityModified = true;
			}
		}
		deck(from, yawFrom);
		seatCarried();
		return true;
	}

	/** Puts the axle exactly a drawbar's length behind the hitch, on the heading it has. */
	private void seat(GolfEntity car) {
		Vec3d hitch = tractorHitch(car);
		double yaw = Math.toRadians(getYaw());
		setPosition(hitch.x + Math.sin(yaw) * DRAWBAR, getY(), hitch.z - Math.cos(yaw) * DRAWBAR);
	}

	/** The car on the deck goes with it in the same tick; each side sets down its own. */
	private void seatCarried() {
		if (state() != STATE_LOADED || !(getWorld().getEntityById(this.dataTracker.get(CARRIED_ID)) instanceof GolfEntity load) || load.isRemoved()) {
			return;
		}
		Vec3d at = deckPosition(load);
		if (getWorld().isClient) {
			load.seatOn(at, getYaw());
		} else {
			place(load, at, getYaw());
		}
	}

	public boolean isCoupledTo(GolfEntity car) {
		return car.getId() == this.dataTracker.get(TRACTOR_ID) || car.getId() == this.dataTracker.get(CARRIED_ID);
	}

	// ------------------------------------------------------------------ collision

	/** The deck and the drawbar as boxes in the world, as a vehicle's outline is given. */
	List<Box> outlineBoxes() {
		List<Box> out = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			double from = DECK_REAR + (DECK_FRONT - DECK_REAR) * i / 10;
			slice(out, from, from + (DECK_FRONT - DECK_REAR) / 10, HALF_WIDTH, DECK_HEIGHT + 0.1);
		}
		for (int i = 0; i < 3; i++) {
			double from = DECK_FRONT + (DRAWBAR - DECK_FRONT) * i / 3;
			slice(out, from, from + (DRAWBAR - DECK_FRONT) / 3, 0.12, DECK_HEIGHT);
		}
		return out;
	}

	private void slice(List<Box> out, double from, double to, double half, double top) {
		double yaw = Math.toRadians(getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		int cells = Math.max(1, (int) Math.round(half * 4));
		double hw = half / cells;
		double hl = (to - from) / 2;
		double middle = (from + to) / 2;
		double bx = Math.abs(fz) * hw + Math.abs(fx) * hl;
		double bz = Math.abs(fx) * hw + Math.abs(fz) * hl;
		for (int cell = 0; cell < cells; cell++) {
			double across = -half + hw * (2 * cell + 1);
			double cx = getX() + fx * middle + fz * across;
			double cz = getZ() + fz * middle - fx * across;
			out.add(new Box(cx - bx, getY() + 0.15, cz - bz, cx + bx, getY() + top, cz + bz));
		}
	}

	/**
	 * Walls stop the trailer by its whole outline, as they stop a vehicle: the entity's own box is only the middle
	 * of the deck, and the rest of it and the drawbar would go into them. What it can climb does not stop it.
	 */
	private Vec3d limitByBlocks(Vec3d step) {
		if (step.x == 0 && step.z == 0) {
			return step;
		}
		World world = getWorld();
		double low = getY() + getStepHeight() + 0.05;
		Vec3d free = step;
		for (Box box : outlineBoxes()) {
			Box body = new Box(box.minX, low, box.minZ, box.maxX, low + 0.5, box.maxZ);
			// Already in a wall, there is nothing to be had from standing still
			if (world.isSpaceEmpty(this, body)) {
				free = Entity.adjustMovementForCollisions(this, free, body, world, List.of());
			}
		}
		return free;
	}

	private boolean clearOfBlocks() {
		World world = getWorld();
		double low = getY() + getStepHeight() + 0.05;
		for (Box box : outlineBoxes()) {
			if (!world.isSpaceEmpty(this, new Box(box.minX, low, box.minZ, box.maxX, low + 0.5, box.maxZ))) {
				return false;
			}
		}
		return true;
	}

	/** Other vehicles and trailers stop the trailer outline to outline. */
	private Vec3d limitByTraffic(Vec3d step) {
		if (step.x == 0 && step.z == 0) {
			return step;
		}
		List<Entity> near = getWorld().getOtherEntities(this, Box.of(getPos(), 26, 10, 26),
				e -> e.isAlive() && (e instanceof GolfEntity car ? !isCoupledTo(car) && !car.machinery.isCarried() : e instanceof TrailerEntity));
		if (near.isEmpty()) {
			return step;
		}
		List<Box> mine = outlineBoxes();
		double dx = step.x;
		double dz = step.z;
		for (Entity entity : near) {
			List<Box> theirs = entity instanceof GolfEntity car ? car.outlineBoxes() : ((TrailerEntity) entity).outlineBoxes();
			// Already in one another, there is nothing to be had from standing still
			if (OutlineSweep.overlaps(mine, theirs, 0, 0)) {
				continue;
			}
			if (Math.abs(dx) >= Math.abs(dz)) {
				dx = OutlineSweep.sweep(mine, theirs, true, dx, 0, 0);
				dz = OutlineSweep.sweep(mine, theirs, false, dz, dx, 0);
			} else {
				dz = OutlineSweep.sweep(mine, theirs, false, dz, 0, 0);
				dx = OutlineSweep.sweep(mine, theirs, true, dx, 0, dz);
			}
		}
		return dx == step.x && dz == step.z ? step : new Vec3d(dx, 0, dz);
	}

	/**
	 * The deck is a floor: whoever is over it stands on it and is carried along, and whoever walks into its side is
	 * put back out. With the ramps down it is walked up from behind. The server moves creatures and things, and each
	 * client its own player.
	 */
	private void deck(Vec3d from, float yawFrom) {
		World world = getWorld();
		double yaw = Math.toRadians(getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		float turned = MathHelper.wrapDegrees(getYaw() - yawFrom);
		double cos = Math.cos(Math.toRadians(turned));
		double sin = Math.sin(Math.toRadians(turned));
		// Not after a teleport
		boolean carries = from.squaredDistanceTo(getPos()) < 64;
		Map<Entity, Vec3d> before = this.aboard;
		this.aboard = new HashMap<>();
		for (Entity entity : world.getOtherEntities(this, getBoundingBox().expand(4.0, 2.5, 4.0),
				e -> (e instanceof LivingEntity || e instanceof ItemEntity) && e.isAlive() && !e.isSpectator() && !e.noClip && !e.hasVehicle())) {
			double r = entity.getWidth() / 2;
			double dx = entity.getX() - getX();
			double dz = entity.getZ() - getZ();
			double along = dx * fx + dz * fz;
			double across = dx * fz - dz * fx;
			double feet = entity.getY() - getY();
			if (entity instanceof PlayerEntity player ? !player.isMainPlayer() : world.isClient) {
				// Moved by their own client: here they are only kept from being thrown out for floating
				if (entity instanceof ServerPlayerEntity rider && rider.networkHandler != null && feet > 0.4 && feet < 3.0 && along < DECK_FRONT + 2
						&& along > DECK_REAR - 2 && Math.abs(across) < HALF_WIDTH + 1) {
					((dev.golfgti.mixin.FloatingAccessor) rider.networkHandler).golfgti$setFloatingTicks(0);
				}
				continue;
			}
			Vec3d was = before.get(entity);
			if (was != null && carries) {
				double px = was.x - from.x;
				double pz = was.z - from.z;
				Vec3d carry = new Vec3d(getX() + px * cos - pz * sin - was.x, getY() - from.y, getZ() + pz * cos + px * sin - was.z);
				if (carry.lengthSquared() > 1.0e-8) {
					entity.move(MovementType.SELF, carry);
				}
				if (turned != 0f) {
					entity.setYaw(entity.getYaw() + turned);
					if (entity instanceof LivingEntity living) {
						living.setHeadYaw(living.getHeadYaw() + turned);
						living.setBodyYaw(living.bodyYaw + turned);
					}
				}
				dx = entity.getX() - getX();
				dz = entity.getZ() - getZ();
				along = dx * fx + dz * fz;
				across = dx * fz - dz * fx;
				feet = entity.getY() - getY();
			}
			boolean over = along <= DECK_FRONT && along >= DECK_REAR && Math.abs(across) <= HALF_WIDTH;
			// The ramps lie on the ground behind until a car is on
			double stepUp = state() != STATE_LOADED && along < DECK_REAR + 0.8 ? 0.9 : 0.5;
			if (over && feet <= DECK_HEIGHT + 1.6 && (feet >= DECK_HEIGHT - stepUp || was != null)) {
				if (feet < DECK_HEIGHT + 0.02 && entity.getVelocity().y <= 0.05) {
					entity.setPosition(entity.getX(), getY() + DECK_HEIGHT, entity.getZ());
					entity.setVelocity(entity.getVelocity().multiply(1, 0, 1));
					entity.setOnGround(true);
					entity.fallDistance = 0f;
				}
				this.aboard.put(entity, entity.getPos());
				continue;
			}
			double side = HALF_WIDTH + r - Math.abs(across);
			double front = DECK_FRONT + r - along;
			double back = along - DECK_REAR + r;
			if (feet >= DECK_HEIGHT - 0.2 || feet + entity.getHeight() <= 0.3 || side <= 0 || front <= 0 || back <= 0) {
				continue;
			}
			// Against the side of the deck: out the shortest way
			double sa = 0;
			double sc = 0;
			if (side <= front && side <= back) {
				sc = Math.copySign(side, across);
			} else if (front <= back) {
				sa = front;
			} else {
				sa = -back;
			}
			entity.move(MovementType.SELF, new Vec3d(fx * sa + fz * sc, 0, fz * sa - fx * sc));
		}
	}

	/** Vehicles are met outline to outline, not hitbox to hitbox. */
	@Override
	public boolean collidesWith(Entity other) {
		return !(other instanceof GolfEntity) && super.collidesWith(other);
	}

	private void tickCarried(ServerWorld server) {
		if (this.carried == null) {
			this.dataTracker.set(CARRIED_ID, -1);
			return;
		}
		if (!(server.getEntity(this.carried) instanceof GolfEntity car) || car.isRemoved()) {
			if (++this.carriedLost > 400) {
				this.carried = null;
				this.dataTracker.set(STATE, STATE_EMPTY);
			}
			return;
		}
		this.carriedLost = 0;
		this.dataTracker.set(CARRIED_ID, car.getId());
		car.machinery.setCarried(true);
		Vec3d deck = deckPosition(car);
		if (this.winch > 0) {
			this.winch--;
			float t = 1f - this.winch / (float) WINCH_TICKS;
			t = t * t * (3 - 2 * t);
			Vec3d from = this.unloading ? deck : this.winchFrom;
			Vec3d to = this.unloading ? this.winchFrom : deck;
			Vec3d at = from.lerp(to, t);
			place(car, at, MathHelper.lerpAngleDegrees(t, this.unloading ? getYaw() : this.winchYaw, this.unloading ? this.winchYaw : getYaw()));
			if (this.winch == 0) {
				if (this.unloading) {
					car.machinery.setCarried(false);
					this.carried = null;
					this.unloading = false;
					this.dataTracker.set(STATE, STATE_EMPTY);
					car.playSound(SoundEvents.BLOCK_PISTON_EXTEND, 0.8f, 0.7f);
				} else {
					this.dataTracker.set(STATE, STATE_LOADED);
					car.playSound(SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.9f, 0.6f);
				}
			} else if (this.winch % 6 == 0) {
				playSound(SoundEvents.BLOCK_CHAIN_STEP, 0.6f, 0.8f);
			}
			return;
		}
		place(car, deck, getYaw());
	}

	private Vec3d deckPosition(GolfEntity car) {
		double centre = (car.spec.nose + car.spec.tail) / 2;
		return toWorld(0, DECK_HEIGHT, (DECK_FRONT + DECK_REAR) / 2 - centre);
	}

	private static void place(GolfEntity car, Vec3d at, float yaw) {
		car.setPosition(at);
		car.setYaw(yaw);
		car.setVelocity(Vec3d.ZERO);
		car.velocityModified = true;
	}

	// ------------------------------------------------------------------ using it

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (!(getWorld() instanceof ServerWorld server)) {
			return ActionResult.SUCCESS;
		}
		if (player.isSneaking()) {
			if (this.tractor != null) {
				unhitch(player);
			} else {
				hitch(server, player);
			}
		} else if (this.carried != null) {
			unload(server, player);
		} else {
			load(server, player);
		}
		return ActionResult.CONSUME;
	}

	private void hitch(ServerWorld server, PlayerEntity player) {
		Vec3d here = hitchPoint();
		GolfEntity best = null;
		double bestGap = 2.4;
		for (GolfEntity car : server.getEntitiesByClass(GolfEntity.class, Box.of(here, 8, 6, 8), c -> canTow(c.spec))) {
			double gap = tractorHitch(car).distanceTo(here);
			if (gap < bestGap) {
				best = car;
				bestGap = gap;
			}
		}
		if (best == null) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_no_hitch"), true);
			return;
		}
		UUID wanted = best.getUuid();
		for (TrailerEntity other : server.getEntitiesByClass(TrailerEntity.class, Box.of(best.getPos(), 40, 20, 40), t -> t != this && wanted.equals(t.tractor))) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_busy"), true);
			return;
		}
		this.tractor = best.getUuid();
		this.tractorLost = 0;
		this.dataTracker.set(HITCHED, true);
		this.dataTracker.set(TRACTOR_ID, best.getId());
		// Onto the ball: the trailer is drawn up to the hitch, not the tractor back to the trailer
		Vec3d ball = tractorHitch(best);
		setYaw((float) Math.toDegrees(Math.atan2(getX() - ball.x, ball.z - getZ())));
		seat(best);
		playSound(SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 1f, 1.3f);
		player.sendMessage(Text.translatable("golfgti.msg.trailer_hitched"), true);
	}

	private void unhitch(PlayerEntity player) {
		this.tractor = null;
		this.dataTracker.set(HITCHED, false);
		this.dataTracker.set(TRACTOR_ID, -1);
		playSound(SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, 1f, 1.3f);
		if (player != null) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_unhitched"), true);
		}
	}

	/** Winches the car standing behind the ramps up onto the deck. */
	private void load(ServerWorld server, PlayerEntity player) {
		Vec3d rear = toWorld(0, 0, DECK_REAR - 2.6);
		GolfEntity best = null;
		double bestGap = 4.5;
		for (GolfEntity car : server.getEntitiesByClass(GolfEntity.class, Box.of(rear, 14, 6, 14), c -> true)) {
			double gap = car.getPos().multiply(1, 0, 1).distanceTo(rear.multiply(1, 0, 1));
			if (gap < bestGap) {
				best = car;
				bestGap = gap;
			}
		}
		if (best == null) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_no_car"), true);
			return;
		}
		double length = best.spec.nose - best.spec.tail;
		if (best.spec.tracked || best.spec.tool != VehicleSpec.TOOL_NONE || best.spec.mass > 2600 || length > DECK_FRONT - DECK_REAR + 0.8) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_too_big"), true);
			return;
		}
		if (best.isLocked() || best.towLeaderId() != 0 || best.machinery.isCarried()) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_car_busy"), true);
			return;
		}
		float off = MathHelper.wrapDegrees(best.getYaw() - getYaw());
		if (Math.abs(off) > 40) {
			player.sendMessage(Text.translatable("golfgti.msg.trailer_align"), true);
			return;
		}
		best.removeAllPassengers();
		this.carried = best.getUuid();
		this.carriedLost = 0;
		this.unloading = false;
		this.winch = WINCH_TICKS;
		this.winchFrom = best.getPos();
		this.winchYaw = best.getYaw();
		best.machinery.setCarried(true);
		this.dataTracker.set(STATE, STATE_WINCHING);
		playSound(SoundEvents.BLOCK_CHAIN_PLACE, 1f, 0.7f);
	}

	private void unload(ServerWorld server, PlayerEntity player) {
		if (this.winch > 0 || !(server.getEntity(this.carried) instanceof GolfEntity car)) {
			return;
		}
		Vec3d down = toWorld(0, 0.1, DECK_REAR - 2.9);
		this.winchFrom = down;
		this.winchYaw = getYaw();
		this.unloading = true;
		this.winch = WINCH_TICKS;
		this.dataTracker.set(STATE, STATE_WINCHING);
		playSound(SoundEvents.BLOCK_CHAIN_PLACE, 1f, 0.9f);
	}

	@Override
	public boolean canHit() {
		return !isRemoved();
	}

	@Override
	public boolean isAttackable() {
		return true;
	}

	@Override
	public boolean damage(DamageSource source, float amount) {
		if (getWorld().isClient || isRemoved() || isInvulnerableTo(source)) {
			return false;
		}
		if (source.getAttacker() instanceof PlayerEntity player) {
			freeCarried();
			if (!player.getAbilities().creativeMode) {
				dropStack(new ItemStack(MachineryRegistry.TRAILER_ITEM));
			}
			discard();
			return true;
		}
		return false;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!getWorld().isClient && reason.shouldDestroy()) {
			freeCarried();
		}
		super.remove(reason);
	}

	private void freeCarried() {
		if (this.carried != null && getWorld() instanceof ServerWorld server && server.getEntity(this.carried) instanceof GolfEntity car) {
			car.machinery.setCarried(false);
			car.setPosition(toWorld(0, DECK_HEIGHT + 0.2, DECK_REAR - 1.0));
		}
		this.carried = null;
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(MachineryRegistry.TRAILER_ITEM);
	}

	// ------------------------------------------------------------------ interpolation and saving

	@Override
	public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
		this.lerpX = x;
		this.lerpY = y;
		this.lerpZ = z;
		this.lerpYaw = yaw;
		this.lerpSteps = Math.max(interpolationSteps, 2);
	}

	@Override
	public double getLerpTargetX() {
		return this.lerpSteps > 0 ? this.lerpX : getX();
	}

	@Override
	public double getLerpTargetY() {
		return this.lerpSteps > 0 ? this.lerpY : getY();
	}

	@Override
	public double getLerpTargetZ() {
		return this.lerpSteps > 0 ? this.lerpZ : getZ();
	}

	@Override
	public float getLerpTargetYaw() {
		return this.lerpSteps > 0 ? (float) this.lerpYaw : getYaw();
	}

	@Override
	public float getStepHeight() {
		return 1.1f;
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		this.tractor = nbt.containsUuid("Tractor") ? nbt.getUuid("Tractor") : null;
		this.carried = nbt.containsUuid("Carried") ? nbt.getUuid("Carried") : null;
		this.dataTracker.set(HITCHED, this.tractor != null);
		this.dataTracker.set(STATE, this.carried != null ? STATE_LOADED : STATE_EMPTY);
		// Trailers saved before the workshop took them in carry neither
		this.dataTracker.set(MODS, Tuning.sanitize(VehicleSpec.TRAILER, nbt.getLong("Mods")));
		this.dataTracker.set(COLOR, nbt.contains("Color") ? nbt.getInt("Color") & 0xFFFFFF : BARE_COLOR);
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		if (this.tractor != null) {
			nbt.putUuid("Tractor", this.tractor);
		}
		if (this.carried != null) {
			nbt.putUuid("Carried", this.carried);
		}
		nbt.putLong("Mods", getFittedMods());
		nbt.putInt("Color", getFittedColor());
	}

	// ------------------------------------------------------------------ the workshop

	@Override
	public Entity entity() {
		return this;
	}

	@Override
	public VehicleSpec tuningSpec() {
		return VehicleSpec.TRAILER;
	}

	@Override
	public long getFittedMods() {
		return this.dataTracker.get(MODS);
	}

	@Override
	public int getFittedColor() {
		return this.dataTracker.get(COLOR);
	}

	/** The fittings to draw: those being tried on, while the order sheet is open. */
	public long getMods() {
		return this.previewing ? this.previewMods : getFittedMods();
	}

	public int getColor() {
		return this.previewing && this.previewColor >= 0 ? this.previewColor : getFittedColor();
	}

	@Override
	public void fit(Tuning.Slot slot, int option) {
		this.dataTracker.set(MODS, slot.with(getFittedMods(), option));
	}

	@Override
	public void respray(int color) {
		this.dataTracker.set(COLOR, color & 0xFFFFFF);
	}

	@Override
	public int repairCost() {
		return 0;
	}

	@Override
	public void workshopRepair() {
	}

	@Override
	public boolean isBurning() {
		return false;
	}

	@Override
	public void tryOn(boolean on, long mods, int color) {
		this.previewing = on;
		this.previewMods = mods;
		this.previewColor = color;
	}

	@Override
	public long previewMods() {
		return this.previewMods;
	}

	/** Hitched, it is the tractor's customer and the tractor's state that count; parked, only that it is standing still. */
	@Override
	public String refusal(PlayerEntity player) {
		if (this.tractor != null && getWorld() instanceof ServerWorld server && server.getEntity(this.tractor) instanceof GolfEntity car) {
			String refusal = CustomsWorkbenchBlock.refusal(car, player);
			if (refusal != null) {
				return refusal;
			}
		}
		return this.speed > 0.5 ? "golfgti.msg.customs_moving" : null;
	}
}
