package dev.golfgti.entity;

/** Pure drivetrain maths: the torque curve, engine braking, steering lock and gear ratios, from a vehicle's figures. */
public final class DriveMath {
	/** The Golf's full-throttle torque in N·m by rpm, scaled for other engines. */
	static final float[][] TORQUE_CURVE = {{0, 60}, {900, 105}, {2000, 140}, {3100, 155}, {4000, 151}, {5500, 143}, {6500, 116}, {7200, 70}};

	private DriveMath() {
	}

	/** Full-throttle engine torque in N·m at the given rpm, zero beyond the end of the curve. */
	public static double torqueAt(VehicleSpec spec, double rpm) {
		double[][] own = spec.curve;
		if (own != null) {
			for (int i = 1; i < own.length; i++) {
				if (rpm <= own[i][0]) {
					return own[i - 1][1] + (own[i][1] - own[i - 1][1]) * (rpm - own[i - 1][0]) / (own[i][0] - own[i - 1][0]);
				}
			}
			return 0;
		}
		rpm /= spec.rev;
		for (int i = 1; i < TORQUE_CURVE.length; i++) {
			if (rpm <= TORQUE_CURVE[i][0]) {
				float[] a = TORQUE_CURVE[i - 1];
				float[] b = TORQUE_CURVE[i];
				return (a[1] + (b[1] - a[1]) * (rpm - a[0]) / (b[0] - a[0])) * spec.torque;
			}
		}
		return 0;
	}

	/** Pumping and friction losses with the throttle closed, in N·m. */
	public static double engineBrakeTorque(VehicleSpec spec, double rpm) {
		return (18 + 0.011 * rpm / spec.rev) * spec.torque;
	}

	public static double maxSteerAngle(VehicleSpec spec, double absSpeed, double grip) {
		// Full lock when slow; at speed the wheel only turns a little past the tyres' grip limit
		return Math.min(spec.maxSteer, Math.atan(1.3 * Math.max(grip, 0.3) * GolfEntity.G * spec.wheelbase / Math.max(absSpeed * absSpeed, 1.0)));
	}

	/** Engine revolutions per wheel revolution in a gear (negative is reverse, zero is neutral), final drive included. */
	public static double totalRatio(VehicleSpec spec, double finalDriveTuning, int g) {
		return g == 0 ? 0 : (g < 0 ? -spec.reverse : spec.ratios[g]) * spec.finalDrive * finalDriveTuning;
	}
}
