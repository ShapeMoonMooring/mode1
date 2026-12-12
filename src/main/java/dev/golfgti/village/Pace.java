package dev.golfgti.village;

/**
 * How the last act of a scene builds to its end. The rhythm quickens and deepens over the rise, then there is the
 * climax of whoever the act is for, the stroke slowed and the body shuddering, and the two are spent. Everything is
 * worked from the ticks since the rise began, which the server sets on both of the two ({@link #code}), so that both
 * figures and every client keep the same time.
 */
public final class Pace {
	/** The longest rise, the climax and the ticks the two are spent after it. */
	public static final int RISE = 160, CLIMAX = 56, SPENT = 24;
	/** What the last act is lengthened by, for the climax and the rest to have their time. */
	public static final int EXTRA = CLIMAX + SPENT;
	/** Whose climax: the first, the second, or both. */
	public static final int HIS = 1, HERS = 2, BOTH = 3;

	/** How many times quicker the stroke is at the top of the rise, how slow it is through the climax, and how much deeper it gets. */
	private static final double QUICKEST = 2.2, SLOW = 0.25;
	private static final float DEEPEST = 0.25f;
	/** The ticks over which the body takes up the climax and gives it up. */
	private static final float TAKE = 8f;
	/** How many ticks of the world a code reaches ahead of the clock it is read by: the clients' clocks run a little behind. */
	private static final long AHEAD = 100;
	private static final long SPAN = 1L << 19;

	private Pace() {
	}

	/** One to and fro of the hips, -1 to 1: not quite the same each time, as no two are. */
	public static float beat(float time) {
		float swell = 0.9f + 0.1f * (float) Math.sin(time * 0.0213f + 1f);
		return swell * (float) Math.sin(time * 0.42f + 0.3f * Math.sin(time * 0.047f));
	}

	/** How long the rise is for an act that is this long before the climax. */
	public static int riseFor(int ticks) {
		return Math.max(20, Math.min(RISE, ticks * 3 / 4));
	}

	private static double smooth(double x) {
		double t = Math.max(0, Math.min(1, x));
		return t * t * (3 - 2 * t);
	}

	/** How worked up they are: 0 before the rise, 1 at the top of it and through the climax, then 0 again as they are spent. */
	public static float arousal(float tau, int rise) {
		if (tau <= 0) {
			return 0f;
		}
		if (tau < rise) {
			return (float) smooth(tau / rise);
		}
		if (tau < rise + CLIMAX) {
			return 1f;
		}
		return (float) (1 - smooth((tau - rise - CLIMAX) / SPENT));
	}

	/** How much time has been added to the clock the hips keep, by the quickening, then taken by the slowing. */
	public static float extra(float tau, int rise) {
		if (tau <= 0) {
			return 0f;
		}
		double x = Math.min(tau, rise) / rise;
		double added = (QUICKEST - 1) * rise * (x * x * x - x * x * x * x / 2);
		if (tau > rise) {
			added += (SLOW - 1) * (Math.min(tau, rise + CLIMAX) - rise);
		}
		if (tau > rise + CLIMAX) {
			double u = Math.min(tau - rise - CLIMAX, SPENT) / SPENT;
			added += (SLOW - 1) * SPENT * (u - u * u / 2);
		}
		return (float) added;
	}

	/** The stroke at a time, quickened, slowed and deepened as the rise has it: -1.25 to 1.25. */
	public static float stroke(float time, float tau, int rise) {
		return beat(time + extra(tau, rise)) * (1f + DEEPEST * arousal(tau, rise));
	}

	/** How tensed whoever is climaxing is, 0 to 1: taken up quickly, held, and let go through the time they are spent. */
	public static float tension(float tau, int rise) {
		float into = tau - rise;
		if (into <= 0) {
			return 0f;
		}
		if (into < CLIMAX) {
			return (float) smooth(into / TAKE);
		}
		return (float) (1 - smooth((into - CLIMAX) / SPENT));
	}

	/** The shudder of whoever is climaxing, -1 to 1: strongest while they are most tensed. */
	public static float shudder(float tau, int rise) {
		return (float) Math.sin(tau * 1.9) * tension(tau, rise);
	}

	/** Whether the climax is going on. */
	public static boolean climbing(float tau, int rise) {
		return tau >= rise && tau < rise + CLIMAX;
	}

	// ---------------------------------------------------------------- what the two are told

	/**
	 * What is set on each of the two as the rise begins: when it began, how long it is, and whether this one climaxes
	 * and whether the other does.
	 */
	public static int code(long start, int rise, boolean self, boolean other) {
		return (int) (Math.floorMod(start, SPAN) << 12 | (long) (rise / 2) << 2 | (self ? 1 : 0) | (other ? 2 : 0));
	}

	public static int rise(int code) {
		return (code >> 2 & 0x3FF) * 2;
	}

	public static boolean self(int code) {
		return (code & 1) != 0;
	}

	public static boolean other(int code) {
		return (code & 2) != 0;
	}

	/** When the rise began, reckoned from the clock it is now read by: a code never names a time far ahead of it. */
	public static long start(int code, long now) {
		long coded = code >>> 12;
		return now + AHEAD - Math.floorMod(now + AHEAD - coded, SPAN);
	}
}
