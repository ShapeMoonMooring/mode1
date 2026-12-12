package dev.golfgti.village;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * The rules of pointing a villager where to go and what to do there, with no game in them: who may be directed, why they
 * obey (a bond, fear, a favour, a few emeralds), what they refuse, when an order ends, where a group stands, and who counts as
 * coerced. {@link Direct} applies them to the world.
 */
public final class Directing {
	/** What they are told to do on arrival. */
	public static final int STAND = 0, SIT = 1, LIE = 2, KNEEL = 3, FOLLOW = 4, RELEASE = 5, MODES = 6;

	/** Why they obey; FEAR is the only coerced one. */
	public enum Route { NONE, BOND, FEAR, FAVOUR, PAID }

	public enum Reply {
		OK, BABY, BUSY, SHOP, ASLEEP, CAPTIVE,
		/** Will not, and does not say why. */
		REFUSE_STRANGER, REFUSE_BIG, REFUSE_HURT, NEEDS_PAYMENT,
		/** Frightened, but braver than that: refuses, runs, or runs for help. */
		DEFY_REFUSE, DEFY_RUN, DEFY_HELP
	}

	public enum Release { NONE, HURT, STUCK, OWNER_GONE, OWNER_FAR, TIMEOUT, THREAT_GONE }

	/** What is known of the villager and the player, gathered by the caller. */
	public record Facts(boolean baby, boolean alive, boolean asleep, boolean atWork, boolean busy, boolean captive, int level, int trust, int liking,
			int hurt, int courage, int bits, boolean submissive, boolean threatened, int standing, int emeralds) {
	}

	public record Verdict(Reply reply, Route route, int cost) {
		public boolean ok() {
			return reply == Reply.OK;
		}
	}

	/** How the owner and the order stand now. */
	public record Status(long held, long ownerAway, long farFor, long threatGone, boolean hurt, boolean stuck) {
	}

	/** Trust and bond a villager needs to take any instruction willingly. */
	public static final int LOVER_TRUST = 35, SUBMISSIVE_TRUST = 40, SUBMISSIVE_LIE_TRUST = 55;
	/** A favour for one who likes the player this much; or for this many emeralds. */
	public static final int FAVOUR_LIKING = 40, PRICE = 2;
	/** A recent hurt this bad and they will not do a thing. */
	public static final int HURT_LIMIT = 30;
	/** A district's fear of the player (a "terrified" standing) that is enough to be obeyed. */
	public static final int FEAR_STANDING = 58;
	/** Ticks a fear-driven villager stays out of every play, courtship and scene after the order ends. */
	public static final long COOL_OFF = 6000;
	public static final int MOST_SELECTED = 8;
	public static final double SELECT_RANGE = 24, TARGET_RANGE = 48;
	/** Ticks: leaving the player's order for good, and how long without progress counts as stuck. */
	public static final long OWNER_AWAY_BOND = 6000, OWNER_AWAY = 1200, FAR_FOR = 600, THREAT_GRACE = 200, STUCK_TICKS = 160;
	public static final double FAR_AWAY = 96;

	private Directing() {
	}

	public static int next(int mode) {
		return (mode + 1) % MODES;
	}

	/** A mode that needs no place to go to. */
	public static boolean placeless(int mode) {
		return mode == FOLLOW || mode == RELEASE;
	}

	// ---------------------------------------------------------------- who obeys, and why

	public static boolean eligible(boolean baby, boolean alive, boolean sleeping, boolean atWork, boolean busy, boolean captive) {
		return reason(baby, alive, sleeping, atWork, busy, captive) == Reply.OK;
	}

	private static Reply reason(boolean baby, boolean alive, boolean sleeping, boolean atWork, boolean busy, boolean captive) {
		if (baby) {
			return Reply.BABY;
		}
		if (!alive) {
			return Reply.BUSY;
		}
		if (captive) {
			return Reply.CAPTIVE;
		}
		if (busy) {
			return Reply.BUSY;
		}
		if (sleeping) {
			return Reply.ASLEEP;
		}
		return atWork ? Reply.SHOP : Reply.OK;
	}

	/** A partner, a lover who trusts, or a submissive one who trusts enough: takes simple directions without being pushed. */
	public static boolean bondWilling(int level, int trust, boolean submissive, int mode) {
		if (level >= Bond.PARTNER || level >= Bond.LOVER && trust >= LOVER_TRUST) {
			return true;
		}
		return submissive && trust >= (mode == LIE ? SUBMISSIVE_LIE_TRUST : SUBMISSIVE_TRUST);
	}

	/** Whether fear alone is a reason: a weapon in the player's hand in sight, or a district that dreads them. */
	public static boolean frightening(boolean threatened, int standing) {
		return threatened || standing >= FEAR_STANDING;
	}

	/** The chance in a hundred that one frightened refuses anyway: the braver, the likelier; the more pressure, the less. */
	public static int defiance(int courage, boolean threatened, int standing) {
		int pressure = (threatened ? 40 : 0) + Math.min(50, standing / 2);
		return Math.max(0, Math.min(90, courage - pressure - 20));
	}

	/** What the brave do instead, from their id: most call for help or run, the bold of them stand and say no. */
	public static Reply defiantReply(int courage, int bits) {
		if (courage >= 70) {
			return Reply.DEFY_REFUSE;
		}
		return (bits >>> 13 & 1) == 0 ? Reply.DEFY_HELP : Reply.DEFY_RUN;
	}

	/** What a favour from one who is not a friend is: somewhere else to stand, or to sit down. Never lying down, kneeling or following. */
	public static boolean smallFavour(int mode) {
		return mode == STAND || mode == SIT;
	}

	/** Judges one villager for one instruction. {@code roll} is 0-99. */
	public static Verdict judge(Facts f, int mode, int roll) {
		Reply reason = reason(f.baby(), f.alive(), f.asleep(), f.atWork(), f.busy(), f.captive());
		if (reason != Reply.OK) {
			return new Verdict(reason, Route.NONE, 0);
		}
		if (mode == RELEASE) {
			return new Verdict(Reply.OK, Route.NONE, 0);
		}
		if (bondWilling(f.level(), f.trust(), f.submissive(), mode)) {
			return new Verdict(Reply.OK, Route.BOND, 0);
		}
		if (frightening(f.threatened(), f.standing())) {
			if (roll < defiance(f.courage(), f.threatened(), f.standing())) {
				return new Verdict(defiantReply(f.courage(), f.bits()), Route.NONE, 0);
			}
			return new Verdict(Reply.OK, Route.FEAR, 0);
		}
		if (f.hurt() >= HURT_LIMIT) {
			return new Verdict(Reply.REFUSE_HURT, Route.NONE, 0);
		}
		if (!smallFavour(mode)) {
			return new Verdict(Reply.REFUSE_BIG, Route.NONE, 0);
		}
		if (f.liking() >= FAVOUR_LIKING) {
			return new Verdict(Reply.OK, Route.FAVOUR, 0);
		}
		if (f.emeralds() >= PRICE) {
			return new Verdict(Reply.OK, Route.PAID, PRICE);
		}
		return new Verdict(f.liking() > 0 || f.trust() > Consent.START_TRUST ? Reply.NEEDS_PAYMENT : Reply.REFUSE_STRANGER, Route.NONE, 0);
	}

	// ---------------------------------------------------------------- how long

	/** The ticks an order holds at most; 0 for none (following ends when released or the player goes). */
	public static long holdLimit(Route route, int mode) {
		return switch (route) {
			case BOND -> mode == FOLLOW ? 0 : 12000;
			case FEAR -> 3600;
			case FAVOUR -> 2400;
			case PAID -> 1200;
			default -> 1;
		};
	}

	/** Why an order ends now, if it does. Every order ends: none holds a villager for ever. */
	public static Release release(Route route, int mode, Status s) {
		if (s.hurt()) {
			return Release.HURT;
		}
		if (s.stuck()) {
			return Release.STUCK;
		}
		if (s.ownerAway() > (route == Route.BOND ? OWNER_AWAY_BOND : OWNER_AWAY)) {
			return Release.OWNER_GONE;
		}
		long limit = holdLimit(route, mode);
		if (limit > 0 && s.held() > limit) {
			return Release.TIMEOUT;
		}
		if (route == Route.FEAR && s.threatGone() > THREAT_GRACE) {
			return Release.THREAT_GONE;
		}
		if (mode != FOLLOW && route != Route.BOND && s.farFor() > FAR_FOR) {
			return Release.OWNER_FAR;
		}
		return Release.NONE;
	}

	/** Reached, near enough to its place. */
	public static boolean arrived(double dx, double dz, double dy) {
		return dx * dx + dz * dz < 1.3 * 1.3 && Math.abs(dy) < 1.5;
	}

	/** Whether this distance is real progress towards a place, over the best so far. */
	public static boolean progressed(double best, double now) {
		return now < best - 0.75;
	}

	// ---------------------------------------------------------------- coercion

	/** Under fear-direction, or still cooling off after it: no intimacy, courtship, play, filming, undressing or stall for them. */
	public static boolean coerced(Route route, long now, long coolUntil) {
		return route == Route.FEAR || now < coolUntil;
	}

	public static long coolUntil(long now) {
		return now + COOL_OFF;
	}

	// ---------------------------------------------------------------- where a group stands

	/**
	 * Up to {@code count} distinct cells around the target (0, 0), the nearest first, that {@code free} accepts, within
	 * {@code radius}: so that a group does not stack on one block.
	 */
	public static List<int[]> spread(int count, int radius, BiPredicate<Integer, Integer> free) {
		List<int[]> cells = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz <= radius * radius) {
					cells.add(new int[] {dx, dz});
				}
			}
		}
		cells.sort(Comparator.<int[]>comparingInt(c -> c[0] * c[0] + c[1] * c[1]).thenComparingDouble(c -> Math.atan2(c[1], c[0])));
		List<int[]> out = new ArrayList<>();
		for (int[] cell : cells) {
			if (out.size() >= count) {
				break;
			}
			if (free.test(cell[0], cell[1])) {
				out.add(cell);
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- what is kept

	/** One instruction as kept with the villager: who gave it, what, why, since when, where, and whether they have got there. */
	public record Order(UUID owner, int mode, Route route, long since, long ownerSeen, double x, double y, double z, float yaw, boolean arrived) {
		public String encode() {
			return owner + "|" + mode + "|" + route.ordinal() + "|" + since + "|" + ownerSeen + "|" + x + "|" + y + "|" + z + "|" + yaw + "|" + (arrived ? 1 : 0);
		}

		public static Order decode(String text) {
			if (text == null || text.isEmpty()) {
				return null;
			}
			try {
				String[] p = text.split("\\|");
				if (p.length < 10) {
					return null;
				}
				int mode = Integer.parseInt(p[1]);
				int route = Integer.parseInt(p[2]);
				if (mode < 0 || mode >= MODES || route <= 0 || route >= Route.values().length) {
					return null;
				}
				double x = Double.parseDouble(p[5]);
				double y = Double.parseDouble(p[6]);
				double z = Double.parseDouble(p[7]);
				if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
					return null;
				}
				return new Order(UUID.fromString(p[0]), mode, Route.values()[route], Long.parseLong(p[3]), Long.parseLong(p[4]), x, y, z, Float.parseFloat(p[8]), "1".equals(p[9]));
			} catch (RuntimeException e) {
				return null;
			}
		}
	}
}
