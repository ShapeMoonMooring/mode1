package dev.golfgti.client.render;

import com.mojang.authlib.GameProfile;
import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Draws a body as the creature it was: a copy of it made from what the corpse carries, laid on its side without what
 * it has lost (or that part by itself), turned over and over while it flies, flattened by what has driven over it, and with its
 * blood spreading on the ground where it has come to rest.
 */
public class CorpseRenderer extends EntityRenderer<CorpseEntity> {
	private static final Identifier WHITE = Identifier.ofVanilla("textures/misc/white.png");
	private static final Object NONE = new Object();
	private final EntityRenderDispatcher dispatcher;

	public CorpseRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.dispatcher = context.getRenderDispatcher();
	}

	private static Entity drawn(CorpseEntity corpse) {
		if (corpse.drawn instanceof Entity made) {
			return made;
		}
		if (corpse.drawn == NONE || !(corpse.getWorld() instanceof ClientWorld world)) {
			return null;
		}
		Entity made = null;
		try {
			if (corpse.player().isPresent()) {
				made = new OtherClientPlayerEntity(world, new GameProfile(corpse.player().get(), corpse.playerName()));
			} else if (corpse.body().isEmpty()) {
				// Not told yet who it was
				return null;
			} else {
				made = EntityType.getEntityFromNbt(corpse.body(), world).orElse(null);
			}
		} catch (RuntimeException e) {
			made = null;
		}
		if (made instanceof LivingEntity living) {
			if (corpse.body().contains(CorpseEntity.TORN)) {
				living.setAttached(dev.golfgti.combat.Trauma.TORN, corpse.body().getInt(CorpseEntity.TORN));
			}
			if (corpse.body().containsUuid(CorpseEntity.WHO)) {
				living.setUuid(corpse.body().getUuid(CorpseEntity.WHO));
			}
			if (corpse.body().getBoolean(CorpseEntity.BARE)) {
				living.setAttached(dev.golfgti.village.Holdup.BARE, 1);
			}
			living.deathTime = 0;
			living.hurtTime = 0;
			living.setYaw(0f);
			living.setPitch(0f);
			living.prevYaw = 0f;
			living.prevPitch = 0f;
			living.bodyYaw = 0f;
			living.prevBodyYaw = 0f;
			living.headYaw = 0f;
			living.prevHeadYaw = 0f;
		}
		corpse.drawn = made != null ? made : NONE;
		return made;
	}

	@Override
	public void render(CorpseEntity corpse, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		float squash = corpse.squash();
		int piece = corpse.piece();
		if (piece == CorpseEntity.STAIN) {
			pool(corpse, matrices, vertexConsumers, corpse.pool(tickDelta), light);
			return;
		}
		float hauled = piece == 0 ? MathHelper.lerp(tickDelta, corpse.prevDrag, corpse.drag) : 0f;
		if (corpse.onRoad() && hauled < 1f) {
			// The pool stays where it ran out: under a body that is hauled off there is none
			pool(corpse, matrices, vertexConsumers, corpse.pool(tickDelta) * (1f - hauled), light);
		}
		Entity body = drawn(corpse);
		if (body == null && piece == 0) {
			return;
		}
		float tumble = MathHelper.lerp(tickDelta, corpse.prevTumble, corpse.tumble) % 360f;
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(tickDelta, corpse.prevYaw, corpse.getYaw())));
		matrices.scale(1f + 0.25f * squash, 1f - 0.82f * squash, 1f + 0.25f * squash);
		EntityRenderer<? super Entity> renderer = body != null ? this.dispatcher.getRenderer(body) : null;
		ModelPart part = piece != 0 && renderer instanceof LivingEntityRenderer<?, ?> living ? Dismember.find(living.getModel(), piece) : null;
		if (body != null) {
			body.setPosition(corpse.getX(), corpse.getY(), corpse.getZ());
			body.prevX = body.lastRenderX = corpse.getX();
			body.prevY = body.lastRenderY = corpse.getY();
			body.prevZ = body.lastRenderZ = corpse.getZ();
		}
		if (piece != 0 && part == null) {
			// Flesh, or what this creature's model has no part for
			matrices.translate(0f, 0.06f, 0f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tumble));
			chunk(matrices, vertexConsumers, light, 0.045f + (corpse.getId() & 3) * 0.015f);
		} else if (piece != 0) {
			// The part alone, laid flat with its joint over the spot
			matrices.translate(0f, 0.13f, 0f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tumble + 90f));
			float[] joint = Dismember.joint(((LivingEntityRenderer<?, ?>) renderer).getModel(), part);
			matrices.translate(-joint[0] / 16f, joint[1] / 16f - 1.501f, joint[2] / 16f);
			Dismember.piece(piece);
			try {
				renderer.render(body, 0f, 1f, matrices, vertexConsumers, light);
			} finally {
				Dismember.done();
			}
		} else {
			// On its side, its middle over the spot, turning end over end while it flies
			float half = body.getHeight() / 2f;
			float phase = MathHelper.lerp(tickDelta, corpse.prevDragPhase, corpse.dragPhase);
			float stow = corpse.stowProgress(tickDelta);
			boolean byHand = corpse.dragByHand || stow > 0f;
			// Hauled, it is on its back and not on its side, so it lies lower
			matrices.translate(0f, MathHelper.lerp(hauled, Math.min(body.getWidth(), 0.9f) * 0.45f, Math.min(body.getWidth(), 0.9f) * 0.22f), 0f);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(tumble));
			if (hauled > 0f) {
				float heave = MathHelper.sin(phase);
				if (byHand) {
					// Held up by the arm, the shoulders are off the ground and come up further with each heave; the heels drag.
					// Lifted into a boot it is carried level.
					float lift = hauled * (13f + 5f * heave) * (1f - stow);
					matrices.translate(half, 0f, 0f);
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-lift));
					matrices.translate(-half, 0f, 0f);
				} else {
					// On a rope by the ankles: the feet are a little off the ground, and it jolts over what it is pulled across
					matrices.translate(-half, 0.05f * hauled * Math.abs(heave), 0f);
					matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(hauled * (5f + 3f * heave)));
					matrices.translate(half, 0f, 0f);
				}
				// Over onto its back, rolling a little from side to side as it goes
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(hauled * (-90f + 7f * MathHelper.sin(phase * 0.5f) * (1f - stow))));
				// Into the boot it goes knees first, folded smaller
				float fold = 1f - 0.35f * MathHelper.clamp((stow - 0.6f) / 0.4f, 0f, 1f);
				matrices.scale(fold, fold, fold);
			}
			matrices.translate(half, 0f, 0f);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(90f));
			Dismember.whole(corpse.missing());
			CorpsePose.begin(hauled, phase, byHand, stow);
			try {
				renderer.render(body, 0f, 1f, matrices, vertexConsumers, light);
			} finally {
				CorpsePose.end();
				Dismember.done();
			}
		}
		matrices.pop();
	}

	private static void chunk(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, float half) {
		VertexConsumer buffer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
		MatrixStack.Entry entry = matrices.peek();
		float[][] faces = {
				{-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1, 0, 0, -1}, {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, 0, 0, 1},
				{-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1, 0, 0}, {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, 0, 0},
				{-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1, 0, 1, 0}, {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1, 0, -1, 0}};
		for (float[] face : faces) {
			for (int corner = 0; corner < 4; corner++) {
				buffer.vertex(entry, face[corner * 3] * half, face[corner * 3 + 1] * half * 0.7f, face[corner * 3 + 2] * half * 1.4f)
						.color(122, 14, 14, 255).texture(0.5f, 0.5f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, face[12], face[13], face[14]);
			}
		}
	}

	private static final Identifier POOL = GolfGti.id("textures/effect/blood_pool.png");
	private static final Identifier SPOT = GolfGti.id("textures/effect/blood_spot.png");
	/** The pool is laid in this many squares each way, each at the height of the ground under it. */
	private static final int CELLS = 6;
	private static final int DROPS = 7;
	/** How far out of the middle of its texture the pool reaches. */
	private static final float POOL_REACH = 0.72f;

	/** The ground under a pool, relative to the body: NaN where there is none, as over an edge or inside a wall. */
	private static final class Ground {
		double x;
		double y;
		double z;
		float half;
		int age;
		final float[] cells = new float[CELLS * CELLS];
		final float[] dropX = new float[DROPS];
		final float[] dropZ = new float[DROPS];
		final float[] dropHalf = new float[DROPS];
		final float[] dropY = new float[DROPS];
	}

	private static float groundAt(CorpseEntity corpse, double dx, double dz) {
		Vec3d from = new Vec3d(corpse.getX() + dx, corpse.getY() + 0.6, corpse.getZ() + dz);
		Vec3d to = new Vec3d(from.x, corpse.getY() - 0.8, from.z);
		BlockHitResult hit = corpse.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, corpse));
		if (hit.getType() == HitResult.Type.MISS || hit.getPos().y >= from.y - 1.0e-6) {
			return Float.NaN;
		}
		return (float) (hit.getPos().y - corpse.getY());
	}

	private static Ground ground(CorpseEntity corpse, float half) {
		Ground ground = corpse.pooled instanceof Ground known ? known : new Ground();
		boolean fresh = corpse.pooled != ground;
		if (!fresh && Math.abs(half - ground.half) < 0.04f && corpse.age - ground.age < 40
				&& corpse.squaredDistanceTo(ground.x, ground.y, ground.z) < 0.0025) {
			return ground;
		}
		corpse.pooled = ground;
		ground.x = corpse.getX();
		ground.y = corpse.getY();
		ground.z = corpse.getZ();
		ground.half = half;
		ground.age = corpse.age;
		float cell = 2f * half / CELLS;
		for (int i = 0; i < CELLS * CELLS; i++) {
			ground.cells[i] = groundAt(corpse, -half + (i % CELLS + 0.5f) * cell, -half + (i / CELLS + 0.5f) * cell);
		}
		// Drops thrown out round it, the same for a body every time
		long seed = corpse.getId() * 0x9E3779B97F4A7C15L;
		float spread = half * POOL_REACH;
		for (int drop = 0; drop < DROPS; drop++) {
			seed = seed * 6364136223846793005L + 1442695040888963407L;
			float angle = MathHelper.TAU * ((seed >>> 40) & 0xFFFF) / 65535f;
			float out = spread * (1.0f + 0.6f * ((seed >>> 24) & 0xFF) / 255f);
			ground.dropX[drop] = MathHelper.cos(angle) * out;
			ground.dropZ[drop] = MathHelper.sin(angle) * out;
			ground.dropHalf[drop] = Math.min(0.2f, spread * (0.1f + 0.14f * ((seed >>> 16) & 0xFF) / 255f));
			ground.dropY[drop] = groundAt(corpse, ground.dropX[drop], ground.dropZ[drop]);
		}
		return ground;
	}

	/**
	 * A pool of blood with drops round it, lying on the ground it has run over: down a step, and not out over an
	 * edge. Wet it is red and dark in the middle; as it dries it goes dull.
	 */
	private static void pool(CorpseEntity corpse, MatrixStack matrices, VertexConsumerProvider vertexConsumers, float spread, int light) {
		if (spread < 0.05f) {
			return;
		}
		float half = spread / POOL_REACH;
		Ground ground = ground(corpse, half);
		half = ground.half;
		float wet = corpse.wetness();
		int tone = (int) (140f + 115f * wet);
		int alpha = (int) (205f + 40f * wet);
		MatrixStack.Entry entry = matrices.peek();
		VertexConsumer buffer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(POOL));
		// Which way round the texture lies differs from body to body
		boolean flipU = (corpse.getId() & 1) != 0;
		boolean flipV = (corpse.getId() & 2) != 0;
		float cell = 2f * half / CELLS;
		for (int i = 0; i < CELLS * CELLS; i++) {
			float y = ground.cells[i];
			if (Float.isNaN(y)) {
				continue;
			}
			float x0 = -half + (i % CELLS) * cell;
			float z0 = -half + (i / CELLS) * cell;
			for (int corner = 0; corner < 4; corner++) {
				float x = x0 + (corner == 2 || corner == 3 ? cell : 0f);
				float z = z0 + (corner == 1 || corner == 2 ? cell : 0f);
				float u = (x + half) / (2f * half);
				float v = (z + half) / (2f * half);
				buffer.vertex(entry, x, y + 0.02f, z).color(tone, tone, tone, alpha).texture(flipU ? 1f - u : u, flipV ? 1f - v : v)
						.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
			}
		}
		buffer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(SPOT));
		for (int drop = 0; drop < DROPS; drop++) {
			float y = ground.dropY[drop];
			if (Float.isNaN(y)) {
				continue;
			}
			float size = ground.dropHalf[drop];
			float u0 = (drop & 1) * 0.5f;
			float v0 = (drop >> 1 & 1) * 0.5f;
			for (int corner = 0; corner < 4; corner++) {
				float cx = corner == 2 || corner == 3 ? 1f : -1f;
				float cz = corner == 1 || corner == 2 ? 1f : -1f;
				buffer.vertex(entry, ground.dropX[drop] + cx * size, y + 0.022f, ground.dropZ[drop] + cz * size).color(tone, tone, tone, alpha)
						.texture(u0 + (cx + 1f) * 0.25f, v0 + (cz + 1f) * 0.25f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, 0f, 1f, 0f);
			}
		}
	}

	@Override
	public Identifier getTexture(CorpseEntity entity) {
		return WHITE;
	}
}
