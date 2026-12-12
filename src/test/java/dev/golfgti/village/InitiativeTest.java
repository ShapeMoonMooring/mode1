package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InitiativeTest {
	private static Initiative.Gate gate(boolean adult, boolean baby, boolean afraid, boolean busy, boolean playerBusy, boolean riding, boolean pending) {
		return new Initiative.Gate(adult, baby, true, afraid, busy, false, false, false, playerBusy, riding, false, pending);
	}

	@Test
	void speaksOnlyWhenFree() {
		assertTrue(Initiative.free(gate(true, false, false, false, false, false, false)));
		assertFalse(Initiative.free(gate(false, false, false, false, false, false, false)));
		assertFalse(Initiative.free(gate(true, true, false, false, false, false, false)));
		assertFalse(Initiative.free(gate(true, false, true, false, false, false, false)));
		assertFalse(Initiative.free(gate(true, false, false, true, false, false, false)));
		assertFalse(Initiative.free(gate(true, false, false, false, true, false, false)));
		assertFalse(Initiative.free(gate(true, false, false, false, false, true, false)));
		assertFalse(Initiative.free(gate(true, false, false, false, false, false, true)));
	}

	@Test
	void fightingArmedOrTradingStopsIt() {
		assertFalse(Initiative.free(new Initiative.Gate(true, false, true, false, false, false, false, true, false, false, false, false)));
		assertFalse(Initiative.free(new Initiative.Gate(true, false, true, false, false, false, false, false, false, false, true, false)));
		assertFalse(Initiative.free(new Initiative.Gate(true, false, true, false, false, false, true, false, false, false, false, false)));
		assertFalse(Initiative.free(new Initiative.Gate(true, false, true, false, false, true, false, false, false, false, false, false)));
	}

	@Test
	void keennessGrowsWithLikingTrustAndTheBond() {
		int base = Initiative.score(50, 20, 0, Bond.STRANGER, 0, 0);
		assertTrue(Initiative.score(80, 20, 0, Bond.STRANGER, 0, 0) > base);
		assertTrue(Initiative.score(50, 60, 0, Bond.STRANGER, 0, 0) > base);
		assertTrue(Initiative.score(50, 20, 0, Bond.PARTNER, 0, 0) > base);
		assertTrue(Initiative.score(50, 20, 0, Bond.STRANGER, 0, 40) < base);
	}

	@Test
	void nothingUnderTheThresholdAndNeverMoreThanTheCap() {
		assertEquals(0, Initiative.chance(Initiative.THRESHOLD - 1, Bond.PARTNER));
		assertTrue(Initiative.chance(Initiative.THRESHOLD, Bond.STRANGER) > 0);
		assertEquals(Initiative.MAX_CHANCE, Initiative.chance(1000, Bond.PARTNER));
		assertTrue(Initiative.chance(70, Bond.PARTNER) > Initiative.chance(70, Bond.STRANGER));
	}

	@Test
	void theRollDecides() {
		assertTrue(Initiative.speaks(10, 9));
		assertFalse(Initiative.speaks(10, 10));
		assertFalse(Initiative.speaks(0, 0));
	}

	@Test
	void theWaitsHoldForPlayerAndVillager() {
		assertFalse(Initiative.ready(100, 200, 0));
		assertFalse(Initiative.ready(100, 0, 200));
		assertTrue(Initiative.ready(200, 200, 100));
		assertTrue(Initiative.DECLINED_WAIT > Initiative.VILLAGER_WAIT && Initiative.VILLAGER_WAIT > Initiative.PLAYER_WAIT);
	}

	@Test
	void temperamentAndPrivacy() {
		assertTrue(Initiative.temperament(Onlookers.SHOCKED) < 0);
		assertTrue(Initiative.temperament(Onlookers.AMUSED) > 0);
		assertEquals(0, Initiative.temperament(Onlookers.INDIFFERENT));
		assertTrue(Initiative.needsPrivacy(false));
		assertFalse(Initiative.needsPrivacy(true));
		assertTrue(Initiative.offersLead(true, 0));
		assertFalse(Initiative.offersLead(false, 0));
	}
}
