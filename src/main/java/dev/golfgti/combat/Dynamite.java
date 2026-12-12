package dev.golfgti.combat;

/**
 * What a stick of dynamite is, apart from the game: how long its fuse burns, how far it is thrown, and what it
 * leaves of a body by how near that body stood and how much of the blast reached it.
 */
public final class Dynamite {
	/** The fuse burns four seconds from the match, in the hand or out of it. */
	public static final int FUSE_TICKS = 80;
	/** A little less than a block of TNT. */
	public static final float POWER = 3.6f;
	/** Past this many blocks the blast tears nothing. */
	public static final double REACH = 7.0;
	/** The lengths the fuse is drawn at as it burns down. */
	public static final int STAGES = 6;

	/** What is left of a body. */
	public enum Fate {
		WHOLE, MAIMED, TORN, IN_PIECES
	}

	private Dynamite() {
	}

	/** How much of the fuse is gone this many ticks after it was lit, 0 to 1. */
	public static float burnt(int ticksLit) {
		return Math.max(0f, Math.min(1f, ticksLit / (float) FUSE_TICKS));
	}

	public static int stage(float burnt) {
		return Math.max(0, Math.min(STAGES - 1, (int) (burnt * STAGES)));
	}

	/** Blocks a tick as it leaves the hand: the arm is drawn back over the first three quarters of a second. */
	public static float throwSpeed(int ticksHeld) {
		return 0.7f + 0.55f * Math.max(0f, Math.min(1f, ticksHeld / 15f));
	}

	/** How much of the blast a body takes, 0 to 1: all of it at the stick, none at the edge or behind a wall. */
	public static float closeness(double distance, float exposure) {
		return (float) Math.max(0.0, 1.0 - distance / REACH) * Math.max(0f, Math.min(1f, exposure));
	}

	/**
	 * Within three blocks in the open nothing is left to pick up; to four and a half limbs come off; to six it is
	 * laid open and its bones broken.
	 */
	public static Fate fate(float closeness) {
		return closeness >= 0.6f ? Fate.IN_PIECES : closeness >= 0.35f ? Fate.TORN : closeness >= 0.15f ? Fate.MAIMED : Fate.WHOLE;
	}
}
