package dev.golfgti.crime;

/** A kidnapping for money: what the family answers, how the handover goes, and what hunger does to the victim. */
public final class Ransom {
	public enum Decision { PAY, HAGGLE, REFUSE, AMBUSH }

	public enum Outcome { PAID, SHORT, AMBUSHED, SNATCHED, NO_SHOW }

	/** A case's stage. */
	public static final int DELIVERED = 1, ANSWERED = 2, CLOSED = 3;

	/** Ticks the family takes to answer at least, and at most; to come to the meeting; and that the meeting is open. */
	public static final int ANSWER_MIN = 1200, ANSWER_SPREAD = 2400, MEET_AFTER = 1200, WINDOW = 3600;
	public static final int WORD_MAX = 6;
	/** How far from a victim's home a note still reaches family. */
	public static final double REACH = 48;

	private Ransom() {
	}

	/** A victim's price, from what it is worth: twice its own wealth. */
	public static int demand(int victimWealth) {
		return Math.max(6, victimWealth * 2);
	}

	/** In ticks, how long the family takes over its answer. */
	public static int answerDelay(int bits) {
		return ANSWER_MIN + Resolve.mix(bits, 60) % ANSWER_SPREAD;
	}

	/** From 0 (a corpse) to 100: the victim as the family would find it. */
	public static int condition(float healthShare, int hunger, boolean alive) {
		if (!alive) {
			return 0;
		}
		int c = (int) (healthShare * 100f) - hunger * 15;
		return Math.max(1, Math.min(100, c));
	}

	/**
	 * What the family decides. {@code word} is how well the player has kept faith before, from {@code -WORD_MAX} up;
	 * {@code roll} runs from 0 to 99.
	 */
	public static Decision decide(int demand, int familyWealth, int condition, int fear, int word, int courage, int roll) {
		if (condition <= 0) {
			return Decision.REFUSE;
		}
		float afford = familyWealth * 3f * (1f + fear / 200f + (condition < 50 ? 0.3f : 0f));
		if (demand > afford * 2f) {
			return Decision.REFUSE;
		}
		int ambush = courage / 2 - fear / 3 - word * 8 - (condition < 40 ? 10 : 0);
		ambush = Math.max(0, Math.min(60, ambush));
		if (roll < ambush) {
			return Decision.AMBUSH;
		}
		return demand <= afford ? Decision.PAY : Decision.HAGGLE;
	}

	/** What the family says it will bring. */
	public static int offer(Decision decision, int demand, int familyWealth) {
		return switch (decision) {
			case PAY -> demand;
			case HAGGLE -> Math.max(1, Math.min((int) (demand * 0.6f), familyWealth * 3));
			default -> 0;
		};
	}

	/**
	 * How it goes when both are there with the victim: an ambush if that was the plan; otherwise the family may take
	 * the victim and run if the player carries no weapon, may bring less, or pays what it said.
	 */
	public static Outcome handover(Decision decision, boolean victimPresent, boolean playerArmed, int roll) {
		if (!victimPresent || decision == Decision.REFUSE) {
			return Outcome.NO_SHOW;
		}
		if (decision == Decision.AMBUSH) {
			return Outcome.AMBUSHED;
		}
		if (roll < 8 && !playerArmed) {
			return Outcome.SNATCHED;
		}
		if (decision == Decision.HAGGLE || roll < 25) {
			return Outcome.SHORT;
		}
		return Outcome.PAID;
	}

	/** Emeralds dropped at the meeting. */
	public static int paid(Outcome outcome, Decision decision, int demand, int offered) {
		return switch (outcome) {
			case PAID -> offered;
			case SHORT -> decision == Decision.HAGGLE ? offered : Math.max(1, demand * 7 / 10);
			default -> 0;
		};
	}

	/** Whether the victim goes free with the money, which is so for any outcome in which money changes hands. */
	public static boolean released(Outcome outcome) {
		return outcome == Outcome.PAID || outcome == Outcome.SHORT;
	}

	/** The change to the player's word: kept when released, and lost for good, to the most, when the victim is dead. */
	public static int wordChange(Outcome outcome, boolean victimDead) {
		if (victimDead) {
			return -3;
		}
		return released(outcome) ? 1 : 0;
	}

	public static int word(int word, int change) {
		return Math.max(-WORD_MAX, Math.min(WORD_MAX, word + change));
	}

	/** 0 fed, 1 hungry (slow), 2 starving (harm), 3 dead of it, from the ticks since a meal. */
	public static int hunger(long sinceFed) {
		return sinceFed < 12000 ? 0 : sinceFed < 24000 ? 1 : sinceFed < 72000 ? 2 : 3;
	}

	/** Whether this recipient is near enough the victim's home to be its people. */
	public static boolean family(double distanceSquared) {
		return distanceSquared <= REACH * REACH;
	}

	/** The fear a kidnapping that ends in a death is worth, at most. */
	public static boolean timedOut(long now, long meetAt) {
		return now > meetAt + WINDOW;
	}
}
