package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EdgingTest {
	@Test
	void whoeverRefusesIsHeldForNoTimeAndTheMoreTheyEnjoyTheLongerTheTarget() {
		assertEquals(0, Edging.target(Consent.REFUSES, 100));
		assertTrue(Edging.target(Consent.ENJOYS, 50) > Edging.target(Consent.TOLERATES, 50));
		assertTrue(Edging.target(Consent.TOLERATES, 90) > Edging.target(Consent.TOLERATES, 50));
	}

	@Test
	void theHoldIsNeverKeptPastWhatTheSceneAllows() {
		for (int attitude : new int[] {Consent.ENJOYS, Consent.TOLERATES}) {
			for (int trust = 0; trust <= 100; trust += 10) {
				int target = Edging.target(attitude, trust);
				assertTrue(Edging.limit(target) >= target || target > Edging.HARD_CAP);
				assertTrue(Edging.limit(target) <= Edging.HARD_CAP);
			}
		}
	}

	@Test
	void theOutcomeFollowsTheClock() {
		int target = 600, limit = Edging.limit(target);
		assertEquals(Edging.Outcome.EARLY, Edging.outcome(target - 1, target, limit));
		assertEquals(Edging.Outcome.SUCCESS, Edging.outcome(target, target, limit));
		assertEquals(Edging.Outcome.SUCCESS, Edging.outcome(limit, target, limit));
		assertEquals(Edging.Outcome.TOO_LONG, Edging.outcome(limit + 1, target, limit));
	}

	@Test
	void keptHoldsPayAndDraggedOnesCost() {
		assertTrue(Edging.arousal(Edging.Outcome.SUCCESS, Consent.ENJOYS) > Edging.arousal(Edging.Outcome.EARLY, Consent.ENJOYS));
		assertEquals(0, Edging.arousal(Edging.Outcome.TOO_LONG, Consent.ENJOYS));
		assertTrue(Edging.trustDelta(Edging.Outcome.SUCCESS, Consent.TOLERATES) > 0);
		assertEquals(0, Edging.trustDelta(Edging.Outcome.EARLY, Consent.ENJOYS));
		assertTrue(Edging.trustDelta(Edging.Outcome.TOO_LONG, Consent.ENJOYS) < 0);
		assertTrue(Edging.satisfying(Edging.Outcome.SUCCESS));
		assertEquals(false, Edging.satisfying(Edging.Outcome.EARLY));
	}

	@Test
	void theClockReadsMinutesAndSeconds() {
		assertEquals("0:00", Edging.clock(0));
		assertEquals("0:09", Edging.clock(190));
		assertEquals("0:30", Edging.clock(600));
		assertEquals("1:05", Edging.clock(1300));
		assertEquals("0:00", Edging.clock(-5));
	}
}
