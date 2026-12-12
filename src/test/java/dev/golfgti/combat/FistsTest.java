package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.combat.Melee.Zone;
import dev.golfgti.combat.WeaponItem.Kind;
import org.junit.jupiter.api.Test;

/** The bare hand strikes as the brass knuckles do, at three fifths of their harm, and breaks and cuts less. */
class FistsTest {
	@Test
	void aFistIsBluntAndShorterAndLighterThanTheKnuckles() {
		assertTrue(Kind.FISTS.blunt);
		assertEquals(0.6f * Kind.BRASS_KNUCKLES.cut, Kind.FISTS.cut, 1.0e-6f);
		assertEquals(0.6f * Kind.BRASS_KNUCKLES.thrust, Kind.FISTS.thrust, 1.0e-6f);
		assertTrue(Kind.FISTS.reach < Kind.BRASS_KNUCKLES.reach);
	}

	@Test
	void everyBlowOfAFistIsWeakerThanTheSameBlowOfTheKnuckles() {
		for (Zone zone : Zone.values()) {
			for (float speed : new float[] {6f, 15f, 30f}) {
				for (boolean thrust : new boolean[] {false, true}) {
					float fist = Melee.harm(Kind.FISTS, thrust, false, speed, false, false, zone, 4f);
					float brass = Melee.harm(Kind.BRASS_KNUCKLES, thrust, false, speed, false, false, zone, 4f);
					assertTrue(fist < brass, zone + " " + speed + " " + thrust + ": " + fist + " " + brass);
				}
			}
		}
	}

	@Test
	void aFistBreaksNothingThatTheKnucklesDoNotAndLessOften() {
		assertTrue(Melee.breaks(Kind.BRASS_KNUCKLES, Zone.ARM, 5.5f));
		assertFalse(Melee.breaks(Kind.FISTS, Zone.ARM, 5.5f));
		assertTrue(Melee.breaks(Kind.FISTS, Zone.LEG, 8f));
		assertFalse(Melee.breaks(Kind.FISTS, Zone.TORSO, 20f));
	}

	@Test
	void aFistIsReadyAgainAboutAsSoonAsTheKnucklesAre() {
		assertTrue(Melee.cooldown(Kind.FISTS) <= Melee.cooldown(Kind.BRASS_KNUCKLES));
		assertTrue(Melee.cooldown(Kind.FISTS) > 6f);
	}

	@Test
	void anArmourHelpsAsMuchAgainstAFistAsAgainstTheKnuckles() {
		assertEquals(1f, Melee.pierce(Kind.FISTS, false, false, 20f));
		assertEquals(1f, Melee.pierce(Kind.BRASS_KNUCKLES, false, false, 20f));
	}
}
