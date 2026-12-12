package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FigureTest {
	@Test
	void everyLookHasABuildOfItsOwnWithinReason() {
		assertEquals(DancerEntity.LOOKS, Figure.count());
		for (int look = 0; look < DancerEntity.LOOKS; look++) {
			Figure figure = Figure.of(look);
			for (float part : new float[] {figure.height(), figure.bust(), figure.waist(), figure.hips(), figure.limbs()}) {
				assertTrue(part >= 0.8f && part <= 1.25f, "look " + look + " has " + part);
			}
			// Her thighs must not run into one another
			assertTrue(figure.limbs() <= figure.hips() + 0.02f, "look " + look);
			for (int other = 0; other < look; other++) {
				assertNotEquals(Figure.of(other), figure);
			}
		}
	}
}
