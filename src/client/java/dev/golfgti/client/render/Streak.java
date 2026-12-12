package dev.golfgti.client.render;

import net.minecraft.client.render.Camera;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Turns a flat particle so that the top of its sprite, the tail, points away from where it is going on the screen. */
final class Streak {
	private Streak() {
	}

	/** The roll that does it, or {@code fallback} when it is hardly moving across the view. */
	static float roll(Camera camera, double vx, double vy, double vz, float fallback) {
		Vector3f v = new Vector3f((float) vx, (float) vy, (float) vz);
		new Quaternionf(camera.getRotation()).conjugate().transform(v);
		if (v.x * v.x + v.y * v.y < 1.0e-6f) {
			return fallback;
		}
		return (float) Math.atan2(-v.x, v.y) + 3.1415927f;
	}
}
