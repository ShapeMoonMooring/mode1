package dev.golfgti.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/**
 * A puddle on the ground, yellow and thin like spilt fuel and no more than that: it dries up in a few minutes, rain washes it
 * away at once, and there are never many in a chunk.
 */
public class UrinePuddleBlock extends Block {
	private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);
	/** How many may lie in one chunk; counted as they are made and lost, so a count is lost with the game being closed, which only lets a few more in. */
	public static final int PER_CHUNK = 16;
	private static final Map<Long, Integer> COUNTS = new ConcurrentHashMap<>();

	public UrinePuddleBlock(Settings settings) {
		super(settings);
	}

	private static long key(World world, BlockPos pos) {
		return world.getRegistryKey().getValue().hashCode() * 31L + new ChunkPos(pos).toLong();
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		return world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP);
	}

	/** Whether a puddle can lie here: on firm ground, in air or what grows there, not in water, and not where the chunk has its fill. */
	public boolean pours(World world, BlockPos pos) {
		BlockState there = world.getBlockState(pos);
		return !there.isOf(this) && (there.isAir() || there.isReplaceable()) && there.getFluidState().isEmpty() && canPlaceAt(getDefaultState(), world, pos)
				&& COUNTS.getOrDefault(key(world, pos), 0) < PER_CHUNK;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
		return canPlaceAt(state, world, pos) ? state : Blocks.AIR.getDefaultState();
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (!oldState.isOf(this)) {
			COUNTS.merge(key(world, pos), 1, Integer::sum);
		}
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!newState.isOf(this)) {
			COUNTS.merge(key(world, pos), -1, (a, b) -> Math.max(0, a + b));
		}
	}

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (world.hasRain(pos) || random.nextInt(4) == 0) {
			world.removeBlock(pos, false);
		}
	}
}
