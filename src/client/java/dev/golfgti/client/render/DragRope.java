package dev.golfgti.client.render;

import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.entity.Drag;
import dev.golfgti.entity.GolfEntity;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** The rope from a vehicle's hitch to whoever is dragged behind it. */
public final class DragRope {
	private static final int SEGMENTS = 10;

	private DragRope() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(DragRope::render);
	}

	private static Vec3d at(Entity entity, float tickDelta) {
		return new Vec3d(MathHelper.lerp(tickDelta, entity.prevX, entity.getX()), MathHelper.lerp(tickDelta, entity.prevY, entity.getY()), MathHelper.lerp(tickDelta, entity.prevZ, entity.getZ()));
	}

	private static void render(WorldRenderContext context) {
		VertexConsumerProvider consumers = context.consumers();
		if (consumers == null) {
			return;
		}
		float tickDelta = context.tickCounter().getTickDelta(false);
		Vec3d camera = context.camera().getPos();
		MatrixStack matrices = null;
		for (Entity entity : context.world().getEntities()) {
			int id = entity.getAttachedOrElse(Drag.ROPED_TO, 0);
			if (id == 0 || !(context.world().getEntityById(id) instanceof GolfEntity car)) {
				continue;
			}
			if (matrices == null) {
				matrices = context.matrixStack() != null ? context.matrixStack() : new MatrixStack();
				matrices.push();
				matrices.translate(-camera.x, -camera.y, -camera.z);
			}
			float yaw = MathHelper.lerpAngleDegrees(tickDelta, car.prevYaw, car.getYaw());
			Vec3d from = at(car, tickDelta).add(new Vec3d(0, 0.55, car.spec.tail + Math.signum(car.spec.tail) * 0.1).rotateY((float) -Math.toRadians(yaw)));
			Vec3d to = at(entity, tickDelta).add(0, entity instanceof CorpseEntity ? 0.15 : entity.getHeight() * 0.3, 0);
			if (entity instanceof CorpseEntity corpse && corpse.piece() == 0) {
				// A body is tied by the ankles, which are the end of it that leads
				double turned = Math.toRadians(MathHelper.lerpAngleDegrees(tickDelta, corpse.prevYaw, corpse.getYaw()));
				to = to.add(Math.cos(turned) * 0.8, 0.05, Math.sin(turned) * 0.8);
			}
			double sag = Math.max(0, Drag.ROPE - to.subtract(from).length()) * 0.45;
			Vec3d across = new Vec3d(-(to.z - from.z), 0, to.x - from.x);
			across = across.lengthSquared() < 1.0e-6 ? new Vec3d(1, 0, 0) : across.normalize().multiply(0.03);
			int light = WorldRenderer.getLightmapCoordinates(context.world(), BlockPos.ofFloored(to.x, to.y + 0.3, to.z));
			VertexConsumer out = consumers.getBuffer(RenderLayer.getLeash());
			Matrix4f m = matrices.peek().getPositionMatrix();
			for (int i = 0; i < SEGMENTS; i++) {
				double t0 = i / (double) SEGMENTS;
				double t1 = (i + 1) / (double) SEGMENTS;
				Vec3d a = from.lerp(to, t0).add(0, -sag * 4 * t0 * (1 - t0), 0);
				Vec3d b = from.lerp(to, t1).add(0, -sag * 4 * t1 * (1 - t1), 0);
				float tone = 0.25f + 0.12f * (i % 2);
				TowRope.ribbon(out, m, a, b, across, tone, light);
				TowRope.ribbon(out, m, a, b, new Vec3d(0, 0.03, 0), tone * 0.9f, light);
			}
		}
		if (matrices != null) {
			matrices.pop();
		}
	}
}
