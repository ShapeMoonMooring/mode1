package dev.golfgti.village;

/**
 * The poses of the acts that came after the first five (a sixty-nine, a hand, water made on one), worked out on the
 * joints of {@link FolkRig} like those of {@link FolkPose}, and put so that the two of each meet where it says. What
 * is stood to is the same at every size: one who stands bends the knees to the height the other's hand is at.
 */
public final class FolkActs {
	/** On his back for a sixty-nine his head is turned this far (chin to his chest) for a villager over him, and this far (thrown back) for a dancer, who is longer. */
	private static final float UNDER_HEAD = 1.0f, UNDER_HEAD_BACK = -0.4f;
	/** Her legs are this far apart as she squats over him, and how far her rocking carries her along him. */
	private static final float SIXTY_APART = 0.75f, SIXTY_ROCK = 0.03f;

	/** A man's sex, and a woman's crotch, as a hand is put to them standing: how high and how far before the one who stands. */
	public static final float HIM_HEIGHT = 0.75f, HIM_REACH = FolkPose.HIS_REACH, HER_HEIGHT = 0.66f, HER_REACH = 0.04f;
	/** How far before the one who kneels the hand is, and how far it goes along what it strokes. */
	public static final float HAND_BEFORE = 0.45f, STROKE = 0.04f;
	/** A man's sex held out before him to make water: how it is turned. */
	public static final float HELD = -1.1f;

	private FolkActs() {
	}

	static float[] work(int pose, float beat, float scale) {
		return switch (pose) {
			case Intimacy.SIXTY_UNDER -> under(scale, UNDER_HEAD);
			case Intimacy.SIXTY_UNDER_BACK -> under(scale, UNDER_HEAD_BACK);
			case Intimacy.SIXTY_OVER -> over(scale, beat, false);
			case Intimacy.SIXTY_OVER_MAN -> over(scale, beat, true);
			case Intimacy.STAND_ON_HIM -> standOn(scale, beat, true);
			case Intimacy.STAND_ON_HER -> standOn(scale, beat, false);
			case Intimacy.KNEEL_ON_HIM -> kneelOn(scale, beat, true);
			case Intimacy.KNEEL_ON_HER -> kneelOn(scale, beat, false);
			case Intimacy.STRADDLE_HIM -> straddle(scale, true);
			case Intimacy.STRADDLE_HER -> straddle(scale, false);
			default -> CarActs.any(pose) ? CarActs.work(pose, beat, scale) : HoleActs.his(pose) ? HoleActs.work(pose, beat, scale) : FolkRig.stand();
		};
	}

	/** Brings one hand to a point: how high, how far before the figure and how far to its left. */
	static void reachOne(float[] r, float scale, int side, double up, double before, double left) {
		int a = FolkRig.arm(side, 0);
		java.util.function.Function<double[], double[]> gap = v -> {
			float[] t = FolkRig.copy(r);
			t[a + FolkRig.PITCH] = (float) v[0];
			t[a + FolkRig.YAW] = (float) v[1];
			t[a + FolkRig.BEND] = (float) v[2];
			double[] h = FolkPose.hand(t, scale, side);
			return new double[] {h[0] - up, h[1] - before, h[2] - left};
		};
		// The arm that does it is not found from every start: the nearest of a few is taken
		double[] x = null;
		double worst = Double.MAX_VALUE;
		for (double[] start : new double[][] {{r[a + FolkRig.PITCH], 0.0, Math.min(r[a + FolkRig.BEND], -0.5)}, {-1.2, 0.3, -0.5}, {-0.6, 0.2, -1.0}, {-1.5, 0.5, -1.2}, {-0.9, 0.4, -0.3}}) {
			double[] found = FolkPose.newton(gap, start);
			double off = 0;
			for (double d : gap.apply(found)) {
				off = Math.max(off, Math.abs(d));
			}
			if (off < worst) {
				worst = off;
				x = found;
			}
		}
		r[a + FolkRig.PITCH] = (float) x[0];
		r[a + FolkRig.YAW] = (float) x[1];
		r[a + FolkRig.BEND] = (float) Math.max(-2.4, Math.min(0.0, x[2]));
	}

	// ---------------------------------------------------------------- sixty-nine

	private static float[] underAt(float scale, float shift, float head) {
		float[] r = FolkRig.stand();
		r[FolkRig.TILT] = 90f;
		FolkPose.legs(r, 0f, 0f, 0.1f);
		FolkPose.look(r, head);
		r[FolkRig.HEAD_DZ] = -2f;
		// The hands up to her hips
		FolkPose.arms(r, -1.25f, -0.5f, 0.3f, 0.1f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.ground(r, scale);
		return r;
	}

	/** He lies on his back as for the others, his sex at the same place along him. */
	private static float[] under(float scale, float head) {
		double reach = FolkPose.sex(underAt(scale, 0f, head), scale, 1)[1];
		return underAt(scale, (float) (reach - FolkPose.LYING_REACH), head);
	}

	/** What was worked out for the man beneath, for each size and sex over him, and for the direction of a hand's stroke: working them out takes thousands of sums. */
	private static final java.util.Map<Boolean, double[][]> UNDER = new java.util.concurrent.ConcurrentHashMap<>();
	private static final java.util.Map<Long, float[]> SOLVED = new java.util.concurrent.ConcurrentHashMap<>();
	private static volatile double[] direction;

	/** The man beneath: where his mouth is, and the middle of his sex, each as height and how far before him. */
	public static double[][] underPoints(boolean back) {
		return UNDER.computeIfAbsent(back, b -> workedUnder(b));
	}

	private static double[][] workedUnder(boolean back) {
		float[] him = under(FolkPose.MAN, back ? UNDER_HEAD_BACK : UNDER_HEAD);
		return new double[][] {FolkPose.mouth(him, FolkPose.MAN), FolkPose.sex(him, FolkPose.MAN, 1)};
	}

	/** Where along a man's sex a mouth is as he squats over it: toward its root, which is where it comes to be there. */
	public static final double ROOT = 0.5;

	/** The part of the one over that meets his mouth: a woman's crotch, or a man's sex. */
	public static double[] meets(float[] rig, float scale, boolean man) {
		return meets(rig, scale, man, Size.AVERAGE);
	}

	public static double[] meets(float[] rig, float scale, boolean man, Size size) {
		return man ? FolkPose.sex(rig, scale, ROOT, FolkPose.ERECT, size) : FolkPose.crotch(rig, scale);
	}

	private static float[] overAt(float scale, float thigh, float lean, float head, float elbow, float shift) {
		float[] r = FolkRig.stand();
		// Squatting over his face, her feet to either side of his head
		FolkPose.legs(r, thigh, -thigh, SIXTY_APART);
		FolkPose.lean(r, lean);
		FolkPose.look(r, head);
		FolkPose.arms(r, -lean, elbow, 0.1f, 0.15f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.groundLegs(r, scale);
		return r;
	}

	/** The thigh, the lean, the head and the elbow of one over him whose mouth is at his sex and whose own is at his mouth. */
	private static float[] overSolved(float scale, boolean man) {
		return SOLVED.computeIfAbsent((long) Math.round(scale * 4096) << 1 | (man ? 1 : 0), k -> solveOver(scale, man)).clone();
	}

	private static float[] solveOver(float scale, boolean man) {
		double[][] him = underPoints(false);
		java.util.function.Function<double[], double[]> gap = v -> {
			float[] r = overAt(scale, (float) v[0], (float) v[1], (float) v[2], 0f, 0f);
			double[] meet = meets(r, scale, man);
			double[] mouth = FolkPose.mouth(r, scale);
			return new double[] {meet[0] - him[0][0], mouth[0] - him[1][0], (mouth[1] - meet[1]) - (him[1][1] - him[0][1])};
		};
		// The joints that do it are not found from one start for every size: the nearest of a few is taken
		double[] x = null;
		double worst = Double.MAX_VALUE;
		for (double[] start : new double[][] {{-0.45, 1.8, 1.95}, {-0.05, 1.85, 1.85}, {-0.25, 1.8, 1.8}, {0.0, 1.9, 1.4}}) {
			double[] found = FolkPose.newton(gap, start);
			double off = 0;
			for (double d : gap.apply(found)) {
				off = Math.max(off, Math.abs(d));
			}
			if (off < worst) {
				worst = off;
				x = found;
			}
		}
		double[] solved = x;
		// The hands on the ground beside him
		float elbow = FolkPose.bisect(b -> FolkRig.lowest(overAt(scale, (float) solved[0], (float) solved[1], (float) solved[2], (float) b, 0f), scale, FolkRig.R_ARM, FolkRig.R_LEG), -2.4, 0.0);
		return new float[] {(float) solved[0], (float) solved[1], (float) solved[2], elbow};
	}

	/** How far before him one over a man on his back is put: the part of them that meets his mouth is at it. */
	public static double sixtyApart(float scale, boolean man) {
		float[] s = overSolved(scale, man);
		return underPoints(false)[0][1] - meets(overAt(scale, s[0], s[1], s[2], s[3], 0f), scale, man)[1];
	}


	private static float[] over(float scale, float beat, boolean man) {
		float[] s = overSolved(scale, man);
		return overAt(scale, s[0], s[1], s[2], s[3], SIXTY_ROCK * beat);
	}

	// ---------------------------------------------------------------- a hand

	/** The one a hand is put to: standing, the knees bent to the height of the hand, and put so that the sex is where it is to be. */
	private static float[] standOnAt(float scale, float beat, float bend, float shift) {
		float[] r = FolkRig.stand();
		FolkPose.legs(r, -bend, 2f * bend, 0.1f);
		r[FolkRig.HIP_P] = -0.03f;
		FolkPose.look(r, 0.55f + 0.05f * beat);
		// The hands light on the shoulders of the one who kneels
		FolkPose.arms(r, -0.6f, -0.7f, 0.1f, 0.12f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.ground(r, scale);
		return r;
	}

	private static double[] touched(float[] r, float scale, boolean man) {
		return man ? FolkPose.sex(r, scale, 1) : FolkPose.crotch(r, scale);
	}

	private static float[] standOn(float scale, float beat, boolean man) {
		float height = man ? HIM_HEIGHT : HER_HEIGHT;
		float bend = FolkPose.bisect(b -> touched(standOnAt(scale, 0f, (float) b, 0f), scale, man)[0] - height, 0.0, 1.3);
		double reach = touched(standOnAt(scale, 0f, bend, 0f), scale, man)[1];
		return standOnAt(scale, beat, bend, (float) (reach - (man ? HIM_REACH : HER_REACH)));
	}

	/** How far before a man's sex, or a woman's crotch, one who kneels puts a hand: along what it strokes, as height and forward. */
	public static double[] strokeDirection(boolean man) {
		if (!man) {
			return new double[] {0.6, 0.8};
		}
		double[] known = direction;
		if (known == null) {
			float[] him = standOn(FolkPose.MAN, 0f, true);
			double[] root = FolkPose.sex(him, FolkPose.MAN, 0.2);
			double[] tip = FolkPose.sex(him, FolkPose.MAN, 1.8);
			double length = Math.hypot(tip[0] - root[0], tip[1] - root[1]);
			known = new double[] {(tip[0] - root[0]) / length, (tip[1] - root[1]) / length};
			direction = known;
		}
		return known.clone();
	}

	/** How far apart the two of a hand's act stand, the one kneeling facing the one standing. */
	public static double handApart(boolean man) {
		return (man ? HIM_REACH : HER_REACH) + HAND_BEFORE;
	}

	private static float[] kneelOn(float scale, float beat, boolean man) {
		float[] r = FolkRig.stand();
		FolkPose.legs(r, -0.2f, FolkPose.shinBack(-0.2f), 0.2f);
		FolkPose.lean(r, man ? 0.12f : 0.4f);
		FolkPose.look(r, 0.5f);
		// The left hand rests on a thigh of its own; the right is put to the one stood to
		FolkPose.arms(r, -0.3f, -0.8f, 0.15f, 0.12f);
		FolkRig.ground(r, scale);
		double[] along = strokeDirection(man);
		double stroke = STROKE * beat;
		reachOne(r, scale, 0, (man ? HIM_HEIGHT : HER_HEIGHT) + along[0] * stroke, HAND_BEFORE - along[1] * stroke, 0.0);
		return r;
	}

	// ---------------------------------------------------------------- water

	private static float[] straddleAt(float scale, boolean man) {
		float[] r = FolkRig.stand();
		if (man) {
			FolkPose.legs(r, -0.6f, 1.2f, 0.45f);
			FolkPose.lean(r, 0.7f);
			FolkPose.look(r, 0.7f);
			FolkPose.arms(r, -0.3f, -0.6f, 0.2f, 0.15f);
		} else {
			// Squatting low, her knees out, her hands on them
			FolkPose.legs(r, -0.85f, 1.7f, 0.55f);
			FolkPose.lean(r, 0.25f);
			FolkPose.look(r, 0.8f);
			FolkPose.arms(r, -0.55f, -0.3f, 0.35f, 0.1f);
		}
		FolkRig.ground(r, scale);
		return r;
	}

	/** The part of the one over that the water leaves: a man's sex at its tip, or a woman's crotch. */
	public static double[] spout(float[] rig, float scale, boolean man) {
		return spout(rig, scale, man, Size.AVERAGE);
	}

	public static double[] spout(float[] rig, float scale, boolean man, Size size) {
		return man ? FolkPose.sex(rig, scale, 2, HELD, size) : FolkPose.crotch(rig, scale);
	}

	private static float[] straddle(float scale, boolean man) {
		float[] r = straddleAt(scale, man);
		if (man) {
			// Held in his hand, which goes with it
			double[] mid = FolkPose.sex(r, scale, 0.7, HELD);
			reachOne(r, scale, 0, mid[0], mid[1], mid[2]);
		}
		return r;
	}

	// ---------------------------------------------------------------- the climax

	/** Whether a pose has a mouth at the other's sex, which a body must not be moved from. */
	public static boolean mouthful(int pose) {
		return pose == Intimacy.KNEEL || pose == Intimacy.KNEEL_LOW || pose == Intimacy.SIXTY_UNDER || pose == Intimacy.SIXTY_UNDER_BACK
				|| pose == Intimacy.SIXTY_OVER || pose == Intimacy.SIXTY_OVER_MAN;
	}

	/**
	 * One who climaxes: the back arched, the head thrown back, the arms drawn in, and the shudder of it. Where a mouth is
	 * at the other's sex only the shudder is kept, for the two to stay together.
	 */
	public static float[] tensed(float[] rig, int pose, float tension, float shudder) {
		if (tension <= 0f) {
			return rig;
		}
		float[] r = rig.clone();
		r[FolkRig.LIFT_Y] += 0.008f * shudder;
		if (mouthful(pose)) {
			return r;
		}
		if (CarActs.her(pose)) {
			// Her hands stay on the bonnet: her head goes back and her hips shudder
			r[FolkRig.HEAD_P] -= 0.3f * tension;
			r[FolkRig.HEAD_R] += 0.1f * shudder;
			return r;
		}
		// Standing or kneeling the chest goes back; on the back the chest comes up off the ground
		boolean lying = r[FolkRig.TILT] > 45f;
		r[FolkRig.WAIST_P] += (lying ? 0.03f : -0.2f) * tension;
		r[FolkRig.HEAD_P] -= (lying ? 0.25f : 0.3f) * tension;
		r[FolkRig.HEAD_R] += 0.1f * shudder;
		for (int side = 0; !lying && side < 2; side++) {
			r[FolkRig.arm(side, FolkRig.BEND)] -= 0.3f * tension;
		}
		return r;
	}

	// ---------------------------------------------------------------- where the water and the rest land

	/** The front of the chest, where what is made falls on one lying: how high, how far before them and to the left. */
	public static double[] chest(float[] rig, float scale) {
		return FolkRig.scene(rig, scale, FolkRig.BODY, 0, 4, -2);
	}

	/** How far before one lying on her back the front of her chest is, as she is drawn at this size. */
	public static double lyingChest(float scale) {
		return chest(FolkPose.rig(Intimacy.LYING, 0f, scale), scale)[1];
	}

	/** How far before one who stands over one lying the other is put, for the water to fall on the chest: the other's chest is this far before it. */
	public static double waterOnApart(double lyingChest, float scale) {
		return spout(straddle(scale, true), scale, true)[1] - lyingChest;
	}

	/** And for one standing or squatting over the man lying at the origin: how far before him she is put, her water falling on his chest. */
	public static double waterFromApart(float scale, boolean man) {
		return lyingChest(FolkPose.MAN) - spout(straddle(scale, man), scale, man)[1];
	}

	/** The belly, where what a man spills goes. */
	public static double[] belly(float[] rig, float scale) {
		return FolkRig.scene(rig, scale, FolkRig.BODY, 0, 7, -2);
	}

	/** The small of the back of one on all fours. */
	public static double[] back(float[] rig, float scale) {
		return FolkRig.scene(rig, scale, FolkRig.PELVIS, 0, 1, 2);
	}
}
