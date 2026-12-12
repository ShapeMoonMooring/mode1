package dev.golfgti.village;

import java.util.ArrayList;
import java.util.List;

/**
 * What a grown villager likes in bed, free of the game: for each act the scenes know (the positions of the menu) it likes it,
 * does not mind, or refuses, the same for the same character every time. A refused act never happens.
 */
public final class Taste {
	public static final int LIKES = 0, NEUTRAL = 1, REFUSES = 2;
	/** The acts are the positions 0 to 9 of {@link Intimacy}: mouth, hand, behind, astride, on top, sixty-nine, hands, water. */
	public static final int ACTS = 10;
	/** From here the acts are the water ones: rarely liked, never suggested. */
	public static final int WATER = 8;
	/** Acts seen as a first in the one who is a stranger, and added as they know the player better. */
	public static final int BASIC = 5, LOVERS = 8;

	public enum Reaction { OK, LOCKED, DECLINES, STOPS }

	/** Rough acts, a taste of their own beside the positions: hair pulled, a slap, a hand at the throat as an agreed act. */
	public static final int HAIR = 0, SLAP = 1, CHOKE = 2, ROUGH_ACTS = 3;

	private Taste() {
	}

	private static int mix(int value) {
		int h = (value ^ 0x2C1B3C6D) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		return h;
	}

	private static int roll(int bits, int act) {
		return (mix(bits * 31 + 7 + act * 0x1B873593) >>> 8 & 0xFFFF) % 10;
	}

	/** Likes three of ten, refuses three; the water acts are liked by one in ten and refused by seven. */
	private static int raw(int bits, int act) {
		int roll = roll(bits, act);
		if (act >= WATER) {
			return roll < 1 ? LIKES : roll < 3 ? NEUTRAL : REFUSES;
		}
		return roll < 3 ? LIKES : roll < 7 ? NEUTRAL : REFUSES;
	}

	private static int roughRoll(int bits, int kind) {
		return (mix(bits * 17 + 0x3C6EF372 + kind * 0x7FEB352D) >>> 8 & 0xFFFF) % 10;
	}

	/**
	 * How a villager takes a rough act, the same every time: hair pulled is liked by two in ten and put up with by three,
	 * a slap by two and two, a hand at the throat by one and two; the rest refuse it.
	 */
	public static int rough(int bits, int kind) {
		if (kind < 0 || kind >= ROUGH_ACTS) {
			return REFUSES;
		}
		int roll = roughRoll(bits, kind);
		int likes = kind == CHOKE ? 1 : 2;
		int mild = kind == HAIR ? 5 : kind == SLAP ? 4 : 3;
		return roll < likes ? LIKES : roll < mild ? NEUTRAL : REFUSES;
	}

	/** Every character likes at least two of the acts that are open to a stranger. */
	public static int[] profile(int bits) {
		int[] profile = new int[ACTS];
		int likes = 0;
		for (int act = 0; act < ACTS; act++) {
			profile[act] = raw(bits, act);
			likes += act < BASIC && profile[act] == LIKES ? 1 : 0;
		}
		for (int round = 0; round < BASIC && likes < 2; round++) {
			int best = -1;
			for (int act = 0; act < BASIC; act++) {
				if (profile[act] != LIKES && (best < 0 || mix(bits + act * 77 + 5) < mix(bits + best * 77 + 5))) {
					best = act;
				}
			}
			if (best < 0) {
				break;
			}
			profile[best] = LIKES;
			likes++;
		}
		return profile;
	}

	public static int of(int bits, int act) {
		return act < 0 || act >= ACTS ? REFUSES : profile(bits)[act];
	}

	/** Whether the acts of a relationship level are open: more of them as the two have been together more ({@link Bond}). */
	public static boolean available(int level, int act) {
		int open = level >= Bond.PARTNER ? ACTS : level >= Bond.LOVER ? LOVERS : BASIC;
		return act >= 0 && act < open;
	}

	/** What the answer to a request for an act is: the first time a refused one is declined, pressed again it ends the scene. */
	public static Reaction react(int taste, boolean available, int pressedBefore) {
		if (taste == REFUSES) {
			return pressedBefore == 0 ? Reaction.DECLINES : Reaction.STOPS;
		}
		return available ? Reaction.OK : Reaction.LOCKED;
	}

	/** An act it likes and is open to the level, and is not a water one, picked by the salt; -1 if there is none. */
	public static int suggest(int bits, int level, int salt) {
		int[] profile = profile(bits);
		List<Integer> liked = new ArrayList<>();
		for (int act = 0; act < WATER; act++) {
			if (profile[act] == LIKES && available(level, act)) {
				liked.add(act);
			}
		}
		return liked.isEmpty() ? -1 : liked.get(Math.floorMod(salt, liked.size()));
	}

	/** The acts a first scene is made of: those it likes first, then those it does not mind, never one refused or one that is water. */
	public static List<Integer> plan(int bits, int level, int salt, int count) {
		int[] profile = profile(bits);
		List<Integer> chosen = new ArrayList<>();
		for (int pass = LIKES; pass <= NEUTRAL && chosen.size() < count; pass++) {
			List<Integer> pool = new ArrayList<>();
			for (int act = 0; act < WATER; act++) {
				if (profile[act] == pass && available(level, act) && !chosen.contains(act)) {
					pool.add(act);
				}
			}
			int start = pool.isEmpty() ? 0 : Math.floorMod(salt + pass, pool.size());
			for (int i = 0; i < pool.size() && chosen.size() < count; i++) {
				chosen.add(pool.get((start + i) % pool.size()));
			}
		}
		return chosen;
	}
}
