package dev.golfgti.item;

import dev.golfgti.village.Play;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/** A collar, offered: used on a villager it asks whether it will wear it, and on one wearing it takes it off again. */
public class CollarItem extends Item {
	public CollarItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (user instanceof ServerPlayerEntity player && hand == Hand.MAIN_HAND) {
			if (entity instanceof VillagerEntity villager) {
				Play.collarOn(player, villager);
			} else {
				player.sendMessage(Text.translatable("message.golfgti.play_collar_villager"), true);
			}
		}
		return ActionResult.success(user.getWorld().isClient);
	}
}
