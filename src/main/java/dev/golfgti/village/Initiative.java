package dev.golfgti.village;

/** When a villager makes the first move, free of the game: how keen it is, what stops it, and how often it may. */
public final class Initiative {
	/** Ticks: the one asked may not be asked again by anyone for this long, and the same villager again, and after it was turned down. */
	public static final long PLAYER_WAIT = 6000, VILLAGER_WAIT = 12000, DECLINED_WAIT = 24000, IGNORED_WAIT = 6000;
	public static final int THRESHOLD = 55;
	public static final int MAX_CHANCE = 30;
	/** How long an offer stands, in ticks. */
	public static final int OFFER_LIFE = 700;
	/** How long a villager that has said yes keeps looking for somewhere private. */
	public static final int PRIVATE_LIFE = 3600;

	/** What stops a villager from making an advance, or a player from being asked. */
	public record Gate(boolean adultRule, boolean baby, boolean alive, boolean afraid, boolean busy, boolean asleep, boolean trading, boolean fighting,
			boolean playerBusy, boolean playerRiding, boolean armed, boolean pending) {
	}

	private Initiative() {
	}

	public static boolean free(Gate gate) {
		return gate.adultRule() && !gate.baby() && gate.alive() && !gate.afraid() && !gate.busy() && !gate.asleep() && !gate.trading() && !gate.fighting()
				&& !gate.playerBusy() && !gate.playerRiding() && !gate.armed() && !gate.pending();
	}

	/** How keen it is: liking and trust most, then its own arousal, the level and what it remembers, less any hurt. */
	public static int score(int liking, int trust, int arousal, int level, int mood, int hurt) {
		return liking / 2 + trust * 3 / 10 + arousal / 5 + level * 5 + mood - hurt / 2;
	}

	/** The chance in a hundred, at each look, that it speaks: nothing under the threshold. */
	public static int chance(int score, int level) {
		if (score < THRESHOLD) {
			return 0;
		}
		return Math.min(MAX_CHANCE, (score - THRESHOLD) / 2 + 2 + level * 2);
	}

	/** The shocked are slow to start, the amused quick. */
	public static int temperament(int temperament) {
		return temperament == Onlookers.SHOCKED ? -10 : temperament == Onlookers.AMUSED ? 6 : 0;
	}

	public static boolean ready(long now, long villagerNext, long playerNext) {
		return now >= villagerNext && now >= playerNext;
	}

	public static boolean speaks(int chance, int roll) {
		return roll < chance;
	}

	/** One who takes the lead may offer to, when it has the standing; otherwise it proposes an act. */
	public static boolean offersLead(boolean willingToLead, int roll) {
		return willingToLead && roll < 35;
	}

	/** A line of the villager's own: private if both are sheltered, else it proposes going somewhere private first. */
	public static boolean needsPrivacy(boolean sheltered) {
		return !sheltered;
	}
}
