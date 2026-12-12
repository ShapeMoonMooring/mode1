package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BladderTest {
	@Test
	void itFillsSlowlyByItselfAndNeverPastFull() {
		assertEquals(61, Bladder.filled(1, 60));
		assertEquals(Bladder.MAX, Bladder.filled(Bladder.MAX - 3, 60));
		// From empty it takes a quarter of an hour to be full
		assertEquals(Bladder.MAX, Bladder.filled(0, 1000));
		assertTrue(Bladder.filled(0, 900) < Bladder.MAX);
	}

	@Test
	void aDrinkAddsATenthAndTheCapHolds() {
		assertEquals(250, Bladder.drunk(150));
		assertEquals(Bladder.MAX, Bladder.drunk(Bladder.MAX - 10));
	}

	@Test
	void aFullOneTakesTenSecondsToEmptyAndThenThereIsNothing() {
		int level = Bladder.MAX;
		int ticks = 0;
		while (Bladder.has(level)) {
			level = Bladder.emptied(level);
			ticks++;
		}
		assertEquals(10 * 20, ticks);
		assertEquals(0, Bladder.emptied(0));
	}

	@Test
	void itIsNoticedAndPressingOnlyFromFairlyFull() {
		assertFalse(Bladder.noticed(Bladder.NOTICED - 1));
		assertTrue(Bladder.noticed(Bladder.NOTICED));
		assertFalse(Bladder.urgent(Bladder.URGENT - 1));
		assertTrue(Bladder.urgent(Bladder.MAX));
	}

	@Test
	void theStreamThinsAtTheEnd() {
		assertEquals(1f, Bladder.strength(500));
		assertTrue(Bladder.strength(30) < 1f);
		assertEquals(0f, Bladder.strength(0));
	}
}
