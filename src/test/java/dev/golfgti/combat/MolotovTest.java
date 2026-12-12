package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class MolotovTest {
	@Test
	void theArmDrawnBackThrowsFurther() {
		assertTrue(Molotov.throwSpeed(0) < Molotov.throwSpeed(6));
		assertEquals(Molotov.throwSpeed(Molotov.CHARGE_TICKS), Molotov.throwSpeed(100));
	}

	@Test
	void thePoolIsARoundPatchStartingAtTheCentre() {
		List<int[]> pool = Molotov.pool();
		assertArrayEquals(new int[] {0, 0}, pool.get(0));
		assertEquals(21, pool.size());
		for (int[] c : pool) {
			assertTrue(c[0] * c[0] + c[1] * c[1] <= Molotov.RADIUS * Molotov.RADIUS);
		}
	}

	@Test
	void aLighterAnywhereOnTheThrowerLightsIt() {
		assertTrue(Molotov.lights(true, false, false));
	}

	@Test
	void theOtherWaysOfLightingItStillWork() {
		assertTrue(Molotov.lights(false, true, false));
		assertTrue(Molotov.lights(false, false, true));
	}

	@Test
	void withNothingToLightItTheBottleFliesUnlit() {
		assertFalse(Molotov.lights(false, false, false));
	}

	@Test
	void aLighterOrAFireNearSavesTheToolInTheOtherHand() {
		assertTrue(Molotov.spendsTool(false, false, true));
		assertFalse(Molotov.spendsTool(true, false, true));
		assertFalse(Molotov.spendsTool(false, true, true));
		assertFalse(Molotov.spendsTool(false, false, false));
	}
}
