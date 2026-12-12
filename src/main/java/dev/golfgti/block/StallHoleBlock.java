package dev.golfgti.block;

import dev.golfgti.village.Stall;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/** The wall of the glory stall of the club's restroom: a panel with the one opening in it. If nobody is bent over at it, somebody is, in time. */
public class StallHoleBlock extends StallWindowBlock {
	public StallHoleBlock(Settings settings, double[][] boxes) {
		super(settings, boxes);
	}

	@Override
	protected boolean hasRandomTicks(BlockState state) {
		return true;
	}

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		Stall.refill(world, pos, state.get(FACING));
	}
}
