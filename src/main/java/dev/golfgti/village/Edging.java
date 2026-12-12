package dev.golfgti.village;

/**
 * Holding the end off against a clock, free of the game: how long the partner is willing to be held back, what a hold that
 * keeps to it is worth and what one cut short or dragged past what they bear costs.
 */
public final class Edging {
	/** What they will be held for, in ticks, when they enjoy it and when they put up with it. */
	public static final int ENJOYS_TICKS = 800, TOLERATES_TICKS = 400, TRUSTED_BONUS = 200;
	/** The partner calls it once the hold is this many times the target. */
	public static final int LIMIT_NUM = 3, LIMIT_DEN = 2;
	/** The hold is never kept past this: under the scene's own longest wait. */
	public static final int HARD_CAP = 1100;

	public enum Outcome { EARLY, SUCCESS, TOO_LONG }

	private Edging() {
	}

	/** The time the hold is to keep to: more for one who enjoys it, a little more for one who trusts the player well. */
	public static int target(int attitude, int trust) {
		if (attitude == Consent.REFUSES) {
			return 0;
		}
		return (attitude == Consent.ENJOYS ? ENJOYS_TICKS : TOLERATES_TICKS) + (trust >= 80 ? TRUSTED_BONUS : 0);
	}

	/** The longest the hold may go before the partner calls it. */
	public static int limit(int target) {
		return Math.min(HARD_CAP, target * LIMIT_NUM / LIMIT_DEN);
	}

	/** What the hold came to when it was let go, or when the partner called it. */
	public static Outcome outcome(int held, int target, int limit) {
		if (held > limit) {
			return Outcome.TOO_LONG;
		}
		return held >= target ? Outcome.SUCCESS : Outcome.EARLY;
	}

	/** The arousal the end is the stronger by: all of it for a hold kept to, a little for one cut short, none for one dragged out. */
	public static int arousal(Outcome outcome, int attitude) {
		return switch (outcome) {
			case SUCCESS -> attitude == Consent.ENJOYS ? 14 : 8;
			case EARLY -> 4;
			default -> 0;
		};
	}

	public static int trustDelta(Outcome outcome, int attitude) {
		return switch (outcome) {
			case SUCCESS -> attitude == Consent.ENJOYS ? 4 : 2;
			case EARLY -> 0;
			default -> Consent.TIRED;
		};
	}

	/** Whether the hold counts as a good one for what the villager remembers of the night. */
	public static boolean satisfying(Outcome outcome) {
		return outcome == Outcome.SUCCESS;
	}

	/** The clock as the player sees it: minutes and seconds. */
	public static String clock(int ticks) {
		int seconds = Math.max(0, ticks) / 20;
		return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
	}
}
