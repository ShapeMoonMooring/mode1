package dev.golfgti.combat;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.Wounds;
import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import dev.golfgti.GolfGti;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * What stops bleeding. A bandage takes a moment to put on, closes a shallow wound and makes a deep one shallow. A
 * tourniquet is on at once and stops anything, the stump of a limb included, but the limb under it is numb for a
 * while. Either is put on oneself with the use button, or on someone else by using it on them.
 */
public class DressingItem extends Item {
	/** How long a bandage takes to put on oneself, and how long a tourniquet numbs. */
	static final int WRAP_TICKS = 32;
	static final int NUMB_TICKS = 900;

	public final boolean tourniquet;

	public DressingItem(boolean tourniquet, Item.Settings settings) {
		super(settings);
		this.tourniquet = tourniquet;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if ((Trauma.state(user) & Trauma.BLEEDING) == 0) {
			if (!world.isClient) {
				user.sendMessage(Text.translatable("golfgti.msg.no_wound"), true);
			}
			return TypedActionResult.fail(stack);
		}
		if (this.tourniquet) {
			apply(stack, user, user);
			return TypedActionResult.consume(stack);
		}
		user.setCurrentHand(hand);
		return TypedActionResult.consume(stack);
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world.isClient && !this.tourniquet && remainingUseTicks % 3 == 0) {
			// Loose threads of the cloth as it is wound
			Vec3d at = user.getEyePos().add(user.getRotationVec(1f).multiply(0.45)).add(0, -0.55, 0);
			world.addParticle(GolfGti.FIBRE, at.x + user.getRandom().nextGaussian() * 0.12, at.y, at.z + user.getRandom().nextGaussian() * 0.12, 0, 0.01, 0);
		}
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		if (!world.isClient && user instanceof PlayerEntity player) {
			apply(stack, player, user);
		}
		return stack;
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (user.getWorld().isClient) {
			return ActionResult.PASS;
		}
		if (Wounds.bleeding(entity) == 0) {
			return ActionResult.PASS;
		}
		// The stack handed in is a copy in creative mode: take it from the hand
		apply(user.getStackInHand(hand), user, entity);
		return ActionResult.SUCCESS;
	}

	private void apply(ItemStack stack, PlayerEntity by, LivingEntity on) {
		World world = on.getWorld();
		if (world.isClient || !Wounds.dress(on, this.tourniquet)) {
			return;
		}
		if (this.tourniquet) {
			on.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, NUMB_TICKS, 0, false, false));
			on.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, NUMB_TICKS, 0, false, false));
		}
		world.playSound(null, on.getX(), on.getY() + on.getHeight() * 0.5, on.getZ(), this.tourniquet ? GolfGti.TOURNIQUET_TIGHTEN : GolfGti.BANDAGE_WRAP,
				SoundCategory.PLAYERS, 0.9f, 0.95f + world.random.nextFloat() * 0.1f);
		int left = Wounds.bleeding(on);
		by.sendMessage(Text.translatable(left == 0 ? "golfgti.msg.wound_closed" : "golfgti.msg.wound_eased"), true);
		if (!by.getAbilities().creativeMode) {
			stack.decrement(1);
		}
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return this.tourniquet ? 0 : WRAP_TICKS;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.dressing.tooltip").formatted(Formatting.DARK_GRAY));
	}
}
