package dev.golfgti.client.render;

/** Deterministic hash and noise functions that give each torn edge its ragged but repeatable shape. */
final class ShellNoise {
	/** The same number, 0 to 1, for the same point every time: faces that share a corner tear at the same place there. */
	static float hash(float x, float y, float z, int salt) {
		int h = Math.round(x * 500f) * 73856093 ^ Math.round(y * 500f) * 19349663 ^ Math.round(z * 500f) * 83492791 ^ salt * 0x9E3779B9;
		h ^= h >>> 13;
		h *= 0x5bd1e995;
		h ^= h >>> 15;
		return (h & 0xFFFF) / 65535f;
	}

	static float hash(int i, int salt) {
		int h = i * 374761393 ^ salt * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535f;
	}

	/** A number 0 to 1 that keeps its value over each whole step of {@code t} and jumps at the next. */
	static float cell(float t, int salt) {
		return hash((int) Math.floor(t), salt);
	}

	/** A number 0 to 1 that wanders smoothly as {@code t} goes on. */
	static float noise(float t, int salt) {
		int i = (int) Math.floor(t);
		float f = smooth(t - i);
		return hash(i, salt) * (1f - f) + hash(i + 1, salt) * f;
	}

	static float smooth(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return t * t * (3f - 2f * t);
	}
	private ShellNoise() {
	}
}
