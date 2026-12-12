package dev.golfgti.village;

/**
 * Where the two of an {@link Intimacy} scene meet. The figures without knees have a man's sex and a woman's at
 * fixed heights; a dancer, who is taller and jointed, is bent to those, each look by as much as her height asks.
 * Lengths are in blocks; a dancer's own measures are in the units of her model, sixteen to a block at full height.
 */
public final class SceneFit {
	/** A standing man's sex half way along it: how high, and how far before him. */
	public static final float HIS_HEIGHT = 0.8f, HIS_REACH = 0.16f;
	/** How far apart two are who walk hand in hand. */
	public static final float HANDS_APART = 0.75f;
	/** Between a standing woman's legs. */
	public static final float HER_HEIGHT = 0.69f;
	/** Over a man on his back, the root of his sex and short of its tip: a woman astride him moves between the two. */
	public static final float LYING_LOW = 0.25f, LYING_HIGH = 0.33f;

	/** A dancer sitting on her heels: her thighs, her knees, how far apart they are, and what her knees hold her hips up by. */
	public static final float KNEEL_THIGH = -1.25f, KNEEL_KNEE = 2.6f, KNEEL_APART = 0.3f, KNEEL_RAISE = -1.5f;
	/** The shares of her lean forward taken at her hips, her waist and her chest, and how far down her face is turned. */
	public static final float HIP_SHARE = 0.45f, WAIST_SHARE = 0.3f, CHEST_SHARE = 0.25f, FACE_DOWN = 0.35f;
	/** How far apart a dancer's legs are as she stands over him, and as she kneels astride him. */
	public static final float STAND_APART = 0.3f, ASTRIDE_APART = 0.85f;
	/** Half the thickness of her shin: how high the middle of a knee on the ground is. */
	public static final float KNEE = 1.7f;

	private static final float THIGH = 6f, SHIN = 7f;
	/** The ground under the root of her model, and its units to a block. */
	private static final float GROUND = 24.016f, UNITS = 16f;

	private SceneFit() {
	}

	/** Where the mouth of a dancer on her heels is, leaning forward so far: how high, and how far before her. */
	public static float[] kneelMouth(float height, float lean) {
		double legs = (THIGH * Math.cos(KNEEL_THIGH) + SHIN * Math.cos(KNEEL_THIGH + KNEEL_KNEE)) * Math.cos(KNEEL_APART);
		// Her hips are as high as her folded legs hold them, and a little more for the knees under her
		double hips = GROUND - 24 + legs - KNEEL_RAISE;
		// Up from her hips joint by joint; y is down and z back, as in her model
		double y = -2, z = -4;
		double[] turns = {FACE_DOWN - lean, CHEST_SHARE * lean, WAIST_SHARE * lean, HIP_SHARE * lean};
		double[] rises = {6, 3, 3, 0};
		for (int i = 0; i < turns.length; i++) {
			double cos = Math.cos(turns[i]), sin = Math.sin(turns[i]);
			double turned = y * cos - z * sin;
			z = y * sin + z * cos;
			y = turned - rises[i];
		}
		return new float[] {(float) ((hips - y) / UNITS * height), (float) (-z / UNITS * height)};
	}

	/** How far a dancer of this height leans forward on her heels for her mouth to be at his sex. */
	public static float kneelLean(float height) {
		float low = 0f, high = 1.5f;
		for (int i = 0; i < 24; i++) {
			float lean = (low + high) / 2f;
			if (kneelMouth(height, lean)[0] > HIS_HEIGHT) {
				low = lean;
			} else {
				high = lean;
			}
		}
		return (low + high) / 2f;
	}

	/** How far before him she kneels for it. */
	public static double oralApart(float height) {
		return HIS_REACH + kneelMouth(height, kneelLean(height))[1];
	}

	/** How far a standing dancer bends her knees, her thighs forward by this and her shins back by it, to be no higher than a woman of his own make. */
	public static float squat(float height) {
		return (float) Math.acos(Math.min(1.0, HER_HEIGHT * UNITS / ((THIGH + SHIN) * Math.cos(STAND_APART) * height)));
	}

	/** How high a dancer's hips are, her knees on the ground and her thighs at this pitch, this far apart. */
	public static float kneelingHips(float thigh, float apart, float height) {
		return (float) ((THIGH * Math.cos(thigh) * Math.cos(apart) + KNEE) / UNITS * height);
	}

	/** The pitch of her thighs astride him, from risen (0) to sunk on him (1). */
	public static float astrideThigh(float sit, float height) {
		double hips = (LYING_HIGH - (LYING_HIGH - LYING_LOW) * sit) * UNITS / height;
		return (float) -Math.acos(Math.max(0.0, Math.min(1.0, (hips - KNEE) / (THIGH * Math.cos(ASTRIDE_APART)))));
	}
}
