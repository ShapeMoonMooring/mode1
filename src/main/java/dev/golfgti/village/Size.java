package dev.golfgti.village;

import net.minecraft.entity.Entity;

/**
 * How big a man's sex is: its length (in the model's units, where {@link #MID} is the one the poses of
 * {@link FolkPose} are worked out for), how thick, and the sac. Told from the id like the rest of {@link Person}, so it
 * is the same on the server and on every client, and for good.
 *
 * <p>A point three quarters of the way to the tip ({@link #PIN}) stays where the poses put it at every length, so
 * that a hand or a mouth at the middle, and the tip that goes into another, keep to within a hair of where they meet;
 * the root draws back into the body, or comes out of it, as the length asks.
 */
public record Size(float length, float girth, float sac) {
	/** The length the poses are worked out for, and the shortest and longest there are. */
	public static final float MID = 2f, MIN = 1.6f, MAX = 2.3f;
	/** The point along the shaft (0 the root, 2 the tip of the middle length) that does not move with the length. */
	public static final double PIN = 1.5;
	public static final Size AVERAGE = new Size(MID, 1f, 1f);
	public static final Size SMALLEST = new Size(MIN, 0.75f, 0.75f);
	public static final Size LARGEST = new Size(MAX, 1.4f, 1.35f);

	/** From the bits of {@link Person#bits}, the upper ones (so apart from what looks and age are told from). */
	public static Size of(int bits) {
		float a = unit(bits >>> 12);
		float b = unit(bits >>> 18);
		// Two throws make most men middling and few of them either end; thickness goes with length, but not wholly
		float length = (a + b) / 2f;
		float thick = 0.65f * length + 0.35f * unit((bits >>> 3) ^ (bits >>> 20));
		float sac = 0.5f * length + 0.5f * unit((bits >>> 6) ^ (bits >>> 15));
		return new Size(MIN + (MAX - MIN) * length, 0.75f + 0.65f * thick, 0.75f + 0.6f * sac);
	}

	public static Size of(Entity entity) {
		return of(Person.bits(entity));
	}

	private static float unit(int six) {
		return (six & 0x3F) / 63f;
	}

	/** Where the root is, as the middle length has the shaft: it is behind that, inside the body, for a longer one. */
	public float root() {
		return (float) along(0);
	}

	/** Where along the shaft (of the middle length) a point of this one's is: 0 is its root, 2 its tip. */
	public double along(double along) {
		return PIN + (along - PIN) * length / MID;
	}
}
