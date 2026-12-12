package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.tuning.Tuning;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.joml.Vector3f;
import static dev.golfgti.entity.GolfEntity.*;

/**
 * The winch in the front bumper. The driver hooks its line onto the block they are looking at; the drum then reels
 * in by itself, engine running or not, and drags the vehicle towards the hook: across a bog, out of a river, and up
 * and over a ledge its wheels cannot climb. Hooked onto another vehicle, it drags that one in instead: out of the
 * mud, up a bank, and back onto its wheels if it lies on its roof.
 *
 * <p>The server owns the line (where it is hooked on, when it lets go). The pull on this vehicle is part of the
 * driving physics, so it is worked out where those are, on the driver's client; another vehicle is pulled by the
 * server, which is where a vehicle with nobody in it is driven.
 */
final class Winch {
	/** How far the line reaches, in blocks. */
	static final double REACH = 32.0;
	/** The speed the drum reels in at, in blocks a tick (2 m/s). */
	static final double REEL = 0.1;
	/** The most speed the line adds in a tick: a winch pulls hard, but it does not jerk. */
	static final double PULL = 0.05;
	/** How fast the nose is hauled up a face it is pulled against, in blocks a tick. */
	static final double LIFT = 0.16;
	/** With the hook this near the drum there is no line left to reel in. */
	static final double HOME = 1.6;
	/** With the handbrake on, a vehicle holds against one this many times its own weight. */
	static final double BRACED = 3.0;
	/** How many blocks above the one hooked the line looks for an edge to run over. */
	private static final int EDGE_SEARCH = 3;

	private final GolfEntity car;
	/** Ticks the line has been pulling at another vehicle. */
	private int hauling;

	Winch(GolfEntity car) {
		this.car = car;
	}

	/** A winch is fitted as standard, or comes with the workshop's winch bumper; it goes with the bumper if that is lost. */
	boolean fitted() {
		boolean has = car.spec.winch || Tuning.offroader(car.spec) && Tuning.Slot.FRONT_BUMPER.of(car.getMods()) == Tuning.WINCH_BUMPER;
		return has && !car.isBroken(P_BUMPER_F) && !car.isLoose(L_BUMPER_F) && !car.isBroken(P_FRONT_CLIP);
	}

	boolean attached() {
		return !Float.isNaN(car.getDataTracker().get(WINCH_TOP));
	}

	/** The vehicle on the hook, if it is one; whichever of the two is the lighter end is the one that moves. */
	GolfEntity target() {
		int id = Math.abs(car.getDataTracker().get(WINCH_TARGET));
		return id != 0 && car.getWorld().getEntityById(id) instanceof GolfEntity other && !other.isRemoved() ? other : null;
	}

	/** Whether the line drags the vehicle on its hook towards this one, rather than this one towards its hook. */
	boolean haulsTarget() {
		return car.getDataTracker().get(WINCH_TARGET) > 0;
	}

	Vec3d anchor() {
		Vector3f at = car.getDataTracker().get(WINCH);
		return new Vec3d(at.x, at.y, at.z);
	}

	/** Where the line leaves the bumper. */
	Vec3d hook() {
		double yaw = Math.toRadians(car.getYaw());
		return new Vec3d(car.getX() - Math.sin(yaw) * car.spec.nose, car.getY() + car.spec.wheelRadius * 1.9, car.getZ() + Math.cos(yaw) * car.spec.nose);
	}

	/** The end of another vehicle that is nearer the drum: where the hook goes on. */
	private Vec3d hitch(GolfEntity other) {
		Vec3d from = hook();
		Vec3d nose = other.bodyToWorld(0, 0.6, other.spec.nose);
		Vec3d tail = other.bodyToWorld(0, 0.6, other.spec.tail);
		return nose.squaredDistanceTo(from) < tail.squaredDistanceTo(from) ? nose : tail;
	}

	/** The vehicle the player is looking at, nearer than the given distance along their line of sight. */
	private GolfEntity lookedAt(ServerPlayerEntity player, Vec3d eye, Vec3d look, double nearer) {
		GolfEntity found = null;
		double best = nearer;
		for (GolfEntity other : car.getWorld().getEntitiesByClass(GolfEntity.class, Box.of(eye, 2 * REACH, 2 * REACH, 2 * REACH), e -> e != car && !e.isRemoved())) {
			// Its middle, and both its ends: a lorry is long
			double flat = look.x * look.x + look.z * look.z;
			if (flat < 1.0e-4) {
				continue;
			}
			for (double z : new double[] {0, other.spec.nose * 0.7, other.spec.tail * 0.7}) {
				// Where the line of sight passes this part of it, seen from above, and whether it does so at the height of the bodywork
				Vec3d part = other.bodyToWorld(0, 0, z).subtract(eye);
				double along = (part.x * look.x + part.z * look.z) / flat;
				Vec3d pass = look.multiply(along);
				if (along > 0 && along < best && Math.hypot(pass.x - part.x, pass.z - part.z) < other.spec.halfWidth + 0.3
						&& pass.y > part.y - 0.3 && pass.y < part.y + other.spec.height + 0.8) {
					best = along;
					found = other;
				}
			}
		}
		return found;
	}

	/** The winch key: hooks the line onto what the driver is looking at, or lets it go. */
	void toggle(ServerPlayerEntity player) {
		if (attached()) {
			release(player, "golfgti.msg.winch_off");
			return;
		}
		if (!fitted()) {
			player.sendMessage(Text.translatable("golfgti.msg.winch_none"), true);
			return;
		}
		World world = car.getWorld();
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVec(1f);
		BlockHitResult hit = world.raycast(new RaycastContext(eye, eye.add(look.multiply(REACH)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		boolean block = hit.getType() == HitResult.Type.BLOCK;
		GolfEntity other = lookedAt(player, eye, look, block ? hit.getPos().distanceTo(eye) + 0.5 : REACH);
		if (other == null && !block) {
			player.sendMessage(Text.translatable("golfgti.msg.winch_far"), true);
			return;
		}
		Vec3d at = other != null ? hitch(other) : hit.getPos();
		double yaw = Math.toRadians(car.getYaw());
		double ahead = (at.x - car.getX()) * -Math.sin(yaw) + (at.z - car.getZ()) * Math.cos(yaw);
		if (ahead < car.spec.nose + HOME) {
			player.sendMessage(Text.translatable("golfgti.msg.winch_ahead"), true);
			return;
		}
		car.getDataTracker().set(WINCH, new Vector3f((float) at.x, (float) at.y, (float) at.z));
		car.playSound(GolfGti.BELT, 1.0f, 0.6f);
		this.hauling = 0;
		if (other != null) {
			boolean holds = holds(car.effectiveMass(), car.hasSwitch(F_HANDBRAKE), other.effectiveMass()) && other.getControllingPassenger() == null;
			car.getDataTracker().set(WINCH_TARGET, holds ? other.getId() : -other.getId());
			car.getDataTracker().set(WINCH_TOP, Float.NEGATIVE_INFINITY);
			player.sendMessage(Text.translatable(holds ? "golfgti.msg.winch_car" : "golfgti.msg.winch_car_self", other.getName()), true);
			return;
		}
		car.getDataTracker().set(WINCH_TARGET, 0);
		car.getDataTracker().set(WINCH_TOP, edgeAbove(world, hit.getBlockPos()));
		player.sendMessage(Text.translatable("golfgti.msg.winch_on"), true);
	}

	/**
	 * Which end of the line moves. A winch pulls both ends towards each other and the lighter one gives: a vehicle
	 * drags in anything no heavier than itself, and, with its handbrake on, anything up to three times its weight.
	 */
	static boolean holds(double mass, boolean braced, double otherMass) {
		return mass * (braced ? BRACED : 1.0) >= otherMass;
	}

	/**
	 * The height the vehicle may be hauled up to once it has reached the hook: the top of the hooked block, or of the
	 * edge a little above it that the line runs over. A hook with no edge within reach above it (a tree trunk, a
	 * cliff) gives none: the vehicle is drawn up to it, over whatever ledge lies between, and stops there.
	 */
	static float edgeAbove(World world, BlockPos hooked) {
		for (int up = 1; up <= EDGE_SEARCH + 1; up++) {
			BlockPos above = hooked.up(up);
			if (world.getBlockState(above).getCollisionShape(world, above).isEmpty()) {
				return hooked.getY() + up;
			}
		}
		return Float.NEGATIVE_INFINITY;
	}

	void release(ServerPlayerEntity player, String message) {
		car.getDataTracker().set(WINCH_TOP, Float.NaN);
		car.getDataTracker().set(WINCH_TARGET, 0);
		car.playSound(GolfGti.BELT, 0.9f, 0.8f);
		if (player != null) {
			player.sendMessage(Text.translatable(message), true);
		}
	}

	void serverTick() {
		if (!attached()) {
			return;
		}
		ServerPlayerEntity driver = car.getControllingPassenger() instanceof ServerPlayerEntity player ? player : null;
		if (car.getDataTracker().get(WINCH_TARGET) != 0) {
			tickTarget(driver);
			return;
		}
		Vec3d at = anchor();
		Vec3d hook = hook();
		double flat = Math.hypot(at.x - hook.x, at.z - hook.z);
		float top = car.getDataTracker().get(WINCH_TOP);
		BlockPos hooked = BlockPos.ofFloored(at.x, at.y - 1.0e-3, at.z);
		World world = car.getWorld();
		boolean gone = world.getBlockState(hooked).getCollisionShape(world, hooked).isEmpty()
				&& world.getBlockState(BlockPos.ofFloored(at)).getCollisionShape(world, BlockPos.ofFloored(at)).isEmpty();
		if (!fitted() || gone || hook.distanceTo(at) > REACH + 8 || car.isOverturned()) {
			release(driver, "golfgti.msg.winch_snap");
		} else if (flat < HOME && !(car.getY() < top - 0.02)) {
			release(driver, "golfgti.msg.winch_done");
		} else if (car.age % 8 == 0) {
			// The pawl clicking over the drum
			car.playSound(GolfGti.SWITCH, 0.35f, 1.7f);
		}
	}

	/** The line is on another vehicle: keeps the hook with it, and drags it in if this end is the one that holds. */
	private void tickTarget(ServerPlayerEntity driver) {
		GolfEntity other = target();
		Vec3d hook = hook();
		if (other == null || !fitted() || car.isOverturned() || hook.distanceTo(other.getPos()) > REACH + 12) {
			release(driver, "golfgti.msg.winch_snap");
			return;
		}
		Vec3d at = hitch(other);
		car.getDataTracker().set(WINCH, new Vector3f((float) at.x, (float) at.y, (float) at.z));
		double dx = hook.x - at.x;
		double dz = hook.z - at.z;
		double flat = Math.hypot(dx, dz);
		if (flat < HOME + 0.6) {
			release(driver, "golfgti.msg.winch_done");
			return;
		}
		if (car.age % 8 == 0) {
			car.playSound(GolfGti.SWITCH, 0.35f, 1.7f);
		}
		if (!haulsTarget() || other.getControllingPassenger() != null) {
			return;
		}
		this.hauling++;
		if (other.isOverturned() && this.hauling == 20) {
			// The line comes taut and rolls it back onto its wheels
			other.getDataTracker().set(RIGHT_SEQ, other.getDataTracker().get(RIGHT_SEQ) + 1);
		}
		double ux = dx / flat;
		double uz = dz / flat;
		Vec3d v = other.getVelocity();
		double add = reelIn(v.x * ux + v.z * uz);
		// Against a bank it cannot climb, it is hauled up it as far as the drum stands above it
		double up = other.horizontalCollision && hook.y > other.getY() + 0.9 ? Math.max(v.y, LIFT) : v.y;
		other.setVelocity(v.x + ux * add, up, v.z + uz * add);
	}

	/** The speed the line adds along its own direction to a vehicle already moving at this speed along it. */
	static double reelIn(double along) {
		return MathHelper.clamp(REEL - along, 0, PULL);
	}

	/** The line's pull on this tick's movement: towards the hook, and the nose swung round to face it. */
	Vec3d pull(Vec3d motion) {
		if (!attached() || haulsTarget()) {
			return motion;
		}
		Vec3d at = anchor();
		Vec3d hook = hook();
		double dx = at.x - hook.x;
		double dz = at.z - hook.z;
		double flat = Math.hypot(dx, dz);
		if (flat < 0.3) {
			return motion;
		}
		double ux = dx / flat;
		double uz = dz / flat;
		float bearing = (float) Math.toDegrees(Math.atan2(-ux, uz));
		car.setYaw(CarPhysics.approach(car.getYaw(), bearing, 1.5f));
		double add = flat > HOME * 0.5 ? reelIn(motion.x * ux + motion.z * uz) : 0;
		return motion.add(ux * add, 0, uz * add);
	}

	/**
	 * Pulled against a face it cannot drive up, the vehicle is hauled up it: on the way, as high as the hook itself;
	 * at the hook, over the edge the line runs over, if there is one.
	 */
	Vec3d lift(Vec3d wanted, Vec3d limited) {
		if (!attached() || haulsTarget()) {
			return limited;
		}
		boolean blocked = car.horizontalCollision || limited.x != wanted.x || limited.z != wanted.z;
		Vec3d at = anchor();
		Vec3d hook = hook();
		boolean onTheWay = Math.hypot(at.x - hook.x, at.z - hook.z) > HOME + 0.4;
		double top = onTheWay ? Math.max(at.y, car.getDataTracker().get(WINCH_TOP)) : car.getDataTracker().get(WINCH_TOP);
		if (blocked && car.getY() < top + 0.02) {
			return new Vec3d(limited.x, Math.max(limited.y, LIFT), limited.z);
		}
		return limited;
	}
}
