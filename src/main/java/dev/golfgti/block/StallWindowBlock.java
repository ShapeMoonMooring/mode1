package dev.golfgti.block;

import dev.golfgti.village.Stall;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A stall panel with a window in it, used from its front: whoever is free on the far side takes her place there. */
public class StallWindowBlock extends VillageDecorBlock {
	public StallWindowBlock(Settings settings, double[][] boxes) {
		super(settings, false, boxes);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (hit.getSide() != state.get(FACING)) {
			return ActionResult.PASS;
		}
		if (!world.isClient && player instanceof ServerPlayerEntity self) {
			Stall.use(self, pos, state.get(FACING));
		}
		return ActionResult.success(world.isClient);
	}
}
