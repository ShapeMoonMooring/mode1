package dev.golfgti.client.render;

import dev.golfgti.village.Jiggle;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/**
 * What of a bare body is soft: a spring each for the bust, the buttocks and the belly, driven by how the body is thrown
 * about (it falls, is stopped, walks) and, in a scene, by the stroke of the hips. A spring is advanced by the time the
 * body is drawn at and a draw of the same moment changes nothing, so a second pass (a shadow, the inventory) is harmless.
 */
public final class SoftBody {
	private static final Map<Entity, State> STATES = new WeakHashMap<>();
	/** The push of the hips on what hangs from them, in sixteenths of a block: about what a weight swings by at that pace. */
	private static final double STROKE = 0.6;
	private static final double LIMIT = 6;

	/** The springs of one body, and how it was moving at its last tick. */
	public static final class State {
		public final Jiggle bust = new Jiggle(0.34, 0.17, 1.1);
		public final Jiggle butt = new Jiggle(0.28, 0.2, 1.0);
		public final Jiggle belly = new Jiggle(0.22, 0.24, 0.8);
		private int tick = Integer.MIN_VALUE;
		private double vx, vy, vz;
		private double pvx, pvy, pvz;
	}

	private SoftBody() {
	}

	/**
	 * Brings the springs of a body to this moment. {@code age} is the model's own clock (ticks and the part of one), the two
	 * walking numbers are the model's, and {@code thrusting} says the hips are at it, which takes the beat of the pair.
	 */
	public static State at(Entity entity, float age, float limbAngle, float limbDistance, boolean thrusting) {
		State s = STATES.computeIfAbsent(entity, key -> new State());
		if (s.tick != entity.age) {
			boolean first = s.tick == Integer.MIN_VALUE;
			s.pvx = s.vx;
			s.pvy = s.vy;
			s.pvz = s.vz;
			s.vx = MathHelper.clamp(entity.getX() - entity.prevX, -0.6, 0.6);
			s.vy = MathHelper.clamp(entity.getY() - entity.prevY, -0.6, 0.6);
			s.vz = MathHelper.clamp(entity.getZ() - entity.prevZ, -0.6, 0.6);
			if (first || Math.abs(entity.age - s.tick) > 5) {
				s.pvx = s.vx;
				s.pvy = s.vy;
				s.pvz = s.vz;
			}
			s.tick = entity.age;
		}
		double yaw = Math.toRadians(entity.getBodyYaw());
		double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
		// In sixteenths of a block per tick squared; what hangs lags behind, so the weight is thrown the other way (Jiggle does it)
		double up = (s.vy - s.pvy) * 16;
		double out = ((s.vx - s.pvx) * forwardX + (s.vz - s.pvz) * forwardZ) * 16;
		if (limbDistance > 0.02f) {
			// Each footfall jars the body: twice to a stride
			up += 0.5 * Math.min(1f, limbDistance * 1.4f) * Math.cos(2.0 * limbAngle * 0.6662);
		}
		if (thrusting) {
			float tickDelta = age - entity.age;
			float time = LovePose.time(entity, tickDelta);
			double h = 0.5;
			double stroke = (LovePose.beat((float) (time + h)) - 2.0 * LovePose.beat(time) + LovePose.beat((float) (time - h))) / (h * h);
			up += 0.5 * STROKE * stroke;
			out += STROKE * stroke;
		}
		up = MathHelper.clamp(up, -LIMIT, LIMIT);
		out = MathHelper.clamp(out, -LIMIT, LIMIT);
		s.bust.advance(age, up, out);
		s.butt.advance(age, up, out);
		s.belly.advance(age, up, out);
		return s;
	}
}
