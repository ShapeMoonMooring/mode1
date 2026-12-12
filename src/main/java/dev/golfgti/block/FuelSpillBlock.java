package dev.golfgti.block;

import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

/**
 * Fuel on the ground, poured from a canister or run out of a holed tank. Fire that touches it runs along it from
 * puddle to puddle, a few blocks a second, and leaves ordinary fire where it lay. Left alone it dries up in a
 * quarter of an hour or so, and rain washes it away sooner.
 */
public class FuelSpillBlock extends Block {
	private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);

	public FuelSpillBlock(Settings settings) {
		super(settings);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		return world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP);
	}

	/** Whether fuel can be poured here: on firm ground, into air or whatever grows there, not into water. */
	public boolean pours(World world, BlockPos pos) {
		BlockState there = world.getBlockState(pos);
		return !there.isOf(this) && (there.isAir() || there.isReplaceable()) && there.getFluidState().isEmpty() && canPlaceAt(getDefaultState(), world, pos);
	}

	private static boolean burns(BlockState state) {
		return state.isIn(BlockTags.FIRE) || state.getFluidState().isIn(FluidTags.LAVA);
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighborState, WorldAccess world, BlockPos pos, BlockPos neighborPos) {
		if (!canPlaceAt(state, world, pos)) {
			return Blocks.AIR.getDefaultState();
		}
		if (burns(neighborState)) {
			world.scheduleBlockTick(pos, this, 3);
		}
		return state;
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		for (Direction direction : Direction.values()) {
			if (burns(world.getBlockState(pos.offset(direction)))) {
				world.scheduleBlockTick(pos, this, 2);
				return;
			}
		}
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (!world.isClient && entity.isOnFire()) {
			world.scheduleBlockTick(pos, this, 1);
		}
	}

	/** Sets light to the fuel lying here, if there is any. */
	public static void ignite(World world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		if (state.getBlock() instanceof FuelSpillBlock spill && !world.isClient) {
			world.scheduleBlockTick(pos, spill, 1);
		}
	}

	@Override
	protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		world.setBlockState(pos, AbstractFireBlock.getState(world, pos), Block.NOTIFY_ALL);
		if (random.nextInt(3) == 0) {
			world.playSound(null, pos, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 0.5f, 0.9f + random.nextFloat() * 0.3f);
		}
		// It runs on to whatever fuel lies next to it, also across a corner and up or down a step
		for (BlockPos near : BlockPos.iterate(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
			if (world.getBlockState(near).isOf(this)) {
				world.scheduleBlockTick(near, this, 3 + random.nextInt(3));
			}
		}
	}

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (random.nextInt(world.hasRain(pos) ? 2 : 12) == 0) {
			world.removeBlock(pos, false);
		}
	}
}
