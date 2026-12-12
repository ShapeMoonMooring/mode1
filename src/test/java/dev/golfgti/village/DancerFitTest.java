package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The dancers in the acts that came after the first five; what meets for each of the builds is in {@link FolkFitTest}. */
class DancerFitTest {
	private static final float[] BEATS = {-1.25f, -1f, -0.5f, 0f, 0.5f, 1f, 1.25f};
	private static final int[] POSES = {Intimacy.SIXTY_OVER, Intimacy.STAND_ON_HER, Intimacy.KNEEL_ON_HIM, Intimacy.STRADDLE_HER, Intimacy.LYING};

	@Test
	void aDancerOfAnyBuildRestsOnTheGroundInEachOfThem() {
		for (int look = 0; look < Figure.count(); look++) {
			Figure figure = Figure.of(look);
			for (int pose : POSES) {
				for (float beat : BEATS) {
					double low = DancerRig.lowest(DancerPose.joints(pose, beat, figure), figure);
					assertEquals(0, low, 0.03, "look " + look + " pose " + pose + " beat " + beat);
				}
			}
		}
	}

	@Test
	void aDancerStandingToAHandIsAtAWomansHeight() {
		for (int look = 0; look < Figure.count(); look++) {
			Figure figure = Figure.of(look);
			double[] crotch = DancerRig.crotch(DancerPose.joints(Intimacy.STAND_ON_HER, 0f, figure), figure);
			assertEquals(FolkActs.HER_HEIGHT, crotch[0], 0.01, "look " + look);
		}
	}

	@Test
	void whoClimaxesStaysOnTheGroundAndWhereTheyWere() {
		for (int look = 0; look < Figure.count(); look++) {
			Figure figure = Figure.of(look);
			for (int pose : new int[] {Intimacy.SIXTY_OVER, Intimacy.STAND_ON_HER, Intimacy.LYING}) {
				float[] at = DancerPose.joints(pose, 0f, figure);
				for (float shudder : new float[] {-1f, 0f, 1f}) {
					float[] tensed = DancerPose.tensed(at, pose, 1f, shudder);
					assertEquals(0, DancerRig.lowest(tensed, figure), 0.03, "look " + look + " pose " + pose);
					double[] was = DancerRig.crotch(at, figure);
					double[] is = DancerRig.crotch(tensed, figure);
					assertEquals(0, Math.hypot(was[0] - is[0], was[1] - is[1]), 0.02, "her crotch stays at its place: look " + look + " pose " + pose);
				}
			}
		}
	}
}
