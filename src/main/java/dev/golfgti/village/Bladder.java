package dev.golfgti.village;

/**
 * How full a player's bladder is, in thousandths: it fills slowly by itself, faster after a drink, and empties as it is
 * let go. The numbers are gentle: from empty it is full in a quarter of an hour, a drink is a tenth of it, and a full
 * bladder takes ten seconds to empty. Nothing happens to anyone with a full one but a word now and then.
 */
public final class Bladder {
	public static final int MAX = 1000;
	/** From which it is noticed, and fairly full: the meter is shown and a word is said now and then. */
	public static final int NOTICED = 600, URGENT = 850;
	/** What one second adds by itself, and what a drink adds. */
	private static final int PER_SECOND = 1, DRINK = 100;
	/** What a tick lets out. */
	public static final int PER_TICK = 5;

	private Bladder() {
	}

	public static int clamp(int level) {
		return Math.max(0, Math.min(MAX, level));
	}

	public static int filled(int level, int seconds) {
		return clamp(level + PER_SECOND * seconds);
	}

	/** What a drink adds: a bottle of water or a potion, a bucket of milk. */
	public static int drunk(int level) {
		return clamp(level + DRINK);
	}

	/** What is left after a tick of it being let out. */
	public static int emptied(int level) {
		return clamp(level - PER_TICK);
	}

	/** Whether it can be let out: there is something in it. */
	public static boolean has(int level) {
		return level > 0;
	}

	public static boolean noticed(int level) {
		return level >= NOTICED;
	}

	public static boolean urgent(int level) {
		return level >= URGENT;
	}

	/** How much of the stream is left for what is in it: a thin one at the end. */
	public static float strength(int level) {
		return level <= 0 ? 0f : Math.min(1f, level / 100f);
	}
}
