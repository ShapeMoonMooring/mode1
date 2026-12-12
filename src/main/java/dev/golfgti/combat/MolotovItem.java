package dev.golfgti.combat;

import java.util.List;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.MolotovEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.CampfireBlock;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A Molotov cocktail: a bottle of fuel with a rag in its neck. Hold use to draw back, let go to throw. The rag is lit
 * if there is a lighter anywhere in the thrower's inventory, or, as the hand is drawn back, flint and steel (or a fire
 * charge) in the other hand, a fire, lava or lit campfire within two blocks, or the thrower is alight; otherwise the
 * bottle goes unlit and only spills.
 */
public class MolotovItem extends Item {
	public MolotovItem() {
		super(new Item.Settings().maxCount(8));
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		user.setCurrentHand(hand);
		return TypedActionResult.consume(user.getStackInHand(hand));
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.SPEAR;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	/** Whether the bottle in this one's drawn hand has a lit rag; the same on both sides, so that it can be drawn. */
	public static boolean lit(LivingEntity holder) {
		return holder != null && holder.isUsingItem() && holder.getActiveItem().getItem() instanceof MolotovItem && Molotov.lights(carriesLighter(holder), near(holder), tool(holder) != null);
	}

	/** A lighter anywhere on the holder: the main inventory, the hotbar or the off hand. */
	public static boolean carriesLighter(LivingEntity holder) {
		if (holder instanceof PlayerEntity player) {
			return player.getInventory().contains(stack -> stack.isOf(GolfGti.LIGHTER));
		}
		return holder.getMainHandStack().isOf(GolfGti.LIGHTER) || holder.getOffHandStack().isOf(GolfGti.LIGHTER);
	}

	private static boolean near(LivingEntity holder) {
		if (holder.isOnFire()) {
			return true;
		}
		BlockPos at = holder.getBlockPos();
		for (BlockPos pos : BlockPos.iterate(at.add(-2, -1, -2), at.add(2, 2, 2))) {
			BlockState state = holder.getWorld().getBlockState(pos);
			if (state.isIn(BlockTags.FIRE) || state.getFluidState().isIn(FluidTags.LAVA) || CampfireBlock.isLitCampfire(state)) {
				return true;
			}
		}
		return false;
	}

	/** The lighter in the hand that does not hold the bottle, if there is one. */
	private static ItemStack tool(LivingEntity holder) {
		ItemStack other = holder.getStackInHand(holder.getActiveHand() == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
		return other.isOf(Items.FLINT_AND_STEEL) || other.isOf(Items.FIRE_CHARGE) ? other : null;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (!world.isClient && getMaxUseTime(stack, user) - remainingUseTicks == 2 && lit(user)) {
			world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.MOLOTOV_IGNITE, SoundCategory.PLAYERS, 0.5f, 1.2f);
		}
	}

	@Override
	public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (!(world instanceof ServerWorld server)) {
			return;
		}
		int held = getMaxUseTime(stack, user) - remainingUseTicks;
		if (held < 3) {
			return;
		}
		boolean lit = lit(user);
		if (lit && Molotov.spendsTool(carriesLighter(user), near(user), tool(user) != null)) {
			ItemStack lighter = tool(user);
			EquipmentSlot slot = user.getActiveHand() == Hand.MAIN_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
			if (lighter.isOf(Items.FIRE_CHARGE)) {
				if (!(user instanceof PlayerEntity p && p.getAbilities().creativeMode)) {
					lighter.decrement(1);
				}
			} else {
				lighter.damage(1, user, slot);
			}
		}
		Vec3d thrown = user.getRotationVec(1f).add(0, 0.15, 0).normalize().multiply(Molotov.throwSpeed(held)).add(user.getVelocity().multiply(1, 0, 1));
		MolotovEntity bottle = new MolotovEntity(server, user, lit);
		Vec3d from = DynamiteItem.fuseEnd(user).add(0, -0.25, 0);
		bottle.refreshPositionAndAngles(from.x, from.y, from.z, user.getYaw(), 0f);
		bottle.setVelocity(thrown);
		server.spawnEntity(bottle);
		world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.MOLOTOV_THROW, SoundCategory.PLAYERS, 0.8f, 1f);
		if (user instanceof PlayerEntity player) {
			if (!player.getAbilities().creativeMode) {
				stack.decrement(1);
			}
			player.getItemCooldownManager().set(this, 10);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.golfgti.molotov.tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.molotov.tooltip.1").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.molotov.tooltip.2").formatted(Formatting.DARK_GRAY));
	}
}
