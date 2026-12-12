package dev.golfgti.crime;

/** What a survivor of violence keeps for good, told from what was done and what the wound system already holds. */
public final class Injuries {
	/** Parts of the body as {@code Trauma} has them: head 1, arms 2 and 4, legs 8 and 16, torso 32. */
	public static final int PARTS = 63;
	public static final int MOST_FINGERS = 10;
	/** A villager that has got a limp walks at this share of its speed. */
	public static final float LIMP_SPEED = 0.78f;

	public enum Grudge { NONE, FLEES, HATES }

	private Injuries() {
	}

	/**
	 * The scars a blow leaves: those parts that were hit, if it took at least a quarter of the villager's health; a
	 * part picked from its bits if it is not known where. {@code roll} runs from 0 to 99.
	 */
	public static int scars(int hitParts, float takenShare, int bits, int roll) {
		if (takenShare < 0.25f || roll >= Math.min(100, (int) (takenShare * 160f))) {
			return 0;
		}
		int hit = hitParts & PARTS;
		return hit != 0 ? hit : 1 << Resolve.mix(bits, 70) % 6;
	}

	/** A broken leg may not set right. */
	public static boolean limps(boolean brokenLeg, boolean lostLeg, int roll) {
		return lostLeg || brokenLeg && roll < 70;
	}

	public static int fingers(int had, int lost) {
		return Math.max(0, Math.min(MOST_FINGERS, had + lost));
	}

	/** Whether a villager of this kind may lose a finger: grown, alive, with fingers left. */
	public static boolean mayLoseFinger(boolean baby, boolean alive, int lost) {
		return !baby && alive && lost < MOST_FINGERS;
	}

	/** Whether this has anything lasting to show. */
	public static boolean marked(int scars, boolean limp, int fingers) {
		return scars != 0 || limp || fingers > 0;
	}

	/** What a survivor does about the one who did it: the timid run from sight, the rest hold it against them. */
	public static Grudge grudge(int courage, boolean marked) {
		if (!marked) {
			return Grudge.NONE;
		}
		return courage < 50 ? Grudge.FLEES : Grudge.HATES;
	}

	/** A grudge-holder joins a crowd that comes for the player: the ones who hate, and those of the brave that are marked. */
	public static boolean joinsMob(Grudge grudge, int courage) {
		return grudge == Grudge.HATES || grudge == Grudge.FLEES && courage >= 35;
	}
}
