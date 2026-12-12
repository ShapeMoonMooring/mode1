package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LeadTest {
	@Test
	void aboutOneInThreeLeadAndNeverTheSubmissive() {
		int leaders = 0;
		for (int bits = 0; bits < 3000; bits++) {
			boolean dominant = Lead.dominant(bits);
			leaders += dominant ? 1 : 0;
			assertFalse(dominant && Consent.trait(bits));
		}
		assertTrue(leaders > 400 && leaders < 1000, "leaders " + leaders);
	}

	@Test
	void onlyATrustedGrownPartnerOfDominantLeaningMayLead() {
		assertTrue(Lead.willing(Bond.PARTNER, true, Lead.MIN_TRUST, Lead.MIN_LIKING, false, false));
		assertFalse(Lead.willing(Bond.LOVER, true, 100, 100, false, false));
		assertFalse(Lead.willing(Bond.PARTNER, false, 100, 100, false, false));
		assertFalse(Lead.willing(Bond.PARTNER, true, Lead.MIN_TRUST - 1, 100, false, false));
		assertFalse(Lead.willing(Bond.PARTNER, true, 100, Lead.MIN_LIKING - 1, false, false));
		assertFalse(Lead.willing(Bond.PARTNER, true, 100, 100, true, false));
		assertFalse(Lead.willing(Bond.PARTNER, true, 100, 100, false, true));
	}

	@Test
	void limitsStartOpenAndToggle() {
		for (int kind = 0; kind < Lead.KINDS; kind++) {
			assertTrue(Lead.allowed(0, kind));
		}
		int mask = Lead.toggle(0, Lead.KNEEL, false);
		assertFalse(Lead.allowed(mask, Lead.KNEEL));
		assertTrue(Lead.allowed(mask, Lead.HOLD));
		assertTrue(Lead.allowed(Lead.toggle(mask, Lead.KNEEL, true), Lead.KNEEL));
	}

	@Test
	void aRuledOutKindIsNeverPicked() {
		int mask = Lead.toggle(Lead.toggle(0, Lead.KNEEL, false), Lead.KISS, false);
		for (int roll = 0; roll < 200; roll++) {
			int kind = Lead.pick(mask, 100, true, true, -1, roll);
			assertTrue(kind == Lead.COME || kind == Lead.HOLD, "kind " + kind);
		}
		int all = Lead.toggle(Lead.toggle(Lead.toggle(Lead.toggle(0, 0, false), 1, false), 2, false), 3, false);
		assertEquals(-1, Lead.pick(all, 100, true, true, -1, 0));
	}

	@Test
	void trustAndPlaceLimitWhatIsAsked() {
		assertEquals(-1, Lead.pick(0, 5, true, true, -1, 0));
		for (int roll = 0; roll < 50; roll++) {
			assertEquals(Lead.COME, Lead.pick(0, 15, true, true, -1, roll));
		}
		// In the open only a bold partner who trusts the player enough asks for a kneel or a kiss
		for (int roll = 0; roll < 50; roll++) {
			int kind = Lead.pick(0, 70, false, false, -1, roll);
			assertTrue(kind != Lead.KNEEL && kind != Lead.KISS);
		}
		assertTrue(Lead.fitsPlace(Lead.KISS, false, Consent.PUBLIC_TRUST, true));
		assertFalse(Lead.fitsPlace(Lead.KISS, false, Consent.PUBLIC_TRUST - 1, true));
		assertTrue(Lead.fitsPlace(Lead.HOLD, false, 0, false));
	}

	@Test
	void theSameOrderIsNotRepeatedWhileAnotherFits() {
		for (int roll = 0; roll < 100; roll++) {
			assertTrue(Lead.pick(0, 100, true, true, Lead.COME, roll) != Lead.COME);
		}
		int onlyCome = Lead.toggle(Lead.toggle(Lead.toggle(0, 1, false), 2, false), 3, false);
		assertEquals(Lead.COME, Lead.pick(onlyCome, 100, true, true, Lead.COME, 0));
	}

	@Test
	void ordersAreKeptByWhatThePlayerDoes() {
		assertEquals(Lead.Result.OBEYED, Lead.judge(Lead.COME, 1.0, 0, 20));
		assertEquals(Lead.Result.PENDING, Lead.judge(Lead.COME, 100.0, 0, 20));
		assertEquals(Lead.Result.DEFIED, Lead.judge(Lead.COME, 100.0, 0, Lead.deadline(Lead.COME)));
		assertEquals(Lead.Result.PENDING, Lead.judge(Lead.HOLD, 100.0, Lead.HOLD_TICKS - 10, 150));
		assertEquals(Lead.Result.OBEYED, Lead.judge(Lead.HOLD, 100.0, Lead.HOLD_TICKS, 150));
		assertEquals(Lead.Result.OBEYED, Lead.judge(Lead.KNEEL, 1.0, Lead.KNEEL_TICKS, 80));
		assertEquals(Lead.Result.DEFIED, Lead.judge(Lead.KNEEL, 1.0, 0, Lead.deadline(Lead.KNEEL)));
		assertEquals(Lead.Result.OBEYED, Lead.judge(Lead.KISS, 4.0, 0, 5));
	}

	@Test
	void consequencesAreMild() {
		assertTrue(Lead.trustDelta(Lead.Result.OBEYED) > 0);
		assertEquals(0, Lead.trustDelta(Lead.Result.PENDING));
		assertTrue(Lead.trustDelta(Lead.Result.DEFIED) < 0 && Lead.trustDelta(Lead.Result.DEFIED) >= -2);
		assertFalse(Lead.letRest(1));
		assertTrue(Lead.letRest(Lead.PATIENCE));
		assertTrue(Lead.wentWell(3, 1));
		assertFalse(Lead.wentWell(1, 0));
		assertFalse(Lead.wentWell(2, 2));
	}

	@Test
	void everyOrderNeedsTrustBelowWhatALeaderHas() {
		for (int kind = 0; kind < Lead.KINDS; kind++) {
			assertTrue(Lead.needs(kind) <= Lead.MIN_TRUST);
		}
	}
}
