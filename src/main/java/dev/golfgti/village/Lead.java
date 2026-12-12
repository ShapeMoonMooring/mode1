package dev.golfgti.village;

/**
 * A partner takes the lead and gives the player orders, free of the game: who may, what is asked, what the player has
 * ruled out, and whether an order was kept. Every order is kept or let go by the player alone, and costs nothing worse
 * than a little trust.
 */
public final class Lead {
	public static final int COME = 0, HOLD = 1, KNEEL = 2, KISS = 3, KINDS = 4;
	public static final int MIN_TRUST = 40, MIN_LIKING = 60;
	public static final int MAX_ORDERS = 6;
	/** Orders let go in a row after which the partner lets the matter rest. */
	public static final int PATIENCE = 2;
	public static final int OBEYED_TRUST = 2, OBEYED_LIKING = 1, DEFIED_TRUST = -1, AFTERCARE_TRUST = 3;
	/** The trust that each order needs, and the one that asks of the player in the open. */
	private static final int[] NEEDS = {10, 25, 40, 30};
	private static final int[] DEADLINE = {300, 400, 300, 300};
	/** Ticks a hold lasts, and a kneel. */
	public static final int HOLD_TICKS = 100, KNEEL_TICKS = 60;

	public enum Result { PENDING, OBEYED, DEFIED }

	private Lead() {
	}

	private static int mix(int value) {
		int h = (value ^ 0x7F4A7C15) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		return h;
	}

	/** One in three has it in them to lead, and not one with the submissive trait. */
	public static boolean dominant(int bits) {
		return !Consent.trait(bits) && (mix(bits * 31 + 3) >>> 8 & 0xFFFF) % 3 == 0;
	}

	/** A partner of a dominant leaning, who trusts and likes the player enough, and who is grown and not afraid. */
	public static boolean willing(int level, boolean dominant, int trust, int liking, boolean baby, boolean afraid) {
		return level >= Bond.PARTNER && dominant && trust >= MIN_TRUST && liking >= MIN_LIKING && !baby && !afraid;
	}

	public static int needs(int kind) {
		return NEEDS[kind];
	}

	public static int deadline(int kind) {
		return DEADLINE[kind];
	}

	/** The player's limits are a mask of the kinds ruled out: all are open to start. */
	public static boolean allowed(int excluded, int kind) {
		return (excluded & 1 << kind) == 0;
	}

	public static int toggle(int excluded, int kind, boolean allow) {
		return allow ? excluded & ~(1 << kind) : excluded | 1 << kind;
	}

	/** In the open, kneeling and kissing are asked only of a player of a bold partner who trusts them: {@link Consent#publicOk}. */
	public static boolean fitsPlace(int kind, boolean sheltered, int trust, boolean bold) {
		return sheltered || (kind != KNEEL && kind != KISS) || Consent.publicOk(trust, bold);
	}

	/** The next order: one not ruled out, with the trust it needs, that fits the place and is not the last one given; -1 if there is none. */
	public static int pick(int excluded, int trust, boolean sheltered, boolean bold, int last, int roll) {
		int[] fits = new int[KINDS];
		int count = 0;
		for (int kind = 0; kind < KINDS; kind++) {
			if (allowed(excluded, kind) && trust >= NEEDS[kind] && fitsPlace(kind, sheltered, trust, bold) && kind != last) {
				fits[count++] = kind;
			}
		}
		if (count == 0 && last >= 0 && allowed(excluded, last) && trust >= NEEDS[last] && fitsPlace(last, sheltered, trust, bold)) {
			return last;
		}
		return count == 0 ? -1 : fits[Math.floorMod(roll, count)];
	}

	/** Whether an order is kept, by how near the player is, how long they have held it, and how long it has stood. */
	public static Result judge(int kind, double distSq, int held, int age) {
		boolean kept = switch (kind) {
			case COME -> distSq <= 4.0;
			case HOLD -> held >= HOLD_TICKS;
			case KNEEL -> held >= KNEEL_TICKS;
			case KISS -> distSq <= 6.25;
			default -> false;
		};
		return kept ? Result.OBEYED : age >= DEADLINE[kind] ? Result.DEFIED : Result.PENDING;
	}

	public static int trustDelta(Result result) {
		return result == Result.OBEYED ? OBEYED_TRUST : result == Result.DEFIED ? DEFIED_TRUST : 0;
	}

	public static boolean letRest(int defiedInARow) {
		return defiedInARow >= PATIENCE;
	}

	/** Whether the session is a good meeting: at least two orders kept and more kept than let go. */
	public static boolean wentWell(int obeyed, int defied) {
		return obeyed >= 2 && obeyed > defied;
	}
}
