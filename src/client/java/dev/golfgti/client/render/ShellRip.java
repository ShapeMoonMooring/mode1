package dev.golfgti.client.render;

import java.util.Random;

import static dev.golfgti.client.render.ShellNoise.*;
import static dev.golfgti.client.render.ShellTear.*;

/** One ragged line: round the body at some place along it, or level across the pillars. */
final class ShellRip implements ShellEdge {
	final int axis;
	final float base;
	final float slopeX;
	final float slopeY;
	final float waveA;
	final float waveAt;
	final float waveAphase;
	final float waveB;
	final float waveBt;
	final float waveBphase;
	final float amount;
	/** However the line wanders, it stays within this of where the shell is meant to part. */
	final float reach;
	final int salt;
	/** The structure under the skin, which parts along a line of its own near the skin's. */
	final boolean inner;

	ShellRip(Random random, int axis, float base, float amount) {
		this.axis = axis;
		this.base = base;
		this.amount = amount;
		this.inner = false;
		if (axis == 2) {
			// Slanted across the car and from sill to roof, as the blow that tore it was
			this.slopeX = (random.nextFloat() - 0.5f) * 0.36f;
			this.slopeY = (random.nextFloat() - 0.5f) * 0.40f;
			this.waveA = 0.03f + random.nextFloat() * 0.03f;
			this.waveAt = 3f + random.nextFloat() * 4f;
			this.waveB = 0.03f + random.nextFloat() * 0.03f;
			this.waveBt = 4f + random.nextFloat() * 5f;
			this.reach = 0.26f * amount;
		} else {
			// Higher on one side than the other, and from pillar to pillar
			this.slopeX = (random.nextFloat() - 0.5f) * 0.2f;
			this.slopeY = 0f;
			this.waveA = 0.05f + random.nextFloat() * 0.05f;
			this.waveAt = 1.5f + random.nextFloat() * 2f;
			this.waveB = 0f;
			this.waveBt = 0f;
			this.reach = 0.2f * amount;
		}
		this.waveAphase = random.nextFloat() * 6.2832f;
		this.waveBphase = random.nextFloat() * 6.2832f;
		this.salt = random.nextInt();
	}

	/** A ruled line across the car, for what does not tear raggedly. */
	ShellRip(float base) {
		this.axis = 2;
		this.base = base;
		this.slopeX = 0f;
		this.slopeY = 0f;
		this.waveA = 0f;
		this.waveAt = 0f;
		this.waveAphase = 0f;
		this.waveB = 0f;
		this.waveBt = 0f;
		this.waveBphase = 0f;
		this.amount = 0f;
		this.reach = 1f;
		this.salt = 0;
		this.inner = false;
	}

	private ShellRip(ShellRip skin) {
		this.axis = skin.axis;
		this.base = skin.base;
		this.slopeX = skin.slopeX;
		this.slopeY = skin.slopeY;
		this.waveA = skin.waveA;
		this.waveAt = skin.waveAt;
		this.waveAphase = skin.waveAphase;
		this.waveB = skin.waveB;
		this.waveBt = skin.waveBt;
		this.waveBphase = skin.waveBphase;
		this.amount = skin.amount;
		this.reach = skin.reach;
		this.salt = skin.salt;
		this.inner = true;
	}

	ShellRip inner() {
		return new ShellRip(this);
	}

	@Override
	public float along(float x, float y, float z) {
		// Round the body from under the floor, so that the place where the count starts again is out of sight
		return this.axis == 2 ? (float) Math.atan2(x, y - 0.9f) * 0.9f : z + (x > 0f ? 7f : 0f);
	}

	@Override
	public float weight(float x, float y, float z) {
		if (this.amount == 0f) {
			return 0f;
		}
		if (this.axis != 2) {
			// Pillars are box members
			return 0.15f;
		}
		float weight = smooth((noise(along(x, y, z) * 0.9f, this.salt + 2) - 0.42f) / 0.16f);
		// So are the sills
		return y < 0.5f && Math.abs(x) > 0.7f ? weight * 0.2f : weight;
	}

	@Override
	public void inward(float x, float y, float z, float[] into) {
		if (this.axis == 2) {
			float dx = -x;
			float dy = 0.9f - y;
			float length = (float) Math.sqrt(dx * dx + dy * dy);
			into[0] = length < 1.0e-3f ? 0f : dx / length;
			into[1] = length < 1.0e-3f ? 1f : dy / length;
		} else {
			into[0] = -Math.signum(x);
			into[1] = 0f;
		}
		into[2] = 0f;
	}

	@Override
	public float flare() {
		return 0.6f;
	}

	@Override
	public float scale() {
		return 1f;
	}

	@Override
	public float bend(float chance) {
		return 0.5f + 2.2f * chance;
	}

	@Override
	public int salt() {
		return this.salt;
	}

	/** How far the line strays, at a point, from its smooth course. */
	private float ragged(float x, float y, float z) {
		if (this.amount == 0f) {
			return 0f;
		}
		float u = along(x, y, z);
		float shift = this.inner ? 1.7f : 0f;
		float fine = 0.012f * (hash(x, y, z, this.salt) * 2f - 1f);
		if (this.axis != 2) {
			// Each pillar at a height of its own
			return this.amount * ((cell(u * 1.6f + shift, this.salt + 3) - 0.5f) * 0.10f + fine);
		}
		float weight = weight(x, y, z);
		// A seam unzipped: straight, with the scallops of welds pulled out of the flange, and a step to the next
		float seam = (cell(u * 2.2f + shift * 0.3f, this.salt + 3) - 0.5f) * 0.07f + 0.012f * Math.abs((float) Math.sin(u * 70f));
		// Sheet torn into tongues, longer on one flank than the other and of no two sizes alike
		float phase = u * 5f + 1.2f * noise(u * 2f, this.salt + 6) + shift;
		float part = phase - (float) Math.floor(phase);
		float tongue = part < 0.7f ? part / 0.7f : (1f - part) / 0.3f;
		float size = (0.05f + 0.07f * noise(u * 1.7f, this.salt + 8)) * (this.inner ? 0.7f : 1f);
		return this.amount * (seam * (1f - weight) + (tongue - 0.5f) * 2f * size * weight + fine * (0.4f + 0.6f * weight) + (this.inner ? 0.02f : 0f));
	}

	/** How far a point lies beyond the line: ahead of it, or above it. */
	float beyond(float x, float y, float z) {
		float ragged = ragged(x, y, z);
		if (this.axis == 2) {
			float wander = this.slopeX * x + this.slopeY * (y - 0.9f) + this.waveA * (float) Math.sin(this.waveAt * x + this.waveAphase)
					+ this.waveB * (float) Math.sin(this.waveBt * y + this.waveBphase);
			return z - (this.base + this.reach * (float) Math.tanh(wander / this.reach) + ragged);
		}
		float wander = this.slopeX * x + this.waveA * (float) Math.sin(this.waveAt * z + this.waveAphase);
		return y - (this.base + this.reach * (float) Math.tanh(wander / this.reach) + ragged);
	}
}
