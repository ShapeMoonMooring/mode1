package dev.golfgti.village;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The poses of a scene on the bonnet of a car: one bent over it, the hands flat on it, and the other standing close
 * behind, knees bent to bring the sex to her height. Worked out on the joints of {@link FolkRig} like those of
 * {@link FolkActs}. The pose of the one bent over carries the height of the bonnet in its id, in steps of
 * {@link #STEP}, so that the fits hold for every car there is without a number besides the pose to be sent.
 */
public final class CarActs {
	/** How many heights of bonnet there are, the lowest and the step between them, in blocks. */
	public static final int LEVELS = 8;
	public static final float LOW = 0.70f, STEP = 0.05f;
	/** Where the crotch of the one bent over is, whoever she is and however high the bonnet: the one standing is brought to it. */
	public static final float CROTCH = 0.64f;
	/** How far before the feet of the one bent over her hands are, on the bonnet. */
	public static final float HANDS_BEFORE = 0.72f;
	/** How far back of the nose of the car her hands are, on the bonnet. */
	public static final float HANDS_BACK = 0.30f;
	/** How far apart the hands are. */
	private static final float HANDS_APART = 0.17f;
	/** How far the two rock with the stroke: together, as the others of {@link Intimacy#KNEEL_BEHIND} do. */
	private static final float ROCK = 0.02f;

	private static final Map<Long, double[]> SOLVED = new ConcurrentHashMap<>();

	private CarActs() {
	}

	public static float height(int level) {
		return LOW + STEP * level;
	}

	/** The level of the bonnet of this height, or -1 where it is lower or higher than there are poses for. */
	public static int level(double height) {
		int level = (int) Math.round((height - LOW) / STEP);
		return level < 0 || level >= LEVELS ? -1 : level;
	}

	public static boolean her(int pose) {
		return pose >= Intimacy.BONNET_HER && pose < Intimacy.BONNET_HER + LEVELS;
	}

	public static boolean him(int pose) {
		return pose == Intimacy.BONNET_HIM;
	}

	public static boolean any(int pose) {
		return her(pose) || him(pose);
	}

	static float[] work(int pose, float beat, float scale) {
		if (her(pose)) {
			double[] s = herSolved(scale, pose - Intimacy.BONNET_HER);
			return herAt(scale, (float) s[3], (float) s[0], (float) s[1], (float) s[2], -ROCK * beat);
		}
		double squat = himSolved(scale);
		return himAt(scale, (float) squat, beat);
	}

	// ---------------------------------------------------------------- bent over

	/** How far she leans: the lower the bonnet the further over it she is. */
	static float lean(int level) {
		return 1.2f - 1.9f * (height(level) - LOW);
	}

	private static float[] herAt(float scale, float lean, float squat, float arm, float elbow, float shift) {
		float[] r = FolkRig.stand();
		FolkPose.legs(r, -squat, 2f * squat, 0.12f);
		FolkPose.lean(r, lean);
		FolkPose.look(r, 0.25f);
		FolkPose.arms(r, arm, elbow, HANDS_APART / 2f, 0.06f);
		r[FolkRig.LIFT_Z] = shift;
		FolkRig.ground(r, scale);
		return r;
	}

	/** The bend of her knees, and the pitch and the elbow of her arms, for her forearms flat on a bonnet of this level, her hands before her and her crotch where it is to be. */
	private static double[] herSolved(float scale, int level) {
		return SOLVED.computeIfAbsent((long) Math.round(scale * 4096) << 8 | level, key -> {
			double height = height(level);
			float lean = lean(level);
			// On a low bonnet the upper arm is the lower of the two, and lies on it too
			int low = level <= 7 ? FolkRig.R_ARM : FolkRig.R_FORE;
			Function<double[], double[]> gap = v -> {
				float[] r = herAt(scale, lean, (float) v[0], (float) v[1], (float) v[2], 0f);
				double[] hand = FolkPose.hand(r, scale, 0);
				// The arm lies on the bonnet, the elbow no lower than the hand: the lowest of it is at its height
				return new double[] {FolkRig.lowest(r, scale, low, FolkRig.L_ARM) - height - 0.01, hand[1] - HANDS_BEFORE, FolkPose.crotch(r, scale)[0] - CROTCH};
			};
			double[] best = null;
			double worst = Double.MAX_VALUE;
			for (double squat : new double[] {0.1, 0.5}) {
				for (double arm : new double[] {-lean - 0.4, -lean - 1.0, -lean + 0.2}) {
					for (double elbow : new double[] {-0.2, -0.8}) {
						double[] found = FolkPose.newton(gap, new double[] {squat, arm, elbow});
						double off = 0;
						for (double d : gap.apply(found)) {
							off = Math.max(off, Math.abs(d));
						}
						if (found[0] >= -0.05 && found[0] <= 1.4 && found[2] <= 0.0 && found[2] >= -2.4 && off < worst) {
							worst = off;
							best = found;
						}
					}
				}
			}
			return best != null ? new double[] {best[0], best[1], best[2], lean} : new double[] {0.2, -lean - 0.5, -0.3, lean};
		});
	}

	// ---------------------------------------------------------------- standing behind

	private static float[] himAt(float scale, float squat, float beat) {
		float[] r = FolkRig.stand();
		FolkPose.legs(r, -squat, 2f * squat, 0.1f);
		r[FolkRig.HIP_P] = -0.04f + 0.03f * beat;
		FolkPose.look(r, 0.4f);
		FolkPose.arms(r, -0.9f, -0.5f, 0.2f, 0.1f);
		r[FolkRig.LIFT_Z] = -ROCK * beat;
		FolkRig.ground(r, scale);
		return r;
	}

	/** How far he bends his knees for the tip of his sex to be at {@link #CROTCH}. */
	private static double himSolved(float scale) {
		return SOLVED.computeIfAbsent((long) Math.round(scale * 4096) << 8 | 255, key -> new double[] {FolkPose.bisect(
				s -> FolkPose.sex(himAt(scale, (float) s, 0f), scale, 2, FolkPose.ERECT)[0] - CROTCH, 0.0, 1.4)})[0];
	}

	// ---------------------------------------------------------------- where things are

	/** Where she is touching the bonnet: the middle of her hands, as height, how far before her and across. */
	public static double[] hands(int pose, float beat, float scale) {
		float[] r = FolkPose.rig(pose, beat, scale);
		double[] one = FolkPose.hand(r, scale, 0);
		double[] two = FolkPose.hand(r, scale, 1);
		return new double[] {(one[0] + two[0]) / 2, (one[1] + two[1]) / 2, (one[2] + two[2]) / 2};
	}

	/** How far before him she is put, bent over: the tip of his sex at her crotch. */
	public static double apart(float scale, int level, Size size) {
		float[] him = FolkPose.rig(Intimacy.BONNET_HIM, 0f, FolkPose.MAN);
		float[] her = FolkPose.rig(Intimacy.BONNET_HER + level, 0f, scale);
		return FolkPose.sex(him, FolkPose.MAN, 2, FolkPose.ERECT, size)[1] - FolkPose.crotch(her, scale)[1];
	}
}
