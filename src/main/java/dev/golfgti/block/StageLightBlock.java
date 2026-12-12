package dev.golfgti.block;

import com.mojang.serialization.MapCodec;
import dev.golfgti.village.Club;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.sound.SoundCategory;
import dev.golfgti.GolfGti;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * A spotlight hung from the ceiling of the Vanilla Unicorn. Its beam leans the way the block faces and sweeps
 * about that; using the block changes the colour. The beam itself is drawn by the client.
 */
public class StageLightBlock extends BlockWithEntity {
	public static final MapCodec<StageLightBlock> CODEC = createCodec(StageLightBlock::new);
	public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
	/** Which of {@link #COLOURS} the beam is. */
	public static final IntProperty COLOUR = IntProperty.of("colour", 0, 3);
	/** Pink, cyan, violet, amber. */
	public static final int[] COLOURS = {0xFF4FB0, 0x4FD8FF, 0xA060FF, 0xFFB040};
	private static final VoxelShape SHAPE = Block.createCuboidShape(5, 6, 5, 11, 16, 11);

	public StageLightBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(FACING, net.minecraft.util.math.Direction.NORTH).with(COLOUR, 0));
	}

	@Override
	protected MapCodec<? extends BlockWithEntity> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING, COLOUR);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		return getDefaultState().with(FACING, context.getHorizontalPlayerFacing());
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient) {
			world.setBlockState(pos, state.cycle(COLOUR), Block.NOTIFY_ALL);
			world.playSound(null, pos, GolfGti.STAGE_SWITCH, SoundCategory.BLOCKS, 0.6f, 1f);
		}
		return ActionResult.success(world.isClient);
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new StageLightBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return world.isClient ? validateTicker(type, Club.STAGE_LIGHT_ENTITY, StageLightBlockEntity::haze) : null;
	}
}
