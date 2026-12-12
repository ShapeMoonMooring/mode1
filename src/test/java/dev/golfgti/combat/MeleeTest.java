package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.combat.Melee.Zone;
import dev.golfgti.combat.WeaponItem.Kind;
import net.minecraft.world.Difficulty;
import org.junit.jupiter.api.Test;

class MeleeTest {
	@Test
	void theFasterTheViewTurnsTheHarderTheCut() {
		assertEquals(0.35f, Melee.swing(3.3, 2f), 1.0e-6f);
		assertTrue(Melee.swing(3.3, 10f) < Melee.swing(3.3, 15f));
		assertEquals(1.5f, Melee.swing(3.3, 40f), 1.0e-6f);
		// The same turn of the wrist moves the end of a longer weapon faster
		assertTrue(Melee.swing(3.3, 10f) > Melee.swing(2.8, 10f));
	}

	@Test
	void aBlowLandsOnThePartItMeets() {
		assertEquals(Zone.HEAD, Melee.zone(0.9f, 0f, true));
		assertEquals(Zone.TORSO, Melee.zone(0.6f, 0.2f, true));
		assertEquals(Zone.ARM, Melee.zone(0.6f, -0.8f, true));
		assertEquals(Zone.LEG, Melee.zone(0.2f, 0.9f, true));
		// A cow has no head on top of it
		assertEquals(Zone.TORSO, Melee.zone(0.9f, 0f, false));
		assertEquals(Zone.LEG, Melee.zone(0.2f, 0f, false));
	}

	@Test
	void theHeadTakesMostAndALimbLeast() {
		float head = Melee.harm(Kind.MACHETE, false, false, 15f, false, false, Zone.HEAD, 0f);
		float torso = Melee.harm(Kind.MACHETE, false, false, 15f, false, false, Zone.TORSO, 0f);
		float arm = Melee.harm(Kind.MACHETE, false, false, 15f, false, false, Zone.ARM, 0f);
		assertTrue(head > torso && torso > arm);
		assertEquals(Kind.MACHETE.cut * Melee.swing(Kind.MACHETE.reach, 15f), torso, 1.0e-5f);
	}

	@Test
	void armourIsLittleHelpAgainstASledgehammerOrAPointFromTheGuard() {
		float bare = Melee.harm(Kind.SLEDGEHAMMER, false, false, 15f, false, false, Zone.TORSO, 0f);
		float plate = Melee.harm(Kind.SLEDGEHAMMER, false, false, 15f, false, false, Zone.TORSO, 20f);
		assertEquals(bare * 1.8f, plate, 1.0e-4f);
		assertEquals(1f, Melee.pierce(Kind.MACHETE, false, false, 20f));
		assertEquals(1f, Melee.pierce(Kind.MACHETE, true, false, 20f));
		assertEquals(1.6f, Melee.pierce(Kind.MACHETE, true, true, 20f), 1.0e-6f);
		assertTrue(Melee.harm(Kind.MACHETE, true, true, 0f, false, false, Zone.TORSO, 0f) > Melee.harm(Kind.MACHETE, true, false, 0f, false, false, Zone.TORSO, 0f));
		// Only the machete has a point worth stabbing with
		assertEquals(Kind.FIRE_AXE.thrust, Melee.harm(Kind.FIRE_AXE, true, true, 0f, false, false, Zone.TORSO, 0f));
	}

	@Test
	void onlyAHardCutWithAnEdgeTakesAnythingOff() {
		assertTrue(Melee.severs(Kind.FIRE_AXE, false, 12f));
		assertFalse(Melee.severs(Kind.MACHETE, false, 10f));
		assertTrue(Melee.severs(Kind.MACHETE, false, 14f));
		assertFalse(Melee.severs(Kind.MACHETE, true, 30f));
		assertFalse(Melee.severs(Kind.SLEDGEHAMMER, false, 40f));
	}

	@Test
	void brassKnucklesAreAFistWithMetalOnIt() {
		// A straight punch is the thrust; a hook thrown with the body is harder, but the arm is short
		assertEquals(5f, Melee.harm(Kind.BRASS_KNUCKLES, true, false, 0f, false, false, Zone.TORSO, 0f), 1.0e-6f);
		assertTrue(Melee.swing(Kind.BRASS_KNUCKLES.reach, 15f) < Melee.swing(Kind.SLEDGEHAMMER.reach, 15f));
		assertTrue(Melee.harm(Kind.BRASS_KNUCKLES, false, false, 40f, false, false, Zone.HEAD, 0f) > 12f);
		// Blunt: it severs nothing and a hard hook breaks an arm, but plate is not crushed by it as by the hammer
		assertFalse(Melee.severs(Kind.BRASS_KNUCKLES, false, 40f));
		assertTrue(Melee.breaks(Kind.BRASS_KNUCKLES, Zone.ARM, Melee.harm(Kind.BRASS_KNUCKLES, false, false, 40f, false, false, Zone.ARM, 0f)));
		assertEquals(1f, Melee.pierce(Kind.BRASS_KNUCKLES, false, false, 20f), 1.0e-6f);
	}

	@Test
	void aGuardedBlowIsReckonedFromWhatItWasBeforeTheDifficulty() {
		assertEquals(6f, Melee.unscaled(6f, Difficulty.NORMAL));
		assertEquals(6f, Melee.unscaled(9f, Difficulty.HARD));
		assertEquals(6f, Melee.unscaled(4f, Difficulty.EASY));
		assertEquals(1.5f, Melee.unscaled(1.5f, Difficulty.EASY));
	}
}
