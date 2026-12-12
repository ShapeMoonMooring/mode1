package dev.golfgti.block;

import com.mojang.serialization.MapCodec;
import dev.golfgti.GolfGti;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.entity.TrailerEntity;
import dev.golfgti.tuning.Tunable;
import dev.golfgti.tuning.Tuning;
import dev.golfgti.net.OpenCustomsPayload;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * The customs workshop's tool chest, with the diagnostic computer on top: using it takes in the nearest parked car it has parts for
 * and opens its order sheet.
 */
public class CustomsWorkbenchBlock extends HorizontalFacingBlock {
	public static final MapCodec<CustomsWorkbenchBlock> CODEC = createCodec(CustomsWorkbenchBlock::new);
	/** How far from the chest a car can stand and still be in the bay. */
	public static final double BAY = 7.0;
	private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 14, 16);

	public CustomsWorkbenchBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(FACING, net.minecraft.util.math.Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
		return CODEC;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext context) {
		return getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	/** Whether a car or trailer stands in the bay of some workbench. */
	public static boolean inBay(World world, Entity car) {
		BlockPos at = car.getBlockPos();
		int reach = (int) Math.ceil(BAY);
		for (BlockPos pos : BlockPos.iterate(at.add(-reach, -3, -reach), at.add(reach, 3, reach))) {
			if (world.getBlockState(pos).isOf(GolfGti.CUSTOMS_WORKBENCH) && car.squaredDistanceTo(pos.toCenterPos()) <= (BAY + 1) * (BAY + 1)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world.isClient) {
			return ActionResult.SUCCESS;
		}
		Box reach = new Box(pos).expand(BAY);
		List<Entity> found = new java.util.ArrayList<>(world.getEntitiesByClass(GolfEntity.class, reach, Entity::isAlive));
		found.addAll(world.getEntitiesByClass(TrailerEntity.class, reach, Entity::isAlive));
		Entity nearest = found.stream().filter(candidate -> candidate instanceof Tunable tunable && Tuning.fits(tunable.tuningSpec()))
				.min(Comparator.comparingDouble(candidate -> candidate.squaredDistanceTo(pos.toCenterPos()))).orElse(null);
		if (!(nearest instanceof Tunable car)) {
			player.sendMessage(Text.translatable(found.isEmpty() ? "golfgti.msg.customs_no_car" : "golfgti.msg.customs_golf_only"), true);
			return ActionResult.CONSUME;
		}
		String refusal = car.refusal(player);
		if (refusal != null) {
			player.sendMessage(Text.translatable(refusal), true);
		} else if (player instanceof ServerPlayerEntity server) {
			world.playSound(null, pos, GolfGti.CUSTOMS_OPEN, SoundCategory.BLOCKS, 0.9f, 1.0f);
			ServerPlayNetworking.send(server, new OpenCustomsPayload(nearest.getId()));
		}
		return ActionResult.CONSUME;
	}

	/** Why the workshop will not take this car from this customer, as a message key; null if it will. Asked again for every order. */
	public static String refusal(GolfEntity car, PlayerEntity player) {
		if (!car.canAccess(player)) {
			return "golfgti.msg.is_locked";
		}
		if (car.isBroken(GolfEntity.P_FIRE) || car.isOverturned()) {
			// A wreck is welcome, but not one that is still burning or lying on its roof
			return "golfgti.msg.customs_wreck";
		}
		if (Math.abs(car.getSpeed()) > 0.5f) {
			return "golfgti.msg.customs_moving";
		}
		return null;
	}
}
