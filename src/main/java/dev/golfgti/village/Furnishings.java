package dev.golfgti.village;

import com.mojang.serialization.MapCodec;
import dev.golfgti.GolfGti;
import dev.golfgti.block.VillageDecorBlock;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock.Settings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Dismounting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class Furnishings {
	public static final IntProperty LEVEL = IntProperty.of("level", 0, 3);
	public static final Block CURTAIN = Registry.register(Registries.BLOCK, GolfGti.id("curtain"), new Curtain(Settings.create()
			.strength(0.4f).sounds(BlockSoundGroup.WOOL).nonOpaque().noCollision()));
	public static final Block DIMMER_LAMP = Registry.register(Registries.BLOCK, GolfGti.id("dimmer_lamp"), new DimmerLamp(Settings.create()
			.strength(0.5f).sounds(BlockSoundGroup.LANTERN).nonOpaque().luminance(state -> state.get(LEVEL) * 5)));
	public static final Block CITY_CHAIR = Registry.register(Registries.BLOCK, GolfGti.id("city_chair"), new Chair(Settings.create()
			.strength(1.5f).sounds(BlockSoundGroup.WOOD).nonOpaque()));

	public static void init() {
		Registry.register(Registries.ITEM, GolfGti.id("city_chair"), new BlockItem(CITY_CHAIR, new Item.Settings()));
		Registry.register(Registries.ITEM, GolfGti.id("dimmer_lamp"), new BlockItem(DIMMER_LAMP, new Item.Settings()));
		Registry.register(Registries.ITEM, GolfGti.id("curtain"), new BlockItem(CURTAIN, new Item.Settings()));
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main")))
				.register(entries -> {
					entries.add(CURTAIN);
					entries.add(DIMMER_LAMP);
					entries.add(CITY_CHAIR);
				});
	}

	private static final class Curtain extends VillageDecorBlock {
		private static final MapCodec<Curtain> CODEC = createCodec(Curtain::new);
		private static final VoxelShape OPEN_NS = VoxelShapes.union(
				createCuboidShape(0, 0, 7, 3, 16, 9), createCuboidShape(13, 0, 7, 16, 16, 9));
		private static final VoxelShape OPEN_EW = VoxelShapes.union(
				createCuboidShape(7, 0, 0, 9, 16, 3), createCuboidShape(7, 0, 13, 9, 16, 16));

		Curtain(Settings settings) {
			super(settings, false, new double[][] {{0, 0, 7, 16, 16, 9}});
			setDefaultState(getDefaultState().with(Properties.OPEN, false));
		}

		@Override
		protected MapCodec<Curtain> getCodec() {
			return CODEC;
		}

		@Override
		protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
			super.appendProperties(builder);
			builder.add(Properties.OPEN);
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			if (!state.get(Properties.OPEN)) return super.getOutlineShape(state, world, pos, context);
			return state.get(FACING).getAxis() == Direction.Axis.Z ? OPEN_NS : OPEN_EW;
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
			if (!world.isClient) {
				world.setBlockState(pos, state.cycle(Properties.OPEN), NOTIFY_ALL);
				world.playSound(null, pos, SoundEvents.BLOCK_WOOL_STEP, SoundCategory.BLOCKS, 1f,
						state.get(Properties.OPEN) ? 0.8f : 1.2f);
			}
			return ActionResult.success(world.isClient);
		}
	}

	private static final class DimmerLamp extends Block {
		private static final MapCodec<DimmerLamp> CODEC = createCodec(DimmerLamp::new);
		private static final VoxelShape SHAPE = VoxelShapes.union(createCuboidShape(4, 0, 4, 12, 2, 12),
				createCuboidShape(7, 2, 7, 9, 8, 9), createCuboidShape(2, 8, 2, 14, 16, 14));

		DimmerLamp(Settings settings) {
			super(settings);
			setDefaultState(getDefaultState().with(LEVEL, 3));
		}

		@Override
		protected MapCodec<DimmerLamp> getCodec() {
			return CODEC;
		}

		@Override
		protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
			builder.add(LEVEL);
		}

		@Override
		protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
			return SHAPE;
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
			if (!world.isClient) {
				BlockState next = state.cycle(LEVEL);
				world.setBlockState(pos, next, NOTIFY_ALL);
				world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.45f,
						0.65f + next.get(LEVEL) * 0.15f);
			}
			return ActionResult.success(world.isClient);
		}
	}

	private static final class Chair extends VillageDecorBlock {
		private static final MapCodec<Chair> CODEC = createCodec(Chair::new);

		Chair(Settings settings) {
			super(settings, false, new double[][] {
					{1, 5, 1, 15, 8, 15}, {1, 8, 13, 15, 16, 15},
					{1, 0, 1, 3, 5, 3}, {13, 0, 1, 15, 5, 3},
					{1, 0, 13, 3, 5, 15}, {13, 0, 13, 15, 5, 15}
			});
		}

		@Override
		protected MapCodec<Chair> getCodec() {
			return CODEC;
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
			if (player.hasVehicle() || !world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()) {
				return ActionResult.FAIL;
			}
			if (!world.isClient) {
				if (!world.getEntitiesByClass(Seat.class, new Box(pos), Seat::hasPassengers).isEmpty()) {
					return ActionResult.FAIL;
				}
				Direction facing = state.get(FACING);
				Seat seat = new Seat(world, pos, facing);
				if (!world.spawnEntity(seat)) return ActionResult.FAIL;
				player.setYaw(facing.asRotation());
				player.setPitch(0);
				if (!player.startRiding(seat, true)) {
					seat.discard();
					return ActionResult.FAIL;
				}
			}
			return ActionResult.success(world.isClient);
		}
	}

	// A vanilla marker on the client; the server owns it only for the duration of the ride.
	private static final class Seat extends ArmorStandEntity {
		private final Direction facing;

		Seat(World world, BlockPos pos, Direction facing) {
			super(world, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5);
			this.facing = facing;
			NbtCompound data = new NbtCompound();
			data.putBoolean("Marker", true);
			readCustomDataFromNbt(data);
			setInvisible(true);
			setNoGravity(true);
			setInvulnerable(true);
			setSilent(true);
		}

		@Override
		public boolean saveSelfNbt(NbtCompound nbt) {
			return false;
		}

		@Override
		public void tick() {
			super.tick();
			if (!hasPassengers() || !getWorld().getBlockState(getBlockPos()).isOf(CITY_CHAIR)) discard();
		}

		@Override
		public Vec3d updatePassengerForDismount(LivingEntity passenger) {
			for (Direction dir : new Direction[] {facing, facing.rotateYClockwise(), facing.rotateYCounterclockwise(), facing.getOpposite()}) {
				Vec3d exit = Dismounting.findRespawnPos(passenger.getType(), getWorld(), getBlockPos().offset(dir), true);
				if (exit != null) return exit;
			}
			return super.updatePassengerForDismount(passenger);
		}
	}
}
