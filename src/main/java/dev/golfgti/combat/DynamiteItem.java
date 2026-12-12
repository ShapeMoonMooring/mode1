package dev.golfgti.combat;

import java.util.List;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.DynamiteEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A stick of dynamite: see {@link Dynamite}. Pressing use lights the fuse and draws the arm back; letting go throws
 * it, with as much of the fuse as is left. Held until the fuse is gone, it goes off in the hand.
 */
public class DynamiteItem extends Item {
	public DynamiteItem() {
		super(new Item.Settings().maxCount(16));
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		user.setCurrentHand(hand);
		world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.MATCH_STRIKE, SoundCategory.PLAYERS, 0.8f, 0.95f + world.random.nextFloat() * 0.1f);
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

	/** Ticks since the fuse of the stick in this one's hand was lit; -1 if it is not. */
	public static int lit(LivingEntity holder) {
		return holder != null && holder.isUsingItem() && holder.getActiveItem().getItem() instanceof DynamiteItem ? holder.getItemUseTime() : -1;
	}

	/** Where the end of the fuse is, near enough, on one who holds the stick drawn back. */
	public static Vec3d fuseEnd(LivingEntity holder) {
		Vec3d look = holder.getRotationVec(1f);
		Vec3d right = new Vec3d(-look.z, 0, look.x);
		right = right.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : right.normalize();
		double side = (holder.getActiveHand() == Hand.MAIN_HAND) == (holder.getMainArm() == net.minecraft.util.Arm.RIGHT) ? 1 : -1;
		return holder.getEyePos().add(look.multiply(0.3)).add(right.multiply(0.42 * side)).add(0, 0.22, 0);
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		int burning = getMaxUseTime(stack, user) - remainingUseTicks;
		if (!(world instanceof ServerWorld server)) {
			return;
		}
		if (burning % 9 == 1) {
			world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.DYNAMITE_FUSE, SoundCategory.PLAYERS, 0.7f, 0.95f + world.random.nextFloat() * 0.1f);
		}
		if (burning >= Dynamite.FUSE_TICKS) {
			// Held too long: it goes off where it is
			user.clearActiveItem();
			release(server, user, stack, Vec3d.ZERO, 1);
		}
	}

	@Override
	public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (!(world instanceof ServerWorld server)) {
			return;
		}
		int burning = getMaxUseTime(stack, user) - remainingUseTicks;
		Vec3d look = user.getRotationVec(1f);
		// Thrown a little above where the eye looks, as anything thrown is
		Vec3d thrown = look.add(0, 0.12, 0).normalize().multiply(Dynamite.throwSpeed(burning)).add(user.getVelocity().multiply(1, 0, 1));
		release(server, user, stack, thrown, Math.max(1, Dynamite.FUSE_TICKS - burning));
		world.playSound(null, user.getX(), user.getEyeY(), user.getZ(), GolfGti.DYNAMITE_THROW, SoundCategory.PLAYERS, 0.8f, 0.95f + world.random.nextFloat() * 0.1f);
		if (user instanceof PlayerEntity player) {
			player.getItemCooldownManager().set(this, 8);
		}
	}

	private static void release(ServerWorld world, LivingEntity user, ItemStack stack, Vec3d velocity, int fuse) {
		DynamiteEntity stick = new DynamiteEntity(world, user, fuse);
		Vec3d from = velocity.lengthSquared() < 1e-6 ? user.getEyePos().add(0, -0.3, 0) : fuseEnd(user).add(0, -0.25, 0);
		stick.refreshPositionAndAngles(from.x, from.y, from.z, user.getYaw(), 0f);
		stick.setVelocity(velocity);
		world.spawnEntity(stick);
		if (!(user instanceof PlayerEntity player && player.getAbilities().creativeMode)) {
			stack.decrement(1);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.golfgti.dynamite.tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.dynamite.tooltip.1").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.dynamite.tooltip.2").formatted(Formatting.DARK_GRAY));
	}
}
