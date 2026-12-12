package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SceneFitTest {
	@Test
	void aDancerOfAnyHeightKneelsWithHerMouthAtHisSex() {
		for (int look = 0; look < Figure.count(); look++) {
			float height = Figure.of(look).height();
			float lean = SceneFit.kneelLean(height);
			assertEquals(SceneFit.HIS_HEIGHT, SceneFit.kneelMouth(height, lean)[0], 0.005f, "look " + look);
			// Well below his head, and bowed but not flat
			assertTrue(lean > 0.8f && lean < 1.3f, "look " + look + " leans " + lean);
		}
	}

	@Test
	void theTallerSheIsTheFurtherOffSheKneels() {
		double small = SceneFit.oralApart(0.94f);
		double tall = SceneFit.oralApart(1.03f);
		assertTrue(small > 0.85 && small < tall && tall < 1.1, small + " to " + tall);
	}

	@Test
	void aStandingDancerComesDownToAWomansHeight() {
		for (int look = 0; look < Figure.count(); look++) {
			float height = Figure.of(look).height();
			float squat = SceneFit.squat(height);
			double hips = 13 * Math.cos(squat) * Math.cos(SceneFit.STAND_APART) / 16 * height;
			assertEquals(SceneFit.HER_HEIGHT, hips, 0.005, "look " + look);
		}
	}

	@Test
	void astrideSheMovesBetweenTheRootOfHisSexAndItsTip() {
		for (int look = 0; look < Figure.count(); look++) {
			float height = Figure.of(look).height();
			float risen = SceneFit.kneelingHips(SceneFit.astrideThigh(0f, height), SceneFit.ASTRIDE_APART, height);
			float sunk = SceneFit.kneelingHips(SceneFit.astrideThigh(1f, height), SceneFit.ASTRIDE_APART, height);
			assertEquals(SceneFit.LYING_HIGH, risen, 0.012f, "look " + look);
			assertEquals(SceneFit.LYING_LOW, sunk, 0.005f, "look " + look);
		}
	}
}
