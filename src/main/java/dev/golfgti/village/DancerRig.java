package dev.golfgti.village;

/**
 * The joints of a dancer and where each part of her is for them: the sums DancerModel's parts make, so that the
 * poses of {@link DancerPose} are fitted on what is drawn. A pose is the thirty-one angles of DancerModel; lengths
 * are in model units, sixteen to a block at full height, and the points come out in blocks as {@link FolkRig#scene}
 * has them: how high, how far before her and how far to her left.
 */
public final class DancerRig {
	public static final int LIFT = 0, GROUND = 1, HIP_P = 2, HIP_R = 3, HIP_Y = 4, WAIST_P = 5, WAIST_R = 6, WAIST_Y = 7,
			CHEST_P = 8, CHEST_R = 9, CHEST_Y = 10, HEAD_P = 11, HEAD_Y = 12, HEAD_R = 13,
			R_ARM_P = 14, R_ARM_Y = 15, R_ARM_R = 16, R_ELBOW = 17, L_ARM_P = 18, L_ARM_Y = 19, L_ARM_R = 20, L_ELBOW = 21,
			R_LEG_P = 22, R_LEG_Y = 23, R_LEG_R = 24, R_KNEE = 25, L_LEG_P = 26, L_LEG_Y = 27, L_LEG_R = 28, L_KNEE = 29, RAISE = 30, SLIDE = 31, JOINTS = 32;
	public static final float THIGH = 6f, SHIN = 7f, STANDING = 24f - THIGH - SHIN;
	/** The ground under the root of her model. */
	public static final float FLOOR = 24.016f;

	public static final int HIPS = 0, WAIST = 1, CHEST = 2, HEAD = 3, R_ARM = 4, R_FORE = 5, L_ARM = 6, L_FORE = 7, R_LEG = 8, R_SHIN = 9, L_LEG = 10, L_SHIN = 11, PARTS = 12;

	/** The boxes of each part, from its own joint: x0, y0, z0, x1, y1, z1. The shin's takes in the sole. */
	private static final float[][] BOXES = {
			{-4f, -3f, -2f, 4f, 0f, 2f},
			{-3f, -3f, -1.5f, 3f, 0f, 1.5f},
			{-4f, -6f, -1.5f, 4f, 0f, 1.5f},
			{-4f, -8f, -4f, 4f, 0f, 4f},
			{-1.5f, -1.5f, -1.5f, 1.5f, 4.5f, 1.5f},
			{-1.5f, 0f, -1.5f, 1.5f, 6f, 1.5f},
			{-1.5f, -1.5f, -1.5f, 1.5f, 4.5f, 1.5f},
			{-1.5f, 0f, -1.5f, 1.5f, 6f, 1.5f},
			{-2f, 0f, -2f, 2f, 6f, 2f},
			{-2f, 0f, -3f, 2f, 7f, 2f},
			{-2f, 0f, -2f, 2f, 6f, 2f},
			{-2f, 0f, -3f, 2f, 7f, 2f},
	};

	private DancerRig() {
	}

	/** Where the root of her model is, in sixteenths down from where it stands: the hips as high as the straighter leg holds them, and what the pose adds. */
	private static double base(float[] p) {
		double right = (THIGH * Math.cos(p[R_LEG_P]) + SHIN * Math.cos(p[R_LEG_P] + p[R_KNEE])) * Math.cos(p[R_LEG_R]);
		double left = (THIGH * Math.cos(p[L_LEG_P]) + SHIN * Math.cos(p[L_LEG_P] + p[L_KNEE])) * Math.cos(p[L_LEG_R]);
		double sunk = THIGH + SHIN - Math.max(right, left);
		return STANDING + p[GROUND] * sunk + (1 - p[GROUND]) * p[LIFT] + p[RAISE];
	}

	/** A point of a part, in the model's units from the root of the model: x to the left, y down, z back. */
	private static double[] model(float[] p, Figure figure, int part, double x, double y, double z) {
		double[] v = {x, y, z};
		double[][] chain = switch (part) {
			case HIPS -> new double[][] {hips(p)};
			case WAIST -> new double[][] {hips(p), waist(p)};
			case CHEST -> new double[][] {hips(p), waist(p), chest(p)};
			case HEAD -> new double[][] {hips(p), waist(p), chest(p), head(p)};
			case R_ARM -> new double[][] {hips(p), waist(p), chest(p), arm(p, 0)};
			case R_FORE -> new double[][] {hips(p), waist(p), chest(p), arm(p, 0), fore(p, 0)};
			case L_ARM -> new double[][] {hips(p), waist(p), chest(p), arm(p, 1)};
			case L_FORE -> new double[][] {hips(p), waist(p), chest(p), arm(p, 1), fore(p, 1)};
			case R_LEG -> new double[][] {leg(p, figure, 0)};
			case R_SHIN -> new double[][] {leg(p, figure, 0), shin(p, 0)};
			case L_LEG -> new double[][] {leg(p, figure, 1)};
			default -> new double[][] {leg(p, figure, 1), shin(p, 1)};
		};
		for (int i = chain.length - 1; i >= 0; i--) {
			double[] j = chain[i];
			double[] r = FolkRig.zyx(j[3], j[4], j[5]);
			v = new double[] {r[0] * v[0] + r[1] * v[1] + r[2] * v[2] + j[0], r[3] * v[0] + r[4] * v[1] + r[5] * v[2] + j[1], r[6] * v[0] + r[7] * v[1] + r[8] * v[2] + j[2]};
		}
		return new double[] {v[0], v[1] + base(p), v[2] + p[SLIDE]};
	}

	private static double[] hips(float[] p) {
		return new double[] {0, 0, 0, p[HIP_P], p[HIP_Y], p[HIP_R]};
	}

	private static double[] waist(float[] p) {
		return new double[] {0, -3, 0, p[WAIST_P], p[WAIST_Y], p[WAIST_R]};
	}

	private static double[] chest(float[] p) {
		return new double[] {0, -3, 0, p[CHEST_P], p[CHEST_Y], p[CHEST_R]};
	}

	private static double[] head(float[] p) {
		return new double[] {0, -6, 0, p[HEAD_P], p[HEAD_Y], p[HEAD_R]};
	}

	private static double[] arm(float[] p, int side) {
		int a = side == 0 ? R_ARM_P : L_ARM_P;
		return new double[] {side == 0 ? -5.5 : 5.5, -4.5, 0, p[a], p[a + 1], p[a + 2]};
	}

	private static double[] fore(float[] p, int side) {
		return new double[] {0, 4.5, 0, p[side == 0 ? R_ELBOW : L_ELBOW], 0, 0};
	}

	private static double[] leg(float[] p, Figure figure, int side) {
		int l = side == 0 ? R_LEG_P : L_LEG_P;
		return new double[] {(side == 0 ? -2 : 2) * figure.hips(), 0, 0, p[l], p[l + 1], p[l + 2]};
	}

	private static double[] shin(float[] p, int side) {
		return new double[] {0, THIGH, 0, p[side == 0 ? R_KNEE : L_KNEE], 0, 0};
	}

	/** A point of a part of her in the scene: how high, how far before her and how far to her left, in blocks. */
	public static double[] point(float[] p, Figure figure, int part, double x, double y, double z) {
		double[] m = model(p, figure, part, x, y, z);
		double k = figure.height() / 16.0;
		return new double[] {(FLOOR - m[1]) * k, -m[2] * k, m[0] * k};
	}

	/** The mouth. */
	public static double[] mouth(float[] p, Figure figure) {
		return point(p, figure, HEAD, 0, -2, -4);
	}

	/** Where her legs meet, at the front of her hips. */
	public static double[] crotch(float[] p, Figure figure) {
		return point(p, figure, HIPS, 0, 0, -1);
	}

	/** Where her anus is: at the top of the cleft between her cheeks, which DancerModel sets turned by the pitch of the cheeks and as deep as her hips are. */
	public static double[] anus(float[] p, Figure figure) {
		double hips = figure.hips();
		double y = 0.9 * hips, z = hips;
		return point(p, figure, HIPS, 0, -3.2 + y * Math.cos(0.32) - z * Math.sin(0.32), 0.2 + y * Math.sin(0.32) + z * Math.cos(0.32));
	}

	/** The end of a forearm, where a hand is. */
	public static double[] hand(float[] p, Figure figure, int side) {
		return point(p, figure, side == 0 ? R_FORE : L_FORE, 0, 5.5, 0);
	}

	/** The front of her chest, where she is wetted lying on her back. */
	public static double[] chest(float[] p, Figure figure) {
		return point(p, figure, CHEST, 0, -3, -1.5);
	}

	/** The lowest her body gets, in blocks over the ground. */
	public static double lowest(float[] p, Figure figure) {
		return lowest(p, figure, 0, PARTS);
	}

	/** The same of the parts from one to short of another. */
	public static double lowest(float[] p, Figure figure, int from, int to) {
		double low = Double.MAX_VALUE;
		for (int part = from; part < to; part++) {
			float[] b = BOXES[part];
			for (int corner = 0; corner < 8; corner++) {
				double u = point(p, figure, part, (corner & 1) == 0 ? b[0] : b[3], (corner & 2) == 0 ? b[1] : b[4], (corner & 4) == 0 ? b[2] : b[5])[0];
				low = Math.min(low, u);
			}
		}
		return low;
	}

	/** Lets her down or raises her until the lowest of her is on the ground. */
	public static void ground(float[] p, Figure figure) {
		p[RAISE] += (float) (lowest(p, figure) / (figure.height() / 16.0));
	}
}
