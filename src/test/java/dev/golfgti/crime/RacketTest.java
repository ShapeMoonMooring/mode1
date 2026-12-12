package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RacketTest {
	@Test
	void aTimidShopkeeperInAFrightenedVillagePays() {
		assertEquals(Racket.Answer.PAY, Racket.offer(10, 30, 50));
	}

	@Test
	void aBraveShopkeeperInACalmVillageGoesToTheGuardsAndAMiddlingOneRefuses() {
		assertEquals(Racket.Answer.REPORT, Racket.offer(90, 60, 5));
		assertEquals(Racket.Answer.REFUSE, Racket.offer(60, 60, 10));
	}

	@Test
	void theSumGrowsWithWealthAndFearWithinLimits() {
		assertTrue(Racket.weekly(60, 80) > Racket.weekly(10, 0));
		assertEquals(2, Racket.weekly(0, 0));
		assertEquals(14, Racket.weekly(1000, 100));
	}

	@Test
	void paymentsFallDueEveryWeek() {
		assertEquals(17, Racket.nextDue(10));
		assertFalse(Racket.due(16, 17));
		assertTrue(Racket.due(17, 17));
		assertEquals(3, Racket.lateDays(20, 17));
		assertEquals(0, Racket.lateDays(10, 17));
	}

	@Test
	void anObedientVillageSimplyPays() {
		assertEquals(Racket.Verdict.PAYS, Racket.collect(60, 50, 60, 0));
	}

	@Test
	void pressureDecidesWhatAShopkeeperDoes() {
		assertEquals(Racket.Verdict.STALLS, Racket.collect(60, 60, 10, 0));
		assertEquals(Racket.Verdict.PAYS_SULLENLY, Racket.collect(60, 60, 10, 8));
		assertEquals(Racket.Verdict.PAYS, Racket.collect(60, 60, 10, 14));
		assertEquals(Racket.Verdict.RESISTS, Racket.collect(80, 60, 20, 6));
		assertEquals(Racket.Verdict.CLOSES, Racket.collect(50, 20, 20, 10));
		assertEquals(Racket.Verdict.FLEES, Racket.collect(20, 20, 20, 16));
	}

	@Test
	void onlyAGrownLivingOpenShopkeeperIsAsked() {
		assertTrue(Racket.mayAsk(true, false, true, true));
		assertFalse(Racket.mayAsk(true, true, true, true));
		assertFalse(Racket.mayAsk(true, false, true, false));
		assertFalse(Racket.mayAsk(false, false, true, true));
	}

	@Test
	void incidentsWeighMoreTheWorseTheyAre() {
		assertTrue(Racket.Incident.FIRE.pressure > Racket.Incident.INJURY.pressure);
		assertTrue(Racket.Incident.INJURY.pressure > Racket.Incident.WINDOW.pressure);
	}
}
