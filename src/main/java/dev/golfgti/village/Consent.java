package dev.golfgti.village;

/**
 * The decisions of consensual play between grown people, free of the game: who has the trait, what each attitude is,
 * what trust allows, and when a session is stopped by the one it is played with. Nothing in a session happens unless
 * {@link #decide} says {@link Verdict#OK}.
 */
public final class Consent {
	public static final int ORDER = 0, BEG = 1, WRITE = 2, SPANK = 3, DENY = 4, COLLAR = 5,
			BOND = 6, BLIND = 7, GAG = 8, WAX = 9, CLAMP = 10, EDGE = 11, PLAYS = 12;
	public static final int ENJOYS = 0, TOLERATES = 1, REFUSES = 2;

	public static final int START_TRUST = 20;
	public static final int MAX_TRUST = 100;
	/** Below this nobody agrees to begin. */
	public static final int START_MIN = 10;
	/** How well a villager must like the player before the subject can be raised. */
	public static final int FOR_PLAY = 45;
	/** Trust that each play needs: orders are mild, a collar is much more. */
	private static final int[] NEEDS = {10, 25, 35, 45, 55, 60, 50, 40, 45, 45, 50, 55};
	/** Collar, leash and writing in the open need this much trust and a bold character. */
	public static final int PUBLIC_TRUST = 80;
	/** Tolerated plays in one session before the character calls a stop; after the second each costs trust. */
	public static final int TOLERANCE = 4;
	public static final int STRAIN_FROM = 2;

	public static final int AFTERCARE = 6, WALKED_OFF = -4, PUSHED = -15, TIRED = -5, STRAIN = -2, RESPECTED = 2, GRANTED = 3;

	/** How long a mark takes to lose one of its five levels, and how long writing stays on the skin. */
	public static final long MARK_STEP = 4800L, WRITING_LIFE = 24000L;
	public static final int MARK_MAX = 5;

	public enum Verdict { OK, NOT_YET, DECLINES, STOPS_PUSHED, STOPS_TIRED }

	private Consent() {
	}

	private static int mix(int value) {
		int h = (value ^ 0x5BD1E995) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		return h;
	}

	/** One grown character in four is submissive: stable for the same character. */
	public static boolean trait(int bits) {
		return mix(bits * 31 + 17) >>> 30 == 0;
	}

	/** Enjoys in four of ten plays, tolerates in four and refuses in two: stable for the same character and play. */
	public static int attitude(int bits, int play) {
		int roll = (mix(bits * 31 + 101 + play * 0x632BE5AB) >>> 8 & 0xFFFF) % 10;
		return roll < 4 ? ENJOYS : roll < 8 ? TOLERATES : REFUSES;
	}

	/** Trust at which a character who refuses one of the soft plays (blindfold, gag, wax, clamps) may be open to it, if its own nature is. */
	public static final int OPENS_AT = 90;

	/**
	 * What a play is to this character now: a limit is only ever softened, from refusing to putting up with, for the soft plays,
	 * by a character who trusts the player fully and is of an open nature (one in three); trust that falls puts the limit back.
	 */
	public static int attitudeAt(int bits, int play, int trust) {
		int attitude = attitude(bits, play);
		boolean soft = play == BLIND || play == GAG || play == WAX || play == CLAMP;
		if (attitude == REFUSES && soft && trust >= OPENS_AT && (mix(bits * 7 + play) >>> 4 & 0xFF) % 3 == 0) {
			return TOLERATES;
		}
		return attitude;
	}

	/** The sort to go out in a collar: the amused villagers of {@link Onlookers}. */
	public static boolean bold(int bits) {
		return Onlookers.temperament(bits) == Onlookers.AMUSED;
	}

	public static int needs(int play) {
		return NEEDS[play];
	}

	/** Never a child, nobody dead or frightened (held up or threatened), and only one with the trait. */
	public static boolean eligible(boolean baby, boolean alive, boolean afraid, boolean trait) {
		return !baby && alive && !afraid && trait;
	}

	/** Whether the subject may be raised with a villager at this liking, or a character at this trust. */
	public static boolean accepts(boolean trait, int liking, int trust) {
		return trait && liking >= FOR_PLAY && trust >= START_MIN;
	}

	public static boolean publicOk(int trust, boolean bold) {
		return trust >= PUBLIC_TRUST && bold;
	}

	/** How many times the build to the end may be held back: as often as she enjoys it, once if she puts up with it. */
	public static int denials(int attitude) {
		return attitude == ENJOYS ? 3 : attitude == TOLERATES ? 1 : 0;
	}

	/** What a play comes to: refused ones are declined once and end the session the second time. */
	public static Verdict decide(int attitude, int trust, int play, int refusedBefore, int toleratedUsed) {
		if (trust < NEEDS[play]) {
			return Verdict.NOT_YET;
		}
		if (attitude == REFUSES) {
			return refusedBefore == 0 ? Verdict.DECLINES : Verdict.STOPS_PUSHED;
		}
		if (attitude == TOLERATES && toleratedUsed >= TOLERANCE) {
			return Verdict.STOPS_TIRED;
		}
		return Verdict.OK;
	}

	/** The change in trust that a verdict brings. */
	public static int delta(Verdict verdict, int attitude, int toleratedUsed) {
		return switch (verdict) {
			case OK -> attitude == ENJOYS ? RESPECTED : toleratedUsed >= STRAIN_FROM ? STRAIN : 0;
			case STOPS_PUSHED -> PUSHED;
			case STOPS_TIRED -> TIRED;
			default -> 0;
		};
	}

	public static int clamp(int trust) {
		return Math.max(0, Math.min(MAX_TRUST, trust));
	}

	/** The lowest play whose attitude is not yet known, or -1: what asking tells next. */
	public static int revealNext(int known) {
		for (int play = 0; play < PLAYS; play++) {
			if ((known & 1 << play) == 0) {
				return play;
			}
		}
		return -1;
	}

	public static int markAfter(int level) {
		return Math.min(MARK_MAX, level + 1);
	}

	/** A mark fades by a level for each {@link #MARK_STEP} since it was last made: gone within a day. */
	public static int markFaded(int level, long elapsed) {
		return (int) Math.max(0, level - Math.max(0, elapsed) / MARK_STEP);
	}

	/** Writing is washed off by rain or water, or when the day is out. */
	public static boolean washed(boolean rain, boolean water, long elapsed) {
		return rain || water || elapsed >= WRITING_LIFE;
	}
}
