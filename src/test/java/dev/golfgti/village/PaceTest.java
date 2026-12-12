package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaceTest {
	private static final int RISE = Pace.RISE;

	@Test
	void theRhythmQuickensThroughTheRiseAndSlowsThroughTheClimax() {
		float last = 0f;
		for (int tau = 1; tau < RISE; tau++) {
			float gain = Pace.extra(tau + 1, RISE) - Pace.extra(tau, RISE);
			assertTrue(gain >= -1e-4f && gain >= last - 1e-3f, "the clock runs ever faster at " + tau);
			last = gain;
		}
		float topSpeed = Pace.extra(RISE, RISE) - Pace.extra(RISE - 1, RISE);
		assertEquals(1.2f, topSpeed, 0.05f, "a little over twice as fast as at the start, which is one");
		float slowed = Pace.extra(RISE + 20, RISE) - Pace.extra(RISE + 19, RISE);
		assertEquals(-0.75f, slowed, 0.001f, "through the climax the clock crawls");
		assertEquals(0f, Pace.extra(0, RISE), 0f);
		assertEquals(0f, Pace.extra(-5, RISE), 0f);
	}

	@Test
	void theClockNeverJumps() {
		for (float tau = -5; tau < RISE + Pace.EXTRA + 30; tau += 0.5f) {
			assertEquals(Pace.extra(tau, RISE), Pace.extra(tau + 0.5f, RISE), 0.8f, "at " + tau);
		}
	}

	@Test
	void theStrokeDeepensButStaysWithinAQuarterMore() {
		for (float tau = 0; tau < RISE + Pace.EXTRA; tau += 1f) {
			for (float time = 0; time < 400; time += 7.3f) {
				assertTrue(Math.abs(Pace.stroke(time, tau, RISE)) <= 1.25f + 1e-4f, "stroke at " + time + " and " + tau);
			}
		}
		float deepest = 0f;
		for (float time = 0; time < 2000; time += 0.5f) {
			deepest = Math.max(deepest, Math.abs(Pace.stroke(time, RISE + 10, RISE)));
		}
		assertTrue(deepest > 1.1f, "at the top of the rise the stroke is deeper than any before: " + deepest);
	}

	@Test
	void theClimaxIsTensedThroughoutAndLetGo() {
		assertEquals(0f, Pace.tension(RISE - 1, RISE), 0f);
		assertEquals(1f, Pace.tension(RISE + 20, RISE), 0.001f);
		assertEquals(0f, Pace.tension(RISE + Pace.EXTRA, RISE), 0.001f);
		assertEquals(0f, Pace.arousal(RISE + Pace.EXTRA + 5, RISE), 0f);
		assertTrue(Pace.climbing(RISE + 1, RISE) && !Pace.climbing(RISE - 1, RISE) && !Pace.climbing(RISE + Pace.CLIMAX, RISE));
		// A climax lasts two or three seconds
		assertTrue(Pace.CLIMAX >= 40 && Pace.CLIMAX <= 60);
	}

	@Test
	void whatIsToldTheTwoIsReadBackWhateverTheClocksAreAt() {
		for (long start : new long[] {0L, 7L, 24000L, 1_000_000L, 123_456_789_012L}) {
			for (int rise : new int[] {20, 90, 160}) {
				int code = Pace.code(start, rise, true, false);
				assertTrue(code >= 0, "no sign bit");
				assertEquals(rise, Pace.rise(code));
				assertTrue(Pace.self(code) && !Pace.other(code));
				assertTrue(!Pace.self(Pace.code(start, rise, false, true)) && Pace.other(Pace.code(start, rise, false, true)));
				// A client a few ticks behind the server, and one well on in the scene
				for (long now : new long[] {start - 3, start, start + 1, start + 400}) {
					assertEquals(start, Pace.start(code, now), "start read at " + now);
				}
			}
		}
	}

	@Test
	void theRiseOfAShortActIsAShareOfIt() {
		assertEquals(Pace.RISE, Pace.riseFor(400));
		assertEquals(112, Pace.riseFor(150));
		assertEquals(20, Pace.riseFor(10));
	}
}
