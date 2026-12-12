package dev.golfgti.village;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The acts at the glory hole of the restroom stall: she stands in the stall bent over at the hips, her feet on the floor,
 * her back level and her head, arms and chest through the hole in the wall in front of her, out of sight; he stands
 * behind her on his own two feet. Everything is reckoned along one line, "x", from the front face of the wall towards
 * the hole, in blocks: the point where the two meet is at {@link #CONTACT} (so before the wall, as it is negative) and
 * {@link #CROTCH} high at her sex, {@link #ANUS} at her anus, whoever she is and whatever the act. His pose is worked out so
 * that what meets her (the tip of his sex, his mouth, his hand) is at that point, and hers (by {@link DancerPose}) so that her sex
 * or her anus is, with her feet on the floor, whatever her build. Both are drawn from the one beat, so that they rock together.
 */
public final class HoleActs {
	/** His poses: the sex at her sex, at her anus, his mouth at her, his hand at her. Hers: bent over, and bent over for the second. */
	public static final int HIM = 26, ANAL_HIM = 27, MOUTH_HIM = 28, HAND_HIM = 29;
	public static final int HER = 40, ANAL_HER = 41;
	/** The acts, as they are asked for in the position panel from {@link #FIRST_POSITION} up. */
	public static final int VAGINAL = 0, ANAL = 1, MOUTH = 2, HAND = 3, ACTS = 4, FIRST_POSITION = 12;
	/** The wall (a panel flush with the stall side of its cell), and how wide and how high (from the floor) its opening is. */
	public static final double THICK = 0.125, HALF_WIDTH = 0.3125, SILL = 0.5625, TOP = 0.9375;
	/** Where they meet: how far before the face of the wall, and how high at her sex and at her anus. */
	public static final double CONTACT = -0.30;
	public static final float CROTCH = 0.73f, ANUS = 0.84f;
	/** How far before him his mouth and his hand are held to her. */
	private static final double MOUTH_REACH = 0.5, HAND_REACH = 0.55;
	/** How far the two rock with the stroke, and the slide of her model, in its units, that does it. */
	static final float ROCK = 0.01f, SLIDE = 0.16f;
	/** How far his knees are bent standing behind her: slightly. How far he leans over for his hand to reach her. */
	private static final float KNEES = 0.3f, HAND_LEAN = 0.7f, WIDE = 0.7f;

	private static final Map<Long, double[]> SOLVED = new ConcurrentHashMap<>();

	private HoleActs() {
	}

	public static boolean position(int position) {
		return position >= FIRST_POSITION && position < FIRST_POSITION + ACTS;
	}

	public static int him(int act) {
		return HIM + act;
	}

	/** Hers for the act: the same bent over for all but the second. */
	public static int her(int act) {
		return act == ANAL ? ANAL_HER : HER;
	}

	public static boolean hers(int pose) {
		return pose == HER || pose == ANAL_HER;
	}

	public static boolean his(int pose) {
		return pose >= HIM && pose < HIM + ACTS;
	}

	public static boolean any(int pose) {
		return hers(pose) || his(pose);
	}

	public static float height(int act) {
		return act == ANAL ? ANUS : CROTCH;
	}

	static float[] work(int pose, float beat, float scale) {
		if (!his(pose)) {
			return FolkRig.stand();
		}
		int act = pose - HIM;
		double[] s = solved(act, scale);
		return switch (act) {
			case MOUTH -> mouthAt(scale, (float) s[0], (float) s[1], beat);
			case HAND -> handAt(scale, beat);
			default -> sexAt(act, scale, (float) s[0], beat);
		};
	}

	// ---------------------------------------------------------------- his poses

	private static float[] base(float squat, float apart, float lean, float thrust, float beat) {
		float[] r = FolkRig.stand();
		FolkPose.legs(r, -squat, 2f * squat, apart);
		FolkPose.lean(r, lean);
		r[FolkRig.HIP_P] += thrust * 0.03f * beat;
		FolkPose.look(r, 0.2f);
		// His hands on her hips
		FolkPose.arms(r, -0.2f, -0.3f, 0.2f, 0.1f);
		r[FolkRig.LIFT_Z] = -ROCK * beat;
		return r;
	}

	/** Standing on both feet, leaning over her (or back) as far as puts the tip of his sex where the act has it; the feet wide for her sex, closer for her anus, which is higher. */
	private static float[] sexAt(int act, float scale, float lean, float beat) {
		float[] r = base(KNEES, act == ANAL ? 0.15f : WIDE, lean, 1f, beat);
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] mouthAt(float scale, float squat, float lean, float beat) {
		float[] r = base(squat, 0.25f, lean, 0f, beat);
		FolkPose.look(r, 0.5f);
		FolkRig.ground(r, scale);
		return r;
	}

	private static float[] handAt(float scale, float beat) {
		float[] r = base(KNEES, WIDE, HAND_LEAN, 0f, beat);
		FolkRig.ground(r, scale);
		FolkActs.reachOne(r, scale, 0, CROTCH, HAND_REACH + ROCK * beat, 0.0);
		return r;
	}

	private static double[] solved(int act, float scale) {
		return SOLVED.computeIfAbsent((long) Math.round(scale * 4096) << 8 | act, key -> switch (act) {
			case MOUTH -> FolkPose.newton(v -> {
				double[] mouth = FolkPose.mouth(mouthAt(scale, (float) v[0], (float) v[1], 0f), scale);
				return new double[] {mouth[0] - CROTCH, mouth[1] - MOUTH_REACH};
			}, new double[] {0.9, 0.5});
			case HAND -> new double[] {0.0};
			default -> new double[] {FolkPose.bisect(l -> FolkPose.sex(sexAt(act, scale, (float) l, 0f), scale, 2, FolkPose.ERECT)[0] - height(act), -1.0, 1.0)};
		});
	}

	// ---------------------------------------------------------------- where things meet

	/** What of him is at her, as height, along from his own place and across, at this moment of the stroke. */
	public static double[] his(int act, float beat, Size size) {
		float[] r = FolkPose.rig(him(act), beat, FolkPose.MAN);
		return switch (act) {
			case MOUTH -> FolkPose.mouth(r, FolkPose.MAN);
			case HAND -> FolkPose.hand(r, FolkPose.MAN, 0);
			default -> FolkPose.sex(r, FolkPose.MAN, 2, FolkPose.ERECT, size);
		};
	}

	/** What of her is at him: her sex, or for the second her anus. */
	public static double[] hers(int act, float beat, Figure figure) {
		float[] p = DancerPose.joints(her(act), beat, figure);
		return act == ANAL ? DancerRig.anus(p, figure) : DancerRig.crotch(p, figure);
	}

	/** How far before him she is put: what meets her is at what she meets. */
	public static double apart(int act, Figure figure, Size size) {
		return his(act, 0f, size)[1] - hers(act, 0f, figure)[1];
	}

	/** Where they meet for the act: her anus is further forward on her than her sex, so it is further on, for her to stand where she does for both. */
	public static double contact(int act) {
		return act == ANAL ? CONTACT + ANAL_SHIFT : CONTACT;
	}

	private static final double ANAL_SHIFT = hers(ANAL, 0f, Figure.of(0))[1] - hers(VAGINAL, 0f, Figure.of(0))[1];

	/** Where along x his feet are, for what meets her to be at {@link #CONTACT}: before the face of the wall, so negative. */
	public static double stand(int act) {
		return contact(act) - his(act, 0f, Size.AVERAGE)[1];
	}

	/** Where along x her feet are in the stall, and so where the dancer is kept; for every build within a hand's breadth. */
	public static double station() {
		return contact(VAGINAL) - hers(VAGINAL, 0f, Figure.of(0))[1];
	}
}
