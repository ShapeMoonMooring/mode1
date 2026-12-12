package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DriveMathTest {
	private static final VehicleSpec GOLF = VehicleSpec.GOLF;
	private static final double KMH = 3.6;

	@Test
	void torqueAtTheCurvePointsMatchesTheDocumentedFigures() {
		assertEquals(60, DriveMath.torqueAt(GOLF, 0), 1e-9);
		assertEquals(105, DriveMath.torqueAt(GOLF, 900), 1e-9);
		assertEquals(155, DriveMath.torqueAt(GOLF, 3100), 1e-9);
		assertEquals(143, DriveMath.torqueAt(GOLF, 5500), 1e-9);
	}

	@Test
	void torqueBetweenPointsIsLinear() {
		// Halfway from (2000, 140) to (3100, 155)
		assertEquals(147.5, DriveMath.torqueAt(GOLF, 2550), 1e-9);
		// A quarter of the way from (5500, 143) to (6500, 116)
		assertEquals(136.25, DriveMath.torqueAt(GOLF, 5750), 1e-9);
	}

	@Test
	void torquePeaksAt3100Rpm() {
		int best = 0;
		for (int rpm = 0; rpm <= 7200; rpm += 10) {
			if (DriveMath.torqueAt(GOLF, rpm) > DriveMath.torqueAt(GOLF, best)) {
				best = rpm;
			}
		}
		assertEquals(3100, best, 10);
	}

	@Test
	void powerAt5500RpmIsAbout112Ps() {
		double watts = DriveMath.torqueAt(GOLF, 5500) * 5500 * 2 * Math.PI / 60;
		assertEquals(112, watts / 735.499, 0.5);
	}

	@Test
	void torqueEndsWithTheCurve() {
		assertEquals(70, DriveMath.torqueAt(GOLF, 7200), 1e-9);
		assertEquals(0, DriveMath.torqueAt(GOLF, 7201), 0);
		assertEquals(0, DriveMath.torqueAt(GOLF, 12000), 0);
	}

	@Test
	void torqueScalesWithTheEnginesTorqueAndRevRange() {
		for (VehicleSpec spec : VehicleSpec.all()) {
			if (spec.curve == null) {
				assertEquals(155 * spec.torque, DriveMath.torqueAt(spec, 3100 * spec.rev), 1e-6, spec.id);
				assertEquals(0, DriveMath.torqueAt(spec, 7200 * spec.rev * 1.01), 0, spec.id);
			}
		}
	}

	@Test
	void engineBrakingGrowsWithRevs() {
		assertEquals(18, DriveMath.engineBrakeTorque(GOLF, 0), 1e-9);
		assertEquals(18 + 0.011 * 3000, DriveMath.engineBrakeTorque(GOLF, 3000), 1e-9);
		assertTrue(DriveMath.engineBrakeTorque(GOLF, 6000) > DriveMath.engineBrakeTorque(GOLF, 2000));
	}

	@Test
	void gearRatiosFallThroughTheBox() {
		double previous = Double.MAX_VALUE;
		for (int gear = 1; gear <= GOLF.topGear; gear++) {
			double ratio = DriveMath.totalRatio(GOLF, 1.0, gear);
			assertTrue(ratio > 0 && ratio < previous, "gear " + gear);
			previous = ratio;
		}
		assertEquals(5, GOLF.topGear);
		assertEquals(3.45 * 3.67, DriveMath.totalRatio(GOLF, 1.0, 1), 1e-9);
		assertEquals(0.89 * 3.67, DriveMath.totalRatio(GOLF, 1.0, 5), 1e-9);
	}

	@Test
	void neutralHasNoRatioAndReverseTurnsTheOtherWay() {
		assertEquals(0, DriveMath.totalRatio(GOLF, 1.0, 0), 0);
		assertEquals(-3.17 * 3.67, DriveMath.totalRatio(GOLF, 1.0, -1), 1e-9);
	}

	@Test
	void finalDriveTuningScalesEveryGear() {
		for (int gear = -1; gear <= 5; gear++) {
			assertEquals(1.25 * DriveMath.totalRatio(GOLF, 1.0, gear), DriveMath.totalRatio(GOLF, 1.25, gear), 1e-9);
		}
	}

	@Test
	void fifthGearAt190KmhRunsBelowTheRevLimiter() {
		double rpm = 190 / KMH / GOLF.tire * GolfEntity.RPM_PER_RAD * DriveMath.totalRatio(GOLF, 1.0, 5);
		assertTrue(rpm > 5000 && rpm < 7200, "rpm " + rpm);
	}

	@Test
	void firstGearRunsOutAtAbout60Kmh() {
		double metresPerSecond = 7200 / (GolfEntity.RPM_PER_RAD * DriveMath.totalRatio(GOLF, 1.0, 1)) * GOLF.tire;
		assertEquals(62, metresPerSecond * KMH, 3);
	}

	@Test
	void revsPerRadianIsTheConversionFromRadiansPerSecond() {
		assertEquals(60 / (2 * Math.PI), GolfEntity.RPM_PER_RAD, 1e-4);
	}

	@Test
	void steeringLockIsFullWhenSlowAndShrinksWithSpeed() {
		assertEquals(GOLF.maxSteer, DriveMath.maxSteerAngle(GOLF, 0, 1.0), 1e-12);
		assertEquals(GOLF.maxSteer, DriveMath.maxSteerAngle(GOLF, 1, 1.0), 1e-12);
		double at30 = DriveMath.maxSteerAngle(GOLF, 30, 1.0);
		assertEquals(Math.atan(1.3 * 9.81 * GOLF.wheelbase / 900), at30, 1e-12);
		assertTrue(DriveMath.maxSteerAngle(GOLF, 50, 1.0) < at30);
	}

	@Test
	void steeringLockOnIceNeverDropsBelowThirtyPercentGrip() {
		assertEquals(DriveMath.maxSteerAngle(GOLF, 40, 0.3), DriveMath.maxSteerAngle(GOLF, 40, 0.0), 0);
		assertTrue(DriveMath.maxSteerAngle(GOLF, 40, 0.3) < DriveMath.maxSteerAngle(GOLF, 40, 1.0));
	}
}
