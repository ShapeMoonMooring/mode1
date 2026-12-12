package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.entity.GolfEntity.Surface;
import org.junit.jupiter.api.Test;

class WorldReactsTest {
	@Test
	void aRutIsKeptWithTheBloodButToldApart() {
		BloodTracks.Segment blood = new BloodTracks.Segment(0, 0, 1, 0, 64, 0, 1f, 0);
		assertEquals(0, blood.kind());
		assertEquals(1f, blood.weight());
		BloodTracks.Segment snow = new BloodTracks.Segment(0, 0, 1, 0, 64, 0, 2f * BloodTracks.SNOW + 0.6f, 0);
		assertEquals(BloodTracks.SNOW, snow.kind());
		assertEquals(0.6f, snow.weight(), 1.0e-5f);
		BloodTracks.Segment deepest = new BloodTracks.Segment(0, 0, 1, 0, 64, 0, 2f * BloodTracks.SAND + 1f, 0);
		assertEquals(BloodTracks.SAND, deepest.kind());
		assertEquals(1f, deepest.weight(), 1.0e-5f);
	}

	@Test
	void earthTakesARutOnlyWhenItIsSoft() {
		assertEquals(BloodTracks.MUD, Ground.rutKind(Surface.MUD, false, 0f));
		assertEquals(BloodTracks.SNOW, Ground.rutKind(Surface.SNOW, false, 0f));
		assertEquals(BloodTracks.SAND, Ground.rutKind(Surface.SAND, false, 0f));
		assertEquals(0, Ground.rutKind(Surface.DIRT, false, 0f));
		assertEquals(BloodTracks.MUD, Ground.rutKind(Surface.DIRT, true, 0f));
		assertEquals(BloodTracks.MUD, Ground.rutKind(Surface.DIRT, false, 0.3f));
		assertEquals(0, Ground.rutKind(Surface.ROAD, true, 0f));
		assertTrue(Ground.rutWeight(Surface.MUD, 1f) > Ground.rutWeight(Surface.MUD, 0f));
	}

	@Test
	void creaturesGetOutOfTheWayOfWhatIsComingAtThem() {
		assertEquals(0, Traffic.reach(3));
		assertEquals(8, Traffic.reach(4), 1.0e-9);
		assertEquals(20, Traffic.reach(10), 1.0e-9);
		assertEquals(36, Traffic.reach(40));
		assertTrue(Traffic.inPath(8, 0.5, 0.9, 16));
		assertTrue(Traffic.inPath(8, -2.4, 0.9, 16));
		// Well to the side, behind, or further off than it has been noticed
		assertFalse(Traffic.inPath(8, 2.6, 0.9, 16));
		assertFalse(Traffic.inPath(-1, 0, 0.9, 16));
		assertFalse(Traffic.inPath(17, 0, 0.9, 16));
	}

	@Test
	void waterIsThrownFurtherFromAFordThanFromAWetRoad() {
		assertEquals(0, Spray.reach(4, true));
		assertEquals(0, Spray.reach(10, false));
		assertEquals(3.5, Spray.reach(10, true), 1.0e-9);
		assertEquals(5.0, Spray.reach(30, true), 1.0e-9);
		assertEquals(2.4, Spray.reach(20, false), 1.0e-9);
	}
}
