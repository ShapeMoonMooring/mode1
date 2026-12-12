package dev.golfgti.block;

import dev.golfgti.village.Gloryhole;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A wall panel with a hole in it, used from its front. */
public class GloryholeBlock extends VillageDecorBlock {
	public GloryholeBlock(Settings settings, double[][] boxes) {
		super(settings, false, boxes);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (hit.getSide() != state.get(FACING)) {
			return ActionResult.PASS;
		}
		if (!world.isClient && player instanceof ServerPlayerEntity self) {
			Gloryhole.use(self, pos, state.get(FACING));
		}
		return ActionResult.success(world.isClient);
	}
}
