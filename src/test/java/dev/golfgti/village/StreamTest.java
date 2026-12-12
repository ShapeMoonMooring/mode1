package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StreamTest {
	@Test
	void aDropletLaunchedToAPointLandsThereInTheTicksItHas() {
		double[][] pairs = {{0, 0.7, 0, 0.5, 0.3, 0.05}, {1, 0.6, -2, 1.1, 0.35, -2.3}, {0, 0.45, 0, 0, 0.45, 0}, {0, 0.5, 0, -0.4, 0.2, 0.2}};
		for (double[] pair : pairs) {
			double[] from = {pair[0], pair[1], pair[2]};
			double[] to = {pair[3], pair[4], pair[5]};
			double[] v = Stream.launch(from, to, Stream.FLIGHT);
			double[] at = Stream.fly(from, v, Stream.FLIGHT);
			for (int axis = 0; axis < 3; axis++) {
				assertEquals(to[axis], at[axis], 1e-9, "axis " + axis);
			}
		}
	}

	@Test
	void aStreamFromTheWaistOntoTheChestIsAGentleArcNotAShot() {
		// From a man's tip at 0.56 high to a chest lying at 0.27, a third of a block before it
		double[] v = Stream.launch(new double[] {0, 0.56, 0}, new double[] {0.3, 0.27, 0}, Stream.FLIGHT);
		double speed = Math.hypot(v[0], v[1]);
		assertTrue(speed < 0.2, "speed " + speed);
		assertTrue(v[0] > 0.03, "it goes out before it falls: " + v[0]);
	}
}
