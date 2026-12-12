package dev.golfgti.village;

/**
 * Filming a scene, free of the game: who agrees to be filmed and on what terms, what a tape is worth, and what follows
 * from selling one that was meant to stay between the two. Nothing is recorded without a yes given before the scene, and
 * a stop or the word during it throws the footage away.
 */
public final class Film {
	/** What the one filmed said of the tape: it stays between the two, or it may be sold. */
	public static final int JUST_US = 1, SELL_OK = 2;
	public enum Answer { NO_BABY, NO_STRANGER, NO, TOO_SOON, YES_JUST_US, YES_SELL }

	/** The level (see {@link Bond}) from which anyone agrees, and the trust it takes by temperament: the amused, the rest, the shocked. */
	public static final int MIN_LEVEL = Bond.LOVER;
	private static final int[] NEEDS = {80, 55, 65};
	/** The ticks before one who said no is asked again without minding, and what asking sooner costs in trust. */
	public static final long ASK_AGAIN = 2400L;
	public static final int PESTERED = -2;
	/** How long a yes lasts, and the shortest scene that makes a tape. */
	public static final long PERMIT = 6000L;
	public static final int MIN_SCENE = 400;
	/** Days before a sold tape is found out, at most; and the chance of its being found at all, in tenths. */
	public static final int MAX_DAYS = 6, FOUND_TENTHS = 7;

	/** What a breach costs: trust and liking, a hurt that lingers, and whether it ends the relationship. */
	public record Breach(int trust, int liking, int hurt, boolean leaves) {
	}

	private Film() {
	}

	/** The answer to being asked: a child or a stranger never agrees, and the trust needed is the more for the shocked. */
	public static Answer ask(boolean baby, int level, int trust, int temperament, boolean refusedRecently, int stance) {
		if (baby) {
			return Answer.NO_BABY;
		}
		if (level < MIN_LEVEL) {
			return Answer.NO_STRANGER;
		}
		if (refusedRecently) {
			return Answer.TOO_SOON;
		}
		int needs = temperament == Onlookers.SHOCKED ? NEEDS[0] : temperament == Onlookers.AMUSED ? NEEDS[1] : NEEDS[2];
		if (trust < needs) {
			return Answer.NO;
		}
		return stance == SELL_OK ? Answer.YES_SELL : Answer.YES_JUST_US;
	}

	/** A villager's stance on tapes, the same each time it is asked: the amused sell now and then, the shocked never. */
	public static int stance(int bits, int temperament) {
		int roll = (bits * 0x9E3779B1 >>> 8 & 0xFFFF) % 10;
		int sells = temperament == Onlookers.AMUSED ? 4 : temperament == Onlookers.INDIFFERENT ? 2 : 0;
		return roll < sells ? SELL_OK : JUST_US;
	}

	/** A tape is made of a scene that ran, was filmed with a yes, and was not stopped by either. */
	public static boolean recordable(boolean permitted, int age, boolean stripped, boolean whole, boolean spoiled) {
		return permitted && stripped && age >= MIN_SCENE && whole && !spoiled;
	}

	/** Emeralds for a tape of this many seconds, ten at the least. */
	public static int price(int seconds) {
		return Math.max(10, Math.min(40, 10 + seconds / 6));
	}

	/** Whether selling it breaks what was said. */
	public static boolean breach(int stance) {
		return stance == JUST_US;
	}

	/**
	 * The day a sold tape is found out, counting from the day it was sold, or -1 for never: the next day for certain for one
	 * who lives with the player or is their partner, otherwise seven times in ten within six days, by roll.
	 */
	public static int foundAfter(boolean partner, int roll) {
		if (partner) {
			return 1;
		}
		int r = Math.floorMod(roll, 100);
		if (r % 10 >= FOUND_TENTHS) {
			return -1;
		}
		return 1 + r / 10 % MAX_DAYS;
	}

	public static boolean due(int foundDay, int today) {
		return foundDay >= 0 && today >= foundDay;
	}

	/** The cost of finding out: great for anyone, greater still for a partner, who may leave. */
	public static Breach breachCost(int level, int trust, int liking) {
		boolean partner = level >= Bond.PARTNER;
		int lost = partner ? 55 : 40;
		int likingLost = partner ? 45 : 30;
		boolean leaves = partner && (trust - lost < 20 || liking - likingLost < 15);
		return new Breach(-lost, -likingLost, partner ? 80 : 60, leaves);
	}
}
