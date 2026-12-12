package dev.golfgti.village;

/**
 * Rough acts as an agreed part of love-making, free of the game: hair pulled, a slap, a hand at the throat. Only a grown
 * villager who likes or puts up with the act, knows the player well enough and trusts them enough; a refused act is declined
 * once and pressed again ends the scene. A hand at the throat is short, never hurts and lets go by itself.
 */
public final class Rough {
	/** The positions of the menu from here are the rough acts, {@link Taste#ROUGH_ACTS} of them. */
	public static final int FIRST_POSITION = 20;
	/** The relationship level (see {@link Bond}) from which they are open, and the trust each needs. */
	public static final int MIN_LEVEL = Bond.LOVER;
	private static final int[] NEEDS = {50, 55, 75};
	/** How long each lasts, the throat's being the hard cap: a hand there is never held longer. */
	public static final int HAIR_TICKS = 60, SLAP_TICKS = 8, CHOKE_TICKS = 30, CHOKE_CAP = 60;
	/** The acts one scene takes before they call a stop. */
	public static final int MAX_PER_SCENE = 6;

	public enum Verdict { OK, LOCKED, NOT_YET, DECLINES, STOPS, ENOUGH }

	private Rough() {
	}

	public static boolean isPosition(int position) {
		return position >= FIRST_POSITION && position < FIRST_POSITION + Taste.ROUGH_ACTS;
	}

	public static int kind(int position) {
		return position - FIRST_POSITION;
	}

	public static int needs(int kind) {
		return NEEDS[kind];
	}

	/** What an act asked for comes to: never one to a child, and never one refused. */
	public static Verdict decide(int kind, int taste, int level, int trust, int pressedBefore, int doneInScene, boolean baby) {
		if (baby || kind < 0 || kind >= Taste.ROUGH_ACTS) {
			return Verdict.LOCKED;
		}
		if (taste == Taste.REFUSES) {
			return pressedBefore == 0 ? Verdict.DECLINES : Verdict.STOPS;
		}
		if (level < MIN_LEVEL) {
			return Verdict.LOCKED;
		}
		if (trust < NEEDS[kind]) {
			return Verdict.NOT_YET;
		}
		return doneInScene >= MAX_PER_SCENE ? Verdict.ENOUGH : Verdict.OK;
	}

	public static int ticks(int kind) {
		return kind == Taste.HAIR ? HAIR_TICKS : kind == Taste.SLAP ? SLAP_TICKS : CHOKE_TICKS;
	}

	/** Whether the hand at the throat lets go: time, the cap, any harm to either, or the word. */
	public static boolean chokeReleased(int age, boolean damaged, boolean safeword, boolean sneaking) {
		return age >= CHOKE_TICKS || age >= CHOKE_CAP || damaged || safeword || sneaking;
	}

	public static int arousal(int kind, int taste) {
		return taste == Taste.LIKES ? (kind == Taste.CHOKE ? 8 : 6) : 1;
	}

	public static int liking(int taste) {
		return taste == Taste.LIKES ? 2 : 0;
	}

	public static int trust(int taste) {
		return taste == Taste.LIKES ? 1 : 0;
	}
}
