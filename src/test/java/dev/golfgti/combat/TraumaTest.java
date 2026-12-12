package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.combat.Melee.Zone;
import dev.golfgti.combat.WeaponItem.Kind;
import dev.golfgti.entity.Wounds;
import org.junit.jupiter.api.Test;

class TraumaTest {
	@Test
	void onlyABluntBlowToALimbBreaksABone() {
		assertTrue(Melee.breaks(Kind.SLEDGEHAMMER, Zone.LEG, 6f));
		assertTrue(Melee.breaks(Kind.SLEDGEHAMMER, Zone.ARM, 5f));
		assertFalse(Melee.breaks(Kind.SLEDGEHAMMER, Zone.LEG, 4.9f));
		assertFalse(Melee.breaks(Kind.SLEDGEHAMMER, Zone.HEAD, 12f));
		assertFalse(Melee.breaks(Kind.SLEDGEHAMMER, Zone.TORSO, 12f));
		assertFalse(Melee.breaks(Kind.FIRE_AXE, Zone.LEG, 12f));
		assertFalse(Melee.breaks(Kind.MACHETE, Zone.ARM, 12f));
	}

	@Test
	void aBrokenBoneLastsFarLongerThanACut() {
		// A cut to the leg lames for at most fifteen seconds
		assertTrue(Melee.boneTicks(5f) >= 600);
		assertEquals(1440, Melee.boneTicks(6f));
		assertEquals(Melee.BONE_TICKS, Melee.boneTicks(30f));
	}

	@Test
	void aHardBlowStaggersAndAHarderOneBringsToAKnee() {
		assertEquals(0, Melee.reaction(2f, 18f, 20f));
		assertEquals(1, Melee.reaction(3f, 17f, 20f));
		assertEquals(2, Melee.reaction(7f, 13f, 20f));
		// Whoever has little left goes down to less
		assertEquals(2, Melee.reaction(2f, 5f, 20f));
		assertEquals(0, Melee.reaction(1.5f, 5f, 20f));
		// The dead do not react, nor does harm that did not go in
		assertEquals(0, Melee.reaction(9f, 0f, 20f));
		assertEquals(0, Melee.reaction(0.5f, 20f, 20f));
	}

	@Test
	void aDeeperWoundDrainsFasterAndAStumpFastest() {
		int shallow = Wounds.drainInterval(4f, false, true);
		int deep = Wounds.drainInterval(Wounds.DEEP, false, true);
		int stump = Wounds.drainInterval(20f, true, true);
		assertTrue(shallow > deep && deep > stump);
		assertEquals(100, shallow);
		// A beast's blood runs out sooner than a player's
		assertTrue(Wounds.drainInterval(4f, false, false) < shallow);
		assertTrue(Wounds.drainInterval(20f, true, false) < stump);
	}

	@Test
	void beingDraggedSkinsOnlyAtSpeed() {
		assertEquals(0f, Wounds.abrasion(40, 0.1));
		assertEquals(0f, Wounds.abrasion(4.9, 0.6));
		assertEquals(1f, Wounds.abrasion(5, 0.6));
		assertEquals(3f, Wounds.abrasion(17, 1.2));
	}
}
