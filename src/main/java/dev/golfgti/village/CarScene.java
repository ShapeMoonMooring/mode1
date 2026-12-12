package dev.golfgti.village;

import dev.golfgti.entity.GolfEntity;
import dev.golfgti.entity.VehicleSpec;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Where a scene on the bonnet of a car is: which car is near and fit for it, the height of its bonnet as {@link CarActs}
 * has the heights, and where the two stand, from the car's place and turn. The server decides; a client asks only to
 * know whether to offer it.
 */
public final class CarScene {
	/** How near a car must be, from the player. */
	public static final double RANGE = 6;
	/** The part of the bonnet that is looked at: from this far behind the nose to this far, and how far the top of it may vary. */
	private static final double FROM = 0.75, TO = 0.10, FLAT = 0.12;

	private CarScene() {
	}

	/** Where they are put, for a car: the one who stands, the way they face, and the level of the bonnet. */
	public record Spot(GolfEntity car, int level, Vec3d at, float yaw, double apart) {
	}

	/** The level of the bonnet of a vehicle with this nose and outline, or -1 where it is none to lean on: a bike, a bus, a crawler, one too high or one that is not flat. */
	public static int level(VehicleSpec spec, double nose, java.util.function.DoubleFunction<double[]> slices) {
		if (spec.bike || spec.tracked || spec.passengerDoors) {
			return -1;
		}
		double top = slices.apply(nose - CarActs.HANDS_BACK)[3];
		for (double along = nose - FROM; along <= nose - TO; along += 0.05) {
			if (Math.abs(slices.apply(along)[3] - top) > FLAT) {
				return -1;
			}
		}
		return CarActs.level(top);
	}

	public static int level(GolfEntity car) {
		return level(car.spec, car.bodyNose(), car::sliceAt);
	}

	public static int level(VehicleSpec spec) {
		return level(spec, spec.outlineNose, spec::sliceAt);
	}

	private static boolean still(GolfEntity car) {
		return Math.abs(car.getSpeed()) < 0.4f && !car.hasPassengers() && !car.isOverturned();
	}

	/** Whether a car is near enough for the player to be offered a scene on it. */
	public static boolean near(World world, PlayerEntity player) {
		return !world.getEntitiesByClass(GolfEntity.class, player.getBoundingBox().expand(RANGE), car -> still(car) && level(car) >= 0 && !car.sceneHeld()).isEmpty();
	}

	/** The nearest car that is fit, the two put by it; null where there is none or there is no room to stand. The server alone calls this. */
	public static Spot find(PlayerEntity player, LivingEntity partner) {
		World world = player.getWorld();
		List<GolfEntity> cars = world.getEntitiesByClass(GolfEntity.class, player.getBoundingBox().expand(RANGE), car -> car.freeForScene(player) && level(car) >= 0);
		cars.sort((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)));
		for (GolfEntity car : cars) {
			Spot spot = spot(car, player, partner);
			if (spot != null) {
				return spot;
			}
		}
		return null;
	}

	private static Spot spot(GolfEntity car, PlayerEntity player, LivingEntity partner) {
		int level = level(car);
		double apart = apart(partner, level);
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		double herAlong = car.bodyNose() + CarActs.HANDS_BEFORE - CarActs.HANDS_BACK;
		Vec3d hers = new Vec3d(car.getX() + fx * herAlong, car.getY(), car.getZ() + fz * herAlong);
		Vec3d his = hers.add(fx * apart, 0, fz * apart);
		if (!standable(player, his) || !standable(partner, hers)) {
			return null;
		}
		return new Spot(car, level, his, car.getYaw() + 180f, apart);
	}

	/** How far before him she is put: as the fit of her build has it. */
	private static double apart(LivingEntity partner, int level) {
		if (partner instanceof DancerEntity dancer) {
			return DancerPose.carApart(Figure.of(dancer.look()), level, Size.AVERAGE);
		}
		boolean woman = Person.female(partner);
		float scale = FolkPose.scale(woman, Person.elder(partner));
		return CarActs.apart(scale, level, Size.AVERAGE);
	}

	/** Room for the body to stand there, on something. */
	private static boolean standable(LivingEntity body, Vec3d at) {
		Box box = body.getBoundingBox().offset(at.subtract(body.getPos()));
		World world = body.getWorld();
		return world.isSpaceEmpty(body, box) && !world.isSpaceEmpty(body, box.offset(0, -0.5, 0));
	}
}
