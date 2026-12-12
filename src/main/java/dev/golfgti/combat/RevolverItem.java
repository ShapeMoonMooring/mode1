package dev.golfgti.combat;

import java.util.List;

import dev.golfgti.GolfGti;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * The revolver: see {@link Revolver} for how it is worked. It is held, aimed and fired as the {@link ShotgunItem}
 * is, and its bullet is followed and wounds as a shotgun's slug does; but every pull of the trigger is a shot while
 * there are rounds under the hammer, and the load key first shakes the empties out and then feeds rounds in.
 */
public class RevolverItem extends ShotgunItem {
	private static final String CYLINDER = "GunCylinder";

	public RevolverItem() {
		super(new Item.Settings().maxDamage(900));
	}

	public static Revolver.State cylinder(ItemStack stack) {
		NbtComponent held = stack.get(DataComponentTypes.CUSTOM_DATA);
		return held == null || !held.contains(CYLINDER) ? Revolver.State.EMPTY : new Revolver.State(held.copyNbt().getString(CYLINDER));
	}

	private static void store(ItemStack stack, NbtCompound data, Revolver.State state) {
		data.putString(CYLINDER, state.cylinder());
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
	}

	@Override
	protected void pull(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		if (since(data, FIRED, now) < Revolver.PULL_TICKS || since(data, LOAD, now) < 4) {
			return;
		}
		Revolver.State state = cylinder(stack);
		if (state.pull() == Revolver.Pull.FIRE) {
			data.putLong(FIRED, now);
			store(stack, data, state.fired());
			fire(world, player, Shotgun.Shell.MAGNUM, GolfGti.REVOLVER_FIRE, 0.85);
			stack.damage(1, player, EquipmentSlot.MAINHAND);
		} else {
			store(stack, data, state.clicked());
			Vec3d at = player.getEyePos();
			world.playSound(null, at.x, at.y, at.z, GolfGti.SHOTGUN_DRY, SoundCategory.PLAYERS, 0.6f, 1.25f);
		}
	}

	/** The empties out first, all at once; then one round at a time, from the other hand first and then from what is carried. */
	@Override
	protected void feed(ServerWorld world, ServerPlayerEntity player, ItemStack stack) {
		NbtCompound data = data(stack);
		long now = world.getTime();
		Revolver.State state = cylinder(stack);
		if (since(data, LOAD, now) < Revolver.LOAD_TICKS || since(data, FIRED, now) < Revolver.PULL_TICKS) {
			return;
		}
		if (state.empties() > 0) {
			player.stopUsingItem();
			data.putLong(LOAD, now);
			store(stack, data, state.emptied());
			world.playSound(null, player.getX(), player.getY(), player.getZ(), GolfGti.SHELL_DROP, SoundCategory.PLAYERS, 0.6f, 1.3f + world.random.nextFloat() * 0.2f);
			return;
		}
		if (state.full()) {
			return;
		}
		ItemStack from = carried(player, held -> held.isOf(GolfGti.REVOLVER_ROUND));
		if (from.isEmpty() && !player.getAbilities().creativeMode) {
			return;
		}
		if (!player.getAbilities().creativeMode) {
			from.decrement(1);
		}
		player.stopUsingItem();
		data.putLong(LOAD, now);
		store(stack, data, state.loaded());
		world.playSound(null, player.getX(), player.getEyeY() - 0.3, player.getZ(), GolfGti.SHOTGUN_LOAD, SoundCategory.PLAYERS, 0.7f, 1.3f + world.random.nextFloat() * 0.1f);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		Revolver.State state = cylinder(stack);
		tooltip.add(Text.translatable("item.golfgti.revolver.tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.revolver.cylinder", state.rounds(), Revolver.CHAMBERS, state.empties()).formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.revolver.tooltip.1").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.revolver.tooltip.2").formatted(Formatting.DARK_GRAY));
	}
}
