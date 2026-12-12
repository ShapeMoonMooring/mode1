package dev.golfgti.entity;

/**
 * Soft ground. A vehicle that crawls on mud, deep snow or soul sand sinks into it, and digs itself in fast when it
 * is given the throttle at a standstill; one that is left standing stays as it is. Sunk in, it is held back by the ground it has to push aside, and a wheel that has dug itself a hole
 * spins the drive away through an open differential. Speed keeps a vehicle on top, firm ground lets it climb out.
 *
 * <p>What helps is what helps in a real bog: locked differentials, which keep the drive on the wheels that still
 * grip; tyres let down, which sink less far and bite better; low range, for an engine that would otherwise stall
 * against the drag; and a winch.
 */
final class Bog {
	/** The share of its weight that holds back a vehicle sunk in to its axles. */
	static final double DRAG = 0.9;
	/** How far a bogged vehicle is drawn below the surface, in blocks. */
	static final double SINK = 0.28;
	/** Slower than this, in m/s, a vehicle on soft ground sinks; faster, it rides up again. */
	static final double FLOAT_SPEED = 4.0;
	/** What soft tyres add to traction on loose ground. */
	static final double SOFT_TYRE_TRACTION = 1.25;
	/** Above this speed in m/s soft tyres squirm on a hard road. */
	static final double SOFT_TYRE_SPEED = 12.0;
	/** The walking pace hill-descent control holds, in m/s. */
	static final double DESCENT_SPEED = 2.2;

	private Bog() {
	}

	/** How soft the ground is to this vehicle: wide tyres, clearance and drive to every wheel make it firmer. */
	static double soft(double ground, double offroad) {
		return ground * (1 - 0.2 * offroad);
	}

	/** How deep the vehicle can sink there, 0 to 1. Soft tyres spread the weight. */
	static double depth(double soft, boolean aired) {
		return soft * (aired ? 0.55 : 1.0);
	}

	/** One tick of sinking or climbing out. dig is how hard the wheels are being driven, 0 to 1. */
	static double step(double bog, double depth, double speed, double dig, boolean aired) {
		if (bog > depth) {
			// Firm ground under the wheels again, or tyres just let down: it comes up
			return Math.max(depth, bog - (depth > 0 ? 0.01 : 0.05));
		}
		if (speed >= FLOAT_SPEED) {
			return Math.max(0, bog - 0.01);
		}
		if (dig < 0.05 && speed < 0.3) {
			// Parked, it stays as it is
			return bog;
		}
		return Math.min(depth, bog + (0.003 + 0.03 * dig) * (aired ? 0.4 : 1.0));
	}

	/** The share of its traction a bogged vehicle keeps: half is lost through open differentials, none through three locked ones. */
	static double traction(double bog, int locks) {
		return 1 - 0.5 * bog * (1 - Math.min(3, locks) / 3.0);
	}
}
