package dev.golfgti.village;

/** The numbers of arousal and stamina, both 0 to 100: how they build, what they do to the length of a scene, what a climax costs. */
public final class Desire {
	public static final int MAX = 100;
	/** The least stamina a new undressed scene starts with, what a climax takes of it, and what is left of the arousal after. */
	public static final int MIN_STAMINA = 25, CLIMAX_COST = 40, AFTERGLOW = 15;

	private Desire() {
	}

	public static int clamp(int value) {
		return Math.max(0, Math.min(MAX, value));
	}

	/** How long the build to the end is, against what it would be at half arousal: 1.3 times at none, 0.7 times at the most. */
	public static double lengthFactor(int arousal) {
		return 1.3 - 0.6 * clamp(arousal) / MAX;
	}

	public static int scaled(int ticks, int arousal) {
		return Math.max(40, (int) Math.round(ticks * lengthFactor(arousal)));
	}

	public static boolean canStart(int stamina) {
		return stamina >= MIN_STAMINA;
	}

	public static int afterClimax(int stamina) {
		return clamp(stamina - CLIMAX_COST);
	}

	/** Stamina after a second of rest: faster fed, much faster asleep. */
	public static int recovered(int stamina, boolean asleep, boolean fed) {
		return clamp(stamina + 1 + (fed ? 1 : 0) + (asleep ? 4 : 0));
	}

	/** Arousal after a second in which it was fed by something or not: it fades by one every other second. */
	public static int faded(int arousal, boolean fed, int second) {
		return fed || second % 2 != 0 ? arousal : clamp(arousal - 1);
	}
}
