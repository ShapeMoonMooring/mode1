package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import static dev.golfgti.entity.GolfEntity.*;

/** Ownership, keys and the lock. */
final class CarOwnership {
	private final GolfEntity car;

	CarOwnership(GolfEntity car) {
		this.car = car;
	}

	/** Server: makes this player the owner. Keys already cut for the vehicle go on working. */
	public void setOwner(ServerPlayerEntity player) {
		car.owner = player.getUuid();
		car.ownerName = player.getGameProfile().getName();
	}

	/** Server: hands the vehicle to nobody; it can be claimed again with a blank key. */
	public void clearOwner() {
		car.owner = null;
		car.ownerName = null;
	}

	public boolean isOwner(PlayerEntity player) {
		return car.owner != null && car.owner.equals(player.getUuid());
	}

	public boolean hasKey(PlayerEntity player) {
		return VehicleKeys.holds(player, car.getKeyId());
	}

	/** Operators may open, drive and break any vehicle. */
	static boolean isOperator(PlayerEntity player) {
		return player.hasPermissionLevel(2);
	}

	/**
	 * Whether this player may get in, open it, fuel it, work on it and break it: always while it is unlocked,
	 * and while locked only with its key about them, or as an operator.
	 */
	public boolean canAccess(PlayerEntity player) {
		return !car.isLocked() || hasKey(player) || isOperator(player);
	}

	/** A key cut for this vehicle, ready to hand to a player. A vehicle never has more than one lock. */
	public static ItemStack createKey(GolfEntity car) {
		ItemStack key = new ItemStack(GolfGti.CAR_KEY);
		VehicleKeys.bind(key, car.getKeyId());
		return key;
	}

	/** Locks or unlocks, with the lamps flashing and the lock clunking for everyone nearby. */
	public void setLocked(boolean locked) {
		if (car.isLocked() == locked) {
			return;
		}
		car.setSwitch(F_LOCKED, locked);
		car.playSound(GolfGti.DOOR, 0.6f, locked ? 1.4f : 1.2f);
		car.playSound(locked ? GolfGti.BLINKER_ON : GolfGti.BLINKER_OFF, 1.0f, 1.0f);
	}

	/** Server: the lock button inside, for whoever drives. */
	void toggleLockFromInside(ServerPlayerEntity player) {
		setLocked(!car.isLocked());
		player.sendMessage(Text.translatable(car.isLocked() ? "golfgti.msg.locked" : "golfgti.msg.unlocked"), true);
	}

	/** Tells a player the vehicle is locked against them. */
	void refuse(PlayerEntity player) {
		if (!car.getWorld().isClient) {
			car.playSound(GolfGti.SWITCH, 0.8f, 0.6f);
			player.sendMessage(Text.translatable("golfgti.msg.is_locked"), true);
		}
	}

	/**
	 * A blank key is cut for the vehicle by whoever owns it, by an operator, or by the first player to lay claim to
	 * an unowned one: that makes the owner. A cut key turns the lock, whoever holds it.
	 */
	void useKey(PlayerEntity player, ItemStack key) {
		UUID cut = VehicleKeys.keyId(key);
		if (cut == null) {
			boolean mine = car.owner == null || isOwner(player) || isOperator(player);
			if (!mine) {
				player.sendMessage(Text.translatable("golfgti.msg.key_not_yours"), true);
				return;
			}
			boolean claimed = car.owner == null;
			if (claimed && player instanceof ServerPlayerEntity claimant) {
				setOwner(claimant);
			}
			VehicleKeys.bind(key, car.getKeyId());
			car.playSound(SoundEvents.BLOCK_ANVIL_USE, 0.4f, 1.8f);
			player.sendMessage(Text.translatable(claimed ? "golfgti.msg.key_cut" : "golfgti.msg.key_duplicate"), true);
		} else if (!cut.equals(car.getKeyId())) {
			player.sendMessage(Text.translatable("golfgti.msg.key_wrong"), true);
		} else {
			setLocked(!car.isLocked());
			player.sendMessage(Text.translatable(car.isLocked() ? "golfgti.msg.locked" : "golfgti.msg.unlocked"), true);
		}
	}
}
