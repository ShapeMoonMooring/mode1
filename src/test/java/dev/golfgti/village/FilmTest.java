package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FilmTest {
	private static Film.Answer ask(boolean baby, int level, int trust, int temperament, boolean recently, int stance) {
		return Film.ask(baby, level, trust, temperament, recently, stance);
	}

	@Test
	void aChildNeverAgreesAndNeitherDoesAStranger() {
		for (int trust = 0; trust <= 100; trust += 25) {
			assertEquals(Film.Answer.NO_BABY, ask(true, Bond.PARTNER, trust, Onlookers.AMUSED, false, Film.SELL_OK));
			assertEquals(Film.Answer.NO_STRANGER, ask(false, Bond.STRANGER, trust, Onlookers.AMUSED, false, Film.SELL_OK));
			assertEquals(Film.Answer.NO_STRANGER, ask(false, Bond.ACQUAINTANCE, trust, Onlookers.AMUSED, false, Film.SELL_OK));
		}
	}

	@Test
	void theTrustNeededDependsOnTheTemperament() {
		assertEquals(Film.Answer.NO, ask(false, Bond.LOVER, 54, Onlookers.AMUSED, false, Film.JUST_US));
		assertEquals(Film.Answer.YES_JUST_US, ask(false, Bond.LOVER, 55, Onlookers.AMUSED, false, Film.JUST_US));
		assertEquals(Film.Answer.NO, ask(false, Bond.LOVER, 64, Onlookers.INDIFFERENT, false, Film.JUST_US));
		assertEquals(Film.Answer.YES_JUST_US, ask(false, Bond.LOVER, 65, Onlookers.INDIFFERENT, false, Film.JUST_US));
		assertEquals(Film.Answer.NO, ask(false, Bond.PARTNER, 79, Onlookers.SHOCKED, false, Film.JUST_US));
		assertEquals(Film.Answer.YES_JUST_US, ask(false, Bond.PARTNER, 80, Onlookers.SHOCKED, false, Film.JUST_US));
	}

	@Test
	void theYesCarriesWhatMayBeDoneWithTheTape() {
		assertEquals(Film.Answer.YES_SELL, ask(false, Bond.LOVER, 100, Onlookers.AMUSED, false, Film.SELL_OK));
		assertEquals(Film.Answer.YES_JUST_US, ask(false, Bond.LOVER, 100, Onlookers.AMUSED, false, Film.JUST_US));
	}

	@Test
	void aNoIsNotArguedWith() {
		assertEquals(Film.Answer.TOO_SOON, ask(false, Bond.PARTNER, 100, Onlookers.AMUSED, true, Film.SELL_OK));
		assertTrue(Film.PESTERED < 0);
	}

	@Test
	void stancesAreStableAndTheShockedNeverSell() {
		int sells = 0;
		for (int bits = 0; bits < 1 << 12; bits++) {
			assertEquals(Film.stance(bits, Onlookers.AMUSED), Film.stance(bits, Onlookers.AMUSED));
			assertEquals(Film.JUST_US, Film.stance(bits, Onlookers.SHOCKED));
			sells += Film.stance(bits, Onlookers.AMUSED) == Film.SELL_OK ? 1 : 0;
		}
		assertTrue(sells > 0 && sells < 1 << 12);
	}

	@Test
	void nothingIsRecordedWithoutAYesOrAfterAStopOrTheWord() {
		assertTrue(Film.recordable(true, Film.MIN_SCENE, true, true, false));
		assertFalse(Film.recordable(false, 5000, true, true, false));
		assertFalse(Film.recordable(true, Film.MIN_SCENE - 1, true, true, false));
		assertFalse(Film.recordable(true, 5000, false, true, false));
		assertFalse(Film.recordable(true, 5000, true, false, false));
		assertFalse(Film.recordable(true, 5000, true, true, true));
	}

	@Test
	void aTapeIsWorthMoreTheLongerItIsAndWithinBounds() {
		assertEquals(10, Film.price(0));
		assertTrue(Film.price(120) > Film.price(30));
		assertEquals(40, Film.price(100000));
	}

	@Test
	void onlyASaleAgainstTheWordIsABreach() {
		assertTrue(Film.breach(Film.JUST_US));
		assertFalse(Film.breach(Film.SELL_OK));
	}

	@Test
	void aPartnerFindsOutForCertainTheNextDayAndOthersMaybe() {
		for (int roll = 0; roll < 200; roll++) {
			assertEquals(1, Film.foundAfter(true, roll));
			int days = Film.foundAfter(false, roll);
			assertTrue(days == -1 || days >= 1 && days <= Film.MAX_DAYS, "days " + days);
		}
		int never = 0, found = 0;
		for (int roll = 0; roll < 100; roll++) {
			if (Film.foundAfter(false, roll) < 0) {
				never++;
			} else {
				found++;
			}
		}
		assertEquals(100 * Film.FOUND_TENTHS / 10, found);
		assertTrue(never > 0);
		assertTrue(Film.due(3, 3));
		assertTrue(Film.due(3, 9));
		assertFalse(Film.due(3, 2));
		assertFalse(Film.due(-1, 100));
	}

	@Test
	void findingOutCostsDearlyAndAPartnerWithLittleTrustLeft() {
		Film.Breach stranger = Film.breachCost(Bond.LOVER, 60, 70);
		assertTrue(stranger.trust() <= -40 && stranger.liking() <= -30 && stranger.hurt() > 0);
		assertFalse(stranger.leaves());
		Film.Breach partner = Film.breachCost(Bond.PARTNER, 60, 70);
		assertTrue(partner.trust() < stranger.trust() && partner.liking() < stranger.liking());
		assertTrue(partner.leaves());
		assertFalse(Film.breachCost(Bond.PARTNER, 100, 100).leaves());
	}
}
