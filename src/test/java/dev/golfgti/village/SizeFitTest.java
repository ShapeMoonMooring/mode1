package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The acts of a man's sex still meet, for the smallest, the middling and the largest there is. */
class SizeFitTest {
	private static final double MEET = 0.05;
	private static final float[] BEATS = {-1f, -0.5f, 0f, 0.5f, 1f};
	private static final float[] SCALES = {FolkPose.WOMAN, FolkPose.ELDER, FolkPose.MAN};
	private static final Size[] SIZES = {Size.SMALLEST, Size.AVERAGE, Size.LARGEST};

	private static double[] at(double[] p, double place, int facing) {
		return new double[] {p[0], place + facing * p[1]};
	}

	private static void meet(String what, double[] one, double[] other) {
		assertEquals(0, one[0] - other[0], MEET, what + ": height " + one[0] + " and " + other[0]);
		assertEquals(0, one[1] - other[1], MEET, what + ": along " + one[1] + " and " + other[1]);
	}

	@Test
	void sizesSpreadOverTheRangeAndAreStable() {
		float min = 9, max = 0, sum = 0;
		int n = 1 << 14, small = 0, large = 0;
		for (int bits = 0; bits < n; bits++) {
			Size size = Size.of(bits << 10 | bits & 0x3FF);
			assertEquals(size, Size.of(bits << 10 | bits & 0x3FF));
			assertTrue(size.length() >= Size.MIN - 1e-4 && size.length() <= Size.MAX + 1e-4, "length " + size.length());
			assertTrue(size.girth() >= 0.75f - 1e-4 && size.girth() <= 1.4f + 1e-4, "girth " + size.girth());
			assertTrue(size.sac() >= 0.75f - 1e-4 && size.sac() <= 1.35f + 1e-4, "sac " + size.sac());
			min = Math.min(min, size.length());
			max = Math.max(max, size.length());
			sum += size.length();
			small += size.length() < 1.75f ? 1 : 0;
			large += size.length() > 2.15f ? 1 : 0;
		}
		assertTrue(min < 1.7f && max > 2.2f, "the spread is " + min + " to " + max);
		assertTrue(sum / n > 1.85f && sum / n < 2.05f, "the mean is " + sum / n);
		assertTrue(small > n / 100 && small < n / 4 && large > n / 100 && large < n / 4, "ends " + small + " " + large);
	}

	@Test
	void theMiddleOfHisSexIsWhereTheDancersAreBroughtAtEverySize() {
		for (Size size : SIZES) {
			for (float beat : BEATS) {
				double[] sex = FolkPose.sex(FolkPose.rig(Intimacy.STAND, beat, FolkPose.MAN), FolkPose.MAN, 1, FolkPose.ERECT, size);
				assertEquals(SceneFit.HIS_HEIGHT, sex[0], 0.03, "height " + size);
				assertEquals(SceneFit.HIS_REACH + 0.04 * beat, sex[1], 0.03, "reach " + size);
			}
		}
	}

	@Test
	void oralStillMeetsAtEverySize() {
		for (Size size : SIZES) {
			for (float hers : SCALES) {
				double apart = FolkPose.oralApart(hers);
				for (float beat : new float[] {-1.25f, -1f, -0.5f, 0f, 0.5f, 1f, 1.25f}) {
					double[] sex = at(FolkPose.sex(FolkPose.rig(Intimacy.STAND, beat, FolkPose.MAN), FolkPose.MAN, 1, FolkPose.ERECT, size), 0, 1);
					double[] mouth = at(FolkPose.mouth(FolkPose.rig(Intimacy.KNEEL, beat, hers), hers), apart, -1);
					meet("oral " + hers + " " + size + " beat " + beat, sex, mouth);
				}
			}
		}
	}

	@Test
	void thePutInActsMeetAtEverySize() {
		for (Size size : SIZES) {
			for (float hers : SCALES) {
				for (float beat : new float[] {-1.25f, -1f, -0.5f, 0f, 0.5f, 1f, 1.25f}) {
					double[] tip = at(FolkPose.sex(FolkPose.rig(Intimacy.KNEEL_BEHIND, beat, FolkPose.MAN), FolkPose.MAN, 2, FolkPose.ERECT, size), 0, 1);
					double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.BENT, beat, hers), hers), 0.18, 1);
					meet("behind " + hers + " " + size + " beat " + beat, tip, crotch);
					double[] over = at(FolkPose.sex(FolkPose.rig(Intimacy.OVER, beat, FolkPose.MAN), FolkPose.MAN, 2, FolkPose.ERECT, size), 0, -1);
					double[] spread = at(FolkPose.crotch(FolkPose.rig(Intimacy.SPREAD, beat, hers), hers), 0, 1);
					meet("missionary " + hers + " " + size + " beat " + beat, over, spread);
				}
			}
		}
	}

	@Test
	void sheMovesAlongALongerOrShorterSexAstride() {
		for (Size size : SIZES) {
			double[][] his = FolkPose.lyingSex(size);
			for (float hers : SCALES) {
				for (float beat : BEATS) {
					double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.ASTRIDE, beat, hers), hers), 0, -1);
					double ux = his[1][0] - his[0][0], uy = his[1][1] - his[0][1];
					double along = ((crotch[0] - his[0][0]) * ux + (crotch[1] - his[0][1]) * uy) / (ux * ux + uy * uy);
					double gap = Math.hypot(crotch[0] - (his[0][0] + ux * along), crotch[1] - (his[0][1] + uy * along));
					assertEquals(0, gap, 0.03, "astride " + hers + " " + size + " beat " + beat);
					assertTrue(along > -0.25 && along < 1.3, "astride " + hers + " " + size + " beat " + beat + " is at " + along);
				}
			}
		}
	}

	@Test
	void theActsOfAnotherActFitEverySizeWithDancersToo() {
		for (Size size : SIZES) {
			for (ActFit.Subject base : FolkFitTest.everyone()) {
				ActFit.Subject with = base.dancer() != null ? base : ActFit.Subject.folk(base.scale(), base.man(), size);
				String name = (with.dancer() != null ? "dancer " + with.dancer().height() : "folk " + with.scale() + (with.man() ? " man " : " woman ")) + size;
				// A sixty-nine: her mouth to his sex, his to her
				double apart = ActFit.sixtyApart(with);
				for (float beat : BEATS) {
					float[] him = FolkPose.rig(ActFit.sixtyUnder(with), beat, FolkPose.MAN);
					int over = ActFit.sixtyOver(with);
					double[] mouth = with.dancer() != null ? DancerRig.mouth(DancerPose.joints(over, beat, with.dancer()), with.dancer())
							: FolkPose.mouth(FolkPose.rig(over, beat, with.scale()), with.scale());
					meet("69 her mouth " + name + " " + beat, at(FolkPose.sex(him, FolkPose.MAN, 1, FolkPose.ERECT, size), 0, 1), at(mouth, apart, 1));
					double[] crotch = with.dancer() != null ? DancerRig.crotch(DancerPose.joints(over, beat, with.dancer()), with.dancer())
							: FolkActs.meets(FolkPose.rig(over, beat, with.scale()), with.scale(), with.man(), with.sex());
					meet("69 his mouth " + name + " " + beat, at(FolkPose.mouth(him, FolkPose.MAN), 0, 1), at(crotch, apart, 1));
				}
				// A hand on his sex
				double handApart = ActFit.handOnHimApart();
				for (float beat : BEATS) {
					double[] sex = FolkPose.sex(FolkPose.rig(ActFit.standPose(true), beat, FolkPose.MAN), FolkPose.MAN, 1, FolkPose.ERECT, size);
					double[] hand = with.dancer() != null ? DancerRig.hand(DancerPose.joints(Intimacy.KNEEL_ON_HIM, beat, with.dancer()), with.dancer(), 0)
							: FolkPose.hand(FolkPose.rig(Intimacy.KNEEL_ON_HIM, beat, with.scale()), with.scale(), 0);
					meet("hand on him " + name + " " + beat, at(sex, 0, 1), at(hand, handApart, -1));
				}
				// His hand on a man who stands: on his sex, whatever its size
				if (with.dancer() == null && with.man()) {
					double on = ActFit.handOnThemApart(with);
					for (float beat : BEATS) {
						double[] mine = FolkPose.hand(FolkPose.rig(ActFit.kneelPose(true), beat, FolkPose.MAN), FolkPose.MAN, 0);
						float[] rig = FolkPose.rig(ActFit.standPose(true), beat, with.scale());
						double[] theirs = FolkPose.sex(rig, with.scale(), 1, FolkPose.ERECT, size);
						meet("hand on them " + name + " " + beat, at(mine, 0, 1), at(theirs, on, -1));
					}
				}
				// Water on them, from the tip of him, and on him, from the one over him
				double[] tip = ActFit.tip(Intimacy.STRADDLE_HIM, 0f, FolkPose.MAN, size);
				double[] chest = ActFit.lyingChest(with);
				assertEquals(0, tip[1] - (ActFit.waterOnThemApart(with) + chest[1]), MEET, "on them, along " + name);
				assertTrue(tip[0] - chest[0] > 0.15, "on them, the fall " + name);
				double[] spout = ActFit.spout(ActFit.straddlePose(with), with);
				double[] his = FolkActs.chest(FolkPose.rig(Intimacy.LYING, 0f, FolkPose.MAN), FolkPose.MAN);
				assertEquals(0, ActFit.waterOnHimApart(with) + spout[1] - his[1], MEET, "on him, along " + name);
				assertTrue(spout[0] - his[0] > 0.15, "on him, the fall " + name);
			}
		}
	}
}
