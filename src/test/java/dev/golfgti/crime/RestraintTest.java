package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RestraintTest {
	@Test
	void aTiedVillagerIsNeverAPartner() {
		assertFalse(Restraint.mayBePartner(Restraint.BOUND));
		assertFalse(Restraint.mayBePartner(Restraint.CHAIR));
		assertTrue(Restraint.mayBePartner(Restraint.FREE));
		assertTrue(Restraint.held(Restraint.CHAIR));
		assertFalse(Restraint.held(Restraint.FREE));
	}

	@Test
	void onlyAGrownSubduedVillagerCanBeTied() {
		assertTrue(Restraint.mayTie(false, true, Restraint.FREE, true));
		assertFalse(Restraint.mayTie(true, true, Restraint.FREE, true), "never a child");
		assertFalse(Restraint.mayTie(false, false, Restraint.FREE, true));
		assertFalse(Restraint.mayTie(false, true, Restraint.BOUND, true), "not twice");
		assertFalse(Restraint.mayTie(false, true, Restraint.FREE, false), "one that can still get away");
	}

	@Test
	void subduedIsHeldUpAsleepOrBeaten() {
		assertTrue(Restraint.subdued(true, 1f, false));
		assertTrue(Restraint.subdued(false, 1f, true));
		assertTrue(Restraint.subdued(false, 0.5f, false));
		assertFalse(Restraint.subdued(false, 0.9f, false));
	}

	@Test
	void anAbandonedCaptiveGetsFreeUnlessARansomIsOpen() {
		assertTrue(Restraint.abandoned(Restraint.ABANDONED, false, false));
		assertFalse(Restraint.abandoned(Restraint.ABANDONED, true, false));
		assertFalse(Restraint.abandoned(Restraint.ABANDONED, false, true));
		assertFalse(Restraint.abandoned(100, false, false));
	}

	@Test
	void aCaptiveFollowsOnlyWhenLeftBehindAndNotTooFar() {
		assertFalse(Restraint.follows(4));
		assertTrue(Restraint.follows(100));
		assertFalse(Restraint.follows(900));
	}
}
