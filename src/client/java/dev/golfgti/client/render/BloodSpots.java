package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import java.util.ArrayDeque;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * The spots that drops of blood leave where they land: spatter round a blow, the trail of someone wounded, what
 * bloodied tyres throw off behind them. They dry darker and are gone after two minutes.
 */
public final class BloodSpots {
	private static final Identifier TEXTURE = GolfGti.id("textures/effect/blood_spot.png");
	private static final int LIFETIME = 2400;
	private static final int LIMIT = 1500;

	/** Where it lies, half its width, which of the four spots on the sheet it is and how it is turned, when it landed and the light on it. */
	private record Spot(float x, float y, float z, float half, int look, long born, int light) {
	}

	private static final ArrayDeque<Spot> spots = new ArrayDeque<>();
	private static ClientWorld world;

	private BloodSpots() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(BloodSpots::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			world = null;
			spots.clear();
		});
	}

	static void add(ClientWorld now, double x, double y, double z, float half) {
		if (now != world) {
			world = now;
			spots.clear();
		}
		int light = WorldRenderer.getLightmapCoordinates(now, BlockPos.ofFloored(x, y + 0.2, z));
		spots.addLast(new Spot((float) x, (float) y, (float) z, half, now.random.nextInt(16), now.getTime(), light));
		if (spots.size() > LIMIT) {
			spots.removeFirst();
		}
	}

	private static void render(WorldRenderContext context) {
		if (spots.isEmpty() || context.world() != world) {
			return;
		}
		long time = world.getTime();
		while (!spots.isEmpty() && time - spots.peekFirst().born > LIFETIME) {
			spots.removeFirst();
		}
		VertexConsumerProvider consumers = context.consumers();
		if (consumers == null || spots.isEmpty()) {
			return;
		}
		Vec3d camera = context.camera().getPos();
		MatrixStack matrices = context.matrixStack() != null ? context.matrixStack() : new MatrixStack();
		matrices.push();
		matrices.translate(-camera.x, -camera.y, -camera.z);
		MatrixStack.Entry entry = matrices.peek();
		Matrix4f matrix = entry.getPositionMatrix();
		VertexConsumer consumer = consumers.getBuffer(RenderLayer.getEntityTranslucent(TEXTURE));
		for (Spot s : spots) {
			if (camera.squaredDistanceTo(s.x, s.y, s.z) > 64 * 64) {
				continue;
			}
			float age = (time - s.born) / (float) LIFETIME;
			int alpha = (int) (235f * Math.min(1f, (1f - age) * 5f));
			int tone = (int) (255f * (1f - 0.45f * Math.min(1f, age * 3f)));
			float u0 = (s.look & 1) * 0.5f;
			float v0 = (s.look >> 1 & 1) * 0.5f;
			// Turned a quarter at a time, so that no two look alike
			float cos = (s.look >> 2 & 1) == 0 ? s.half : 0f;
			float sin = (s.look >> 2 & 1) == 0 ? 0f : s.half;
			float flip = (s.look >> 3 & 1) == 0 ? 1f : -1f;
			float y = s.y + 0.012f + (s.look & 3) * 0.0006f;
			for (int corner = 0; corner < 4; corner++) {
				float cx = corner == 0 || corner == 1 ? -1f : 1f;
				float cz = corner == 0 || corner == 3 ? -1f : 1f;
				float px = (cx * cos - cz * sin) * flip;
				float pz = cx * sin + cz * cos;
				consumer.vertex(matrix, s.x + px, y, s.z + pz).color(tone, tone, tone, alpha).texture(u0 + (cx + 1f) * 0.25f, v0 + (cz + 1f) * 0.25f)
						.overlay(OverlayTexture.DEFAULT_UV).light(s.light).normal(entry, 0f, 1f, 0f);
			}
		}
		matrices.pop();
	}
}
