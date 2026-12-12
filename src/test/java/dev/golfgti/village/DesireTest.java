package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DesireTest {
	@Test
	void arousalShortensAndLengthensTheBuild() {
		assertEquals(200, Desire.scaled(200, 50));
		assertTrue(Desire.scaled(200, 100) < 200);
		assertTrue(Desire.scaled(200, 0) > 200);
		assertEquals(40, Desire.scaled(10, 100));
	}

	@Test
	void aClimaxSpendsStaminaUntilNoNewSceneStarts() {
		int stamina = Desire.MAX;
		int rounds = 0;
		while (Desire.canStart(stamina)) {
			stamina = Desire.afterClimax(stamina);
			rounds++;
		}
		assertEquals(2, rounds);
		assertFalse(Desire.canStart(stamina));
	}

	@Test
	void restRecoversFasterAsleepAndFed() {
		assertTrue(Desire.recovered(10, true, false) > Desire.recovered(10, false, true));
		assertTrue(Desire.recovered(10, false, true) > Desire.recovered(10, false, false));
		assertEquals(Desire.MAX, Desire.recovered(Desire.MAX, true, true));
		assertEquals(0, Desire.faded(0, false, 0));
	}
}
