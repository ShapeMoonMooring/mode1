package dev.golfgti.village;

/**
 * Performing on the club's stage for tips, free of the game: what a move or a garment is worth, how the audience's size and the
 * player's name among the patrons raise it, and which request a move answers. Only grown patrons watch, and only where the world
 * allows adult play.
 */
public final class Showtime {
	/** What the player does that can be seen: the moves, a garment off, the last one off, a show of arousal. */
	public static final int SPIN = 0, POP = 1, SWAY = 2, STRUT = 3, GARMENT = 4, BARE = 5, SHOW = 6;
	public static final int KINDS = 7;

	private static final int[] WORTH = {3, 2, 2, 1, 6, 10, 4};
	/** A move done again at once is worth less: this many ticks before it counts in full. */
	public static final int FRESH = 60;
	/** How long a request stays open, and what it pays above the tips. */
	public static final int WINDOW = 300, BONUS = 8;
	/** Most one payout may be, in emeralds, and the ticks between payouts. */
	public static final int MAX_PAYOUT = 12, EVERY = 200;
	public static final int MAX_AUDIENCE = 8;
	public static final int MAX_REP = 100;
	/** The arousal at which a show of it is seen. */
	public static final int SHOW_AROUSAL = 60;

	private Showtime() {
	}

	/** Points for one thing done: the same kind again within {@link #FRESH} ticks is worth half, and never less than one. */
	public static int points(int kind, long sinceSame) {
		int worth = WORTH[kind];
		return sinceSame < FRESH ? Math.max(1, worth / 2) : worth;
	}

	/** The audience's share: nobody watching pays nothing; the most counted is {@link #MAX_AUDIENCE}. */
	public static double crowd(int watching) {
		return Math.min(MAX_AUDIENCE, Math.max(0, watching)) / 4.0;
	}

	/** Reputation among the patrons raises tips by up to half again. */
	public static double fame(int reputation) {
		return 1.0 + Math.min(MAX_REP, Math.max(0, reputation)) / 200.0;
	}

	/** The emeralds for the points gathered since the last payout, for this many watching and this name; at most {@link #MAX_PAYOUT}. */
	public static int payout(int points, int watching, int reputation) {
		return Math.min(MAX_PAYOUT, (int) Math.floor(points * crowd(watching) * fame(reputation) / 2.0));
	}

	/** What a request answered in time pays, the same raised by the name. */
	public static int bonus(int reputation) {
		return (int) Math.round(BONUS * fame(reputation));
	}

	/** A request for a thing is answered by that thing; one for a garment, by the next garment or the last. */
	public static boolean answers(int asked, int done) {
		return asked == done || asked == GARMENT && done == BARE;
	}

	public static boolean inTime(long askedAt, long now) {
		return now - askedAt <= WINDOW && now >= askedAt;
	}

	/** The thing a patron asks for, by roll: a garment only when there is one left to take off. */
	public static int request(int roll, boolean garmentsLeft) {
		int[] asks = garmentsLeft ? new int[] {SPIN, POP, SWAY, STRUT, GARMENT, SHOW} : new int[] {SPIN, POP, SWAY, STRUT, SHOW};
		return asks[Math.floorMod(roll, asks.length)];
	}

	/** Reputation grows by one for each set that earned something and by one for each request answered, up to {@link #MAX_REP}. */
	public static int reputationAfter(int reputation, int earned, int answered) {
		int gain = (earned > 0 ? 1 : 0) + answered;
		return Math.min(MAX_REP, Math.max(0, reputation) + gain);
	}

	/** Whether the player may begin a set: on the stage, in a world that allows it, unarmed, alive and not otherwise engaged. */
	public static boolean mayBegin(boolean adultRule, boolean onStage, boolean armed, boolean busy, boolean spectator) {
		return adultRule && onStage && !armed && !busy && !spectator;
	}

	/** Patrons who may watch: grown, awake, unafraid and not shocked into leaving. */
	public static boolean watches(boolean eligible, int temperament) {
		return eligible && temperament != Onlookers.SHOCKED;
	}

	/** Whether a patron tips: the amused do, the indifferent only now and then (by roll, one in three). */
	public static boolean tips(int temperament, int roll) {
		return temperament == Onlookers.AMUSED || temperament == Onlookers.INDIFFERENT && Math.floorMod(roll, 3) == 0;
	}

	/** The clothes still on, as steps: each armour piece worn is one, and the last is bare skin. */
	public static int stepsLeft(int armourWorn, boolean bare) {
		return bare ? 0 : armourWorn + 1;
	}
}
