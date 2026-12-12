package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WearTest {
	@Test
	void padsLoseALittleAsTheyWearAndMostOnceGone() {
		assertEquals(1.0, Wear.padBite(0f), 1e-9);
		assertTrue(Wear.padBite(Wear.PADS_GONE) > 0.7);
		assertEquals(0.3, Wear.padBite(1f), 1e-6);
		for (float w = 0f; w < 0.95f; w += 0.05f) {
			assertTrue(Wear.padBite(w + 0.05f) < Wear.padBite(w));
		}
	}

	@Test
	void aSetOfPadsLastsAboutAQuarterOfAnHourOfHardBraking() {
		// Braking for a fifth of the time from 25 blocks a second
		double minutes = 1.0 / (Wear.PAD_RATE * 25 * 0.2) / 20 / 60;
		assertTrue(minutes > 8 && minutes < 30, "minutes " + minutes);
	}

	@Test
	void theEngineRunsHotOnlyOnceCoolantIsShort() {
		assertEquals(0f, Wear.shortageHeat(1f));
		assertEquals(0f, Wear.shortageHeat(Wear.COOLANT_ENOUGH));
		// Dry, it boils even at an idle: 0.5 is where the thermostat holds it, 0.92 where the engine suffers
		assertTrue(0.5f + Wear.shortageHeat(0f) > 0.92f);
		// Half short, the needle is up but nothing is harmed yet
		assertTrue(0.5f + 0.14f + Wear.shortageHeat(0.3f) < 0.92f);
	}

	@Test
	void coolantLastsAnHourFlatOutAndFarLongerAtAnIdle() {
		double flatOut = 1.0 / Wear.boilOff(1f, 0.64f) / 20 / 60;
		double idle = 1.0 / Wear.boilOff(0f, 0.5f) / 20 / 60;
		assertTrue(flatOut > 40 && flatOut < 70, "minutes " + flatOut);
		assertTrue(idle > 3 * flatOut);
	}
}
