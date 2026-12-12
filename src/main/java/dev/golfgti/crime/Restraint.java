package dev.golfgti.crime;

/**
 * Who may be tied up, and what tied up means to everything else: a captive is never a partner. {@link #held} is the one
 * rule every courtship, play, scene, stall and relief check defers to, so that a captive fails them all.
 */
public final class Restraint {
	public static final int FREE = 0;
	/** Hands tied: can be led, put in a car, held. */
	public static final int BOUND = 1;
	/** Tied to a chair: can be questioned. */
	public static final int CHAIR = 2;

	/** From this share of health or less a villager can be overpowered without a weapon on it. */
	public static final float SUBDUED_HEALTH = 0.5f;
	/** In-game ticks (three days) after which a captive nobody has come back for works itself loose. */
	public static final long ABANDONED = 72000;

	private Restraint() {
	}

	public static boolean held(int state) {
		return state == BOUND || state == CHAIR;
	}

	/** Whether this state leaves a body free for anything that needs a willing partner: only the free are. */
	public static boolean mayBePartner(int state) {
		return !held(state);
	}

	/** Beaten down, asleep or at the point of a weapon: a grown villager that cannot get away. */
	public static boolean subdued(boolean afraid, float healthShare, boolean asleep) {
		return afraid || asleep || healthShare <= SUBDUED_HEALTH;
	}

	/** Adults only, alive, not already held, and subdued. */
	public static boolean mayTie(boolean baby, boolean alive, int state, boolean subdued) {
		return !baby && alive && state == FREE && subdued;
	}

	/** Whether a captive's owner has been away so long that it gets free. */
	public static boolean abandoned(long heldTicks, boolean ownerNear, boolean ransomOpen) {
		return !ownerNear && !ransomOpen && heldTicks >= ABANDONED;
	}

	/** Whether a captive led by a player is close enough to follow, or must be waited for. */
	public static boolean follows(double distanceSquared) {
		return distanceSquared > 6.25 && distanceSquared <= 20 * 20;
	}
}
