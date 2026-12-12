package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShowtimeTest {
	@Test
	void everyThingDoneIsWorthSomethingAndRepeatingItAtOnceIsWorthLess() {
		for (int kind = 0; kind < Showtime.KINDS; kind++) {
			int fresh = Showtime.points(kind, Showtime.FRESH);
			int again = Showtime.points(kind, 0);
			assertTrue(fresh >= 1 && again >= 1);
			assertTrue(again <= fresh);
		}
		assertTrue(Showtime.points(Showtime.BARE, 1000) > Showtime.points(Showtime.SPIN, 1000));
	}

	@Test
	void nobodyWatchingPaysNothingAndTheCrowdAndTheNameRaiseIt() {
		assertEquals(0, Showtime.payout(100, 0, 100));
		assertTrue(Showtime.payout(8, 8, 0) > Showtime.payout(8, 2, 0));
		assertTrue(Showtime.payout(20, 8, 100) >= Showtime.payout(20, 8, 0));
		assertEquals(Showtime.crowd(Showtime.MAX_AUDIENCE), Showtime.crowd(50), 1e-9);
		assertTrue(Showtime.fame(100) > Showtime.fame(0));
		assertEquals(Showtime.fame(100), Showtime.fame(5000), 1e-9);
	}

	@Test
	void aPayoutIsCappedSoNoSetPaysWithoutLimit() {
		assertEquals(Showtime.MAX_PAYOUT, Showtime.payout(100000, 8, 100));
		assertTrue(Showtime.payout(1, 1, 0) >= 0);
	}

	@Test
	void aBonusRisesWithTheName() {
		assertEquals(Showtime.BONUS, Showtime.bonus(0));
		assertTrue(Showtime.bonus(100) > Showtime.bonus(0));
	}

	@Test
	void aRequestIsAnsweredByItsOwnThingOrAGarmentByTheLastOne() {
		for (int kind = 0; kind < Showtime.KINDS; kind++) {
			assertTrue(Showtime.answers(kind, kind));
		}
		assertTrue(Showtime.answers(Showtime.GARMENT, Showtime.BARE));
		assertFalse(Showtime.answers(Showtime.SPIN, Showtime.POP));
		assertFalse(Showtime.answers(Showtime.BARE, Showtime.GARMENT));
	}

	@Test
	void aRequestHasAWindowAndNothingIsLostWhenItClosesUnanswered() {
		assertTrue(Showtime.inTime(100, 100));
		assertTrue(Showtime.inTime(100, 100 + Showtime.WINDOW));
		assertFalse(Showtime.inTime(100, 101 + Showtime.WINDOW));
		assertFalse(Showtime.inTime(100, 99));
	}

	@Test
	void requestsAreAskedForOnlyWhatCanBeDone() {
		Set<Integer> withGarments = new HashSet<>();
		Set<Integer> without = new HashSet<>();
		for (int roll = -50; roll < 50; roll++) {
			withGarments.add(Showtime.request(roll, true));
			without.add(Showtime.request(roll, false));
		}
		assertTrue(withGarments.contains(Showtime.GARMENT));
		assertFalse(without.contains(Showtime.GARMENT));
		assertFalse(withGarments.contains(Showtime.BARE));
		assertTrue(withGarments.contains(Showtime.SHOW) && withGarments.contains(Showtime.SPIN));
	}

	@Test
	void reputationGrowsByWhatWasEarnedAndAnsweredAndIsCapped() {
		assertEquals(0, Showtime.reputationAfter(0, 0, 0));
		assertEquals(1, Showtime.reputationAfter(0, 5, 0));
		assertEquals(3, Showtime.reputationAfter(0, 5, 2));
		assertEquals(Showtime.MAX_REP, Showtime.reputationAfter(Showtime.MAX_REP, 50, 9));
		assertEquals(0, Showtime.reputationAfter(-4, 0, 0));
	}

	@Test
	void aSetOnlyBeginsOnTheStageUnarmedInAWorldThatAllowsIt() {
		assertTrue(Showtime.mayBegin(true, true, false, false, false));
		assertFalse(Showtime.mayBegin(false, true, false, false, false));
		assertFalse(Showtime.mayBegin(true, false, false, false, false));
		assertFalse(Showtime.mayBegin(true, true, true, false, false));
		assertFalse(Showtime.mayBegin(true, true, false, true, false));
		assertFalse(Showtime.mayBegin(true, true, false, false, true));
	}

	@Test
	void onlyGrownUnshockedPatronsWatchAndOnlyTheAmusedAlwaysTip() {
		assertTrue(Showtime.watches(true, Onlookers.AMUSED));
		assertTrue(Showtime.watches(true, Onlookers.INDIFFERENT));
		assertFalse(Showtime.watches(true, Onlookers.SHOCKED));
		assertFalse(Showtime.watches(false, Onlookers.AMUSED));
		for (int roll = 0; roll < 10; roll++) {
			assertTrue(Showtime.tips(Onlookers.AMUSED, roll));
			assertFalse(Showtime.tips(Onlookers.SHOCKED, roll));
		}
		int tips = 0;
		for (int roll = 0; roll < 30; roll++) {
			tips += Showtime.tips(Onlookers.INDIFFERENT, roll) ? 1 : 0;
		}
		assertEquals(10, tips);
	}

	@Test
	void garmentsCountDownToBareSkin() {
		assertEquals(5, Showtime.stepsLeft(4, false));
		assertEquals(1, Showtime.stepsLeft(0, false));
		assertEquals(0, Showtime.stepsLeft(3, true));
	}
}
