package dev.golfgti.crime;

/**
 * What a tied villager does under questioning. Each is made the same every time from its own bits: how hard it is to
 * break, whether it lies first. Threats work on cowards, beatings risk the senses, and a blade shortens the wait.
 */
public final class Resolve {
	public enum Method { THREAT, BEAT, FINGER }

	public enum Outcome { HOLDS, LIES, TELLS, PASSES_OUT, NOTHING_MORE }

	/** What it is that is given up. */
	public enum Kind { STASH, DEBT, NAME }

	/** Pressure up to 127, blows up to 31, whether it lied, whether it has told the truth. */
	public record State(int pressure, int beatings, boolean lied, boolean told) {
		public static final State NONE = new State(0, 0, false, false);

		public int pack() {
			return pressure & 127 | (beatings & 31) << 7 | (lied ? 1 << 12 : 0) | (told ? 1 << 13 : 0);
		}

		public static State unpack(int bits) {
			return new State(bits & 127, bits >> 7 & 31, (bits >> 12 & 1) != 0, (bits >> 13 & 1) != 0);
		}
	}

	public record Step(State state, Outcome outcome, float harm, boolean newlyOut) {
	}

	private Resolve() {
	}

	static int mix(int bits, int salt) {
		int h = (bits ^ salt * 0x27D4EB2F) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		return (h ^ h >>> 13) & 0x7FFFFFFF;
	}

	/** From 0, a coward, to 100. */
	public static int courage(int bits) {
		return mix(bits, 1) % 101;
	}

	/** Two in five lie before they tell the truth. */
	public static boolean liar(int bits) {
		return mix(bits, 2) % 100 < 40;
	}

	/** The pressure at which it gives something up. */
	public static int breakPoint(int bits) {
		return 45 + (int) (courage(bits) * 0.55f);
	}

	public static int gain(Method method, int courage, boolean armed) {
		return switch (method) {
			case THREAT -> armed ? 16 + (int) ((100 - courage) * 0.2f) : 3;
			case BEAT -> 13 + (int) ((100 - courage) * 0.06f);
			case FINGER -> 34;
		};
	}

	/** The chance in a hundred that this blow leaves it senseless. */
	public static int passOutChance(Method method, int beatings, float healthShare, int courage) {
		if (method == Method.THREAT) {
			return 0;
		}
		int base = method == Method.FINGER ? 28 : 8;
		int chance = base + beatings * 9 + (int) ((1f - healthShare) * 60f) - courage / 7;
		return Math.max(0, Math.min(90, chance));
	}

	/** The harm of a blow: nothing for a threat. */
	public static float harm(Method method, int bits, int beatings) {
		return switch (method) {
			case THREAT -> 0f;
			case BEAT -> 2f + mix(bits, 50 + beatings) % 3;
			case FINGER -> 3f;
		};
	}

	public static int passOutTicks(int bits) {
		return 600 + mix(bits, 7) % 600;
	}

	/**
	 * One question put with one method. Past {@code outUntil} it is awake. While it is out nothing comes of a question,
	 * and blows still land: beating on, it may die, and what it knew goes with it.
	 */
	public static Step step(State state, Method method, int bits, boolean armed, float healthShare, long now, long outUntil) {
		int courage = courage(bits);
		int beatings = Math.min(31, state.beatings() + (method == Method.THREAT ? 0 : 1));
		float harm = harm(method, bits, state.beatings());
		if (now < outUntil) {
			return new Step(new State(state.pressure(), beatings, state.lied(), state.told()), Outcome.NOTHING_MORE, harm, false);
		}
		int pressure = Math.min(127, state.pressure() + gain(method, courage, armed));
		if (method != Method.THREAT && mix(bits, 100 + beatings) % 100 < passOutChance(method, state.beatings(), healthShare, courage)) {
			return new Step(new State(state.pressure(), beatings, state.lied(), state.told()), Outcome.PASSES_OUT, harm, true);
		}
		if (state.told()) {
			return new Step(new State(pressure, beatings, state.lied(), true), Outcome.NOTHING_MORE, harm, false);
		}
		if (pressure >= breakPoint(bits)) {
			if (liar(bits) && !state.lied()) {
				return new Step(new State(Math.max(0, pressure - 20), beatings, true, false), Outcome.LIES, harm, false);
			}
			return new Step(new State(pressure, beatings, state.lied(), true), Outcome.TELLS, harm, false);
		}
		return new Step(new State(pressure, beatings, state.lied(), false), Outcome.HOLDS, harm, false);
	}

	public static Kind kind(int bits) {
		return Kind.values()[mix(bits, 3) % Kind.values().length];
	}

	/** Emeralds the villager has to its name, from its trade level (1 to 5). */
	public static int wealth(int level, int bits) {
		return 4 + Math.max(1, Math.min(5, level)) * 5 + mix(bits, 4) % 6;
	}

	/** What a villager owes or is owed out of its own purse when it gives up a debt. */
	public static int debt(int level, int bits) {
		return Math.max(3, wealth(level, bits) / 2);
	}

	/** What a stash holds, told from where it lies. */
	public static int cache(long pos) {
		return 8 + mix((int) (pos ^ pos >>> 32), 5) % 10;
	}

	/** Where a stash is said to lie, relative to the villager: six to fourteen blocks off, in one of the four quarters. */
	public static int[] offset(int bits, int salt) {
		int far = 6 + mix(bits, 20 + salt) % 9;
		int across = mix(bits, 30 + salt) % 9 - 4;
		return switch (mix(bits, 40 + salt) % 4) {
			case 0 -> new int[] {far, across};
			case 1 -> new int[] {-far, across};
			case 2 -> new int[] {across, far};
			default -> new int[] {across, -far};
		};
	}
}
