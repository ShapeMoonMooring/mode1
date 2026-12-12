package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RansomTest {
	@Test
	void aDeadVictimMeansNoRansomAndTheWorstWord() {
		assertEquals(0, Ransom.condition(1f, 0, false));
		assertEquals(Ransom.Decision.REFUSE, Ransom.decide(20, 100, 0, 50, 0, 10, 99));
		assertEquals(-3, Ransom.wordChange(Ransom.Outcome.NO_SHOW, true));
		assertEquals(1, Ransom.wordChange(Ransom.Outcome.PAID, false));
	}

	@Test
	void aWealthyFamilyPaysAndAPoorOneHaggles() {
		assertEquals(Ransom.Decision.PAY, Ransom.decide(30, 40, 80, 50, 0, 0, 99));
		assertEquals(Ransom.Decision.HAGGLE, Ransom.decide(100, 20, 80, 0, 0, 0, 99));
		assertEquals(Ransom.Decision.REFUSE, Ransom.decide(500, 5, 80, 0, 0, 0, 99));
	}

	@Test
	void aBraveFamilyThatTheVillageDoesNotFearSetsAnAmbush() {
		assertEquals(Ransom.Decision.AMBUSH, Ransom.decide(30, 40, 80, 0, -2, 90, 5));
		assertFalse(Ransom.decide(30, 40, 80, 90, 3, 20, 5) == Ransom.Decision.AMBUSH);
	}

	@Test
	void theOfferIsAtMostTheDemand() {
		assertEquals(40, Ransom.offer(Ransom.Decision.PAY, 40, 50));
		int haggle = Ransom.offer(Ransom.Decision.HAGGLE, 100, 20);
		assertTrue(haggle > 0 && haggle < 100);
		assertEquals(0, Ransom.offer(Ransom.Decision.REFUSE, 40, 50));
	}

	@Test
	void theHandoverCanGoWrongInSeveralWays() {
		assertEquals(Ransom.Outcome.NO_SHOW, Ransom.handover(Ransom.Decision.PAY, false, true, 50));
		assertEquals(Ransom.Outcome.AMBUSHED, Ransom.handover(Ransom.Decision.AMBUSH, true, true, 50));
		assertEquals(Ransom.Outcome.SNATCHED, Ransom.handover(Ransom.Decision.PAY, true, false, 3));
		assertEquals(Ransom.Outcome.SHORT, Ransom.handover(Ransom.Decision.PAY, true, true, 3), "an armed player is not snatched from");
		assertEquals(Ransom.Outcome.SHORT, Ransom.handover(Ransom.Decision.PAY, true, true, 15));
		assertEquals(Ransom.Outcome.PAID, Ransom.handover(Ransom.Decision.PAY, true, true, 80));
		assertEquals(Ransom.Outcome.SHORT, Ransom.handover(Ransom.Decision.HAGGLE, true, true, 80));
	}

	@Test
	void moneyAndReleaseFollowTheOutcome() {
		assertEquals(40, Ransom.paid(Ransom.Outcome.PAID, Ransom.Decision.PAY, 40, 40));
		assertEquals(28, Ransom.paid(Ransom.Outcome.SHORT, Ransom.Decision.PAY, 40, 40));
		assertEquals(24, Ransom.paid(Ransom.Outcome.SHORT, Ransom.Decision.HAGGLE, 40, 24));
		assertEquals(0, Ransom.paid(Ransom.Outcome.AMBUSHED, Ransom.Decision.AMBUSH, 40, 0));
		assertTrue(Ransom.released(Ransom.Outcome.PAID));
		assertFalse(Ransom.released(Ransom.Outcome.SNATCHED));
	}

	@Test
	void hungerWorsensAndKills() {
		assertEquals(0, Ransom.hunger(100));
		assertEquals(1, Ransom.hunger(13000));
		assertEquals(2, Ransom.hunger(30000));
		assertEquals(3, Ransom.hunger(80000));
		assertTrue(Ransom.condition(1f, 2, true) < Ransom.condition(1f, 0, true));
		assertEquals(1, Ransom.condition(0.01f, 3, true));
	}

	@Test
	void theWordIsClampedAndTimeRunsOut() {
		assertEquals(Ransom.WORD_MAX, Ransom.word(Ransom.WORD_MAX, 1));
		assertEquals(-Ransom.WORD_MAX, Ransom.word(-5, -9));
		assertTrue(Ransom.family(100));
		assertFalse(Ransom.family(100000));
		assertFalse(Ransom.timedOut(10, 10));
		assertTrue(Ransom.timedOut(10 + Ransom.WINDOW + 1, 10));
		int d = Ransom.answerDelay(1234);
		assertTrue(d >= Ransom.ANSWER_MIN && d < Ransom.ANSWER_MIN + Ransom.ANSWER_SPREAD);
		assertTrue(Ransom.demand(20) >= 6);
	}
}
