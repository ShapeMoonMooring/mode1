package dev.golfgti.block;

import dev.golfgti.village.Village;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.EntityShapeContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * The rope across the way to the VIP room of the Vanilla Unicorn. It stops everyone, as a fence does, but a
 * player who carries a VIP pass: for him it is not there.
 */
public class VelvetRopeBlock extends VillageDecorBlock {
	// As tall as a fence, so that it is not jumped
	private static final VoxelShape ACROSS_X = Block.createCuboidShape(0, 0, 7, 16, 24, 9);
	private static final VoxelShape ACROSS_Z = Block.createCuboidShape(7, 0, 0, 9, 24, 16);

	public VelvetRopeBlock(Settings settings) {
		super(settings, false, new double[][] {{0, 0, 7, 16, 14, 9}});
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		// The client works this out for its own player from its own inventory, so the two sides agree
		if (context instanceof EntityShapeContext held && held.getEntity() instanceof PlayerEntity player && Village.isVip(player)) {
			return VoxelShapes.empty();
		}
		return state.get(FACING).getAxis() == Direction.Axis.Z ? ACROSS_X : ACROSS_Z;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient) {
			player.sendMessage(Text.translatable(Village.isVip(player) ? "message.golfgti.vip_welcome" : "message.golfgti.vip_only"), true);
		}
		return ActionResult.success(world.isClient);
	}
}
