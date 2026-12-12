package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DisplayTest {
	@Test
	void aBodyOnShowIsStrongAndItsEffectLingersThenEnds() {
		assertEquals(3, Display.strength(1, 0));
		assertEquals(4, Display.strength(3, 0));
		assertEquals(3, Display.strength(0, 0));
		assertEquals(2, Display.strength(0, Fear.DAY));
		assertEquals(0, Display.strength(0, Fear.DAY * Display.LINGER_DAYS));
		assertEquals(0, Display.strength(0, Fear.DAY * 30));
	}

	@Test
	void theMessageAddsToFearButNotPastTheTop() {
		assertEquals(30, Display.effective(0, 3));
		assertEquals(100, Display.effective(95, 4));
		assertEquals(0, Display.effective(0, 0));
	}

	@Test
	void itTipsAVillageThatIsAlreadyAfraidIntoTurning() {
		assertEquals(0, Display.mobBonus(10, 4));
		assertTrue(Display.mobBonus(80, 4) > 0);
	}

	@Test
	void relativesReactEachInTheirWay() {
		assertEquals(Display.Kin.NONE, Display.react(false, 99));
		assertEquals(Display.Kin.VENGEANCE, Display.react(true, 80));
		assertEquals(Display.Kin.GRIEF, Display.react(true, 10));
		assertTrue(Display.kin(77, 77));
	}

	@Test
	void onlyAGrownPersonsWholeBodyIsAMessage() {
		assertTrue(Display.mayDisplay(true, false, true));
		assertFalse(Display.mayDisplay(true, true, true), "never a child");
		assertFalse(Display.mayDisplay(false, false, true));
		assertFalse(Display.mayDisplay(true, false, false));
	}
}
