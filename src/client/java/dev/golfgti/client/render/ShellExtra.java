package dev.golfgti.client.render;

import java.util.Arrays;

import static dev.golfgti.client.render.ShellTear.QUAD;

/** Faces that belong to another part than the one being cut: the steel inside the skin's curls, and the wiring. */
final class ShellExtra {
	final float[] metalUv;
	float[] data = new float[QUAD * 64];
	byte[] sections = new byte[64];
	byte[] ruptures = new byte[64];
	int count;

	ShellExtra(float[] metalUv) {
		this.metalUv = metalUv;
	}

	void add(float[] quad, int section, int rupture) {
		if (this.count == this.sections.length) {
			this.data = Arrays.copyOf(this.data, this.data.length * 2);
			this.sections = Arrays.copyOf(this.sections, this.count * 2);
			this.ruptures = Arrays.copyOf(this.ruptures, this.count * 2);
		}
		System.arraycopy(quad, 0, this.data, this.count * QUAD, QUAD);
		this.sections[this.count] = (byte) section;
		this.ruptures[this.count++] = (byte) rupture;
	}
}
