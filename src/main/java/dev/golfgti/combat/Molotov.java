package dev.golfgti.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A bottle of fuel with a lit rag: how far it is thrown and over how much ground it spreads when it breaks. */
public final class Molotov {
	public static final double RADIUS = 2.5;
	/** Seconds a body burns for: caught in the splash, and struck by the bottle itself. */
	public static final int SPLASH_BURN = 5;
	public static final int DIRECT_BURN = 8;
	public static final int CHARGE_TICKS = 12;

	/** Whether a drawn-back bottle is lit: a lighter anywhere on the thrower, fire close by, or flint and steel in the other hand. */
	public static boolean lights(boolean lighterCarried, boolean fireNear, boolean toolInHand) {
		return lighterCarried || fireNear || toolInHand;
	}

	/** Whether lighting it uses up the tool in the other hand: not when a lighter or a fire near did the lighting. */
	public static boolean spendsTool(boolean lighterCarried, boolean fireNear, boolean toolInHand) {
		return toolInHand && !lighterCarried && !fireNear;
	}

	private Molotov() {
	}

	/** Throw speed for a hand drawn back this many ticks: from a lob to a full throw. */
	public static double throwSpeed(int held) {
		return 0.6 + 0.5 * Math.min(Math.max(held, 0), CHARGE_TICKS) / CHARGE_TICKS;
	}

	/** Column offsets {dx, dz} of the pool, nearest the centre first, so that each has a neighbour before it. */
	public static List<int[]> pool() {
		int reach = (int) Math.ceil(RADIUS);
		List<int[]> cells = new ArrayList<>();
		for (int dx = -reach; dx <= reach; dx++) {
			for (int dz = -reach; dz <= reach; dz++) {
				if (dx * dx + dz * dz <= RADIUS * RADIUS) {
					cells.add(new int[] {dx, dz});
				}
			}
		}
		cells.sort(Comparator.comparingInt(c -> c[0] * c[0] + c[1] * c[1]));
		return cells;
	}
}
