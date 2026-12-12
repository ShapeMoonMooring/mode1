package dev.golfgti.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Used tyres lying on one another: placing a tyre on a stack makes it one higher, up to three. */
public class TyreStackBlock extends Block {
	public static final IntProperty TYRES = IntProperty.of("tyres", 1, 3);
	private static final VoxelShape[] SHAPES = {
			Block.createCuboidShape(1, 0, 1, 15, 5, 15),
			Block.createCuboidShape(1, 0, 1, 15, 10, 15),
			Block.createCuboidShape(1, 0, 1, 15, 15, 15)};

	public TyreStackBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(TYRES, 1));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(TYRES);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		BlockState there = context.getWorld().getBlockState(context.getBlockPos());
		return there.isOf(this) ? there.with(TYRES, Math.min(3, there.get(TYRES) + 1)) : getDefaultState();
	}

	@Override
	protected boolean canReplace(BlockState state, ItemPlacementContext context) {
		return !context.shouldCancelInteraction() && context.getStack().isOf(asItem()) && state.get(TYRES) < 3 || super.canReplace(state, context);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPES[state.get(TYRES) - 1];
	}
}
