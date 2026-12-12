package dev.golfgti.village;

import java.util.UUID;

import dev.golfgti.GolfGti;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockSetType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.Items;
import net.minecraft.item.TallBlockItem;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class Residences {
	public static final DoorBlock APARTMENT_DOOR = Registry.register(Registries.BLOCK, GolfGti.id("apartment_door"), new Entrance(48));
	public static final DoorBlock HOTEL_DOOR = Registry.register(Registries.BLOCK, GolfGti.id("hotel_door"), new Entrance(6));
	private static final BlockEntityType<Room> ROOM = Registry.register(Registries.BLOCK_ENTITY_TYPE,
			GolfGti.id("room"), BlockEntityType.Builder.create(Room::new, APARTMENT_DOOR, HOTEL_DOOR).build(null));

	public static void init() {
		Registry.register(Registries.ITEM, GolfGti.id("apartment_door"), new TallBlockItem(APARTMENT_DOOR, new Item.Settings()));
		Registry.register(Registries.ITEM, GolfGti.id("hotel_door"), new TallBlockItem(HOTEL_DOOR, new Item.Settings()));
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main"))).register(entries -> {
			entries.add(APARTMENT_DOOR);
			entries.add(HOTEL_DOOR);
		});
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) -> {
			if (!(state.getBlock() instanceof Entrance)) return true;
			Room room = room(world, pos, state);
			if (room == null || room.owner == null || room.managedBy(player)) return true;
			message(player, "denied");
			return false;
		});
	}

	private static Room room(World world, BlockPos pos, BlockState state) {
		BlockPos base = state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos;
		if (!(world.getBlockEntity(base) instanceof Room room)) return null;
		room.expire(world.getTime());
		return room;
	}

	private static void message(PlayerEntity player, String key, Object... args) {
		player.sendMessage(Text.translatable("golfgti.residence." + key, args), true);
	}

	/** Only the lower half holds the lease, so replacing the door also removes the lease. */
	private static final class Room extends BlockEntity {
		private UUID owner;
		private boolean locked;
		private long expires;
		private long closeAt;

		Room(BlockPos pos, BlockState state) {
			super(ROOM, pos, state);
		}

		boolean managedBy(PlayerEntity player) {
			return player.isCreative() || player.getUuid().equals(owner);
		}

		void assign(UUID owner, long expires) {
			this.owner = owner;
			this.expires = expires;
			locked = owner != null;
			closeAt = 0;
			markDirty();
		}

		void expire(long now) {
			if (expires != 0 && now >= expires) assign(null, 0);
		}

		@Override
		protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
			super.writeNbt(nbt, registries);
			if (owner != null) {
				nbt.putUuid("Owner", owner);
				nbt.putBoolean("Locked", locked);
				nbt.putLong("Expires", expires);
			}
		}

		@Override
		protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
			super.readNbt(nbt, registries);
			owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
			locked = owner != null && nbt.getBoolean("Locked");
			expires = nbt.getLong("Expires");
		}
	}

	private static final class Entrance extends DoorBlock implements BlockEntityProvider {
		private final int price;

		Entrance(int price) {
			super(BlockSetType.DARK_OAK, AbstractBlock.Settings.copy(Blocks.DARK_OAK_DOOR));
			this.price = price;
		}

		@Override
		public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
			return state.get(HALF) == DoubleBlockHalf.LOWER ? new Room(pos, state) : null;
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
			if (world.isClient || type != ROOM) return null;
			return (level, pos, door, entity) -> {
				Room room = (Room) entity;
				room.expire(level.getTime());
				if (room.locked && door.get(OPEN) && level.getTime() >= room.closeAt) {
					super.setOpen(null, level, door, pos, false);
				}
			};
		}

		@Override
		public BlockState getPlacementState(ItemPlacementContext context) {
			BlockState state = super.getPlacementState(context);
			return state == null ? null : state.with(POWERED, false).with(OPEN, false);
		}

		@Override
		protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block block, BlockPos from, boolean notify) {
			// Mechanical locks ignore redstone. DoorBlock still synchronizes halves via shape updates.
		}

		@Override
		public void setOpen(Entity entity, World world, BlockState state, BlockPos pos, boolean open) {
			// Mob AI and wind charges must not operate a locked door.
			Room room = room(world, pos, state);
			if (room != null && !room.locked) super.setOpen(entity, world, state, pos, open);
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
			if (world.isClient) return ActionResult.SUCCESS;
			Room room = room(world, pos, state);
			if (room == null) return ActionResult.FAIL;
			boolean hotel = this == HOTEL_DOOR;
			boolean manage = room.managedBy(player);
			if (room.owner == null && player.getMainHandStack().isOf(Items.EMERALD)) {
				if (!player.isCreative()) {
					if (player.getInventory().count(Items.EMERALD) < price) {
						message(player, "funds", price);
						return ActionResult.CONSUME;
					}
					player.getInventory().remove(stack -> stack.isOf(Items.EMERALD), price, player.playerScreenHandler.getCraftingInput());
				}
				room.assign(player.getUuid(), hotel ? world.getTime() + 24000 : 0);
				super.setOpen(player, world, state, pos, false);
				message(player, hotel ? "checked_in" : "bought");
			} else if (room.owner != null && manage && player.getMainHandStack().isOf(Items.PAPER)) {
				room.assign(null, 0);
				super.setOpen(player, world, state, pos, false);
				message(player, hotel ? "checked_out" : "released");
			} else if (room.owner != null && manage && player.isSneaking()) {
				room.locked = !room.locked;
				room.markDirty();
				if (room.locked) super.setOpen(player, world, state, pos, false);
				message(player, room.locked ? "locked" : "unlocked");
			} else if (room.locked && !manage) {
				message(player, "denied");
			} else {
				super.setOpen(player, world, state, pos, !state.get(OPEN));
				if (room.locked) room.closeAt = world.getTime() + 50;
				if (room.owner == null) message(player, hotel ? "rent" : "sale", price);
				else if (manage && hotel) message(player, "stay", (room.expires - world.getTime() + 1199) / 1200);
				else if (manage) message(player, "home");
			}
			return ActionResult.CONSUME;
		}
	}
}
