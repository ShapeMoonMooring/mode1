package dev.golfgti.village;

/**
 * Being tied, blindfolded, gagged or clamped in a session of play, free of the game: who may be, how long each is borne,
 * where a body is put on the furniture, and the reasons that undo all of it. Every reason is honoured at once and costs the
 * player nothing but, where it was the other's call, trust.
 */
public final class Restraint {
	/** What the other is tied to: the bed frame (the value is also the {@code TIED} pose), the cross, the stocks. */
	public static final int NONE = 0, BED = 1, CROSS = 2, STOCKS = 3;
	/** Worn on the body, as bits. */
	public static final int BLINDFOLD = 1, GAG = 2, CLAMPS = 4;
	/** Past this far from the player nothing stays on or tied. */
	public static final double WALKED_OFF = 8.0;
	/** Where the one tied stands before the furniture, and how far behind them the player stands. */
	public static final double STAND_OFF = 0.55, BEHIND = 0.8;

	public enum Release { NONE, SAFEWORD, SIGNAL, LIMIT, TRUST, DAMAGE, DISTANCE, OFFLINE, AFRAID, GONE, TIME }

	/** How the one with a gag says stop: aloud, or by tapping out and dropping what they were given to drop. */
	public enum Signal { VOICE, TAP }

	/** Everything that may end it, as it stands this moment. */
	public record State(boolean safeword, boolean signal, boolean limitHit, int trust, int trustNeeded, double distSq, boolean damaged, boolean offline, boolean afraid,
			boolean gone, long held, long limit) {
	}

	private Restraint() {
	}

	/** Never a child, nobody dead, frightened or held by another system (roped, in a boot), and only where the world allows adult play. */
	public static boolean eligible(boolean baby, boolean alive, boolean afraid, boolean captive, boolean adultRule) {
		return !baby && alive && !afraid && !captive && adultRule;
	}

	/** The reason to let go, if there is one; the first that applies, the player's own word before anything else. */
	public static Release release(State s) {
		if (s.safeword()) {
			return Release.SAFEWORD;
		}
		if (s.offline()) {
			return Release.OFFLINE;
		}
		if (s.signal()) {
			return Release.SIGNAL;
		}
		if (s.limitHit()) {
			return Release.LIMIT;
		}
		if (s.damaged()) {
			return Release.DAMAGE;
		}
		if (s.afraid()) {
			return Release.AFRAID;
		}
		if (s.gone()) {
			return Release.GONE;
		}
		if (s.trust() < s.trustNeeded()) {
			return Release.TRUST;
		}
		if (s.distSq() > WALKED_OFF * WALKED_OFF) {
			return Release.DISTANCE;
		}
		if (s.limit() > 0 && s.held() >= s.limit()) {
			return Release.TIME;
		}
		return Release.NONE;
	}

	/** How long one bears it before calling a stop: twice as long if they enjoy it. */
	public static long limitTicks(int play, int attitude) {
		long base = switch (play) {
			case Consent.BOND -> 3000L;
			case Consent.BLIND -> 3000L;
			case Consent.GAG -> 1800L;
			case Consent.CLAMP -> 1200L;
			default -> 2400L;
		};
		return attitude == Consent.ENJOYS ? base * 2 : base;
	}

	/** A gagged one cannot speak: they signal. The signal ends everything exactly as the safeword does. */
	public static Signal signal(int gear) {
		return (gear & GAG) != 0 ? Signal.TAP : Signal.VOICE;
	}


	public static boolean furniture(int kind) {
		return kind == CROSS || kind == STOCKS;
	}

	/** The pose the one tied takes, by the poses of {@link Intimacy}. */
	public static int pose(int kind) {
		return switch (kind) {
			case STOCKS -> Intimacy.BENT;
			case BED -> Intimacy.LYING;
			default -> Intimacy.STAND;
		};
	}

	/** A spot and the way it faces, as the scene's anchor needs them. */
	public record Spot(double x, double z, float yaw) {
	}

	/**
	 * The player's anchor for a body held before a piece of furniture whose front looks the way (fx, fz) from the centre of its
	 * block at (cx, cz): the body stands {@link #STAND_OFF} before it, facing it, and the player {@link #BEHIND} that, both turned
	 * to it. Returns the player's place and the heading the pair share.
	 */
	public static Spot anchor(double cx, double cz, double fx, double fz) {
		double bx = cx + fx * STAND_OFF;
		double bz = cz + fz * STAND_OFF;
		float yaw = (float) Math.toDegrees(Math.atan2(fx, -fz));
		return new Spot(bx + fx * BEHIND, bz + fz * BEHIND, yaw);
	}

	/** The body's place for that anchor, as the scene puts it: the player's place less one stride ahead. */
	public static double[] bodyAt(Spot anchor) {
		double rad = Math.toRadians(anchor.yaw());
		return new double[] {anchor.x() + -Math.sin(rad) * BEHIND, anchor.z() + Math.cos(rad) * BEHIND};
	}

}
