package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class JiggleTest {
	private static Jiggle spring() {
		return new Jiggle(0.3, 0.2, 1.5);
	}

	@Test
	void anIdleBodyStaysAtRestWithoutJitter() {
		Jiggle jiggle = spring();
		for (double t = 0; t < 200; t += 0.37) {
			jiggle.advance(t, 0, 0);
			assertEquals(0f, jiggle.up(), 0f);
			assertEquals(0f, jiggle.out(), 0f);
		}
		assertTrue(jiggle.resting());
	}

	@Test
	void aPushSwingsTheWeightTheOtherWayAndItSettles() {
		Jiggle jiggle = spring();
		jiggle.advance(0, 0, 0);
		jiggle.advance(1, 0.4, 0);
		assertTrue(jiggle.up() < 0, "a body pushed up leaves the weight behind");
		double peak = 0;
		for (double t = 2; t < 400; t += 1) {
			jiggle.advance(t, 0, 0);
			peak = Math.max(peak, Math.abs(jiggle.up()));
		}
		assertTrue(peak > 0.05);
		assertTrue(jiggle.resting() || Math.abs(jiggle.up()) < 0.01, "it comes back to rest: " + jiggle.up());
	}

	@Test
	void theAmplitudeIsBoundedWhateverTheDrive() {
		Jiggle jiggle = spring();
		jiggle.advance(0, 0, 0);
		for (int i = 1; i < 2000; i++) {
			double drive = (i % 2 == 0 ? 50 : -50) * (1 + i % 7);
			jiggle.advance(i * 0.5, drive, -drive);
			assertTrue(Math.abs(jiggle.up()) <= 1.5f && Math.abs(jiggle.out()) <= 1.5f);
		}
	}

	@Test
	void aLongFrameIsAsStableAsAShortOne() {
		Jiggle jiggle = new Jiggle(0.5, 0.1, 100);
		jiggle.advance(0, 0, 0);
		jiggle.advance(8, 0.2, 0.2);
		for (double t = 16; t < 2000; t += 8) {
			jiggle.advance(t, 0, 0);
			assertTrue(Math.abs(jiggle.up()) < 100 && !Float.isNaN(jiggle.up()));
		}
		assertTrue(Math.abs(jiggle.up()) < 0.5, "decays: " + jiggle.up());
	}

	@Test
	void frameRateBarelyChangesTheMotion() {
		Jiggle coarse = spring();
		Jiggle fine = spring();
		coarse.advance(0, 0, 0);
		fine.advance(0, 0, 0);
		// The same one tick of push, then free: drawn every tick or every tenth of one
		coarse.advance(1, 0.3, 0);
		for (int i = 1; i <= 10; i++) {
			fine.advance(i / 10.0, 0.3, 0);
		}
		coarse.advance(1, 0, 0);
		for (double t = 2; t <= 8; t += 1) {
			coarse.advance(t, 0, 0);
		}
		for (int i = 11; i <= 80; i++) {
			fine.advance(i / 10.0, 0, 0);
		}
		assertEquals(coarse.up(), fine.up(), 0.08f);
	}

	@Test
	void drawingTheSameMomentAgainChangesNothing() {
		Jiggle jiggle = spring();
		jiggle.advance(0, 0, 0);
		jiggle.advance(5, 0.3, 0.1);
		float up = jiggle.up();
		float out = jiggle.out();
		jiggle.advance(5, 9, 9);
		jiggle.advance(5, -9, 3);
		assertEquals(up, jiggle.up(), 0f);
		assertEquals(out, jiggle.out(), 0f);
	}

	@Test
	void aGapOrAJumpBackStartsFromRest() {
		Jiggle jiggle = spring();
		jiggle.advance(0, 0, 0);
		jiggle.advance(1, 0.5, 0);
		assertTrue(jiggle.up() != 0f);
		jiggle.advance(500, 0, 0);
		assertEquals(0f, jiggle.up(), 0f);
		jiggle.advance(501, 0.5, 0);
		jiggle.advance(3, 0, 0);
		assertEquals(0f, jiggle.up(), 0f);
	}
}
