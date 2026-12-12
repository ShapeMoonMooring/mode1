package dev.golfgti.village;

import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;

/**
 * How the people of the villages lie in each pose of {@link Intimacy}, worked out on the joints of {@link FolkRig} so
 * that the two of a scene meet where the scene says they do. A figure is posed to the size it is drawn at: the same
 * pose of a taller one leans a little less, and the places the others are brought to ({@link SceneFit}) do not move.
 */
public final class FolkPose {
	/** How big a man, a woman and an elder are drawn, as CitizenRenderer has it. */
	public static final float MAN = 0.9375f, WOMAN = MAN * 0.97f, ELDER = MAN * 0.95f;
	/** Where the middle of a man's sex is when he stands, as the others are brought to it: how high and how far before him. */
	public static final float HIS_HEIGHT = SceneFit.HIS_HEIGHT, HIS_REACH = SceneFit.HIS_REACH;
	/** How far the stroke goes at most. */
	private static final float DEEP = 1.25f;
	/** His mouth when he kneels and bows to a woman standing: how high and how far before him. */
	public static final float LOW_HEIGHT = 0.679f, LOW_REACH = 0.855f;
	/** His sex, kneeling behind a woman on all fours: the middle of it. */
	public static final float BEHIND_HEIGHT = 0.363f, BEHIND_REACH = 0.163f;
	/** On all fours: her crotch. */
	public static final float BENT_HEIGHT = 0.384f, BENT_REACH = 0.008f;

	/** A point of the pelvis: the crotch of one standing. */
	private static final double[] CROTCH = {0, FolkRig.PELVIS_DEPTH, -1};
	private static final double[] MOUTH = {0, -1.5, -4};
	private static final float HALF_PI = (float) (Math.PI / 2);
	/** The share of a lean forward taken at the hips and at the waist. */
	private static final float HIP_SHARE = 0.6f, WAIST_SHARE = 0.4f;
	/** A man's sex as CitizenModel hangs it from the pelvis, and the turn of it when he is roused. */
	private static final double SEX_Y = 3.1, SEX_Z = -2;
	public static final float ERECT = -1.9f, HANGING = 0.2f;

	private FolkPose() {
	}

	public static float scale(boolean female, boolean elder) {
		return elder ? ELDER : female ? WOMAN : MAN;
	}

	// ---------------------------------------------------------------- where things are

	/** The mouth, as height, how far before the figure and how far to its left. */
	public static double[] mouth(float[] rig, float scale) {
		return FolkRig.scene(rig, scale, FolkRig.HEAD, MOUTH[0], MOUTH[1], MOUTH[2]);
	}

	public static double[] crotch(float[] rig, float scale) {
		return FolkRig.scene(rig, scale, FolkRig.PELVIS, CROTCH[0], CROTCH[1], CROTCH[2]);
	}

	/** Along a man's sex when he is roused: 0 at its root, 1 at its middle, 2 at its tip. */
	public static double[] sex(float[] rig, float scale, double along) {
		return sex(rig, scale, along, ERECT);
	}

	/** The same of a sex turned by this much: held out before him to make water, say. */
	public static double[] sex(float[] rig, float scale, double along, double turn) {
		return sex(rig, scale, along, turn, Size.AVERAGE);
	}

	/** The same of a man's sex of this size: its middle is where it is at every size. */
	public static double[] sex(float[] rig, float scale, double along, double turn, Size size) {
		along = size.along(along);
		double y = along * Math.cos(turn) + 0.5 * Math.sin(turn);
		double z = along * Math.sin(turn) - 0.5 * Math.cos(turn);
		return FolkRig.scene(rig, scale, FolkRig.PELVIS, 0, SEX_Y + y, SEX_Z + z);
	}

	/** The end of a forearm, where a hand is. */
	public static double[] hand(float[] rig, float scale, int side) {
		return FolkRig.scene(rig, scale, side == 0 ? FolkRig.R_FORE : FolkRig.L_FORE, 0, FolkRig.FOREARM - 0.5, 0);
	}

	/** The bottom of a shin, and the middle of the knee. */
	public static double[] foot(float[] rig, float scale, int side) {
		return FolkRig.scene(rig, scale, side == 0 ? FolkRig.R_SHIN : FolkRig.L_SHIN, 0, FolkRig.SHIN, 0);
	}

	public static double[] knee(float[] rig, float scale, int side) {
		return FolkRig.scene(rig, scale, side == 0 ? FolkRig.R_SHIN : FolkRig.L_SHIN, 0, 0, 0);
	}

	// ---------------------------------------------------------------- small helpers

	static void legs(float[] r, float thigh, float knee, float apart) {
		r[FolkRig.leg(0, FolkRig.PITCH)] = thigh;
		r[FolkRig.leg(1, FolkRig.PITCH)] = thigh;
		r[FolkRig.leg(0, FolkRig.BEND)] = knee;
		r[FolkRig.leg(1, FolkRig.BEND)] = knee;
		r[FolkRig.leg(0, FolkRig.ROLL)] = apart;
		r[FolkRig.leg(1, FolkRig.ROLL)] = -apart;
	}

	static void arms(float[] r, float pitch, float elbow, float yaw, float roll) {
		for (int side = 0; side < 2; side++) {
			float sign = side == 0 ? 1f : -1f;
			r[FolkRig.arm(side, FolkRig.PITCH)] = pitch;
			r[FolkRig.arm(side, FolkRig.BEND)] = elbow;
			r[FolkRig.arm(side, FolkRig.YAW)] = -sign * yaw;
			r[FolkRig.arm(side, FolkRig.ROLL)] = sign * roll;
		}
	}

	static void lean(float[] r, float total) {
		r[FolkRig.HIP_P] = HIP_SHARE * total;
		r[FolkRig.WAIST_P] = WAIST_SHARE * total;
	}

	/** Sets the head to look at this turn, whatever the chest is at. */
	static void look(float[] r, float pitch) {
		r[FolkRig.HEAD_P] = pitch - r[FolkRig.HIP_P] - r[FolkRig.WAIST_P];
	}

	/** The shin of one kneeling lies flat behind the knee. */
	static float shinBack(float thigh) {
		return HALF_PI - thigh;
	}

	/** The zero of a function that has one between these, or the end of them it is nearer zero at. */
	static float bisect(DoubleUnaryOperator f, double lo, double hi) {
		double flo = f.applyAsDouble(lo);
		double fhi = f.applyAsDouble(hi);
		if ((flo > 0) == (fhi > 0)) {
			return (float) (Math.abs(flo) < Math.abs(fhi) ? lo : hi);
		}
		for (int i = 0; i < 40; i++) {
			double mid = (lo + hi) / 2;
			double fm = f.applyAsDouble(mid);
			if ((fm > 0) == (flo > 0)) {
				lo = mid;
				flo = fm;
			} else {
				hi = mid;
			}
		}
		return (float) ((lo + hi) / 2);
	}

	/** Solves the unknowns that bring the residuals to nothing, by Newton's method with the slopes found by trial. */
	static double[] newton(Function<double[], double[]> residual, double[] start) {
		int n = start.length;
		double[] x = start.clone();
		for (int round = 0; round < 30; round++) {
			double[] f = residual.apply(x);
			double worst = 0;
			for (double v : f) {
				worst = Math.max(worst, Math.abs(v));
			}
			if (worst < 1e-5) {
				break;
			}
			double[][] a = new double[n][n + 1];
			for (int j = 0; j < n; j++) {
				double[] y = x.clone();
				y[j] += 1e-4;
				double[] g = residual.apply(y);
				for (int i = 0; i < n; i++) {
					a[i][j] = (g[i] - f[i]) / 1e-4;
				}
			}
			for (int i = 0; i < n; i++) {
				a[i][n] = -f[i];
			}
			for (int i = 0; i < n; i++) {
				int pivot = i;
				for (int k = i + 1; k < n; k++) {
					if (Math.abs(a[k][i]) > Math.abs(a[pivot][i])) {
						pivot = k;
					}
				}
				double[] swap = a[i];
				a[i] = a[pivot];
				a[pivot] = swap;
				if (Math.abs(a[i][i]) < 1e-12) {
					return x;
				}
				for (int k = i + 1; k < n; k++) {
					double m = a[k][i] / a[i][i];
					for (int j = i; j <= n; j++) {
						a[k][j] -= m * a[i][j];
					}
				}
			}
			double[] step = new double[n];
			for (int i = n - 1; i >= 0; i--) {
				double v = a[i][n];
				for (int j = i + 1; j < n; j++) {
					v -= a[i][j] * step[j];
				}
				step[i] = v / a[i][i];
			}
			for (int i = 0; i < n; i++) {
				// A joint is moved no more than a radian at a time
				x[i] += Math.max(-1, Math.min(1, step[i]));
			}
		}
		return x;
	}

	/** Reaches both hands, the pitch and the elbow of the arms, to a point: how high and how far before the figure. */
	private static void reach(float[] r, float scale, double up, double before) {
		double[] x = newton(v -> {
			float[] t = FolkRig.copy(r);
			arms(t, (float) v[0], (float) v[1], -r[FolkRig.arm(0, FolkRig.YAW)], r[FolkRig.arm(0, FolkRig.ROLL)]);
			double[] h = hand(t, scale, 0);
			return new double[] {h[0] - up, h[1] - before};
		}, new double[] {r[FolkRig.arm(0, FolkRig.PITCH)], Math.min(r[FolkRig.arm(0, FolkRig.BEND)], -0.3)});
		arms(r, (float) x[0], (float) Math.max(-2.4, Math.min(0.0, x[1])), -r[FolkRig.arm(0, FolkRig.YAW)], r[FolkRig.arm(0, FolkRig.ROLL)]);
	}

	// ---------------------------------------------------------------- the poses

	/** The poses worked out, by pose, size and moment of the stroke in sixty-fourths: working one out takes a few thousand sums. */
	private static final java.util.Map<Long, float[]> WORKED = new java.util.concurrent.ConcurrentHashMap<>();

	/** How a pose lies at this moment of the stroke, -1 to 1 (or a quarter further, where it deepens as it is finished), drawn at this size. */
	public static float[] rig(int pose, float beat, float scale) {
		long key = (long) pose << 40 | (long) Math.round(scale * 4096) << 16 | Math.round(Math.max(-DEEP, Math.min(DEEP, beat)) * 64) + 80;
		return WORKED.computeIfAbsent(key, k -> work(pose, Math.round(Math.max(-DEEP, Math.min(DEEP, beat)) * 64) / 64f, scale)).clone();
	}

	private static float[] work(int pose, float beat, float scale) {
		return switch (pose) {
			case Intimacy.KNEEL -> kneel(scale, beat);
			case Intimacy.KNEEL_LOW -> kneelLow(scale, beat);
			case Intimacy.KNEEL_BEHIND -> kneelBehind(scale, beat);
			case Intimacy.STAND -> stand(scale, beat);
			case Intimacy.RECEIVE -> receive(scale, beat);
			case Intimacy.BENT -> bent(scale, beat);
			case Intimacy.LYING -> lying(scale, beat);
			case Intimacy.ASTRIDE -> astride(scale, beat);
			case Intimacy.OVER -> over(scale, beat);
			case Intimacy.SPREAD -> spread(scale, beat);
			case Intimacy.ASLEEP -> asleep(scale);
			case Intimacy.KISS -> kiss(scale, beat);
			case Intimacy.HAND_RIGHT -> hands(0, scale, beat);
			case Intimacy.HAND_LEFT -> hands(1, scale, beat);
			default -> FolkActs.work(pose, beat, scale);
		};
	}

	/** How far before one standing over a man kneeling to her, her crotch is: where his mouth meets it. */
	public static double crotchReach(float scale) {
		return crotch(receiveAt(scale, 0f), scale)[1];
	}

	private static float[] kneelAt(float scale, float beat, float lean) {
		float[] r = FolkRig.stand();
		legs(r, -0.3f, shinBack(-0.3f), 0.18f);
		lean(r, lean);
		look(r, 0.5f + 0.08f * beat);
		arms(r, -1.0f - lean, -0.5f, 0.2f, 0.1f);
		r[FolkRig.LIFT_Z] = 0.04f * beat;
		FolkRig.ground(r, scale);
		return r;
	}

	/** How far one kneeling to a man leans forward for her mouth to be at his sex. */
	public static float kneelLean(float scale) {
		return bisect(lean -> mouth(kneelAt(scale, 0f, (float) lean), scale)[0] - HIS_HEIGHT, 0, 1.5);
	}

	/** How far before him one kneeling to a man is put: her mouth is at his sex. */
	public static double oralApart(float scale) {
		return HIS_REACH + mouth(kneelAt(scale, 0f, kneelLean(scale)), scale)[1];
	}

	private static float[] kneel(float scale, float beat) {
		float[] r = kneelAt(scale, beat, kneelLean(scale));
		// Her hands on his thighs
		reach(r, scale, 0.64, oralApart(scale) - 0.1);
		return r;
	}

	private static float[] kneelLowAt(float scale, float beat, float lean, float back) {
		float[] r = FolkRig.stand();
		legs(r, -1.1f, shinBack(-1.1f), 0.2f);
		lean(r, lean);
		r[FolkRig.HIP_DZ] = back;
		look(r, -0.45f + 0.08f * beat);
		arms(r, -1.2f - lean, -0.4f, 0.25f, 0.1f);
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] kneelLow(float scale, float beat) {
		float lean = bisect(l -> mouth(kneelLowAt(scale, 0f, (float) l, 0f), scale)[0] - LOW_HEIGHT, 0, 1.5);
		double reach = mouth(kneelLowAt(scale, 0f, lean, 0f), scale)[1];
		float[] r = kneelLowAt(scale, beat, lean, (float) ((reach - LOW_REACH) * 16 / scale));
		// His hands on her hips
		reach(r, scale, 0.62, LOW_REACH - 0.03);
		return r;
	}

	private static float[] kneelBehindAt(float scale, float beat, float thigh, float shift) {
		float[] r = FolkRig.stand();
		legs(r, thigh, shinBack(thigh), 0.6f);
		lean(r, 0.2f);
		look(r, 0.3f);
		arms(r, -0.9f, -0.5f, 0.15f, 0.1f);
		r[FolkRig.LIFT_Z] = shift - 0.05f * beat;
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] kneelBehind(float scale, float beat) {
		float thigh = bisect(t -> sex(kneelBehindAt(scale, 0f, (float) t, 0f), scale, 1)[0] - BEHIND_HEIGHT, -1.45, -0.1);
		double reach = sex(kneelBehindAt(scale, 0f, thigh, 0f), scale, 1)[1];
		float[] r = kneelBehindAt(scale, beat, thigh, (float) (reach - BEHIND_REACH));
		// His hands on her hips
		reach(r, scale, BENT_HEIGHT + 0.09, 0.22);
		return r;
	}

	private static float[] standAt(float scale, float beat, float shift, float thrust) {
		float[] r = FolkRig.stand();
		legs(r, 0f, 0f, 0.05f);
		r[FolkRig.HIP_P] = -0.04f + 0.03f * beat;
		look(r, 0.4f);
		arms(r, -0.5f, -0.8f, 0.1f, 0.12f);
		r[FolkRig.LIFT_Z] = shift - 0.04f * beat * thrust;
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] receiveAt(float scale, float beat) {
		float[] r = FolkRig.stand();
		legs(r, 0f, 0f, 0.07f);
		r[FolkRig.HIP_P] = -0.03f + 0.03f * beat;
		look(r, 0.45f - 0.04f * beat);
		arms(r, -0.5f, -0.8f, 0.1f, 0.12f);
		FolkRig.ground(r, scale);
		return r;
	}

	/** Standing over one who kneels to her, her own hips still and her hands on his head. */
	private static float[] receive(float scale, float beat) {
		float[] r = receiveAt(scale, beat);
		reach(r, scale, 0.78, 0.27);
		return r;
	}

	private static float[] stand(float scale, float beat) {
		double reach = sex(standAt(scale, 0f, 0f, 1f), scale, 1)[1];
		// The tilt of his hips carries his sex a little too; the thrust is what is left to make a stroke of exactly the old length
		double tilt = sex(standAt(scale, 1f, 0f, 1f), scale, 1)[1] - reach - 0.04;
		float[] r = standAt(scale, beat, (float) (reach - HIS_REACH), (float) ((0.04 - tilt) / 0.04));
		// Hands to the head of the one at its feet, whoever she is
		reach(r, scale, 0.83, 0.31);
		return r;
	}

	private static float[] bentAt(float scale, float beat, float thigh, float shift, float waist) {
		float[] r = FolkRig.stand();
		legs(r, thigh, shinBack(thigh), 0.4f);
		r[FolkRig.HIP_P] = 1.25f;
		r[FolkRig.WAIST_P] = waist;
		look(r, -0.5f + 0.06f * beat);
		// Arms straight down from the shoulders to the ground
		arms(r, -(r[FolkRig.HIP_P] + waist), 0f, 0.05f, 0.08f);
		r[FolkRig.LIFT_Z] = shift - 0.04f * beat;
		FolkRig.groundLegs(r, scale);
		return r;
	}

	private static float[] bent(float scale, float beat) {
		float thigh = bisect(t -> crotch(bentAt(scale, 0f, (float) t, 0f, 0f), scale)[0] - BENT_HEIGHT, -0.9, 0.5);
		// The back is held at the slope that brings the shoulders to the height of an arm
		float waist = bisect(w -> FolkRig.lowest(bentAt(scale, 0f, thigh, 0f, (float) w), scale, FolkRig.R_ARM, FolkRig.R_LEG), -0.3, 0.6);
		double reach = crotch(bentAt(scale, 0f, thigh, 0f, waist), scale)[1];
		return bentAt(scale, beat, thigh, (float) (reach - BENT_REACH), waist);
	}

	/** On his back: the middle of his sex, how far before him. The one astride him moves along it as she rises and sinks. */
	public static final float LYING_REACH = -0.063f;
	/** Her knees apart as she kneels astride him, the thighs turned out by this much. */
	public static final float ASTRIDE_APART = 0.85f;

	private static float[] lyingAt(float scale, float shift) {
		float[] r = FolkRig.stand();
		r[FolkRig.TILT] = 90f;
		legs(r, 0f, 0f, 0.1f);
		look(r, 0.5f);
		r[FolkRig.HEAD_DZ] = -2f;
		arms(r, -0.35f, -0.2f, 0f, 0.1f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] lying(float scale, float beat) {
		double reach = sex(lyingAt(scale, 0f), scale, 1)[1];
		return lyingAt(scale, (float) (reach - LYING_REACH));
	}

	/** The root and the tip of the sex of a man lying under her, which she moves between. */
	public static double[][] lyingSex() {
		return lyingSex(Size.AVERAGE);
	}

	public static double[][] lyingSex(Size size) {
		float[] him = lying(MAN, 0f);
		return new double[][] {sex(him, MAN, 0, ERECT, size), sex(him, MAN, 2, ERECT, size)};
	}

	private static float[] astrideAt(float scale, float thigh, float shift, float sit) {
		float[] r = FolkRig.stand();
		legs(r, thigh, shinBack(thigh), ASTRIDE_APART);
		r[FolkRig.HIP_P] = -0.1f - 0.1f * sit;
		r[FolkRig.WAIST_P] = 0.35f + 0.1f * sit;
		look(r, 0.2f);
		arms(r, -0.9f, -0.5f, 0.15f, 0.15f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.groundLegs(r, scale);
		return r;
	}

	/** Kneeling astride him: her crotch sinks along his sex and rises, hip to the root of it and back. */
	private static float[] astride(float scale, float beat) {
		double[][] his = lyingSex();
		float sit = 0.5f + 0.5f * beat;
		double u = his[1][0] - (his[1][0] - his[0][0] - 0.02) * sit;
		float thigh = bisect(t -> crotch(astrideAt(scale, (float) t, 0f, sit), scale)[0] - u, -1.45, 0.3);
		// Along the line from the root of his sex to the tip, which she faces
		double along = (u - his[0][0]) / (his[1][0] - his[0][0]);
		double f = -(his[0][1] + (his[1][1] - his[0][1]) * along);
		double reach = crotch(astrideAt(scale, thigh, 0f, sit), scale)[1];
		float[] r = astrideAt(scale, thigh, (float) (reach - f), sit);
		// Her hands on his chest
		reach(r, scale, his[1][0] - 0.12, 0.42);
		return r;
	}

	/** He is face down over her on his arms and the toes of his feet, his sex to hers: the middle of it. */
	public static final float OVER_HEIGHT = 0.232f, OVER_REACH = -0.006f;

	private static float[] overAt(float scale, float beat, float lean, float shift) {
		float[] r = FolkRig.stand();
		r[FolkRig.HIP_P] = lean;
		legs(r, lean, 0f, 0.1f);
		look(r, -0.3f);
		// The arms down to the ground, the forearm upright and the upper arm back from it
		float upper = bisect(a -> {
			float[] t = FolkRig.copy(r);
			arms(t, (float) a - lean, -(float) a, 0.05f, 0.1f);
			FolkRig.groundLegs(t, scale);
			return FolkRig.lowest(t, scale, FolkRig.R_ARM, FolkRig.R_LEG);
		}, 0.0, 1.5);
		arms(r, upper - lean, -upper, 0.05f, 0.1f);
		r[FolkRig.LIFT_Z] = shift - 0.04f * beat;
		FolkRig.groundLegs(r, scale);
		return r;
	}

	private static float[] over(float scale, float beat) {
		float lean = bisect(l -> sex(overAt(scale, 0f, (float) l, 0f), scale, 1)[0] - OVER_HEIGHT, 0.8, 1.5);
		double reach = sex(overAt(scale, 0f, lean, 0f), scale, 1)[1];
		return overAt(scale, beat, lean, (float) (reach - OVER_REACH));
	}

	/** On her back with her knees up, the crotch of her: how high and how far before her. */
	public static final float SPREAD_HEIGHT = 0.188f, SPREAD_REACH = 0.004f;

	private static float[] spreadAt(float scale, float beat, float hips, float shift, float knee) {
		float[] r = FolkRig.stand();
		r[FolkRig.TILT] = 90f;
		r[FolkRig.HIP_P] = hips;
		legs(r, -0.85f - 0.05f * beat, knee, 0.6f);
		look(r, 0.5f);
		r[FolkRig.HEAD_DZ] = -2f;
		// The upper arms up and a little toward the feet, the forearms bent over to his shoulders
		arms(r, -1.5f, -0.45f, 0.3f, 0.1f);
		r[FolkRig.LIFT_Z] = shift + 0.04f * beat;
		FolkRig.groundTrunk(r, scale);
		return r;
	}

	private static float[] spread(float scale, float beat) {
		float hips = bisect(h -> crotch(spreadAt(scale, 0f, (float) h, 0f, 2.3f), scale)[0] - SPREAD_HEIGHT, -0.5, 0.5);
		// Her heels on the ground, and her knees up
		float knee = bisect(k -> FolkRig.lowest(spreadAt(scale, beat, hips, 0f, (float) k), scale, FolkRig.R_LEG), 1.2, 2.7);
		double reach = crotch(spreadAt(scale, 0f, hips, 0f, knee), scale)[1];
		float[] r = spreadAt(scale, beat, hips, (float) (reach - SPREAD_REACH), knee);
		return r;
	}

	/** A villager told to sit (on the ground, legs out), kneel (upright on both knees) or lie down (on its back): plain postures, not a scene's. */
	public static float[] posture(int mode, float scale) {
		float[] r = FolkRig.stand();
		switch (mode) {
			case Directing.SIT -> {
				legs(r, -1.45f, 0f, 0.12f);
				look(r, 0.1f);
				arms(r, -0.45f, -0.5f, 0.1f, 0.15f);
			}
			case Directing.KNEEL -> {
				legs(r, -0.3f, shinBack(-0.3f), 0.12f);
				look(r, 0.05f);
				arms(r, -0.35f, -0.9f, 0f, 0.1f);
			}
			case Directing.LIE -> {
				r[FolkRig.TILT] = 90f;
				legs(r, 0f, 0f, 0.08f);
				look(r, 0.2f);
				r[FolkRig.HEAD_DZ] = -2f;
				arms(r, 0.05f, 0f, 0f, 0.1f);
			}
			default -> {
				return r;
			}
		}
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] asleep(float scale) {
		float[] r = FolkRig.stand();
		r[FolkRig.TILT] = 90f;
		legs(r, 0f, 0f, 0.06f);
		look(r, 0.2f);
		r[FolkRig.HEAD_Y] = 0.5f;
		r[FolkRig.HEAD_DZ] = -2f;
		arms(r, 0.05f, 0f, 0f, 0.1f);
		FolkRig.ground(r, scale);
		return r;
	}

	/** How far before one kissing the mouth is, and how high at most. The other, not so jointed, is leant to it. */
	public static final float KISS_REACH = 0.3f, KISS_HEIGHT = 1.44f;

	private static float[] kissAt(float scale, float lean, float head, float beat) {
		float[] r = FolkRig.stand();
		lean(r, lean);
		look(r, head + 0.04f * beat);
		r[FolkRig.HEAD_R] = 0.15f;
		arms(r, -1.1f, -0.7f, 0.2f, 0.1f);
		return r;
	}

	private static float[] kiss(float scale, float beat) {
		double height = Math.min(KISS_HEIGHT, mouth(FolkRig.stand(), scale)[0]);
		double[] x = newton(v -> {
			double[] m = mouth(kissAt(scale, (float) v[0], (float) v[1], 0f), scale);
			return new double[] {m[0] - height, m[1] - KISS_REACH};
		}, new double[] {0.1, 0.1});
		float[] r = kissAt(scale, (float) x[0], (float) x[1], beat);
		FolkRig.ground(r, scale);
		// Round the other, at the waist
		reach(r, scale, 1.14, 0.55);
		return r;
	}

	/** Two walking hand in hand: one arm out to the other, the hands where the two of them meet. */
	private static float[] hands(int side, float scale, float beat) {
		float sign = side == 0 ? -1f : 1f;
		float[] r = FolkRig.stand();
		look(r, 0f);
		r[FolkRig.HEAD_Y] = -sign * 0.35f;
		int arm = FolkRig.arm(side, 0);
		r[arm + FolkRig.PITCH] = -0.15f;
		r[arm + FolkRig.BEND] = -0.2f;
		float roll = bisect(a -> {
			float[] t = FolkRig.copy(r);
			t[arm + FolkRig.ROLL] = (float) a;
			return hand(t, scale, side)[2] - sign * 0.5 * SceneFit.HANDS_APART;
		}, -0.6, 0.6);
		r[arm + FolkRig.ROLL] = roll;
		return r;
	}
}
