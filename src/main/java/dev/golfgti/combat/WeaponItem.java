package dev.golfgti.combat;

import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A weapon that is swung with the view, not clicked: see {@link Melee}. Held up with the use button it guards
 * against what comes from in front, and a machete is then driven in point first, short and hard.
 */
public class WeaponItem extends Item {
	public enum Kind {
		/** Cuts and stabs; driven in from the guard, its point finds the gaps in armour. */
		MACHETE(3.3, 7f, 6f, false, 2, -2.6f, 420),
		/** The heaviest cut, and the one that takes limbs off most readily; no point to speak of. */
		FIRE_AXE(3.0, 10f, 2.5f, false, 4, -3.0f, 380),
		/** Blunt: it draws little blood and severs nothing, but armour is no help against it and a blow to the head stuns. */
		SLEDGEHAMMER(2.8, 8f, 3f, true, 3, -3.0f, 520),
		/** Blunt and no longer than the arm: a quick straight punch, or a hook with the turn of the body behind it. Armour takes it as it takes any blow. */
		BRASS_KNUCKLES(1.9, 6f, 5f, true, 2, -1.6f, 640),
			/** The bare hand, with no item: the same strikes as the knuckles, at three fifths of their harm and less of their push, nothing of metal in it, and no guard. */
			FISTS(1.7, 3.6f, 3.0f, true, 1, -1.4f, 1);

		/** How far from the eye the weapon reaches, in blocks. */
		public final double reach;
		/** The harm of a full swing and of a thrust, before where it lands and what it meets are reckoned. */
		public final float cut;
		public final float thrust;
		public final boolean blunt;
		final int vanillaDamage;
		public final float attackSpeed;
		final int durability;

		Kind(double reach, float cut, float thrust, boolean blunt, int vanillaDamage, float attackSpeed, int durability) {
			this.reach = reach;
			this.cut = cut;
			this.thrust = thrust;
			this.blunt = blunt;
			this.vanillaDamage = vanillaDamage;
			this.attackSpeed = attackSpeed;
			this.durability = durability;
		}
	}

	public final Kind kind;

	public WeaponItem(Kind kind) {
		super(new Item.Settings().maxDamage(kind.durability)
				.attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON, kind.vanillaDamage, kind.attackSpeed)));
		this.kind = kind;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return TypedActionResult.pass(user.getStackInHand(hand));
		}
		user.setCurrentHand(hand);
		return TypedActionResult.consume(user.getStackInHand(hand));
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.BLOCK;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	private static final String BLOOD = "Blood";
	/** Blood on a weapon dries and flakes off in five minutes, if it is not washed off sooner. */
	static final int BLOOD_TICKS = 6000;

	/** Marks the weapon with the blood of a blow struck at this time of the world. */
	public static void stain(ItemStack stack, long time) {
		NbtCompound data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
		data.putLong(BLOOD, time);
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
	}

	public static boolean bloody(ItemStack stack) {
		NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
		return data != null && data.contains(BLOOD);
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (world.isClient || (world.getTime() + slot) % 20 != 0 || !bloody(stack)) {
			return;
		}
		NbtCompound data = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
		long age = world.getTime() - data.getLong(BLOOD);
		if (age >= 0 && age < BLOOD_TICKS && !entity.isTouchingWaterOrRain()) {
			return;
		}
		data.remove(BLOOD);
		if (data.isEmpty()) {
			stack.remove(DataComponentTypes.CUSTOM_DATA);
		} else {
			stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
		}
	}

	/** Blood coming onto the weapon or off it is no reason to lower it and bring it up again. */
	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(getTranslationKey() + ".tooltip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.weapon.tooltip.1").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.weapon.tooltip.2").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("item.golfgti.weapon.tooltip.3").formatted(Formatting.DARK_GRAY));
	}
}
