package dev.golfgti.village;

/**
 * The build of a dancer: each of the looks has one of its own. All are parts of the common figure's measure:
 * how tall she stands, the fullness of her bust, the width of her waist and of her hips, the thickness of her legs.
 */
public record Figure(float height, float bust, float waist, float hips, float limbs) {
	/** In the order of {@link DancerEntity#look()}. */
	private static final Figure[] OF = {
			new Figure(1.00f, 1.12f, 0.96f, 1.04f, 1.00f),     // blonde: curved
			new Figure(0.97f, 1.00f, 1.00f, 1.14f, 1.06f),     // brunette: wide in the hip
			new Figure(0.94f, 0.84f, 0.92f, 0.94f, 0.93f),     // raven: small and slight
			new Figure(1.03f, 0.94f, 0.95f, 1.00f, 0.97f),     // red: tall, lean
			new Figure(1.01f, 1.20f, 1.00f, 1.20f, 1.08f),     // ebony: full
			new Figure(0.99f, 1.06f, 0.90f, 1.08f, 0.98f),     // silver: narrow in the waist
	};

	public static Figure of(int look) {
		return OF[Math.floorMod(look, OF.length)];
	}

	/** The build of this height: the heights of the builds are all different, and a figure is known elsewhere by its height alone. */
	public static Figure nearest(float height) {
		Figure best = OF[0];
		for (Figure figure : OF) {
			if (Math.abs(figure.height() - height) < Math.abs(best.height() - height)) {
				best = figure;
			}
		}
		return best;
	}

	public static int count() {
		return OF.length;
	}
}
