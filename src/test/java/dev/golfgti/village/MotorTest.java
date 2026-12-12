package dev.golfgti.village;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MotorTest {
	@Test
	void cycleAndStoredValues() {
		Toybox.Mode mode = Toybox.Mode.STEADY;
		for (Toybox.Mode expected : Toybox.Mode.values()) {
			assertEquals(expected, mode);
			assertEquals(expected, Toybox.Mode.of(mode.ordinal()));
			mode = mode.next();
		}
		assertEquals(Toybox.Mode.STEADY, mode);
		assertEquals(mode, Toybox.Mode.of(-1));
		assertEquals(mode, Toybox.Mode.of(999));
	}

	@Test
	void motionRepeatsWithTheTwoSecondSound() {
		for (Toybox.Mode mode : Toybox.Mode.values()) {
			for (float t = 0; t < 40; t += 0.25f) {
				assertEquals(mode.level(t), mode.level(t + 40), 0.00001f);
				assertTrue(mode.level(t) >= 0 && mode.level(t) <= 1);
			}
		}
		assertTrue(Toybox.Mode.PULSE.level(5) > Toybox.Mode.PULSE.level(15));
		assertTrue(Toybox.Mode.WAVE.level(10) > Toybox.Mode.WAVE.level(30));
	}
}
