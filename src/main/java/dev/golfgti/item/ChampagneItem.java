package dev.golfgti.item;

import dev.golfgti.GolfGti;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** A bottle of champagne from the VIP room: luck for a while and a little health, and the head swims. */
public class ChampagneItem extends Item {
	public ChampagneItem(Settings settings) {
		super(settings);
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		if (user instanceof ServerPlayerEntity player) {
			Criteria.CONSUME_ITEM.trigger(player, stack);
			player.incrementStat(Stats.USED.getOrCreateStat(this));
		}
		if (!world.isClient) {
			user.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 3600, 0));
			user.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 1200, 1));
			user.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 160, 0));
		}
		if (user instanceof PlayerEntity player && player.isInCreativeMode()) {
			return stack;
		}
		stack.decrement(1);
		ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
		if (stack.isEmpty()) {
			return bottle;
		}
		if (user instanceof PlayerEntity player) {
			player.getInventory().offerOrDrop(bottle);
		}
		return stack;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (!world.isClient) {
			return;
		}
		int used = getMaxUseTime(stack, user) - remainingUseTicks;
		Vec3d look = user.getRotationVec(1f);
		if (used == 3) {
			// The cork goes and the bottle foams over: a spray out of the neck
			Vec3d neck = user.getEyePos().add(look.multiply(0.5)).add(0, -0.3, 0);
			for (int i = 0; i < 14; i++) {
				world.addParticle(GolfGti.FIZZ, neck.x, neck.y, neck.z, look.x * 0.12 + user.getRandom().nextGaussian() * 0.04,
						look.y * 0.12 + 0.03 + user.getRandom().nextGaussian() * 0.04, look.z * 0.12 + user.getRandom().nextGaussian() * 0.04);
			}
		} else if (used > 8 && used % 2 == 0) {
			// Bubbles rising off the wine as it is tipped
			Vec3d lips = user.getEyePos().add(look.multiply(0.35)).add(0, -0.25, 0);
			world.addParticle(GolfGti.FIZZ, lips.x + user.getRandom().nextGaussian() * 0.04, lips.y, lips.z + user.getRandom().nextGaussian() * 0.04, 0, 0.02, 0);
		}
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 32;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.DRINK;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (!world.isClient) {
			world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.CHAMPAGNE_POP, SoundCategory.PLAYERS, 0.7f, 0.97f + world.random.nextFloat() * 0.06f);
		}
		return ItemUsage.consumeHeldItem(world, user, hand);
	}
}
