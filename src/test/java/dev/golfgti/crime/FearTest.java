package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FearTest {
	@Test
	void levelsRiseWithTheScore() {
		assertEquals(0, Fear.level(0));
		assertEquals(1, Fear.level(12));
		assertEquals(2, Fear.level(32));
		assertEquals(3, Fear.level(58));
		assertEquals(4, Fear.level(100));
	}

	@Test
	void nothingUnseenCountsAndMoreEyesCountMore() {
		assertEquals(0, Fear.gain(Fear.Act.KILLING, 0));
		assertTrue(Fear.gain(Fear.Act.KILLING, 6) > Fear.gain(Fear.Act.KILLING, 1));
		assertTrue(Fear.gain(Fear.Act.KILLING, 50) <= Fear.Act.KILLING.weight * 2);
		assertTrue(Fear.gain(Fear.Act.KILLING, 1) > Fear.gain(Fear.Act.BEATING, 1));
	}

	@Test
	void itFadesSlowlyAndNeverBelowNothing() {
		assertEquals(50, Fear.decayed(50, Fear.DAY - 1));
		assertEquals(47, Fear.decayed(50, Fear.DAY));
		assertEquals(0, Fear.decayed(5, Fear.DAY * 40));
		assertEquals(41, new Fear.Standing(50, 1000, 0).now(1000 + Fear.DAY * 3 + 5));
	}

	@Test
	void theTimidAvoidAndTheBraveStayAtFirst() {
		assertFalse(Fear.avoids(10, 0));
		assertTrue(Fear.avoids(40, 20));
		assertFalse(Fear.avoids(40, 80));
		assertTrue(Fear.avoids(100, 90));
	}

	@Test
	void theTerrifiedStopTalkingAndTradersGiveWay() {
		assertFalse(Fear.silent(40, 0));
		assertTrue(Fear.silent(60, 10));
		assertEquals(0, Fear.discount(30));
		assertTrue(Fear.discount(90) > Fear.discount(60));
		assertTrue(Fear.obedient(60));
		assertFalse(Fear.obedient(20));
	}

	@Test
	void aVillageTurnsOnlyWhenTerrifiedAndNotTwiceInADay() {
		assertFalse(Fear.mobs(50, 0, Fear.DAY * 5, 0));
		assertTrue(Fear.mobs(100, 0, Fear.DAY * 5, 0));
		assertFalse(Fear.mobs(100, 0, Fear.DAY / 2, 0));
		assertFalse(Fear.mobs(75, 99, Fear.DAY * 5, 0));
		assertTrue(Fear.mobs(75, 99, Fear.DAY * 5, 100), "a message on show tips it");
		assertTrue(Fear.mobSize(100) > Fear.mobSize(70));
	}

	@Test
	void guardsAreCalledLessWhereAMessageStands() {
		assertTrue(Fear.guardChance(40, 0) > Fear.guardChance(40, 3));
		assertTrue(Fear.guardChance(0, 4) >= 5);
		assertTrue(Fear.flees(95, 10));
		assertFalse(Fear.flees(95, 80));
	}

	@Test
	void standingKeepsItsClockAndClampsTheScore() {
		Fear.Standing s = Fear.Standing.NONE.with(150, 10);
		assertEquals(100, s.score());
		assertEquals(10, s.at());
		assertEquals(500, s.mobbed(500).mobbedAt());
	}
}
