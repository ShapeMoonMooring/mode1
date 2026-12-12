package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class InjuriesTest {
	@Test
	void aLightBlowLeavesNothing() {
		assertEquals(0, Injuries.scars(2, 0.1f, 5, 0));
	}

	@Test
	void aSeriousBlowScarsWhereItLanded() {
		assertEquals(2 | 8, Injuries.scars(2 | 8, 0.6f, 5, 0));
		assertEquals(0, Injuries.scars(2, 0.3f, 5, 99), "the roll can go the other way");
	}

	@Test
	void whereTheBlowWentIsUnknownAPartIsPicked() {
		int s = Injuries.scars(0, 0.6f, 5, 0);
		assertTrue(s != 0 && (s & (s - 1)) == 0 && s <= Injuries.PARTS);
	}

	@Test
	void aBrokenLegMayLeaveALimpAndALostOneAlways() {
		assertTrue(Injuries.limps(true, false, 10));
		assertFalse(Injuries.limps(true, false, 90));
		assertTrue(Injuries.limps(false, true, 99));
		assertFalse(Injuries.limps(false, false, 0));
	}

	@Test
	void fingersAreCountedAndLimited() {
		assertEquals(3, Injuries.fingers(2, 1));
		assertEquals(Injuries.MOST_FINGERS, Injuries.fingers(9, 5));
		assertFalse(Injuries.mayLoseFinger(true, true, 0), "never a child");
		assertFalse(Injuries.mayLoseFinger(false, true, Injuries.MOST_FINGERS));
		assertTrue(Injuries.mayLoseFinger(false, true, 0));
	}

	@Test
	void survivorsHoldAGrudgeEachInItsWay() {
		assertEquals(Injuries.Grudge.NONE, Injuries.grudge(10, false));
		assertEquals(Injuries.Grudge.FLEES, Injuries.grudge(20, true));
		assertEquals(Injuries.Grudge.HATES, Injuries.grudge(80, true));
		assertTrue(Injuries.joinsMob(Injuries.Grudge.HATES, 10));
		assertFalse(Injuries.joinsMob(Injuries.Grudge.NONE, 99));
		assertFalse(Injuries.joinsMob(Injuries.Grudge.FLEES, 10));
		assertTrue(Injuries.marked(0, true, 0));
		assertFalse(Injuries.marked(0, false, 0));
	}
}
