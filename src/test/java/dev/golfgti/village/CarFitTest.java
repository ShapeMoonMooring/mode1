package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The scenes on the bonnet of a car: what rests on it rests on it, the feet are on the ground, and the two meet, whoever and whatever size. */
class CarFitTest {
	private static final double MEET = 0.05, REST = 0.03;
	private static final float[] BEATS = {-1f, -0.5f, 0f, 0.5f, 1f};
	private static final float[] SCALES = {FolkPose.WOMAN, FolkPose.ELDER, FolkPose.MAN};
	private static final Size[] SIZES = {Size.SMALLEST, Size.AVERAGE, Size.LARGEST};

	/** The corners of the parts that may touch the car, in model units: part, then x0, y0, z0, x1, y1, z1. */
	private static final float[][] BOXES = {
			{FolkRig.HEAD, -4f, -8f, -4f, 4f, 0f, 4f},
			{FolkRig.BODY, -4f, 0f, -2f, 4f, FolkRig.WAIST, 2f},
			{FolkRig.R_ARM, -3f, -2f, -2f, 1f, FolkRig.UPPER_ARM, 2f},
			{FolkRig.R_FORE, -2f, 0f, -2f, 2f, FolkRig.FOREARM, 2f},
			{FolkRig.L_ARM, -1f, -2f, -2f, 3f, FolkRig.UPPER_ARM, 2f},
			{FolkRig.L_FORE, -2f, 0f, -2f, 2f, FolkRig.FOREARM, 2f}};

	@Test
	void theBonnetHeightsAreNumberedAndCovered() {
		for (int level = 0; level < CarActs.LEVELS; level++) {
			assertEquals(level, CarActs.level(CarActs.height(level)));
			assertEquals(level, CarActs.level(CarActs.height(level) + CarActs.STEP * 0.49));
			assertTrue(CarActs.her(Intimacy.BONNET_HER + level));
		}
		assertEquals(-1, CarActs.level(CarActs.height(0) - CarActs.STEP));
		assertEquals(-1, CarActs.level(CarActs.height(CarActs.LEVELS)));
		assertTrue(CarActs.him(Intimacy.BONNET_HIM) && !CarActs.her(Intimacy.BONNET_HIM));
	}

	@Test
	void bentOverTheHandsAreOnTheBonnetAndTheFeetOnTheGround() {
		for (float scale : SCALES) {
			for (int level = 0; level < CarActs.LEVELS; level++) {
				for (float beat : BEATS) {
					int pose = Intimacy.BONNET_HER + level;
					float[] r = FolkPose.rig(pose, beat, scale);
					String what = "scale " + scale + " level " + level + " beat " + beat;
					assertEquals(0, FolkRig.lowest(r, scale), REST, "feet " + what);
					for (int side = 0; side < 2; side++) {
						assertEquals(CarActs.height(level), FolkRig.lowest(r, scale, side == 0 ? FolkRig.R_ARM : FolkRig.L_ARM, side == 0 ? FolkRig.L_ARM : FolkRig.R_LEG), REST, "forearm " + side + " on the bonnet " + what);
					}
					assertEquals(CarActs.CROTCH, FolkPose.crotch(r, scale)[0], REST, "crotch " + what);
					// Nothing of her is down in the bonnet: the nose of the car is this far before her hands
					double nose = CarActs.HANDS_BEFORE - CarActs.HANDS_BACK;
					for (float[] box : BOXES) {
						for (int corner = 0; corner < 8; corner++) {
							double[] p = FolkRig.scene(r, scale, (int) box[0], (corner & 1) == 0 ? box[1] : box[4], (corner & 2) == 0 ? box[2] : box[5], (corner & 4) == 0 ? box[3] : box[6]);
							if (p[1] > nose + 0.05 + 0.04 * Math.abs(beat)) {
								assertTrue(p[0] >= CarActs.height(level) - REST, "part " + (int) box[0] + " in the bonnet at " + p[0] + " " + what);
							}
						}
					}
				}
			}
		}
	}

	@Test
	void standingBehindTheFeetAreOnTheGroundAndTheTipIsAtHerCrotch() {
		for (float beat : BEATS) {
			float[] him = FolkPose.rig(Intimacy.BONNET_HIM, beat, FolkPose.MAN);
			assertEquals(0, FolkRig.lowest(him, FolkPose.MAN), REST, "his feet, beat " + beat);
		}
		for (Size size : SIZES) {
			for (float scale : SCALES) {
				for (int level = 0; level < CarActs.LEVELS; level++) {
					// How far before him she is put is worked out for the middling; the others come to within the measure
					double apart = CarActs.apart(scale, level, Size.AVERAGE);
					for (float beat : new float[] {-1.25f, -1f, 0f, 1f, 1.25f}) {
						double[] tip = FolkPose.sex(FolkPose.rig(Intimacy.BONNET_HIM, beat, FolkPose.MAN), FolkPose.MAN, 2, FolkPose.ERECT, size);
						double[] crotch = FolkPose.crotch(FolkPose.rig(Intimacy.BONNET_HER + level, beat, scale), scale);
						String what = size + " scale " + scale + " level " + level + " beat " + beat;
						assertEquals(0, tip[0] - crotch[0], MEET, "height " + what);
						assertEquals(0, tip[1] - (apart + crotch[1]), MEET, "along " + what);
					}
				}
			}
		}
	}

	@Test
	void theyStayOnTheGroundAndTogetherAsTheyFinish() {
		for (float scale : SCALES) {
			for (int level : new int[] {0, 5, CarActs.LEVELS - 1}) {
				for (float shudder : new float[] {-1f, 0f, 1f}) {
					for (int pose : new int[] {Intimacy.BONNET_HER + level, Intimacy.BONNET_HIM}) {
						float s = pose == Intimacy.BONNET_HIM ? FolkPose.MAN : scale;
						float[] at = FolkPose.rig(pose, 0f, s);
						float[] tensed = FolkActs.tensed(at, pose, 1f, shudder);
						assertEquals(0, FolkRig.lowest(tensed, s), REST, "pose " + pose + " climaxing is off the ground");
						if (CarActs.her(pose)) {
							for (int side = 0; side < 2; side++) {
								assertEquals(CarActs.height(level), FolkRig.lowest(tensed, s, side == 0 ? FolkRig.R_ARM : FolkRig.L_ARM, side == 0 ? FolkRig.L_ARM : FolkRig.R_LEG), REST, "hands stay on the bonnet at the end");
							}
						}
					}
				}
			}
		}
	}

	@Test
	void dancersBentOverTheBonnetRestOnItAndMeetHim() {
		for (int look = 0; look < Figure.count(); look++) {
			Figure figure = Figure.of(look);
			for (int level = 0; level < CarActs.LEVELS; level++) {
				double apart = DancerPose.carApart(figure, level, Size.AVERAGE);
				for (float beat : BEATS) {
					float[] p = DancerPose.joints(Intimacy.BONNET_HER + level, beat, figure);
					String what = "dancer " + figure.height() + " level " + level + " beat " + beat;
					assertEquals(0, DancerRig.lowest(p, figure), REST, "feet " + what);
					assertEquals(CarActs.height(level), DancerRig.lowest(p, figure, DancerRig.R_ARM, DancerRig.R_LEG), REST, "arms on the bonnet " + what);
					assertEquals(CarActs.CROTCH, DancerRig.crotch(p, figure)[0], REST, "crotch " + what);
					assertTrue(DancerRig.chest(p, figure)[0] > CarActs.height(level) - REST, "chest over the bonnet " + what);
					for (Size size : SIZES) {
						double[] tip = FolkPose.sex(FolkPose.rig(Intimacy.BONNET_HIM, beat, FolkPose.MAN), FolkPose.MAN, 2, FolkPose.ERECT, size);
						double[] crotch = DancerRig.crotch(p, figure);
						assertEquals(0, tip[0] - crotch[0], MEET, "height " + size + " " + what);
						assertEquals(0, tip[1] - (apart + crotch[1]), MEET, "along " + size + " " + what);
					}
					double[] tensed = DancerRig.crotch(DancerPose.tensed(p, Intimacy.BONNET_HER + level, 1f, 1f), figure);
					assertEquals(0, Math.hypot(tensed[0] - DancerRig.crotch(p, figure)[0], tensed[1] - DancerRig.crotch(p, figure)[1]), 0.02, "climax keeps the crotch " + what);
				}
			}
		}
	}
}
