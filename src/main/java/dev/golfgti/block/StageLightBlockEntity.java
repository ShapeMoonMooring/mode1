package dev.golfgti.block;

import dev.golfgti.village.Club;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Vector3f;

/** What a stage light is to the client: something to draw a beam from, and to hang a haze in. */
public class StageLightBlockEntity extends BlockEntity {
	/** How far the beam leans the way the light faces, in blocks sideways for each block down. */
	public static final float LEAN = 0.7f;
	/** How far down the beam may reach before something stops it. */
	public static final int REACH = 7;

	/** How far down the beam goes from the lens to what it falls on, found again every second. */
	public float drop = 3f;

	public StageLightBlockEntity(BlockPos pos, BlockState state) {
		super(Club.STAGE_LIGHT_ENTITY, pos, state);
	}

	/** Client side, every tick: motes of the beam's own colour drifting in it, as smoke shows a light up. */
	public static void haze(World world, BlockPos pos, BlockState state, StageLightBlockEntity light) {
		if (world.getTime() % 20 == Math.floorMod(pos.hashCode(), 20)) {
			light.drop = light.measure(world, pos, state);
		}
		Random random = world.random;
		if (random.nextInt(5) != 0) {
			return;
		}
		Direction facing = state.get(StageLightBlock.FACING);
		float down = 0.4f + random.nextFloat() * (light.drop - 0.4f);
		float spread = 0.1f + 0.22f * down;
		double x = pos.getX() + 0.5 + facing.getOffsetX() * LEAN * down + (random.nextFloat() - 0.5f) * 2f * spread;
		double y = pos.getY() + 0.4 - down;
		double z = pos.getZ() + 0.5 + facing.getOffsetZ() * LEAN * down + (random.nextFloat() - 0.5f) * 2f * spread;
		int colour = StageLightBlock.COLOURS[state.get(StageLightBlock.COLOUR)];
		Vector3f rgb = new Vector3f((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f);
		world.addParticle(new DustParticleEffect(rgb, 0.6f), x, y, z, 0.0, 0.0, 0.0);
	}

	/** The beam goes down its leaning line until a block is in the way. */
	private float measure(World world, BlockPos pos, BlockState state) {
		Direction facing = state.get(StageLightBlock.FACING);
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (float down = 1f; down <= REACH; down += 0.5f) {
			at.set(MathHelper.floor(pos.getX() + 0.5 + facing.getOffsetX() * LEAN * down), MathHelper.floor(pos.getY() + 0.4 - down),
					MathHelper.floor(pos.getZ() + 0.5 + facing.getOffsetZ() * LEAN * down));
			VoxelShape shape = world.getBlockState(at).getCollisionShape(world, at);
			if (!shape.isEmpty()) {
				double top = at.getY() + shape.getMax(Direction.Axis.Y);
				return (float) MathHelper.clamp(pos.getY() + 0.4 - top, 0.5, REACH);
			}
		}
		return REACH;
	}
}
