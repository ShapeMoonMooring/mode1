package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DynamiteTest {
	@Test
	void theFuseBurnsDownInStages() {
		assertEquals(0, Dynamite.stage(Dynamite.burnt(0)));
		assertEquals(Dynamite.STAGES / 2, Dynamite.stage(Dynamite.burnt(Dynamite.FUSE_TICKS / 2)));
		assertEquals(Dynamite.STAGES - 1, Dynamite.stage(Dynamite.burnt(Dynamite.FUSE_TICKS)));
		// Nothing is left to burn after the end of it
		assertEquals(1f, Dynamite.burnt(Dynamite.FUSE_TICKS * 3));
	}

	@Test
	void theArmDrawnBackThrowsFurther() {
		assertTrue(Dynamite.throwSpeed(1) < Dynamite.throwSpeed(10));
		assertEquals(Dynamite.throwSpeed(15), Dynamite.throwSpeed(70));
	}

	@Test
	void whatIsLeftOfABodyGoesByHowNearItStood() {
		assertSame(Dynamite.Fate.IN_PIECES, Dynamite.fate(Dynamite.closeness(2.0, 1f)));
		assertSame(Dynamite.Fate.TORN, Dynamite.fate(Dynamite.closeness(4.0, 1f)));
		assertSame(Dynamite.Fate.MAIMED, Dynamite.fate(Dynamite.closeness(5.5, 1f)));
		assertSame(Dynamite.Fate.WHOLE, Dynamite.fate(Dynamite.closeness(6.5, 1f)));
		// A wall between takes it: the same two blocks, with a fifth of the blast getting round
		assertSame(Dynamite.Fate.WHOLE, Dynamite.fate(Dynamite.closeness(2.0, 0.2f)));
		assertEquals(0f, Dynamite.closeness(Dynamite.REACH + 1, 1f));
	}
}
