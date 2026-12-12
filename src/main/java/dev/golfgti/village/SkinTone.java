package dev.golfgti.village;

import java.util.Arrays;

/**
 * The tone of a player's own skin, as the body drawn for them undressed is matched to it: the nearest of the tones the
 * body skins are generated in ({@code tools/gen_citizens.py} has the same list), and what is left over, when it is darker, as a tint.
 */
public final class SkinTone {
	public static final int[][] TONES = {{250, 220, 196}, {240, 204, 176}, {228, 184, 148}, {216, 168, 128}, {206, 156, 112}, {186, 140, 100}, {150, 100, 68}, {104, 68, 48}};
	/** The most a tint takes from a channel: it cannot add, being a multiplier. */
	private static final float TINT = 0.12f;

	private SkinTone() {
	}

	/** The tone of a face: the average of the middle half of its pixels by brightness, which leaves out the hair, the eyes and the mouth. */
	public static int[] face(int[][] rgb) {
		int[][] sorted = Arrays.stream(rgb).sorted((a, b) -> Integer.compare(a[0] + a[1] + a[2], b[0] + b[1] + b[2])).toArray(int[][]::new);
		int from = sorted.length / 4, to = Math.max(from + 1, sorted.length - sorted.length / 4);
		int[] sum = new int[3];
		for (int i = from; i < to; i++) {
			for (int c = 0; c < 3; c++) {
				sum[c] += sorted[i][c];
			}
		}
		for (int c = 0; c < 3; c++) {
			sum[c] /= to - from;
		}
		return sum;
	}

	/** The nearest tone by colour, the red weighed a little less than the green. */
	public static int nearest(int[] rgb) {
		int best = 0;
		double least = Double.MAX_VALUE;
		for (int i = 0; i < TONES.length; i++) {
			double dr = rgb[0] - TONES[i][0], dg = rgb[1] - TONES[i][1], db = rgb[2] - TONES[i][2];
			double d = 0.7 * dr * dr + dg * dg + 0.8 * db * db;
			if (d < least) {
				least = d;
				best = i;
			}
		}
		return best;
	}

	/** What each channel of a tone is multiplied by to come to the colour wanted, kept to a little less than they were. */
	public static float[] tint(int tone, int[] rgb) {
		float[] tint = new float[3];
		for (int c = 0; c < 3; c++) {
			tint[c] = Math.max(1f - TINT, Math.min(1f, rgb[c] / (float) TONES[tone][c]));
		}
		return tint;
	}
}
