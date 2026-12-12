package dev.golfgti.entity;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import static dev.golfgti.entity.GolfEntity.*;

/** Vehicle-to-vehicle outline collision and carrying riders standing on the car. */
final class CarCollision {
	private final GolfEntity car;

	CarCollision(GolfEntity car) {
		this.car = car;
	}

	/**
	 * The hitbox is a square around the cabin; everything else of the vehicle meets walls by its outline, slice by
	 * slice, each as wide and as tall as the bodywork is there and turned with the vehicle. The slices start above
	 * step height: kerbs and single blocks are climbed, walls stop the car.
	 */
	Vec3d limitByOverhangs(Vec3d motion, double fx, double fz) {
		if (motion.x == 0 && motion.z == 0) {
			return motion;
		}
		Vec3d horizontal = new Vec3d(motion.x, 0, motion.z);
		double ax = Math.abs(fx);
		double az = Math.abs(fz);
		for (double[] slice : car.body.outline()) {
			double middle = (slice[0] + slice[1]) / 2;
			double length = (slice[1] - slice[0]) / 2;
			// A little narrower than the bodywork, so that a car as wide as a gap still goes through it
			double half = Math.max(0.3, slice[2] - 0.08);
			double cx = car.getX() + fx * middle;
			double cz = car.getZ() + fz * middle;
			double hx = az * half + ax * length;
			double hz = ax * half + az * length;
			double end = Math.abs(middle) < car.spec.width / 2 ? 0 : Math.signum(middle);
			double lift = end == 0 ? 0 : overhangLift(end > 0, Math.abs(middle));
			Box probe = new Box(cx - hx, car.getY() + 1.15 + lift, cz - hz, cx + hx, car.getY() + Math.max(1.5, slice[3] - 0.08) + lift, cz + hz);
			horizontal = Entity.adjustMovementForCollisions(car, horizontal, probe, car.getWorld(), List.of());
			// Turning on the spot can swing an end into a wall, and a box that already overlaps a block is no
			// longer stopped by it. Such an end may back out but not push further in.
			if (end != 0 && car.getWorld().getBlockCollisions(car, probe.offset(horizontal).contract(0.08, 0, 0.08)).iterator().hasNext()) {
				double inward = (horizontal.x * fx + horizontal.z * fz) * end;
				if (inward > 0) {
					horizontal = horizontal.subtract(fx * inward * end, 0, fz * inward * end);
				}
			}
		}
		horizontal = limitByVehicles(horizontal);
		return new Vec3d(horizontal.x, motion.y, horizontal.z);
	}

	/**
	 * How far an overhang is carried up by the wheels under it. The hitbox is level, but the vehicle is not: once the
	 * wheels at one end stand on a step, the bodywork beyond them has risen with them, the more the further out it is.
	 * Only vehicles with an approach angle to speak of are given this ({@link VehicleSpec#approach}); a wall still
	 * stops them, because the nose reaches a wall before the wheels do.
	 */
	double overhangLift(boolean front, double along) {
		if (car.spec.approach <= 0 || !car.isOnGround()) {
			return 0;
		}
		int first = front ? 0 : 2;
		double ground = Math.max(car.wheelGround[first], car.wheelGround[first + 1]);
		double rise = Math.max(0, Math.min(car.spec.step, ground - car.getY()));
		double axle = Math.abs(front ? car.spec.frontAxle : car.spec.rearAxle);
		return Math.min(rise * along / axle, car.spec.approach * (along - car.spec.width / 2));
	}

	/**
	 * The outline as boxes in the world, for meeting other vehicles: each slice cut across into pieces about as wide
	 * as they are long, so that a vehicle standing at an angle is not made much fatter by boxing it.
	 */
	List<Box> outlineBoxes() {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double ax = Math.abs(fx);
		double az = Math.abs(fz);
		List<Box> out = new ArrayList<>();
		for (double[] slice : car.body.outline()) {
			int cells = Math.max(1, (int) Math.round(slice[2] * 4));
			double hw = slice[2] / cells;
			double hl = (slice[1] - slice[0]) / 2;
			double middle = (slice[0] + slice[1]) / 2;
			double hx = az * hw + ax * hl;
			double hz = ax * hw + az * hl;
			for (int cell = 0; cell < cells; cell++) {
				double across = -slice[2] + hw * (2 * cell + 1);
				double cx = car.getX() + fx * middle + fz * across;
				double cz = car.getZ() + fz * middle - fx * across;
				out.add(new Box(cx - hx, car.getY() + 0.15, cz - hz, cx + hx, car.getY() + slice[3], cz + hz));
			}
		}
		return out;
	}

	/** The vehicle that held this one up most in the last move, and the part of the move it took away. */
	GolfEntity struck;
	double blockedX;
	double blockedZ;

	/**
	 * Vehicles meet each other outline to outline. The game itself only stops one square hitbox at another, which
	 * lets a bonnet pass through a boot and leaves most of a lorry as thin air to other traffic.
	 */
	Vec3d limitByVehicles(Vec3d horizontal) {
		this.struck = null;
		// A vehicle that is not moving cannot run into another
		if (horizontal.x == 0 && horizontal.z == 0) {
			return horizontal;
		}
		double own = Math.max(car.spec.outlineNose, -car.spec.outlineTail) + 1.0;
		double reach = own + 9.0;
		List<Entity> near = car.getWorld().getOtherEntities(car, new Box(car.getX() - reach, car.getY() - 4, car.getZ() - reach, car.getX() + reach,
				car.getY() + car.spec.outlineTop + 4, car.getZ() + reach), e -> (e instanceof GolfEntity || e instanceof TrailerEntity trailer && !trailer.isCoupledTo(car)) && e.isAlive());
		if (near.isEmpty()) {
			return horizontal;
		}
		List<Box> mine = null;
		double dx = horizontal.x;
		double dz = horizontal.z;
		double most = 1.0e-9;
		for (Entity entity : near) {
			double wasX = dx;
			double wasZ = dz;
			GolfEntity other = entity instanceof GolfEntity vehicle ? vehicle : null;
			double span = own + (other != null ? Math.max(other.spec.outlineNose, -other.spec.outlineTail) : TrailerEntity.DRAWBAR) + 1.0;
			double ox = entity.getX() - car.getX();
			double oz = entity.getZ() - car.getZ();
			if (ox * ox + oz * oz > span * span) {
				continue;
			}
			if (mine == null) {
				mine = outlineBoxes();
			}
			List<Box> theirs = other != null ? other.outlineBoxes() : ((TrailerEntity) entity).outlineBoxes();
			if (Math.abs(dx) >= Math.abs(dz)) {
				dx = OutlineSweep.sweep(mine, theirs, true, dx, 0, 0);
				dz = OutlineSweep.sweep(mine, theirs, false, dz, dx, 0);
			} else {
				dz = OutlineSweep.sweep(mine, theirs, false, dz, 0, 0);
				dx = OutlineSweep.sweep(mine, theirs, true, dx, 0, dz);
			}
			// Turning can swing an end into the other vehicle, and boxes that already overlap no longer stop each
			// other: then this one may draw away from it but not push further in
			if ((dx != 0 || dz != 0) && OutlineSweep.overlaps(mine, theirs, dx, dz)) {
				double away = Math.sqrt(ox * ox + oz * oz);
				if (away > 1.0e-6) {
					double toward = (dx * ox + dz * oz) / away;
					if (toward > 0) {
						dx -= ox / away * toward;
						dz -= oz / away * toward;
					}
				}
			}
			double taken = Math.abs(wasX - dx) + Math.abs(wasZ - dz);
			if (other != null && taken > most) {
				most = taken;
				this.struck = other;
			}
		}
		this.blockedX = horizontal.x - dx;
		this.blockedZ = horizontal.z - dz;
		return dx == horizontal.x && dz == horizontal.z ? horizontal : new Vec3d(dx, 0, dz);
	}

	/**
	 * The bonnet, the boot and a lorry's body lie outside the hitbox, where nothing would stop a creature walking
	 * through them. Whoever is over the outline at the height of its surface stands on it: on a roof, a bonnet, or
	 * the floor of a load bed between its sides, and is carried along as the vehicle moves. Whoever is inside it is
	 * eased back to where they last stood on it, or else out by the shortest way. The server moves creatures, and
	 * each client its own player.
	 */
	void keepClear() {
		World world = car.getWorld();
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double reach = Math.max(car.body.outlineNose(), -car.body.outlineTail()) + 1.0;
		Box zone = new Box(car.getX() - reach, car.getY(), car.getZ() - reach, car.getX() + reach, car.getY() + car.spec.outlineTop + 2.0, car.getZ() + reach);
		float turned = car.carriedKnown ? MathHelper.wrapDegrees(car.getYaw() - car.carriedYaw) : 0f;
		double cos = Math.cos(Math.toRadians(turned));
		double sin = Math.sin(Math.toRadians(turned));
		double fromX = car.carriedX;
		double fromY = car.carriedY;
		double fromZ = car.carriedZ;
		// Not after a teleport
		boolean carries = car.carriedKnown && car.squaredDistanceTo(fromX, fromY, fromZ) < 64;
		car.carriedX = car.getX();
		car.carriedY = car.getY();
		car.carriedZ = car.getZ();
		car.carriedYaw = car.getYaw();
		car.carriedKnown = true;
		Map<Entity, Vec3d> before = car.aboard.isEmpty() ? Map.of() : new HashMap<>(car.aboard);
		car.aboard.clear();
		for (Entity entity : world.getOtherEntities(car, zone, e -> (e instanceof LivingEntity || e instanceof ItemEntity) && e.isAlive() && !e.isSpectator() && !e.noClip && !e.hasVehicle())) {
			double r = entity.getWidth() / 2;
			if (entity instanceof PlayerEntity player && !player.isMainPlayer()) {
				// A player is moved by their own client. Here it is only noted that they ride, with room for the
				// distance by which the two sides differ about a moving vehicle
				double along = (entity.getX() - car.getX()) * fx + (entity.getZ() - car.getZ()) * fz;
				double across = (entity.getX() - car.getX()) * fz - (entity.getZ() - car.getZ()) * fx;
				if (!world.isClient && entity.getY() > car.getY() + 0.6 && along < car.body.outlineNose() + 2 && along > car.body.outlineTail() - 2
						&& Math.abs(across) < car.body.sliceAt(along)[2] + 1) {
					car.aboard.put(entity, entity.getPos());
					if (player instanceof ServerPlayerEntity rider && rider.networkHandler != null) {
						((dev.golfgti.mixin.FloatingAccessor) rider.networkHandler).golfgti$setFloatingTicks(0);
					}
				}
				continue;
			}
			if (world.isClient && !(entity instanceof PlayerEntity)) {
				continue;
			}
			// Knocked down in front of the wheels, or small enough to go under: not eased out from beneath
			if (car.crash.liesUnder(entity)) {
				continue;
			}
			Vec3d was = before.get(entity);
			if (was != null && carries) {
				double rx = was.x - fromX;
				double rz = was.z - fromZ;
				Vec3d carry = new Vec3d(car.getX() + rx * cos - rz * sin - was.x, car.getY() - fromY, car.getZ() + rz * cos + rx * sin - was.z);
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
			}
			double dx = entity.getX() - car.getX();
			double dz = entity.getZ() - car.getZ();
			// The hitbox itself stops whoever walks into the cabin, and bears whoever stands on top of it
			if (Math.abs(dx) < car.spec.width / 2 + r && Math.abs(dz) < car.spec.width / 2 + r) {
				if (Math.abs(entity.getY() - car.getBoundingBox().maxY) < 0.15) {
					car.aboard.put(entity, entity.getPos());
				}
				continue;
			}
			double along = dx * fx + dz * fz;
			double across = dx * fz - dz * fx;
			double ahead = car.body.outlineNose() + r - along;
			double behind = along - car.body.outlineTail() + r;
			if (ahead <= 0 || behind <= 0) {
				continue;
			}
			double[] slice = car.body.sliceAt(along);
			double beside = slice[2] + r - Math.abs(across);
			if (beside <= 0) {
				continue;
			}
			double feet = entity.getY() - car.getY();
			boolean over = ahead >= r && behind >= r && beside >= r;
			// Between the sides of a load bed the floor lies lower than they stand
			double deck = slice.length > 4 && Math.abs(across) < slice[2] - 0.3 ? slice[4] : slice[3];
			if (over && feet <= deck + 1.6 && (feet >= deck - DECK_STEP || entity.prevY - fromY >= deck - 0.05 && before.containsKey(entity))) {
				if (feet < deck + 0.02 && entity.getVelocity().y <= 0.05) {
					entity.setPosition(entity.getX(), car.getY() + deck, entity.getZ());
					entity.setVelocity(entity.getVelocity().multiply(1, 0, 1));
					entity.setOnGround(true);
					entity.fallDistance = 0f;
				}
				car.aboard.put(entity, entity.getPos());
				car.footing.put(entity, new double[] {along, across});
				continue;
			}
			if (feet >= slice[3] - 0.2 || entity.getY() + entity.getHeight() <= car.getY() + 0.25) {
				continue;
			}
			double[] foot = was != null ? car.footing.get(entity) : null;
			Vec3d out;
			if (foot != null) {
				// Against the side of the bed or the back of the cab from on board: back to where there was footing
				double da = foot[0] - along;
				double dc = foot[1] - across;
				double far = Math.max(1.0e-4, Math.sqrt(da * da + dc * dc));
				double step = Math.min(0.3, far) / far;
				out = new Vec3d((fx * da + fz * dc) * step, 0, (fz * da - fx * dc) * step);
				entity.move(MovementType.SELF, out);
				car.aboard.put(entity, entity.getPos());
				continue;
			}
			car.footing.remove(entity);
			double step = Math.min(0.2, Math.min(beside, Math.min(ahead, behind)));
			if (beside <= ahead && beside <= behind) {
				double side = across < 0 ? -step : step;
				out = new Vec3d(fz * side, 0, -fx * side);
			} else {
				double way = ahead <= behind ? step : -step;
				out = new Vec3d(fx * way, 0, fz * way);
			}
			entity.move(MovementType.SELF, out);
		}
	}

	/**
	 * Where a line of sight first meets the vehicle's outline, as a share of the way from one point to the other,
	 * or -1 if it passes the vehicle by.
	 */
	public double outlineHit(Vec3d from, Vec3d to) {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double[] start = {(from.x - car.getX()) * fz - (from.z - car.getZ()) * fx, from.y - car.getY(), (from.x - car.getX()) * fx + (from.z - car.getZ()) * fz};
		double[] end = {(to.x - car.getX()) * fz - (to.z - car.getZ()) * fx, to.y - car.getY(), (to.x - car.getX()) * fx + (to.z - car.getZ()) * fz};
		double best = -1;
		for (double[] slice : car.body.outline()) {
			double[] low = {-slice[2], 0.15, slice[0]};
			double[] high = {slice[2], slice[3], slice[1]};
			double enter = 0;
			double leave = 1;
			for (int axis = 0; axis < 3 && enter <= leave; axis++) {
				double run = end[axis] - start[axis];
				if (Math.abs(run) < 1.0e-9) {
					if (start[axis] < low[axis] || start[axis] > high[axis]) {
						leave = -1;
					}
					continue;
				}
				double a = (low[axis] - start[axis]) / run;
				double b = (high[axis] - start[axis]) / run;
				enter = Math.max(enter, Math.min(a, b));
				leave = Math.min(leave, Math.max(a, b));
			}
			if (enter <= leave && (best < 0 || enter < best)) {
				best = enter;
			}
		}
		return best;
	}
}
