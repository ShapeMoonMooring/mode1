package dev.golfgti.client.render;

import dev.golfgti.block.StageLightBlock;
import dev.golfgti.block.StageLightBlockEntity;
import dev.golfgti.client.ClubSound;
import dev.golfgti.village.Club;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * The beam of a stage light: a cone of its colour from the lens to whatever it falls on, with a brighter core
 * and a pool of light at its foot. It leans the way the light faces and sweeps about that in time with the
 * music, flaring on each beat. Light is added to what is behind it, so nothing is hidden by a beam.
 */
public class StageLightRenderer implements BlockEntityRenderer<StageLightBlockEntity> {
	private static final int SIDES = 10;
	/** The lens: where in the block it is, and how wide. */
	private static final float LENS_Y = 0.4f;
	private static final float LENS = 0.09f;
	/** How much wider the beam is for each block it goes down. */
	private static final float WIDEN = 0.2f;

	public StageLightRenderer(BlockEntityRendererFactory.Context context) {
	}

	@Override
	public void render(StageLightBlockEntity light, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int lightmap, int overlay) {
		BlockState state = light.getCachedState();
		if (!(state.getBlock() instanceof StageLightBlock) || light.getWorld() == null) {
			return;
		}
		Direction facing = state.get(StageLightBlock.FACING);
		Direction side = facing.rotateYClockwise();
		int colour = StageLightBlock.COLOURS[state.get(StageLightBlock.COLOUR)];
		int r = colour >> 16 & 255;
		int g = colour >> 8 & 255;
		int b = colour & 255;
		// Each light sweeps at a moment of its own, a round every sixteen beats across and every eight along
		float time = ClubSound.clock(light.getWorld().getTime() + tickDelta);
		float own = Math.floorMod(light.getPos().hashCode(), 628) / 100f;
		float across = 0.3f * MathHelper.sin(time * MathHelper.TAU / (Club.BEAT * 16f) + own);
		float along = StageLightBlockEntity.LEAN + 0.14f * MathHelper.sin(time * MathHelper.TAU / (Club.BEAT * 8f) + own * 1.7f);
		float dx = facing.getOffsetX() * along + side.getOffsetX() * across;
		float dz = facing.getOffsetZ() * along + side.getOffsetZ() * across;
		float drop = light.drop;
		float glow = 0.7f + 0.3f * ClubSound.pulse();
		float footX = 0.5f + dx * drop;
		float footY = LENS_Y - drop;
		float footZ = 0.5f + dz * drop;
		float wide = LENS + WIDEN * drop;

		VertexConsumer buffer = consumers.getBuffer(RenderLayer.getDragonRays());
		Matrix4f matrix = matrices.peek().getPositionMatrix();
		cone(buffer, matrix, footX, footY, footZ, LENS, wide, r, g, b, Math.round(46 * glow));
		cone(buffer, matrix, footX, footY, footZ, LENS * 0.5f, wide * 0.45f, r, g, b, Math.round(60 * glow));
		// The pool at its foot, a hair above what it lies on
		float y = footY + 0.03f;
		for (int i = 0; i < SIDES; i++) {
			float a0 = i * MathHelper.TAU / SIDES;
			float a1 = (i + 1) * MathHelper.TAU / SIDES;
			float x0 = footX + MathHelper.cos(a0) * wide;
			float z0 = footZ + MathHelper.sin(a0) * wide;
			float x1 = footX + MathHelper.cos(a1) * wide;
			float z1 = footZ + MathHelper.sin(a1) * wide;
			int core = Math.round(70 * glow);
			buffer.vertex(matrix, footX, y, footZ).color(r, g, b, core);
			buffer.vertex(matrix, x1, y, z1).color(r, g, b, 0);
			buffer.vertex(matrix, x0, y, z0).color(r, g, b, 0);
			buffer.vertex(matrix, footX, y, footZ).color(r, g, b, core);
			buffer.vertex(matrix, x0, y, z0).color(r, g, b, 0);
			buffer.vertex(matrix, x1, y, z1).color(r, g, b, 0);
		}
	}

	/** A cone from the lens to a ring about the foot, bright at the lens and gone at the foot, seen from both sides. */
	private static void cone(VertexConsumer buffer, Matrix4f matrix, float footX, float footY, float footZ, float top, float bottom, int r, int g, int b, int alpha) {
		for (int i = 0; i < SIDES; i++) {
			float a0 = i * MathHelper.TAU / SIDES;
			float a1 = (i + 1) * MathHelper.TAU / SIDES;
			float c0 = MathHelper.cos(a0);
			float s0 = MathHelper.sin(a0);
			float c1 = MathHelper.cos(a1);
			float s1 = MathHelper.sin(a1);
			float tx0 = 0.5f + c0 * top;
			float tz0 = 0.5f + s0 * top;
			float tx1 = 0.5f + c1 * top;
			float tz1 = 0.5f + s1 * top;
			float bx0 = footX + c0 * bottom;
			float bz0 = footZ + s0 * bottom;
			float bx1 = footX + c1 * bottom;
			float bz1 = footZ + s1 * bottom;
			for (int turn = 0; turn < 2; turn++) {
				boolean back = turn == 1;
				buffer.vertex(matrix, tx0, LENS_Y, tz0).color(r, g, b, alpha);
				buffer.vertex(matrix, back ? bx0 : tx1, back ? footY : LENS_Y, back ? bz0 : tz1).color(r, g, b, back ? 0 : alpha);
				buffer.vertex(matrix, back ? tx1 : bx0, back ? LENS_Y : footY, back ? tz1 : bz0).color(r, g, b, back ? alpha : 0);
				buffer.vertex(matrix, tx1, LENS_Y, tz1).color(r, g, b, alpha);
				buffer.vertex(matrix, back ? bx0 : bx1, footY, back ? bz0 : bz1).color(r, g, b, 0);
				buffer.vertex(matrix, back ? bx1 : bx0, footY, back ? bz1 : bz0).color(r, g, b, 0);
			}
		}
	}

	@Override
	public boolean rendersOutsideBoundingBox(StageLightBlockEntity light) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 48;
	}
}
