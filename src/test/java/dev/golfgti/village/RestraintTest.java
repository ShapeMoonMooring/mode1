package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RestraintTest {
	private static Restraint.State state(boolean safeword, boolean signal, boolean limitHit, int trust, int needed, double distSq, boolean damaged, boolean offline, boolean afraid,
			boolean gone, long held, long limit) {
		return new Restraint.State(safeword, signal, limitHit, trust, needed, distSq, damaged, offline, afraid, gone, held, limit);
	}

	private static Restraint.State calm() {
		return state(false, false, false, 80, 50, 4, false, false, false, false, 100, 3000);
	}

	@Test
	void nobodyWhoIsAChildDeadAfraidOrHeldElsewhereIsEligible() {
		assertTrue(Restraint.eligible(false, true, false, false, true));
		assertFalse(Restraint.eligible(true, true, false, false, true));
		assertFalse(Restraint.eligible(false, false, false, false, true));
		assertFalse(Restraint.eligible(false, true, true, false, true));
		assertFalse(Restraint.eligible(false, true, false, true, true));
		assertFalse(Restraint.eligible(false, true, false, false, false));
	}

	@Test
	void nothingIsReleasedWhileAllIsWell() {
		assertEquals(Restraint.Release.NONE, Restraint.release(calm()));
	}

	@Test
	void everyReasonReleasesAndTheSafewordComesFirst() {
		assertEquals(Restraint.Release.SAFEWORD, Restraint.release(state(true, true, true, 0, 99, 999, true, true, true, true, 99999, 1)));
		assertEquals(Restraint.Release.OFFLINE, Restraint.release(state(false, true, true, 0, 99, 999, true, true, true, true, 99999, 1)));
		assertEquals(Restraint.Release.SIGNAL, Restraint.release(state(false, true, false, 80, 50, 4, false, false, false, false, 0, 0)));
		assertEquals(Restraint.Release.LIMIT, Restraint.release(state(false, false, true, 80, 50, 4, false, false, false, false, 0, 0)));
		assertEquals(Restraint.Release.DAMAGE, Restraint.release(state(false, false, false, 80, 50, 4, true, false, false, false, 0, 0)));
		assertEquals(Restraint.Release.AFRAID, Restraint.release(state(false, false, false, 80, 50, 4, false, false, true, false, 0, 0)));
		assertEquals(Restraint.Release.GONE, Restraint.release(state(false, false, false, 80, 50, 4, false, false, false, true, 0, 0)));
		assertEquals(Restraint.Release.TRUST, Restraint.release(state(false, false, false, 49, 50, 4, false, false, false, false, 0, 0)));
		assertEquals(Restraint.Release.DISTANCE, Restraint.release(state(false, false, false, 80, 50, 8.1 * 8.1, false, false, false, false, 0, 0)));
		assertEquals(Restraint.Release.TIME, Restraint.release(state(false, false, false, 80, 50, 4, false, false, false, false, 3000, 3000)));
		assertEquals(Restraint.Release.NONE, Restraint.release(state(false, false, false, 80, 50, 8.0 * 8.0, false, false, false, false, 2999, 3000)));
	}

	@Test
	void whoeverEnjoysItBearsItTwiceAsLong() {
		for (int play : new int[] {Consent.BOND, Consent.BLIND, Consent.GAG, Consent.WAX, Consent.CLAMP}) {
			assertEquals(2 * Restraint.limitTicks(play, Consent.TOLERATES), Restraint.limitTicks(play, Consent.ENJOYS));
			assertTrue(Restraint.limitTicks(play, Consent.TOLERATES) > 0);
		}
		assertTrue(Restraint.limitTicks(Consent.GAG, Consent.TOLERATES) < Restraint.limitTicks(Consent.BOND, Consent.TOLERATES));
	}

	@Test
	void aGaggedOneSignalsInsteadOfSpeakingAndTheSignalReleasesLikeTheWord() {
		assertEquals(Restraint.Signal.VOICE, Restraint.signal(0));
		assertEquals(Restraint.Signal.VOICE, Restraint.signal(Restraint.BLINDFOLD | Restraint.CLAMPS));
		assertEquals(Restraint.Signal.TAP, Restraint.signal(Restraint.GAG));
		assertEquals(Restraint.Signal.TAP, Restraint.signal(Restraint.GAG | Restraint.BLINDFOLD));
		// A signal releases whatever else is true of the moment, as the word does
		Restraint.State fine = state(false, true, false, 100, 0, 0, false, false, false, false, 0, 0);
		assertEquals(Restraint.Release.SIGNAL, Restraint.release(fine));
	}

	@Test
	void anchorsPutTheBodyBeforeTheFurnitureAndThePlayerBehindIt() {
		double[][] fronts = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		for (double[] f : fronts) {
			Restraint.Spot spot = Restraint.anchor(10.5, 20.5, f[0], f[1]);
			double[] body = Restraint.bodyAt(spot);
			assertEquals(10.5 + f[0] * Restraint.STAND_OFF, body[0], 1e-6);
			assertEquals(20.5 + f[1] * Restraint.STAND_OFF, body[1], 1e-6);
			// The player is farther from the furniture than the body, on the same line
			double player = Math.hypot(spot.x() - 10.5, spot.z() - 20.5);
			assertEquals(Restraint.STAND_OFF + Restraint.BEHIND, player, 1e-6);
		}
		assertEquals(0f, Restraint.anchor(0, 0, 0, -1).yaw(), 1e-4);
		assertEquals(90f, Restraint.anchor(0, 0, 1, 0).yaw(), 1e-4);
		assertEquals(180f, Math.abs(Restraint.anchor(0, 0, 0, 1).yaw()), 1e-4);
		assertEquals(-90f, Restraint.anchor(0, 0, -1, 0).yaw(), 1e-4);
	}

	@Test
	void furnitureHoldsStillAndTheBedDoesNot() {
		assertTrue(Restraint.furniture(Restraint.CROSS));
		assertTrue(Restraint.furniture(Restraint.STOCKS));
		assertFalse(Restraint.furniture(Restraint.BED));
		assertFalse(Restraint.furniture(Restraint.NONE));
		assertEquals(Intimacy.BENT, Restraint.pose(Restraint.STOCKS));
		assertEquals(Intimacy.STAND, Restraint.pose(Restraint.CROSS));
		assertEquals(Intimacy.LYING, Restraint.pose(Restraint.BED));
	}
}
