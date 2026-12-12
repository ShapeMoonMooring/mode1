package dev.golfgti.client;

import dev.golfgti.entity.GolfEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The cars near the camera that rain has to be kept out of. Which cars are near is found once a tick, and only
 * while it rains; their interpolated positions are written into reused arrays each time the weather is drawn.
 */
public final class RainCars {
	private static final double ROOF = 1.7;
	private static final double RANGE = 24;
	private static final List<GolfEntity> NEAR = new ArrayList<>();
	private static double[][] data = new double[8][5];

	/** Position (x, z), heading (-sin, cos) and roof height of each car, for the first {@link #count} entries. */
	public static int count;

	private RainCars() {
	}

	public static double[] get(int index) {
		return data[index];
	}

	public static void tick(MinecraftClient client) {
		NEAR.clear();
		if (client.world == null || client.world.getRainGradient(1f) <= 0f) {
			return;
		}
		Vec3d camera = client.gameRenderer.getCamera().getPos();
		for (Entity entity : client.world.getEntities()) {
			if (entity instanceof GolfEntity car && car.squaredDistanceTo(camera) < (RANGE + 4) * (RANGE + 4)) {
				NEAR.add(car);
			}
		}
	}

	/** Brings the cars' positions up to the moment being drawn. */
	public static void update(MinecraftClient client, float tickDelta, double cameraX, double cameraY, double cameraZ) {
		count = 0;
		if (client.world == null || NEAR.isEmpty() || client.world.getRainGradient(tickDelta) <= 0f) {
			return;
		}
		for (GolfEntity car : NEAR) {
			if (car.isRemoved() || car.squaredDistanceTo(cameraX, cameraY, cameraZ) >= RANGE * RANGE) {
				continue;
			}
			if (count == data.length) {
				data = java.util.Arrays.copyOf(data, count * 2);
				for (int i = count; i < data.length; i++) {
					data[i] = new double[5];
				}
			}
			double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(tickDelta, car.prevYaw, car.getYaw()));
			double[] row = data[count++];
			row[0] = MathHelper.lerp(tickDelta, car.lastRenderX, car.getX());
			row[1] = MathHelper.lerp(tickDelta, car.lastRenderZ, car.getZ());
			row[2] = -Math.sin(yaw);
			row[3] = Math.cos(yaw);
			row[4] = MathHelper.lerp(tickDelta, car.lastRenderY, car.getY()) + ROOF;
		}
	}
}
