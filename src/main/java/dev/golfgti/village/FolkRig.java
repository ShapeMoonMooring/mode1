package dev.golfgti.village;

/**
 * The joints of a villager in a scene, and where each part of the body is for them. The client draws what this
 * works out (CitizenModel), and the fits of {@link FolkPose} are made on the same sums, so what meets in the tests
 * is what meets on the screen. Lengths are model units, sixteen to a block at full size; angles are radians, turned
 * as the model's parts are: a positive pitch sends what hangs from a joint backward, and what stands above it forward.
 */
public final class FolkRig {
	/** The whole figure: tipped over about the root of the model by this many degrees, and moved by this many blocks, up and back. */
	public static final int TILT = 0, LIFT_Y = 1, LIFT_Z = 2;
	/** Where the hips are from where they stand, down and back; how far the pelvis and then the waist lean forward; the head's turns from the chest. */
	public static final int HIP_DY = 3, HIP_DZ = 4, HIP_P = 5, WAIST_P = 6, HEAD_P = 7, HEAD_Y = 8, HEAD_R = 9;
	/** An arm's four joints, the right arm's first and then the left's: pitch, yaw, roll and the elbow. The legs' follow, with the knee. The head may be held out before the neck. */
	public static final int ARM = 10, LEG = 18, HEAD_DZ = 26, COUNT = 27;
	public static final int PITCH = 0, YAW = 1, ROLL = 2, BEND = 3;

	/** The parts, each with the joint it turns on. */
	public static final int HEAD = 0, BODY = 1, PELVIS = 2, R_ARM = 3, R_FORE = 4, L_ARM = 5, L_FORE = 6, R_LEG = 7, R_SHIN = 8, L_LEG = 9, L_SHIN = 10, PARTS = 11;

	/** Where the waist is below the neck, how deep the pelvis is below it, and how far apart the shoulders and the hips are. */
	public static final float WAIST = 8f, PELVIS_DEPTH = 4f, SHOULDER_X = 5f, SHOULDER_Y = 2f, HIP_X = 1.9f;
	public static final float HIP = 12f, UPPER_ARM = 5f, FOREARM = 5f, THIGH = 6f, SHIN = 6f;
	/** The ground, in model units below the neck of one standing, and the height of the neck over it in blocks at full size. */
	public static final float GROUND = 24f, NECK = 1.501f;

	/** The boxes of each part, from its own joint: x0, y0, z0, x1, y1, z1. */
	private static final float[][] BOXES = {
			{-4f, -8f, -4f, 4f, 0f, 4f},      // head
			{-4f, 0f, -2f, 4f, WAIST, 2f},     // body: the chest
			{-4f, 0f, -2f, 4f, PELVIS_DEPTH, 2f},
			{-3f, -2f, -2f, 1f, UPPER_ARM, 2f},
			{-2f, 0f, -2f, 2f, FOREARM, 2f},
			{-1f, -2f, -2f, 3f, UPPER_ARM, 2f},
			{-2f, 0f, -2f, 2f, FOREARM, 2f},
			{-2f, 0f, -2f, 2f, THIGH, 2f},
			{-2f, 0f, -2f, 2f, SHIN, 2f},
			{-2f, 0f, -2f, 2f, THIGH, 2f},
			{-2f, 0f, -2f, 2f, SHIN, 2f},
	};

	private FolkRig() {
	}

	/** A figure standing, its arms down and its legs straight. */
	public static float[] stand() {
		return new float[COUNT];
	}

	public static int arm(int side, int joint) {
		return ARM + side * 4 + joint;
	}

	public static int leg(int side, int joint) {
		return LEG + side * 4 + joint;
	}

	/** The pivot (x, y, z) and the turn (pitch, yaw, roll) of a part, as its model has them: from the root for the loose parts, from the part it hangs from for the rest. */
	public static float[] joint(float[] rig, int part) {
		double bodyPitch = rig[HIP_P] + rig[WAIST_P];
		double hipY = HIP + rig[HIP_DY];
		double hipZ = rig[HIP_DZ];
		double waistY = hipY - PELVIS_DEPTH * Math.cos(rig[HIP_P]);
		double waistZ = hipZ - PELVIS_DEPTH * Math.sin(rig[HIP_P]);
		double neckY = waistY - WAIST * Math.cos(bodyPitch);
		double neckZ = waistZ - WAIST * Math.sin(bodyPitch);
		switch (part) {
			case HEAD:
				// Held forward of the neck, as on a pillow, for one who lies
				return euler(0, neckY - rig[HEAD_DZ] * Math.sin(bodyPitch), neckZ + rig[HEAD_DZ] * Math.cos(bodyPitch), mul(rx(bodyPitch), zyx(rig[HEAD_P], rig[HEAD_Y], rig[HEAD_R])));
			case BODY:
				return new float[] {0f, (float) neckY, (float) neckZ, (float) bodyPitch, 0f, 0f};
			case PELVIS:
				return new float[] {0f, WAIST, 0f, -rig[WAIST_P], 0f, 0f};
			case R_ARM:
			case L_ARM: {
				int side = part == R_ARM ? 0 : 1;
				double x = (side == 0 ? -SHOULDER_X : SHOULDER_X);
				double y = neckY + SHOULDER_Y * Math.cos(bodyPitch);
				double z = neckZ + SHOULDER_Y * Math.sin(bodyPitch);
				int a = arm(side, 0);
				return euler(x, y, z, mul(rx(bodyPitch), zyx(rig[a + PITCH], rig[a + YAW], rig[a + ROLL])));
			}
			case R_FORE:
				return new float[] {-1f, UPPER_ARM, 0f, rig[arm(0, BEND)], 0f, 0f};
			case L_FORE:
				return new float[] {1f, UPPER_ARM, 0f, rig[arm(1, BEND)], 0f, 0f};
			case R_LEG:
			case L_LEG: {
				int side = part == R_LEG ? 0 : 1;
				int l = leg(side, 0);
				return new float[] {side == 0 ? -HIP_X : HIP_X, (float) hipY, (float) hipZ, rig[l + PITCH], rig[l + YAW], rig[l + ROLL]};
			}
			case R_SHIN:
				return new float[] {0f, THIGH, 0f, rig[leg(0, BEND)], 0f, 0f};
			case L_SHIN:
				return new float[] {0f, THIGH, 0f, rig[leg(1, BEND)], 0f, 0f};
			default:
				throw new IllegalArgumentException("part " + part);
		}
	}

	/** Where a point of a part is in the model, with the part's own joints and those it hangs from. */
	public static double[] model(float[] rig, int part, double x, double y, double z) {
		double[] p = {x, y, z};
		int[] chain = switch (part) {
			case HEAD -> new int[] {HEAD};
			case BODY -> new int[] {BODY};
			case PELVIS -> new int[] {BODY, PELVIS};
			case R_ARM -> new int[] {R_ARM};
			case R_FORE -> new int[] {R_ARM, R_FORE};
			case L_ARM -> new int[] {L_ARM};
			case L_FORE -> new int[] {L_ARM, L_FORE};
			case R_LEG -> new int[] {R_LEG};
			case R_SHIN -> new int[] {R_LEG, R_SHIN};
			case L_LEG -> new int[] {L_LEG};
			default -> new int[] {L_LEG, L_SHIN};
		};
		for (int i = chain.length - 1; i >= 0; i--) {
			float[] j = joint(rig, chain[i]);
			double[] r = mul(rz(j[5]), mul(ry(j[4]), rx(j[3])));
			p = new double[] {r[0] * p[0] + r[1] * p[1] + r[2] * p[2] + j[0], r[3] * p[0] + r[4] * p[1] + r[5] * p[2] + j[1], r[6] * p[0] + r[7] * p[1] + r[8] * p[2] + j[2]};
		}
		return p;
	}

	/**
	 * Where a point of the model is in the scene, for a figure drawn at this scale: its height, how far before the
	 * figure (what it faces) and how far to its left, in blocks.
	 */
	public static double[] scene(float[] rig, float scale, double[] model) {
		double up = (NECK - model[1] / 16.0) * scale;
		double back = model[2] / 16.0 * scale;
		double tilt = Math.toRadians(rig[TILT]);
		double tiltedUp = up * Math.cos(tilt) - back * Math.sin(tilt);
		double tiltedBack = up * Math.sin(tilt) + back * Math.cos(tilt);
		return new double[] {tiltedUp + rig[LIFT_Y], -(tiltedBack + rig[LIFT_Z]), model[0] / 16.0 * scale};
	}

	public static double[] scene(float[] rig, float scale, int part, double x, double y, double z) {
		return scene(rig, scale, model(rig, part, x, y, z));
	}

	/** The lowest any part of the body gets, in blocks over the ground. */
	public static double lowest(float[] rig, float scale) {
		return lowest(rig, scale, 0);
	}

	/** The same of the legs only, or of the parts from this one on. */
	public static double lowest(float[] rig, float scale, int from) {
		return lowest(rig, scale, from, PARTS);
	}

	/** The same of the parts from one to short of another. */
	public static double lowest(float[] rig, float scale, int from, int to) {
		double low = Double.MAX_VALUE;
		for (int part = from; part < to; part++) {
			float[] b = BOXES[part];
			for (int corner = 0; corner < 8; corner++) {
				double u = scene(rig, scale, part, (corner & 1) == 0 ? b[0] : b[3], (corner & 2) == 0 ? b[1] : b[4], (corner & 4) == 0 ? b[2] : b[5])[0];
				low = Math.min(low, u);
			}
		}
		return low;
	}

	/** Lets the figure down, or raises it, until the lowest of it is on the ground. */
	public static void ground(float[] rig, float scale) {
		rig[LIFT_Y] -= (float) lowest(rig, scale);
	}

	/** The same, by its head, chest and pelvis: for one on her back, whose legs are up. */
	public static void groundTrunk(float[] rig, float scale) {
		rig[LIFT_Y] -= (float) lowest(rig, scale, HEAD, R_ARM);
	}

	/** The same, by its legs alone: the hands of one on all fours are put to the ground after. */
	public static void groundLegs(float[] rig, float scale) {
		rig[LIFT_Y] -= (float) lowest(rig, scale, R_LEG);
	}

	public static float[] copy(float[] rig) {
		return rig.clone();
	}

	/** Each joint part of the way from one pose to another. */
	public static float[] blend(float[] from, float[] to, float amount) {
		float[] out = new float[COUNT];
		for (int i = 0; i < COUNT; i++) {
			out[i] = from[i] + (to[i] - from[i]) * amount;
		}
		return out;
	}

	static double[] rx(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {1, 0, 0, 0, c, -s, 0, s, c};
	}

	static double[] ry(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {c, 0, s, 0, 1, 0, -s, 0, c};
	}

	static double[] rz(double a) {
		double c = Math.cos(a), s = Math.sin(a);
		return new double[] {c, -s, 0, s, c, 0, 0, 0, 1};
	}

	/** What a model part turns by: about x, then y, then z. */
	static double[] zyx(double pitch, double yaw, double roll) {
		return mul(rz(roll), mul(ry(yaw), rx(pitch)));
	}

	static double[] mul(double[] a, double[] b) {
		double[] m = new double[9];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				m[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
			}
		}
		return m;
	}

	/** The pitch, yaw and roll of a part that is to turn as this does. */
	private static float[] euler(double x, double y, double z, double[] r) {
		double yaw = -Math.asin(Math.max(-1.0, Math.min(1.0, r[6])));
		double pitch = Math.atan2(r[7], r[8]);
		double roll = Math.atan2(r[3], r[0]);
		return new float[] {(float) x, (float) y, (float) z, (float) pitch, (float) yaw, (float) roll};
	}
}
