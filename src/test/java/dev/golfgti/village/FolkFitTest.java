package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FolkFitTest {
	private static final float[] BEATS = {-1f, -0.5f, 0f, 0.5f, 1f};
	/** And the stroke of the end of an act, which goes a quarter further. */
	private static final float[] DEEP_BEATS = {-1.25f, -1f, -0.5f, 0f, 0.5f, 1f, 1.25f};
	/** The man, the village women and the elders of either sex, as they are drawn. */
	private static final float[] SCALES = {FolkPose.MAN, FolkPose.WOMAN, FolkPose.ELDER};
	private static final double MEET = 0.05;

	/** A point of a figure that stands at this place along the scene's axis and faces this way: its height, and where it is along the axis. */
	private static double[] at(double[] p, double place, int facing) {
		return new double[] {p[0], place + facing * p[1]};
	}

	private static void meet(String what, double[] one, double[] other, double within) {
		assertEquals(0, one[0] - other[0], within, what + ": height " + one[0] + " and " + other[0]);
		assertEquals(0, one[1] - other[1], within, what + ": along " + one[1] + " and " + other[1]);
	}

	@Test
	void aStandingManHasHisSexWhereTheDancersAreBroughtToIt() {
		for (float beat : BEATS) {
			double[] sex = FolkPose.sex(FolkPose.rig(Intimacy.STAND, beat, FolkPose.MAN), FolkPose.MAN, 1);
			assertEquals(SceneFit.HIS_HEIGHT, sex[0], 0.02, "height at " + beat);
			assertEquals(SceneFit.HIS_REACH + 0.04 * beat, sex[1], 0.02, "reach at " + beat);
		}
	}

	@Test
	void hisOtherPlacesAreWhereTheyWereForTheDancers() {
		for (float beat : BEATS) {
			float[] low = FolkPose.rig(Intimacy.KNEEL_LOW, beat, FolkPose.MAN);
			assertEquals(0.679, FolkPose.mouth(low, FolkPose.MAN)[0], 0.02, "kneeling low, height at " + beat);
			assertEquals(0.855, FolkPose.mouth(low, FolkPose.MAN)[1], 0.04, "kneeling low, reach at " + beat);
			float[] behind = FolkPose.rig(Intimacy.KNEEL_BEHIND, beat, FolkPose.MAN);
			assertEquals(0.363, FolkPose.sex(behind, FolkPose.MAN, 1)[0], 0.02, "behind, height at " + beat);
			assertEquals(0.163 + 0.05 * beat, FolkPose.sex(behind, FolkPose.MAN, 1)[1], 0.02, "behind, reach at " + beat);
			float[] over = FolkPose.rig(Intimacy.OVER, beat, FolkPose.MAN);
			assertEquals(0.184, FolkPose.sex(over, FolkPose.MAN, 2)[0], 0.02, "over, height at " + beat);
			assertEquals(0.028 + 0.04 * beat, FolkPose.sex(over, FolkPose.MAN, 2)[1], 0.02, "over, reach at " + beat);
		}
		double[][] lying = FolkPose.lyingSex();
		assertEquals(0.238, lying[0][0], 0.03);
		assertEquals(0.349, lying[1][0], 0.03);
		assertEquals(-0.045, lying[0][1], 0.03);
		assertEquals(-0.082, lying[1][1], 0.03);
	}

	@Test
	void sheKneelsToHimWithHerMouthAtHisSex() {
		for (float his : new float[] {FolkPose.MAN, FolkPose.ELDER}) {
			for (float hers : SCALES) {
				double apart = FolkPose.oralApart(hers);
				assertTrue(apart > 0.8 && apart < 1.05, "apart " + apart);
				for (float beat : BEATS) {
					double[] sex = at(FolkPose.sex(FolkPose.rig(Intimacy.STAND, beat, his), his, 1), 0, 1);
					double[] mouth = at(FolkPose.mouth(FolkPose.rig(Intimacy.KNEEL, beat, hers), hers), apart, -1);
					meet("oral " + his + " " + hers + " beat " + beat, sex, mouth, MEET);
				}
			}
		}
	}

	@Test
	void heKneelsLowToHerWithHisMouthAtHerCrotch() {
		for (float hers : SCALES) {
			double apart = FolkPose.LOW_REACH + FolkPose.crotchReach(hers);
			for (float beat : BEATS) {
				double[] mouth = at(FolkPose.mouth(FolkPose.rig(Intimacy.KNEEL_LOW, beat, FolkPose.MAN), FolkPose.MAN), 0, 1);
				double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.RECEIVE, beat, hers), hers), apart, -1);
				meet("licking " + hers + " beat " + beat, mouth, crotch, MEET);
			}
		}
	}

	@Test
	void hePutsHisSexToHerOnAllFours() {
		for (float hers : SCALES) {
			for (float beat : BEATS) {
				double[] tip = at(FolkPose.sex(FolkPose.rig(Intimacy.KNEEL_BEHIND, beat, FolkPose.MAN), FolkPose.MAN, 2), 0, 1);
				double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.BENT, beat, hers), hers), 0.18, 1);
				meet("behind " + hers + " beat " + beat, tip, crotch, MEET);
			}
		}
	}

	@Test
	void sheMovesAlongHisSexAsSheSinksAndRises() {
		double[][] his = FolkPose.lyingSex();
		for (float hers : SCALES) {
			for (float beat : BEATS) {
				double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.ASTRIDE, beat, hers), hers), 0, -1);
				// Nearest to the line from the root of it to its tip
				double ux = his[1][0] - his[0][0], uy = his[1][1] - his[0][1];
				double along = ((crotch[0] - his[0][0]) * ux + (crotch[1] - his[0][1]) * uy) / (ux * ux + uy * uy);
				assertTrue(along > -0.1 && along < 1.1, "astride " + hers + " beat " + beat + " is at " + along);
				double gap = Math.hypot(crotch[0] - (his[0][0] + ux * along), crotch[1] - (his[0][1] + uy * along));
				assertEquals(0, gap, 0.02, "astride " + hers + " beat " + beat);
			}
		}
	}

	@Test
	void theTwoOfTheMissionaryMeet() {
		for (float hers : SCALES) {
			for (float beat : BEATS) {
				double[] tip = at(FolkPose.sex(FolkPose.rig(Intimacy.OVER, beat, FolkPose.MAN), FolkPose.MAN, 2), 0, -1);
				double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.SPREAD, beat, hers), hers), 0, 1);
				meet("missionary " + hers + " beat " + beat, tip, crotch, MEET);
			}
		}
	}

	@Test
	void twoWhoKissMeetMouthToMouth() {
		for (float one : SCALES) {
			for (float other : SCALES) {
				for (float beat : BEATS) {
					double[] a = FolkPose.mouth(FolkPose.rig(Intimacy.KISS, beat, one), one);
					double[] b = FolkPose.mouth(FolkPose.rig(Intimacy.KISS, beat, other), other);
					meet("kiss " + one + " " + other, at(a, 0, 1), at(b, 0.6, -1), MEET);
					// The other faces this way about, so what is to the left of one is to the right of the other
					assertEquals(0, a[2] + b[2], MEET, "across");
				}
			}
		}
	}

	@Test
	void twoWhoWalkHoldHandsHandToHand() {
		for (float one : SCALES) {
			for (float other : SCALES) {
				double[] his = FolkPose.hand(FolkPose.rig(Intimacy.HAND_RIGHT, 0f, one), one, 0);
				double[] hers = FolkPose.hand(FolkPose.rig(Intimacy.HAND_LEFT, 0f, other), other, 1);
				double half = SceneFit.HANDS_APART / 2;
				// Side by side and facing the same way: his right is her left
				assertEquals(0, (half + his[2]) - (-half + hers[2]), 0.03, "across");
				assertEquals(0, his[1] - hers[1], 0.03, "along");
				assertEquals(0, his[0] - hers[0], MEET, "height");
			}
		}
	}

	@Test
	void whatRestsOnTheGroundIsOnIt() {
		int[] poses = {Intimacy.KISS, Intimacy.HAND_RIGHT, Intimacy.HAND_LEFT, Intimacy.KNEEL, Intimacy.STAND, Intimacy.BENT, Intimacy.KNEEL_BEHIND, Intimacy.KNEEL_LOW,
				Intimacy.LYING, Intimacy.ASTRIDE, Intimacy.ASLEEP, Intimacy.OVER, Intimacy.SPREAD, Intimacy.RECEIVE,
				Intimacy.SIXTY_UNDER, Intimacy.SIXTY_UNDER_BACK, Intimacy.SIXTY_OVER, Intimacy.SIXTY_OVER_MAN, Intimacy.STAND_ON_HIM, Intimacy.STAND_ON_HER,
				Intimacy.KNEEL_ON_HIM, Intimacy.KNEEL_ON_HER, Intimacy.STRADDLE_HIM, Intimacy.STRADDLE_HER};
		for (int pose : poses) {
			for (float scale : SCALES) {
				for (float beat : DEEP_BEATS) {
					double low = FolkRig.lowest(FolkPose.rig(pose, beat, scale), scale);
					assertEquals(0, low, 0.03, "pose " + pose + " at " + scale + " beat " + beat + " is " + low + " off the ground");
				}
			}
		}
	}

	/** The stroke goes a quarter further as an act is finished: what meets still does. */
	@Test
	void theDeeperStrokeOfTheEndKeepsTheOthersTogether() {
		for (float beat : new float[] {-1.25f, 1.25f}) {
			for (float hers : SCALES) {
				double apart = FolkPose.oralApart(hers);
				double[] sex = at(FolkPose.sex(FolkPose.rig(Intimacy.STAND, beat, FolkPose.MAN), FolkPose.MAN, 1), 0, 1);
				double[] mouth = at(FolkPose.mouth(FolkPose.rig(Intimacy.KNEEL, beat, hers), hers), apart, -1);
				meet("oral deep " + hers + " beat " + beat, sex, mouth, MEET);
				double[] tip = at(FolkPose.sex(FolkPose.rig(Intimacy.KNEEL_BEHIND, beat, FolkPose.MAN), FolkPose.MAN, 2), 0, 1);
				double[] crotch = at(FolkPose.crotch(FolkPose.rig(Intimacy.BENT, beat, hers), hers), 0.18, 1);
				meet("behind deep " + hers + " beat " + beat, tip, crotch, MEET);
				double[] over = at(FolkPose.sex(FolkPose.rig(Intimacy.OVER, beat, FolkPose.MAN), FolkPose.MAN, 2), 0, -1);
				double[] spread = at(FolkPose.crotch(FolkPose.rig(Intimacy.SPREAD, beat, hers), hers), 0, 1);
				meet("missionary deep " + hers + " beat " + beat, over, spread, MEET);
			}
		}
	}

	// ---------------------------------------------------------------- the acts that came after

	/** The partners a villager can be: a woman or a man, of either age. */
	private static final ActFit.Subject[] FOLK = {ActFit.Subject.folk(FolkPose.WOMAN, false), ActFit.Subject.folk(FolkPose.ELDER, false),
			ActFit.Subject.folk(FolkPose.MAN, true), ActFit.Subject.folk(FolkPose.ELDER, true)};

	private static double[] contact(ActFit.Subject with, int pose, float beat) {
		if (with.dancer() != null) {
			return DancerRig.crotch(DancerPose.joints(pose, beat, with.dancer()), with.dancer());
		}
		return FolkActs.meets(FolkPose.rig(pose, beat, with.scale()), with.scale(), with.man());
	}

	private static double[] mouthOf(ActFit.Subject with, int pose, float beat) {
		if (with.dancer() != null) {
			return DancerRig.mouth(DancerPose.joints(pose, beat, with.dancer()), with.dancer());
		}
		return FolkPose.mouth(FolkPose.rig(pose, beat, with.scale()), with.scale());
	}

	static ActFit.Subject[] everyone() {
		ActFit.Subject[] all = new ActFit.Subject[FOLK.length + Figure.count()];
		System.arraycopy(FOLK, 0, all, 0, FOLK.length);
		for (int look = 0; look < Figure.count(); look++) {
			all[FOLK.length + look] = ActFit.Subject.dancer(Figure.of(look));
		}
		return all;
	}

	private static String name(ActFit.Subject with) {
		return with.dancer() != null ? "dancer " + with.dancer().height() : (with.man() ? "man " : "woman ") + with.scale();
	}

	@Test
	void inASixtyNineEachMouthIsAtTheOthersSex() {
		for (ActFit.Subject with : everyone()) {
			double apart = ActFit.sixtyApart(with);
			for (float beat : BEATS) {
				float[] him = FolkPose.rig(ActFit.sixtyUnder(with), beat, FolkPose.MAN);
				int over = ActFit.sixtyOver(with);
				// Both lie the one way, her head to his feet: his mouth at her sex, her mouth at his
				meet("69 his mouth " + name(with) + " beat " + beat, at(FolkPose.mouth(him, FolkPose.MAN), 0, 1), at(contact(with, over, beat), apart, 1), MEET);
				meet("69 her mouth " + name(with) + " beat " + beat, at(FolkPose.sex(him, FolkPose.MAN, 1), 0, 1), at(mouthOf(with, over, beat), apart, 1), MEET);
			}
		}
	}

	@Test
	void aHandOnHimIsOnHisSexAndStrokesAlongIt() {
		for (ActFit.Subject with : everyone()) {
			double apart = ActFit.handOnHimApart();
			for (float beat : BEATS) {
				double[] sex = FolkPose.sex(FolkPose.rig(ActFit.standPose(true), beat, FolkPose.MAN), FolkPose.MAN, 1);
				double[] hand = with.dancer() != null ? DancerRig.hand(DancerPose.joints(Intimacy.KNEEL_ON_HIM, beat, with.dancer()), with.dancer(), 0)
						: FolkPose.hand(FolkPose.rig(Intimacy.KNEEL_ON_HIM, beat, with.scale()), with.scale(), 0);
				meet("hand on him " + name(with) + " beat " + beat, at(sex, 0, 1), at(hand, apart, -1), MEET);
				assertEquals(0, hand[2], MEET, "hand on him across " + name(with));
			}
		}
	}

	@Test
	void aHandOnThemIsOnTheirSexAndStrokesAlongIt() {
		for (ActFit.Subject with : everyone()) {
			double apart = ActFit.handOnThemApart(with);
			for (float beat : BEATS) {
				double[] mine = FolkPose.hand(FolkPose.rig(ActFit.kneelPose(with.man()), beat, FolkPose.MAN), FolkPose.MAN, 0);
				double[] theirs = with.dancer() != null ? DancerRig.crotch(DancerPose.joints(Intimacy.STAND_ON_HER, beat, with.dancer()), with.dancer())
						: contactStanding(with, beat);
				meet("hand on them " + name(with) + " beat " + beat, at(mine, 0, 1), at(theirs, apart, -1), MEET);
				assertEquals(0, mine[2], MEET, "hand on them across " + name(with));
			}
		}
	}

	@Test
	void whoClimaxesStaysOnTheGroundAndWithTheOther() {
		int[] poses = {Intimacy.STAND, Intimacy.RECEIVE, Intimacy.BENT, Intimacy.KNEEL_BEHIND, Intimacy.LYING, Intimacy.ASTRIDE, Intimacy.OVER, Intimacy.SPREAD,
				Intimacy.SIXTY_UNDER, Intimacy.SIXTY_UNDER_BACK, Intimacy.SIXTY_OVER, Intimacy.SIXTY_OVER_MAN, Intimacy.STAND_ON_HIM, Intimacy.STAND_ON_HER};
		for (int pose : poses) {
			for (float scale : SCALES) {
				// A woman is not drawn at a man's size, nor a man at a woman's
				if (scale == FolkPose.MAN && (pose == Intimacy.SIXTY_OVER || pose == Intimacy.STAND_ON_HER)
						|| scale == FolkPose.WOMAN && (pose == Intimacy.SIXTY_OVER_MAN || pose == Intimacy.STAND_ON_HIM)) {
					continue;
				}
				float[] at = FolkPose.rig(pose, 0f, scale);
				for (float shudder : new float[] {-1f, 0f, 1f}) {
					float[] tensed = FolkActs.tensed(at, pose, 1f, shudder);
					assertEquals(0, FolkRig.lowest(tensed, scale), 0.03, "pose " + pose + " " + scale + " climaxing is off the ground");
					double[] was = FolkPose.crotch(at, scale);
					double[] is = FolkPose.crotch(tensed, scale);
					assertEquals(0, Math.hypot(was[0] - is[0], was[1] - is[1]), 0.02, "pose " + pose + " " + scale + " climaxing keeps its crotch");
					double[] mouthWas = FolkPose.mouth(at, scale);
					double[] mouthIs = FolkPose.mouth(tensed, scale);
					if (FolkActs.mouthful(pose)) {
						assertEquals(0, Math.hypot(mouthWas[0] - mouthIs[0], mouthWas[1] - mouthIs[1]), 0.02, "pose " + pose + " " + scale + " keeps its mouth");
					}
				}
			}
		}
	}

	private static double[] contactStanding(ActFit.Subject with, float beat) {
		float[] rig = FolkPose.rig(ActFit.standPose(with.man()), beat, with.scale());
		return with.man() ? FolkPose.sex(rig, with.scale(), 1) : FolkPose.crotch(rig, with.scale());
	}

	@Test
	void theWaterFallsOnTheChestOfWhoeverLies() {
		for (ActFit.Subject with : everyone()) {
			// He stands over them: the one lying is put before him, their chest where the tip of him is
			double on = ActFit.waterOnThemApart(with);
			double[] tip = ActFit.tip(Intimacy.STRADDLE_HIM, 0f, FolkPose.MAN);
			double[] chest = ActFit.lyingChest(with);
			assertEquals(0, tip[1] - (on + chest[1]), MEET, "on them, along " + name(with));
			assertTrue(tip[0] - chest[0] > 0.15, "on them, the fall " + name(with));
			// They stand or squat over him
			double from = ActFit.waterOnHimApart(with);
			double[] spout = ActFit.spout(ActFit.straddlePose(with), with);
			double[] his = FolkActs.chest(FolkPose.rig(Intimacy.LYING, 0f, FolkPose.MAN), FolkPose.MAN);
			assertEquals(0, from + spout[1] - his[1], MEET, "on him, along " + name(with));
			assertTrue(spout[0] - his[0] > 0.15, "on him, the fall " + name(with));
		}
	}
}
