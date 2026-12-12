package dev.golfgti.crime;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** The protection ledger: used on a shopkeeper it offers protection or collects; in the air it lists who pays what, and when. */
public class LedgerItem extends Item {
	public LedgerItem(Settings settings) {
		super(settings);
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (user instanceof ServerPlayerEntity player) {
			Protection.list(player);
		}
		return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
	}
}
