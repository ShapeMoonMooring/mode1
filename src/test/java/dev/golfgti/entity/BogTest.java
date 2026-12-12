package dev.golfgti.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BogTest {
	private static final VehicleSpec G = VehicleSpec.byId("g_wagon");
	private static final VehicleSpec DEFENDER = VehicleSpec.byId("crew_pickup");
	private static final VehicleSpec GOLF = VehicleSpec.GOLF;

	private static double settle(double depth, double dig, boolean aired) {
		double bog = 0;
		for (int i = 0; i < 2000; i++) {
			bog = Bog.step(bog, depth, 0.5, dig, aired);
		}
		return bog;
	}

	@Test
	void aCrawlingVehicleSinksAsDeepAsTheGroundIsSoftAndNoDeeper() {
		assertEquals(1.0, settle(1.0, 0, false), 1e-9);
		assertEquals(0.6, settle(0.6, 1, false), 1e-9);
		assertEquals(0.0, settle(0.0, 1, false), 1e-9, "firm ground bogs nobody");
	}

	@Test
	void spinningTheWheelsDigsItInFaster() {
		double crawling = Bog.step(0.2, 1.0, 1.0, 0, false);
		double spinning = Bog.step(0.2, 1.0, 1.0, 1, false);
		assertTrue(spinning - 0.2 > 3 * (crawling - 0.2));
		assertEquals(0.2, Bog.step(0.2, 1.0, 0, 0, false), 1e-9, "a parked car stays as it is");
	}

	@Test
	void speedAndFirmGroundBringItUpAgain() {
		assertTrue(Bog.step(0.5, 1.0, Bog.FLOAT_SPEED + 1, 1, false) < 0.5, "momentum keeps a car on top");
		assertTrue(Bog.step(0.5, 0.0, 0, 0, false) < 0.5, "firm ground lets it climb out");
		assertEquals(0.0, Bog.step(0.0, 1.0, 20, 1, false), 1e-9);
	}

	@Test
	void softTyresSinkLessAndLockedDifferentialsKeepTheDrive() {
		assertTrue(Bog.depth(1.0, true) < Bog.depth(1.0, false));
		assertEquals(0.5, Bog.traction(1.0, 0), 1e-9, "open differentials spin half the drive away");
		assertEquals(1.0, Bog.traction(1.0, 3), 1e-9);
		assertTrue(Bog.traction(1.0, 1) < Bog.traction(1.0, 2));
		assertEquals(1.0, Bog.traction(0.0, 0), 1e-9);
	}

	/** Whether a vehicle sunk as deep as mud lets it can still pull itself out: what its tyres can put down against what holds it. */
	private static boolean pullsOut(VehicleSpec spec, int locks, boolean aired) {
		double bog = Bog.depth(Bog.soft(1.0, spec.offroad), aired);
		double grip = GolfEntity.Surface.MUD.grip + (1 - GolfEntity.Surface.MUD.grip) * 0.7 * spec.offroad;
		double traction = grip * spec.drivenShare * (1 + 0.06 * locks) * Bog.traction(bog, locks) * (aired ? Bog.SOFT_TYRE_TRACTION : 1.0);
		return traction > bog * Bog.DRAG + 0.013 * GolfEntity.Surface.MUD.drag * (1 - 0.8 * spec.offroad);
	}

	@Test
	void inMudTheOffRoadGearIsWhatGetsAVehicleOut() {
		assertFalse(pullsOut(GOLF, 0, false), "a road car stays where it sank");
		assertFalse(pullsOut(G, 0, false), "so does the G on open differentials and road pressure");
		assertTrue(pullsOut(G, 3, false), "all three locks get it out");
		assertTrue(pullsOut(G, 0, true), "so do soft tyres");
		assertFalse(pullsOut(DEFENDER, 0, false));
		assertTrue(pullsOut(DEFENDER, 0, true), "the Defender has no locks: it lets its tyres down");
	}

	@Test
	void theOffRoadersHaveALowRangeAndTheRoadCarsDoNot() {
		assertTrue(G.lowRange > 2 && DEFENDER.lowRange > 2 && VehicleSpec.byId("pickup").lowRange > 2);
		assertTrue(G.airdown && DEFENDER.airdown);
		assertEquals(0.0, GOLF.lowRange, 1e-9);
		assertFalse(GOLF.airdown);
	}

	@Test
	void aWinchDragsInWhatItCanHoldAgainst() {
		assertTrue(Winch.holds(3000, false, 2100), "the G reels in a Defender");
		assertFalse(Winch.holds(3000, false, 11000), "but is itself dragged towards a tipper");
		assertFalse(Winch.holds(3000, true, 11000), "even with the handbrake on");
		assertTrue(Winch.holds(3000, true, 4300), "which does hold it against a box lorry");
	}
}
