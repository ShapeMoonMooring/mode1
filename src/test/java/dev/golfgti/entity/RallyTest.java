package dev.golfgti.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RallyTest {
	@Test
	void notesAreCalledEarlierTheFasterTheCarGoes() {
		assertEquals(28.0, Rally.callDistance(0), 1e-9);
		assertEquals(28.0, Rally.callDistance(8), 1e-9, "never later than 28 blocks before");
		assertEquals(78.0, Rally.callDistance(30), 1e-9, "about two and a half seconds ahead");
		assertEquals(Rally.callDistance(20), Rally.callDistance(-20), 1e-9);
	}

	@Test
	void aJumpStartCostsTenSecondsAndTheCountdownIsThreeSecondsAndASettle() {
		assertEquals(200, Rally.JUMP_START);
		assertTrue(Rally.COUNTDOWN > 60);
	}
}
