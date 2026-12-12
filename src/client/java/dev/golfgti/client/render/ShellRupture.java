package dev.golfgti.client.render;

import java.util.Random;

import static dev.golfgti.client.render.ShellNoise.*;
import static dev.golfgti.client.render.ShellTear.*;

/**
 * A split in a crushed panel: a lens-shaped opening along a wavering line across the flank of the car or its
 * roof, wider in some places than others and running out to a crack at each end.
 */
final class ShellRupture implements ShellEdge {
	/** Sheet pulled apart across a crease: a lens-shaped split, which may branch at one end. */
	static final int SPLIT = 0;
	/** Sheet ploughed up by what struck it: two cracks run apart, and the strip between them is pushed up in pleats where they stop. */
	static final int WEDGE = 1;
	/** Sheet punched through: cracks run out from one point and the tongues between them are bent back. */
	static final int PETALS = 2;
	/** A welded seam let go: a long narrow gap with a scalloped edge and only a short flange left along it. */
	static final int SEAM = 3;
	/** From one scallop of a parted seam to the next. */
	private static final float PITCH = 0.08f;

	final int kind;
	/** 1 or -1 for the left or right flank, 0 for the roof. */
	final int side;
	/** Skin nearer the middle of the car than this (or lower, on the roof) is not this panel. */
	final float limit;
	final float centreA;
	final float centreB;
	final float cos;
	final float sin;
	final float length;
	/** Half the opening at its widest; of a punched hole, how far its edge is from its middle. */
	final float width;
	final float bow;
	final float phase;
	final int salt;
	final boolean inner;
	/** Which end of a split branches, 1 or -1, or 0 for neither. */
	final float fork;
	final int petals;
	final float flare;
	private final float reachAlong;
	private final float reachAcross;

	ShellRupture(Random random, int kind, int side, float limit, float centreA, float centreB, float angle, float length, float width) {
		this.kind = kind;
		this.side = side;
		this.limit = limit;
		this.centreA = centreA;
		this.centreB = centreB;
		this.cos = (float) Math.cos(angle);
		this.sin = (float) Math.sin(angle);
		this.length = kind == PETALS ? width * 2f : length;
		this.width = width;
		this.bow = kind == SPLIT ? (random.nextFloat() - 0.5f) * 0.5f : 0f;
		this.phase = random.nextFloat() * 6.2832f;
		this.salt = random.nextInt();
		this.inner = false;
		this.fork = kind == SPLIT && random.nextFloat() < 0.7f ? random.nextBoolean() ? 1f : -1f : 0f;
		this.petals = 4 + random.nextInt(3);
		// What is punched in from outside mostly folds inwards; a seam's flange stays turned in
		this.flare = kind == PETALS ? random.nextFloat() < 0.6f ? 0.92f : 0.08f : kind == SEAM ? 0.8f : 0.35f;
		this.reachAlong = reachAlong();
		this.reachAcross = reachAcross();
	}

	private ShellRupture(ShellRupture skin) {
		this.kind = skin.kind;
		this.side = skin.side;
		this.limit = skin.limit;
		this.centreA = skin.centreA;
		this.centreB = skin.centreB;
		this.cos = skin.cos;
		this.sin = skin.sin;
		this.length = skin.length;
		this.width = skin.width * 0.8f;
		this.bow = skin.bow;
		this.phase = skin.phase;
		this.salt = skin.salt;
		this.inner = true;
		// What is under the skin breaks through, without the skin's fine cracks
		this.fork = 0f;
		this.petals = skin.petals;
		this.flare = skin.flare;
		this.reachAlong = reachAlong();
		this.reachAcross = reachAcross();
	}

	private float reachAlong() {
		return switch (this.kind) {
			case PETALS -> this.width * 1.75f;
			case SPLIT -> this.length / 2f * (this.fork != 0f ? 1.25f : 1f);
			default -> this.length / 2f;
		};
	}

	private float reachAcross() {
		return switch (this.kind) {
			case PETALS -> this.width * 1.75f;
			case WEDGE -> this.width * 1.6f;
			case SEAM -> this.width * 1.1f;
			default -> this.fork != 0f ? Math.max(this.width * 1.45f, 0.19f * this.length + this.width) : this.width * 1.45f;
		};
	}

	/** What lies close under the skin opens with it, a little less widely. */
	ShellRupture inner() {
		return new ShellRupture(this);
	}

	/** Two to each crush zone, in the order of the zones: front left and right, rear, sides, roof. */
	static ShellRupture[] all(Random random, float[] cuts, float half, float top, float roofBack, float roofFront) {
		ShellRupture[] all = new ShellRupture[ZONES * RUPTURES_PER_ZONE];
		float flank = half - 0.2f;
		// Heights are the Golf's, brought to the height of this car's waist
		float scale = cuts[2] / 1.13f;
		for (int zone = 0; zone < ZONES; zone++) {
			int side = zone == 6 ? 0 : zone % 2 == 0 ? 1 : -1;
			ShellRupture first;
			ShellRupture second;
			if (zone < 4) {
				// A wing or a rear quarter: ploughed up from the end that was struck, or split along its crease; then
				// the seam behind the wheel arch lets go, or something comes through the panel
				boolean front = zone < 2;
				float end = front ? cuts[0] : cuts[1];
				float away = front ? 1f : -1f;
				float height = (front ? 0.78f : 0.82f) * scale;
				if (random.nextFloat() < 0.5f) {
					first = new ShellRupture(random, WEDGE, side, flank, end + away * (0.5f + random.nextFloat() * 0.25f), height + random.nextFloat() * 0.14f,
							(front ? 3.1416f : 0f) + (random.nextFloat() - 0.5f) * 0.4f, 0.36f + random.nextFloat() * 0.2f, 0.04f + random.nextFloat() * 0.03f);
				} else {
					first = new ShellRupture(random, SPLIT, side, flank, end + away * (0.45f + random.nextFloat() * 0.3f), height + random.nextFloat() * 0.14f,
							(random.nextFloat() - 0.5f) * 0.5f, 0.42f + random.nextFloat() * 0.25f, 0.04f + random.nextFloat() * 0.035f);
				}
				if (random.nextFloat() < 0.35f) {
					second = new ShellRupture(random, PETALS, side, flank, end + away * (0.2f + random.nextFloat() * 0.2f), height - 0.1f + random.nextFloat() * 0.15f,
							0f, 0f, 0.055f + random.nextFloat() * 0.03f);
				} else {
					second = new ShellRupture(random, SEAM, side, flank, end + away * (0.12f + random.nextFloat() * 0.15f), height - 0.16f + random.nextFloat() * 0.2f,
							(random.nextBoolean() ? 1f : -1f) * (1.1f + random.nextFloat() * 0.4f), 0.26f + random.nextFloat() * 0.14f, 0.022f + random.nextFloat() * 0.012f);
				}
			} else if (zone < 6) {
				// A flank, of which the shell has the sill under the door and the pillar behind it: the sill's seam
				// parts, then the pillar splits
				first = new ShellRupture(random, SEAM, side, flank, (cuts[0] + cuts[1]) / 2f + (random.nextFloat() - 0.5f) * 0.8f, (0.33f + random.nextFloat() * 0.06f) * scale,
						(random.nextFloat() - 0.5f) * 0.12f, 0.4f + random.nextFloat() * 0.25f, 0.02f + random.nextFloat() * 0.012f);
				second = new ShellRupture(random, SPLIT, side, flank, cuts[1] - 0.12f - random.nextFloat() * 0.08f, (0.75f + random.nextFloat() * 0.15f) * scale,
						1.5708f + (random.nextFloat() - 0.5f) * 0.5f, 0.26f + random.nextFloat() * 0.1f, 0.02f + random.nextFloat() * 0.015f);
			} else {
				// The roof buckles and splits, then is punched through
				float middle = (roofBack + roofFront) / 2f;
				float span = Math.max(0.2f, roofFront - roofBack - 0.5f);
				first = new ShellRupture(random, random.nextFloat() < 0.3f ? WEDGE : SPLIT, 0, top - 0.24f, (random.nextFloat() - 0.5f) * 0.6f, middle + (random.nextFloat() - 0.5f) * span * 0.6f,
						random.nextFloat() * 6.2832f, 0.45f + random.nextFloat() * 0.3f, 0.04f + random.nextFloat() * 0.035f);
				second = new ShellRupture(random, PETALS, 0, top - 0.24f, (random.nextFloat() - 0.5f) * 0.9f, middle + (random.nextFloat() - 0.5f) * span,
						0f, 0f, 0.07f + random.nextFloat() * 0.045f);
			}
			all[zone * RUPTURES_PER_ZONE] = first;
			all[zone * RUPTURES_PER_ZONE + 1] = second;
		}
		return all;
	}

	private float a(float x, float z) {
		return this.side == 0 ? x : z;
	}

	private float b(float y, float z) {
		return this.side == 0 ? z : y;
	}

	@Override
	public float along(float x, float y, float z) {
		return (a(x, z) - this.centreA) * this.cos + (b(y, z) - this.centreB) * this.sin;
	}

	/** How far to one side of the opening's middle line a point lies; a split's middle line bows and wavers. */
	private float across(float x, float y, float z) {
		float d = -(a(x, z) - this.centreA) * this.sin + (b(y, z) - this.centreB) * this.cos;
		if (this.kind != SPLIT) {
			return d;
		}
		float s = along(x, y, z);
		return d + this.bow * s * s + 0.012f * (float) Math.sin(s * 23f + this.phase);
	}

	/** How finely the panel has to be cut up for the opening's shape to show. */
	float cell() {
		return this.kind == PETALS || this.kind == SEAM || this.fork != 0f ? 0.024f : 0.035f;
	}

	private float sector() {
		return 6.2832f / this.petals;
	}

	/** Which of the tongues round a punched hole a point belongs to, counted round from nowhere in particular. */
	private int petal(float s, float d) {
		return (int) Math.floor(((float) Math.atan2(d, s) + this.phase + 6.2832f) / sector());
	}

	/** How far round from the middle of its tongue a point is. */
	private float off(float s, float d) {
		return (float) Math.atan2(d, s) + this.phase + 6.2832f - (petal(s, d) + 0.5f) * sector();
	}

	/** How far from the middle of a punched hole the foot of a tongue is: no two the same. */
	private float foot(int petal) {
		return this.width * (0.7f + 0.5f * hash(Math.floorMod(petal, this.petals), this.salt + 9));
	}

	/** Positive inside the opening, for a point so far along it and across it. */
	private float field(float s, float d) {
		float t = 2f * s / this.length;
		switch (this.kind) {
			case WEDGE: {
				float open = this.width * 1.3f * (t + 1f) / 2f * (0.8f + 0.4f * noise(s * 9f, this.salt + 4));
				return Math.min(open - Math.abs(d), this.length / 2f - s);
			}
			case PETALS: {
				float r = (float) Math.sqrt(s * s + d * d);
				float phi = off(s, d);
				float hole = foot(petal(s, d)) / (float) Math.cos(phi) - r;
				// The cracks between the tongues run on past the hole
				float reach = this.width * 1.7f;
				float crack = 0.016f * (1f - r / reach) - r * (float) Math.sin(sector() / 2f - Math.abs(phi));
				return this.inner ? hole : Math.max(hole, crack);
			}
			case SEAM: {
				float open = this.width * (0.5f + 0.5f * Math.abs((float) Math.sin(3.1416f * s / PITCH + this.phase))) * smooth((1f - Math.abs(t)) * 5f);
				return open - Math.abs(d) - (Math.abs(t) > 1f ? 1f : 0f);
			}
			default: {
				float open = this.width * (1f - t * t) * (0.55f + 0.9f * noise(s * 9f, this.salt + 4));
				float split = open - Math.abs(d);
				float u = t * this.fork;
				if (u > 0.5f) {
					// Two cracks run on from the end, one further than the other
					float run = (u - 0.5f) * this.length / 2f;
					float thick = this.width * 0.5f * (1f - (u - 0.5f) / 0.75f);
					split = Math.max(split, Math.max(thick - Math.abs(d - 0.5f * run), thick * 0.8f - (u > 0.95f ? 1f : 0f) - Math.abs(d + 0.3f * run)));
				}
				return split;
			}
		}
	}

	/** Positive inside the opening. */
	float inside(float x, float y, float z) {
		return field(along(x, y, z), across(x, y, z)) + 0.005f * (hash(x, y, z, this.salt) * 2f - 1f);
	}

	/** Whether a face is of the panel that splits: on its flank or the roof, and looking outwards or inwards there. */
	boolean takes(float[] data, int q) {
		// Under the skin, only what lies close to it
		float limit = this.limit + (this.inner ? 0.08f : 0f);
		if (this.side == 0) {
			float y = (data[q + 1] + data[q + 6] + data[q + 11] + data[q + 16]) / 4f;
			return y > limit && Math.abs(data[q + 21]) > 0.45f && reaches(data, q);
		}
		float x = (data[q] + data[q + 5] + data[q + 10] + data[q + 15]) / 4f;
		return x * this.side > limit && Math.abs(data[q + 20]) > 0.45f && reaches(data, q);
	}

	/** Whether a face comes anywhere near the opening. */
	boolean reaches(float[] data, int q) {
		float sLo = Float.MAX_VALUE;
		float sHi = -Float.MAX_VALUE;
		float dLo = Float.MAX_VALUE;
		float dHi = -Float.MAX_VALUE;
		for (int v = 0; v < 4; v++) {
			float s = along(data[q + v * 5], data[q + v * 5 + 1], data[q + v * 5 + 2]);
			float d = across(data[q + v * 5], data[q + v * 5 + 1], data[q + v * 5 + 2]);
			sLo = Math.min(sLo, s);
			sHi = Math.max(sHi, s);
			dLo = Math.min(dLo, d);
			dHi = Math.max(dHi, d);
		}
		float margin = 0.02f;
		return sLo < this.reachAlong + margin && sHi > -this.reachAlong - margin && dLo < this.reachAcross + margin && dHi > -this.reachAcross - margin;
	}

	/** Which way, in the panel, the opening lies from a point on its edge. */
	void towards(float x, float y, float z, float[] into) {
		float s = along(x, y, z);
		float d = across(x, y, z);
		float step = 0.006f;
		float gs = field(s + step, d) - field(s - step, d);
		float gd = field(s, d + step) - field(s, d - step);
		float size = (float) Math.sqrt(gs * gs + gd * gd);
		if (size < 1.0e-6f) {
			gs = 0f;
			gd = d > 0f ? -1f : 1f;
			size = 1f;
		}
		float da = (gs * this.cos - gd * this.sin) / size;
		float db = (gs * this.sin + gd * this.cos) / size;
		if (this.side == 0) {
			into[0] = da;
			into[1] = 0f;
			into[2] = db;
		} else {
			into[0] = 0f;
			into[1] = db;
			into[2] = da;
		}
	}

	@Override
	public float weight(float x, float y, float z) {
		return this.kind == SEAM ? 0.2f : this.kind == PETALS ? 1f : 0.8f;
	}

	@Override
	public void inward(float x, float y, float z, float[] into) {
		into[0] = -this.side;
		into[1] = this.side == 0 ? -1f : 0f;
		into[2] = 0f;
	}

	@Override
	public float flare() {
		return this.flare;
	}

	@Override
	public float scale() {
		return this.kind == WEDGE ? 0.5f : 0.36f;
	}

	@Override
	public float bend(float chance) {
		// Stood up out of the panel, or it would only cover the opening again
		return this.kind == PETALS ? 1f + 0.8f * chance : 1.1f + 1.5f * chance;
	}

	@Override
	public float tongue(float x, float y, float z) {
		if (this.kind != PETALS) {
			return -1f;
		}
		// Each tongue is the triangle of sheet between two cracks, as long in the middle as the hole is deep
		float s = along(x, y, z);
		float d = across(x, y, z);
		float phi = off(s, d);
		float foot = foot(petal(s, d));
		if (Math.sqrt(s * s + d * d) > foot / Math.cos(phi) * 1.15f) {
			return 0.01f;
		}
		return Math.max(0.01f, 0.9f * foot * (1f - (float) (Math.tan(Math.abs(phi)) / Math.tan(sector() / 2f))));
	}

	@Override
	public int folds(float x, float y, float z) {
		return this.kind == WEDGE && !this.inner && along(x, y, z) > this.length / 2f - 0.03f ? 4 : 0;
	}

	@Override
	public int salt() {
		return this.salt;
	}
}
