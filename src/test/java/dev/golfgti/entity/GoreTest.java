package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GoreTest {
	@Test
	void aPrintJoinsOnlyToWhereTheWheelJustWas() {
		assertTrue(BloodTracks.joins(1, 1.1, 0.0));
		assertTrue(BloodTracks.joins(2, 0.3, 0.5));
		// The car was lifted, carried or away for a while: no line is drawn across the gap
		assertFalse(BloodTracks.joins(3, 0.3, 0.0));
		assertFalse(BloodTracks.joins(1, 5.0, 0.0));
		assertFalse(BloodTracks.joins(1, 1.0, -1.0));
	}

	@Test
	void aPrintWashedByRainIsOlder() {
		BloodTracks.Segment print = new BloodTracks.Segment(0, 0, 1, 0, 64, 0, 1, 1000);
		assertEquals(1000 - BloodTracks.RAIN_AGEING, print.aged(BloodTracks.RAIN_AGEING).born());
		assertEquals(print.strength(), print.aged(5).strength());
	}

	@Test
	void woundsBleedLongerTheWorseTheyAre() {
		assertEquals(200, Wounds.duration(1.5f));
		assertEquals(520, Wounds.duration(10f));
		assertEquals(1200, Wounds.duration(60f));
	}
}
