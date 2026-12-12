package dev.golfgti.crime;

/**
 * A body left where it will be seen, with a note on it, is a message, and a village reads it: while it lies there, and for
 * some days after, everyone is more afraid, pays up, and keeps the guards out of it. Remove the body and the direct effect ends.
 */
public final class Display {
	public enum Kin { NONE, GRIEF, VENGEANCE }

	/** Days the effect lingers once the body is gone. */
	public static final int LINGER_DAYS = 3;
	/** How far a message is read: villagers this near it see it. */
	public static final double READ = 24;

	private Display() {
	}

	/** 0 to 4: how strongly the message is felt, from the bodies there now or the ticks since the last one went. */
	public static int strength(int bodies, long sinceRemoved) {
		if (bodies > 0) {
			return bodies >= 3 ? 4 : 3;
		}
		long days = Math.max(0, sinceRemoved) / Fear.DAY;
		return (int) Math.max(0, LINGER_DAYS - days);
	}

	/** What a village's fear counts for while the message stands: the score, and ten for each degree of it. */
	public static int effective(int score, int strength) {
		return Math.min(Fear.MAX, score + strength * 10);
	}

	/** Chance bonus, in a hundred, that a village turns on the player: only where it is already afraid. */
	public static int mobBonus(int score, int strength) {
		return score >= Fear.MOB_FROM - 10 ? strength * 5 : 0;
	}

	/** Two villagers are kin when their bits fall in the same one of eight families. */
	public static boolean kin(int bitsA, int bitsB) {
		return Resolve.mix(bitsA, 9) % 8 == Resolve.mix(bitsB, 9) % 8;
	}

	/** What a relative of the dead makes of it: the brave seek revenge, the rest grieve. */
	public static Kin react(boolean relative, int courage) {
		if (!relative) {
			return Kin.NONE;
		}
		return courage >= 60 ? Kin.VENGEANCE : Kin.GRIEF;
	}

	/** Whether the body is one a village may read: of a person, not a child's, and not a stain. */
	public static boolean mayDisplay(boolean person, boolean child, boolean whole) {
		return person && !child && whole;
	}
}
