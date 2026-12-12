package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ConsentTest {
	@Test
	void aboutOneInFourHasTheTraitAndItIsStable() {
		int n = 1 << 15, count = 0;
		for (int bits = 0; bits < n; bits++) {
			int id = bits * 0x9E3 & 0xFFFFFF;
			assertEquals(Consent.trait(id), Consent.trait(id));
			count += Consent.trait(id) ? 1 : 0;
		}
		assertTrue(count > n * 21 / 100 && count < n * 29 / 100, "with the trait " + count);
	}

	@Test
	void attitudesAreStableAndAllThreeOccur() {
		int[] counts = new int[3];
		for (int bits = 0; bits < 1 << 14; bits++) {
			for (int play = 0; play < Consent.PLAYS; play++) {
				int a = Consent.attitude(bits, play);
				assertEquals(a, Consent.attitude(bits, play));
				counts[a]++;
			}
		}
		int total = counts[0] + counts[1] + counts[2];
		assertTrue(counts[Consent.ENJOYS] > total * 3 / 10 && counts[Consent.TOLERATES] > total * 3 / 10 && counts[Consent.REFUSES] > total / 10 && counts[Consent.REFUSES] < total * 3 / 10);
	}

	@Test
	void aChildOrAFrightenedOrDeadOneOrOneWithoutTheTraitIsNeverEligible() {
		for (int mask = 0; mask < 16; mask++) {
			boolean baby = (mask & 1) != 0, alive = (mask & 2) == 0, afraid = (mask & 4) != 0, trait = (mask & 8) == 0;
			boolean may = Consent.eligible(baby, alive, afraid, trait);
			assertEquals(!baby && alive && !afraid && trait, may);
			if (baby) {
				assertFalse(may);
			}
		}
		assertFalse(Consent.accepts(false, 100, 100));
		assertFalse(Consent.accepts(true, Consent.FOR_PLAY - 1, 100));
		assertFalse(Consent.accepts(true, 100, Consent.START_MIN - 1));
		assertTrue(Consent.accepts(true, Consent.FOR_PLAY, Consent.START_MIN));
	}

	@Test
	void lowTrustAllowsOnlyTheMildAndEachPlayNeedsMoreThanTheLast() {
		for (int play = 0; play < Consent.PLAYS; play++) {
			assertEquals(Consent.Verdict.NOT_YET, Consent.decide(Consent.ENJOYS, Consent.needs(play) - 1, play, 0, 0));
			assertEquals(Consent.Verdict.OK, Consent.decide(Consent.ENJOYS, Consent.needs(play), play, 0, 0));
		}
		assertTrue(Consent.needs(Consent.ORDER) < Consent.START_TRUST);
		for (int play = 1; play < Consent.PLAYS; play++) {
			assertTrue(Consent.needs(play) > Consent.START_TRUST || play == Consent.BEG);
		}
		assertTrue(Consent.needs(Consent.COLLAR) <= Consent.PUBLIC_TRUST);
	}

	@Test
	void aRefusedPlayIsDeclinedOnceAndEndsTheSessionTheSecondTime() {
		for (int play = 0; play < Consent.PLAYS; play++) {
			assertEquals(Consent.Verdict.DECLINES, Consent.decide(Consent.REFUSES, 100, play, 0, 0));
			assertEquals(Consent.Verdict.STOPS_PUSHED, Consent.decide(Consent.REFUSES, 100, play, 1, 0));
		}
		assertTrue(Consent.delta(Consent.Verdict.STOPS_PUSHED, Consent.REFUSES, 0) < 0);
		assertEquals(0, Consent.delta(Consent.Verdict.DECLINES, Consent.REFUSES, 0));
	}

	@Test
	void toleranceRunsOutAndCostsTrustWhenOverused() {
		for (int used = 0; used < Consent.TOLERANCE; used++) {
			assertEquals(Consent.Verdict.OK, Consent.decide(Consent.TOLERATES, 100, Consent.SPANK, 0, used));
		}
		assertEquals(Consent.Verdict.STOPS_TIRED, Consent.decide(Consent.TOLERATES, 100, Consent.SPANK, 0, Consent.TOLERANCE));
		assertEquals(0, Consent.delta(Consent.Verdict.OK, Consent.TOLERATES, 0));
		assertTrue(Consent.delta(Consent.Verdict.OK, Consent.TOLERATES, Consent.STRAIN_FROM) < 0);
		assertTrue(Consent.delta(Consent.Verdict.OK, Consent.ENJOYS, 0) > 0);
		// What is enjoyed never wears out
		assertEquals(Consent.Verdict.OK, Consent.decide(Consent.ENJOYS, 100, Consent.SPANK, 0, 99));
	}

	@Test
	void trustStaysInRangeAndAftercareOutweighsWalkingOff() {
		assertEquals(0, Consent.clamp(-50));
		assertEquals(100, Consent.clamp(500));
		assertTrue(Consent.AFTERCARE > 0 && Consent.WALKED_OFF < 0 && -Consent.WALKED_OFF < Consent.AFTERCARE);
		assertTrue(Consent.PUSHED < Consent.WALKED_OFF);
	}

	@Test
	void denialsFollowTheAttitudeAndPublicDisplayNeedsTrustAndBoldness() {
		assertEquals(0, Consent.denials(Consent.REFUSES));
		assertTrue(Consent.denials(Consent.TOLERATES) < Consent.denials(Consent.ENJOYS));
		assertFalse(Consent.publicOk(Consent.PUBLIC_TRUST - 1, true));
		assertFalse(Consent.publicOk(100, false));
		assertTrue(Consent.publicOk(Consent.PUBLIC_TRUST, true));
	}

	@Test
	void askingRevealsTheLimitsOneByOneUntilNoneAreLeft() {
		int known = 0, steps = 0;
		for (int play = Consent.revealNext(known); play >= 0; play = Consent.revealNext(known)) {
			assertEquals(0, known & 1 << play);
			known |= 1 << play;
			steps++;
		}
		assertEquals(Consent.PLAYS, steps);
		assertEquals(-1, Consent.revealNext(known));
	}

	@Test
	void marksDeepenToAFiveAndFadeWithinADayAndWritingWashesOff() {
		int level = 0;
		for (int i = 0; i < 9; i++) {
			level = Consent.markAfter(level);
		}
		assertEquals(Consent.MARK_MAX, level);
		assertEquals(Consent.MARK_MAX, Consent.markFaded(level, 0));
		assertEquals(0, Consent.markFaded(level, 24000));
		assertTrue(Consent.markFaded(level, Consent.MARK_STEP) < level);
		assertTrue(Consent.washed(true, false, 0) && Consent.washed(false, true, 0) && Consent.washed(false, false, Consent.WRITING_LIFE));
		assertFalse(Consent.washed(false, false, 100));
	}
}
