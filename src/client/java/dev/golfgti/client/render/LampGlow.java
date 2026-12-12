package dev.golfgti.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.golfgti.GolfGti;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The glow of lit lamps: a soft halo at each lit lamp that reads from far off at night, and the pool of light the
 * headlamps throw on the road. Cars queue their lamps while they are drawn; one pass after the entities draws them.
 */
public final class LampGlow {
	private static final Identifier HALO = GolfGti.id("textures/effect/glow.png");
	private static final Identifier POOL = GolfGti.id("textures/effect/light_pool.png");
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final int LIMIT = 96;
	private static final long STALE = 120_000_000L;

	/** The lamps of one part, found by quadrant: the middle of its quads and which way they face. */
	private static final class Cluster {
		float[] source;
		final float[] sum = new float[4 * 7];
	}

	// x, y, z (camera-relative), r, g, b, half size; and the time it was queued
	private static final float[] flares = new float[LIMIT * 7];
	private static final long[] flareTime = new long[LIMIT];
	private static int flareCount;
	// four corners (x, y, z) and r, g, b
	private static final float[] pools = new float[16 * 18];
	private static final long[] poolTime = new long[16];
	private static int poolCount;

	private static final Map<String, Cluster> clusters = new HashMap<>();
	private static final Vector3f scratch = new Vector3f();
	private static final Vector3f right = new Vector3f();
	private static final Vector3f up = new Vector3f();

	private LampGlow() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(LampGlow::render);
		// The additive particle sheet leaves its blend function set
		WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> RenderSystem.defaultBlendFunc());
	}

	/** The z of the front lamps of a part in the car's own space, or NaN when it has none. */
	static float frontZ(String part) {
		Cluster c = cluster(part);
		if (c == null) {
			return Float.NaN;
		}
		float z = 0f;
		float n = 0f;
		for (int slot = 0; slot < 2; slot++) {
			z += c.sum[slot * 7 + 2];
			n += c.sum[slot * 7 + 6];
		}
		return n == 0f ? Float.NaN : z / n;
	}

	private static int slot(int quadrant) {
		return Integer.numberOfTrailingZeros(quadrant);
	}

	private static Cluster cluster(String part) {
		float[] data = CarMesh.part(part);
		if (data == null) {
			return null;
		}
		Cluster c = clusters.computeIfAbsent(part, key -> new Cluster());
		if (c.source != data) {
			c.source = data;
			java.util.Arrays.fill(c.sum, 0f);
			for (int q = 0; q + 23 <= data.length; q += 23) {
				boolean left = data[q] + data[q + 10] > 0;
				boolean front = data[q + 2] + data[q + 12] > 0;
				int s = slot(front ? left ? CarMesh.FRONT_LEFT : CarMesh.FRONT_RIGHT : left ? CarMesh.REAR_LEFT : CarMesh.REAR_RIGHT) * 7;
				c.sum[s] += (data[q] + data[q + 5] + data[q + 10] + data[q + 15]) * 0.25f;
				c.sum[s + 1] += (data[q + 1] + data[q + 6] + data[q + 11] + data[q + 16]) * 0.25f;
				c.sum[s + 2] += (data[q + 2] + data[q + 7] + data[q + 12] + data[q + 17]) * 0.25f;
				c.sum[s + 3] += data[q + 20];
				c.sum[s + 4] += data[q + 21];
				c.sum[s + 5] += data[q + 22];
				c.sum[s + 6] += 1f;
			}
		}
		return c;
	}

	/** How dark it is where the car is: 0 in bright day, 1 at night or underground. */
	static float darkness(int light, net.minecraft.world.World world) {
		float sky = net.minecraft.client.render.LightmapTextureManager.getSkyLightCoordinates(light) / 15f;
		float day = world instanceof net.minecraft.client.world.ClientWorld client ? client.getSkyBrightness(1f) : 1f;
		return 1f - sky * day;
	}

	/**
	 * Queues a halo at every lamp of a part that lies in the given quadrants. {@code strength} already includes how
	 * dark it is; the front and rear lamps can have their own colours.
	 */
	static void flare(String part, MatrixStack.Entry body, int quadrants, float[] front, float[] rear, float size, float strength) {
		if (strength < 0.02f) {
			return;
		}
		Cluster c = cluster(part);
		if (c == null) {
			return;
		}
		Matrix4f matrix = body.getPositionMatrix();
		for (int quadrant = 1; quadrant <= 8; quadrant <<= 1) {
			if ((quadrants & quadrant) == 0) {
				continue;
			}
			int s = slot(quadrant) * 7;
			float n = c.sum[s + 6];
			if (n == 0f || flareCount >= LIMIT) {
				continue;
			}
			boolean isFront = quadrant == CarMesh.FRONT_LEFT || quadrant == CarMesh.FRONT_RIGHT;
			float[] colour = isFront ? front : rear;
			if (colour == null) {
				continue;
			}
			matrix.transformPosition(c.sum[s] / n, c.sum[s + 1] / n, c.sum[s + 2] / n, scratch);
			float px = scratch.x;
			float py = scratch.y;
			float pz = scratch.z;
			// Lamps shine forwards or backwards: one seen from the far side shows little
			body.getNormalMatrix().transform(0f, 0f, isFront ? 1f : -1f, scratch);
			float dist = (float) Math.sqrt(px * px + py * py + pz * pz);
			if (dist < 0.5f) {
				continue;
			}
			float facing = -(scratch.x * px + scratch.y * py + scratch.z * pz) / (dist * Math.max(1.0e-4f, scratch.length()));
			float visible = MathHelper.clamp(facing * 1.3f + 0.4f, 0f, 1f) * MathHelper.clamp((dist - 1f) / 3f, 0.15f, 1f);
			if (visible < 0.02f) {
				continue;
			}
			int i = flareCount * 7;
			// Pulled towards the viewer so that the car's own panels do not cut it
			float pull = 0.12f / dist;
			flares[i] = px - px * pull;
			flares[i + 1] = py - py * pull;
			flares[i + 2] = pz - pz * pull;
			float k = strength * visible;
			flares[i + 3] = colour[0] * k;
			flares[i + 4] = colour[1] * k;
			flares[i + 5] = colour[2] * k;
			flares[i + 6] = Math.min(1.7f, size + dist * 0.022f * size * 2f);
			flareTime[flareCount++] = System.nanoTime();
		}
	}

	/** Queues a patch of light on the road ahead of the car: z0 to z1 along the car, wide at the far end. */
	static void pool(MatrixStack.Entry body, float groundY, float z0, float z1, float near, float far, float[] colour, float strength) {
		if (strength < 0.02f || poolCount >= 16) {
			return;
		}
		Matrix4f matrix = body.getPositionMatrix();
		int i = poolCount * 18;
		float[][] local = {{-near, z0}, {near, z0}, {far, z1}, {-far, z1}};
		for (int v = 0; v < 4; v++) {
			matrix.transformPosition(local[v][0], 0f, local[v][1], scratch);
			pools[i + v * 3] = scratch.x;
			pools[i + v * 3 + 1] = groundY;
			pools[i + v * 3 + 2] = scratch.z;
		}
		pools[i + 12] = colour[0] * strength * 0.55f;
		pools[i + 13] = colour[1] * strength * 0.55f;
		pools[i + 14] = colour[2] * strength * 0.55f;
		poolTime[poolCount++] = System.nanoTime();
	}

	private static void render(WorldRenderContext context) {
		if (flareCount == 0 && poolCount == 0) {
			return;
		}
		VertexConsumerProvider consumers = context.consumers();
		Camera camera = context.camera();
		long now = System.nanoTime();
		if (consumers != null && camera != null) {
			Vec3d cam = camera.getPos();
			if (poolCount > 0) {
				VertexConsumer consumer = consumers.getBuffer(RenderLayer.getEyes(POOL));
				for (int p = 0; p < poolCount; p++) {
					if (now - poolTime[p] > STALE) {
						continue;
					}
					int i = p * 18;
					int r = (int) (MathHelper.clamp(pools[i + 12], 0f, 1f) * 255f);
					int g = (int) (MathHelper.clamp(pools[i + 13], 0f, 1f) * 255f);
					int b = (int) (MathHelper.clamp(pools[i + 14], 0f, 1f) * 255f);
					for (int v = 0; v < 4; v++) {
						consumer.vertex(pools[i + v * 3], pools[i + v * 3 + 1], pools[i + v * 3 + 2]).color(r, g, b, 255)
								.texture(v == 0 || v == 3 ? 0f : 1f, v < 2 ? 0f : 1f).overlay(0, 10).light(FULL_BRIGHT).normal(0f, 1f, 0f);
					}
				}
			}
			if (flareCount > 0) {
				VertexConsumer consumer = consumers.getBuffer(RenderLayer.getEyes(HALO));
				right.set(1f, 0f, 0f).rotate(camera.getRotation());
				up.set(0f, 1f, 0f).rotate(camera.getRotation());
				for (int f = 0; f < flareCount; f++) {
					if (now - flareTime[f] > STALE) {
						continue;
					}
					int i = f * 7;
					float s = flares[i + 6];
					int r = (int) (MathHelper.clamp(flares[i + 3], 0f, 1f) * 255f);
					int g = (int) (MathHelper.clamp(flares[i + 4], 0f, 1f) * 255f);
					int b = (int) (MathHelper.clamp(flares[i + 5], 0f, 1f) * 255f);
					float x = flares[i];
					float y = flares[i + 1];
					float z = flares[i + 2];
					corner(consumer, x - right.x * s - up.x * s, y - right.y * s - up.y * s, z - right.z * s - up.z * s, 0f, 1f, r, g, b);
					corner(consumer, x + right.x * s - up.x * s, y + right.y * s - up.y * s, z + right.z * s - up.z * s, 1f, 1f, r, g, b);
					corner(consumer, x + right.x * s + up.x * s, y + right.y * s + up.y * s, z + right.z * s + up.z * s, 1f, 0f, r, g, b);
					corner(consumer, x - right.x * s + up.x * s, y - right.y * s + up.y * s, z - right.z * s + up.z * s, 0f, 0f, r, g, b);
				}
			}
		}
		flareCount = 0;
		poolCount = 0;
	}

	private static void corner(VertexConsumer consumer, float x, float y, float z, float u, float v, int r, int g, int b) {
		consumer.vertex(x, y, z).color(r, g, b, 255).texture(u, v).overlay(0, 10).light(FULL_BRIGHT).normal(0f, 1f, 0f);
	}

}
