package dev.golfgti.client.render;

import dev.golfgti.net.ThrownPayload;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Someone a vehicle has hit and not killed is not slid along upright: they go head over heels while they are in
 * the air, lie where they come down, and get up again when the time the server gave them is over.
 */
public final class Ragdoll {
	/** Degrees a tick a thrown body turns over by. */
	private static final float SPIN = 26f;
	private static final int RISE = 10;

	private static final class Thrown {
		long start;
		int ticks;
		float landedAt = -1f;
		float landedAngle;
	}

	private static final Map<Integer, Thrown> THROWN = new HashMap<>();

	private Ragdoll() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ThrownPayload.ID, (payload, context) -> {
			if (context.client().world != null) {
				Thrown thrown = new Thrown();
				thrown.start = context.client().world.getTime();
				thrown.ticks = payload.ticks();
				THROWN.put(payload.entity(), thrown);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> THROWN.clear());
	}

	/** The angle nearest to this one at which a body lies flat (upright false) or stands (upright true). */
	static float settle(float angle, boolean upright) {
		return upright ? Math.round(angle / 360f) * 360f : Math.round((angle - 90f) / 180f) * 180f + 90f;
	}

	/** Called with the creature's own turn already applied: turns it over about its middle and lays it down. */
	public static void pose(LivingEntity entity, MatrixStack matrices, float tickDelta) {
		if (THROWN.isEmpty()) {
			return;
		}
		Thrown thrown = THROWN.get(entity.getId());
		if (thrown == null) {
			return;
		}
		float t = entity.getWorld().getTime() - thrown.start + tickDelta;
		if (t < 0 || t >= thrown.ticks || !entity.isAlive()) {
			THROWN.remove(entity.getId());
			return;
		}
		float spin = (entity.getId() & 1) == 0 ? SPIN : -SPIN;
		float angle;
		float lie;
		if (thrown.landedAt < 0f && (entity.isOnGround() && t > 4f || t > thrown.ticks - RISE - 4)) {
			thrown.landedAt = t;
			thrown.landedAngle = spin * t;
		}
		if (thrown.landedAt < 0f) {
			angle = spin * t;
			lie = 0f;
		} else {
			float flat = settle(thrown.landedAngle, false);
			float down = MathHelper.clamp((t - thrown.landedAt) / 4f, 0f, 1f);
			float up = MathHelper.clamp((t - (thrown.ticks - RISE)) / RISE, 0f, 1f);
			angle = MathHelper.lerp(up, MathHelper.lerp(down, thrown.landedAngle, flat), settle(flat, true));
			lie = down * (1f - up);
		}
		float middle = entity.getHeight() * 0.5f;
		matrices.translate(0f, -lie * Math.max(0f, middle - entity.getWidth() * 0.35f), 0f);
		matrices.translate(0f, middle, 0f);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
		matrices.translate(0f, -middle, 0f);
	}
}
