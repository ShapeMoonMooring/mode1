package dev.golfgti.village;

import java.util.UUID;
import net.minecraft.entity.Entity;

/**
 * What makes one grown body unlike another: height, build, a woman's bust and hips, how much body hair, and how old a
 * grown one looks. Told from the id like {@link Person}, so it is the same on the server and on every client, and for
 * good. A player's own choices ({@link Options}) replace what the id would give. Everyone here is an adult: the ages
 * are three kinds of adult, and a child has no body of this kind at all ({@link #nude}).
 */
public record Body(float height, int build, float bust, float hips, int hair, int age) {
	public static final int SLIM = 0, AVERAGE = 1, HEAVY = 2, MUSCULAR = 3, BUILDS = 4;
	public static final int YOUNG = 0, MATURE = 1, OLDER = 2;
	/** Levels of body hair, none to thick. */
	public static final int HAIRS = 4;
	public static final float MIN_HEIGHT = 0.93f, MAX_HEIGHT = 1.05f;
	public static final float MIN_BUST = 0.8f, MAX_BUST = 1.3f, MIN_HIPS = 0.9f, MAX_HIPS = 1.22f;
	public static final Body AVERAGE_BODY = new Body(1f, AVERAGE, 1f, 1f, 1, YOUNG);

	/** From an id; a dancer is of the young and the mature, and an elder is old. */
	public static Body of(UUID id, boolean female, boolean elder) {
		long h = mix(id.getMostSignificantBits() * 31 + id.getLeastSignificantBits() + 0x5851F42D4C957F2DL);
		float tall = (unit(h, 0) + unit(h, 1)) / 2f;
		float height = MIN_HEIGHT + (MAX_HEIGHT - MIN_HEIGHT) * tall + (female ? -0.01f : 0.01f) - (elder ? 0.02f : 0f);
		float roll = unit(h, 2);
		int build;
		if (elder) {
			build = roll < 0.3f ? SLIM : roll < 0.7f ? AVERAGE : HEAVY;
		} else if (female) {
			build = roll < 0.28f ? SLIM : roll < 0.7f ? AVERAGE : roll < 0.92f ? HEAVY : MUSCULAR;
		} else {
			build = roll < 0.22f ? SLIM : roll < 0.6f ? AVERAGE : roll < 0.82f ? HEAVY : MUSCULAR;
		}
		float bust = 1f;
		float hips = 1f;
		if (female) {
			float full = (unit(h, 3) + unit(h, 4)) / 2f;
			bust = MIN_BUST + (MAX_BUST - MIN_BUST) * full + (build == HEAVY ? 0.08f : build == SLIM ? -0.06f : 0f);
			hips = MIN_HIPS + (MAX_HIPS - MIN_HIPS) * (0.6f * unit(h, 5) + 0.4f * full) + (build == HEAVY ? 0.05f : 0f);
		} else {
			hips = 0.94f + 0.12f * unit(h, 5);
		}
		int age = elder ? OLDER : unit(h, 6) < 0.5f ? YOUNG : MATURE;
		// Body hair: most men have some, most women little; more with years
		float hairy = unit(h, 7) + (age == YOUNG ? 0f : 0.15f) + (female ? -0.45f : 0.1f);
		int hair = hairy < 0.25f ? 0 : hairy < 0.55f ? 1 : hairy < 0.85f ? 2 : 3;
		if (female) {
			hair = Math.min(hair, 2);
		}
		return new Body(clamp(height, MIN_HEIGHT - 0.02f, MAX_HEIGHT + 0.01f), build, clamp(bust, MIN_BUST, MAX_BUST + 0.08f), clamp(hips, MIN_HIPS, MAX_HIPS + 0.05f), hair, age);
	}

	public static Body of(Entity entity) {
		return of(entity.getUuid(), Person.female(entity), Person.elder(entity) && !(entity instanceof DancerEntity));
	}

	/** The body a model had before bodies varied: the common figure, with the bust and hips of its look. */
	public static Body legacy(float bust, float hips) {
		return new Body(1f, AVERAGE, bust, hips, 1, YOUNG);
	}

	/** The body a player has unless they chose another: the lean one the undressed player was drawn with before bodies varied. */
	public static Body player(boolean female) {
		return female ? new Body(1f, AVERAGE, 1.12f, 1.06f, 0, YOUNG) : new Body(1f, AVERAGE, 1f, 0.98f, 2, YOUNG);
	}

	/** The same body with what a player chose put over it; a zero in {@link Options} leaves what the id gave. */
	public Body with(Options options, boolean female) {
		options = options.forSex(female);
		int build = options.build() > 0 ? options.build() - 1 : this.build;
		int hair = options.hair() > 0 ? options.hair() - 1 : this.hair;
		if (female) {
			hair = Math.min(hair, 2);
		}
		return new Body(this.height, build, this.bust, this.hips, hair, this.age);
	}

	/**
	 * Whether a bare body is shown at all: only for a grown one. The one rule that keeps every nude part, the skin, the
	 * extra curves and the hair, off a child.
	 */
	public static boolean nude(boolean grown, boolean bare) {
		return grown && bare;
	}

	/**
	 * Whether a character has the rounded bodies of 1.75.0: its extra curves, builds, hair and age sheets and finer skin.
	 * Men do; women keep the bodies they had before. The one place that says so.
	 */
	public static boolean rounded(boolean female) {
		return !female;
	}

	/** How thick the limbs and trunk are for a build, 1 being the common figure. */
	public float limb() {
		return switch (this.build) {
			case SLIM -> 0.9f;
			case HEAVY -> 1.12f;
			case MUSCULAR -> 1.1f;
			default -> 1f;
		};
	}

	/** How wide and deep the trunk is. */
	public float trunk() {
		return switch (this.build) {
			case SLIM -> 0.93f;
			case HEAVY -> 1.07f;
			case MUSCULAR -> 1.05f;
			default -> 1f;
		};
	}

	/** How much belly there is, 0 to 1. */
	public float belly() {
		return switch (this.build) {
			case HEAVY -> 0.85f;
			case AVERAGE -> 0.25f + (this.age == YOUNG ? 0f : 0.2f);
			case SLIM -> this.age == OLDER ? 0.15f : 0f;
			default -> 0f;
		};
	}

	/** How much the chest and shoulders stand out, 0 to 1 (a woman's, a good deal less). */
	public float brawn() {
		return this.build == MUSCULAR ? 1f : this.build == HEAVY ? 0.35f : this.build == AVERAGE ? 0.2f : 0f;
	}

	/** What a player chose, each 0 to leave it to the id: a build, a tone, body hair and (for a man) a size, each counted from 1. */
	public record Options(int build, int tone, int hair, int size) {
		public static final Options NONE = new Options(0, 0, 0, 0);
		public static final int TONES = SkinTone.TONES.length, SIZES = 3;

		public static Options unpack(int bits) {
			return new Options(clampInt(bits & 7, BUILDS), clampInt(bits >>> 3 & 15, TONES), clampInt(bits >>> 7 & 7, HAIRS), clampInt(bits >>> 10 & 3, SIZES));
		}

		public int pack() {
			return this.build | this.tone << 3 | this.hair << 7 | this.size << 10;
		}

		/** What counts for this sex: a woman keeps her earlier body, so her build and hair are left to the id (and she shows none of 1.75.0's). */
		public Options forSex(boolean female) {
			return rounded(female) ? this : new Options(0, this.tone, 0, this.size);
		}

		/** The man's size this asks for, else the one the id gives. */
		public Size size(Size ofId) {
			return switch (this.size) {
				case 1 -> Size.SMALLEST;
				case 2 -> Size.AVERAGE;
				case 3 -> Size.LARGEST;
				default -> ofId;
			};
		}

		private static int clampInt(int v, int max) {
			return Math.max(0, Math.min(max, v));
		}
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** The nth independent number from 0 to 1 out of a hash. */
	private static float unit(long h, int n) {
		return (mix(h + 0x9E3779B97F4A7C15L * (n + 1)) >>> 40) / (float) (1 << 24);
	}
}
