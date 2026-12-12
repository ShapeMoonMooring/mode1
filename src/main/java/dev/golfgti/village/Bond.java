package dev.golfgti.village;

/**
 * How things stand between a villager and a player, as what has passed between them tells: stranger, acquaintance,
 * lover, partner; what each is worth, and what a partner makes of seeing the player with another.
 */
public final class Bond {
	public static final int STRANGER = 0, ACQUAINTANCE = 1, LOVER = 2, PARTNER = 3;
	/** Good meetings, and more of them than bad, that make a lover. */
	public static final int LOVER_GOOD = 3;
	/** The standing a villager needs to be asked to make love, by level; and the same when the one has been wronged lately. */
	private static final int[] LOVE_DISCOUNT = {0, 0, 10, 20};

	public enum Jealousy { SHRUG, HURT, ANGRY, TURNED_ON }

	private Bond() {
	}

	public static int level(Memory memory, boolean partnered) {
		if (partnered) {
			return PARTNER;
		}
		if (memory.good() >= LOVER_GOOD && memory.good() >= 2 * memory.bad()) {
			return LOVER;
		}
		return memory.count() > 0 ? ACQUAINTANCE : STRANGER;
	}

	/** How well it must like the player to make love, as the level and the day's mood have it. */
	public static int loveNeeds(int level, Memory memory, int day) {
		return Math.max(Courtship.FOR_KISS, Courtship.FOR_LOVE - LOVE_DISCOUNT[level] - Math.max(0, memory.mood()) / 3 + memory.hurtAt(day) / 5);
	}

	/** Not today: it was hurt badly, or the last time ended in a stop. */
	public static boolean refusesToday(Memory memory, int day) {
		return memory.hurtAt(day) >= 40 || memory.sourToday(day);
	}

	/** How much the village's gossip of the player is raised in a trade: a lover gives a better price, a partner better still. */
	public static int tradeGossip(int level) {
		return level >= PARTNER ? 4 : level >= LOVER ? 2 : 0;
	}

	/** Only a partner minds; by temperament: the shocked are angry, the amused are turned on or hurt, the rest hurt or shrug. */
	public static Jealousy jealousy(int level, int temperament, int bits) {
		if (level < PARTNER) {
			return Jealousy.SHRUG;
		}
		int pick = (bits >>> 3 & 0xFF) % 6;
		return switch (temperament) {
			case Onlookers.SHOCKED -> Jealousy.ANGRY;
			case Onlookers.AMUSED -> pick < 3 ? Jealousy.TURNED_ON : Jealousy.HURT;
			default -> pick < 4 ? Jealousy.HURT : Jealousy.SHRUG;
		};
	}

	public static int likingLoss(Jealousy jealousy) {
		return switch (jealousy) {
			case ANGRY -> 10;
			case HURT -> 6;
			case TURNED_ON -> 2;
			default -> 0;
		};
	}

	public static int trustLoss(Jealousy jealousy) {
		return jealousy == Jealousy.ANGRY ? 3 : jealousy == Jealousy.HURT ? 2 : 0;
	}

	public static int hurtGain(Jealousy jealousy) {
		return jealousy == Jealousy.ANGRY ? 50 : jealousy == Jealousy.HURT ? 35 : 0;
	}

	/** A home as stored on the villager: x, y, z and the world it is in. */
	public static String packHome(int x, int y, int z, String dimension) {
		return x + "," + y + "," + z + "," + dimension;
	}

	/** The coordinates of a stored home in the given world, or null if it is none, or in another world. */
	public static int[] unpackHome(String text, String dimension) {
		if (text == null) {
			return null;
		}
		String[] part = text.split(",", 4);
		if (part.length < 4 || !part[3].equals(dimension)) {
			return null;
		}
		try {
			return new int[] {Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(part[2])};
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
