package dev.golfgti.block;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Invisible light source a car keeps ahead of its headlights. Removes itself once no car claims it. */
public class HeadlightGlowBlock extends Block {
	private static final int CHECK_INTERVAL = 20;
	/** Where each world's cars want light at the moment and how many of them want it there; kept by the cars, on the server thread. */
	private static final Map<World, Map<BlockPos, Integer>> CLAIMS = new WeakHashMap<>();

	public static void claim(World world, Collection<BlockPos> spots) {
		if (!spots.isEmpty()) {
			Map<BlockPos, Integer> claims = CLAIMS.computeIfAbsent(world, w -> new HashMap<>());
			for (BlockPos pos : spots) {
				claims.merge(pos.toImmutable(), 1, Integer::sum);
			}
		}
	}

	public static void release(World world, Collection<BlockPos> spots) {
		Map<BlockPos, Integer> claims = CLAIMS.get(world);
		if (claims != null) {
			for (BlockPos pos : spots) {
				claims.computeIfPresent(pos, (p, count) -> count > 1 ? count - 1 : null);
			}
		}
	}

	private static boolean claimed(World world, BlockPos pos) {
		Map<BlockPos, Integer> claims = CLAIMS.get(world);
		return claims != null && claims.containsKey(pos);
	}

	public HeadlightGlowBlock(Settings settings) {
		super(settings);
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.INVISIBLE;
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return VoxelShapes.empty();
	}

	@Override
	protected boolean isTransparent(BlockState state, BlockView world, BlockPos pos) {
		return true;
	}

	@Override
	protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		world.scheduleBlockTick(pos, this, CHECK_INTERVAL);
	}

	@Override
	protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (claimed(world, pos)) {
			world.scheduleBlockTick(pos, this, CHECK_INTERVAL);
		} else {
			world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
	}
}
