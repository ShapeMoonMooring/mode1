package dev.golfgti.item;

import dev.golfgti.village.Play;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/** A leash: held, it leads a collared villager that agreed to it, close behind. */
public class LeashItem extends Item {
	public LeashItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (user instanceof ServerPlayerEntity player && hand == Hand.MAIN_HAND) {
			Play.leashed(player, entity);
		}
		return ActionResult.success(user.getWorld().isClient);
	}
}
