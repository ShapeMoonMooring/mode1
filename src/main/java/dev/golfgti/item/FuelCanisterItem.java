package dev.golfgti.item;

import dev.golfgti.GolfGti;
import dev.golfgti.block.FuelSpillBlock;
import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Ten litres of fuel: into a vehicle's tank, or poured out on the ground in a line that fire will run along. */
public class FuelCanisterItem extends Item {
	/** How many blocks of ground one canister wets. */
	public static final int POUR = 5;

	public FuelCanisterItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		World world = context.getWorld();
		PlayerEntity player = context.getPlayer();
		FuelSpillBlock spill = (FuelSpillBlock) GolfGti.FUEL_SPILL;
		BlockPos start = context.getBlockPos();
		if (!spill.pours(world, start)) {
			start = start.offset(context.getSide());
		}
		// Away from whoever pours it, the way they are looking
		Vec3d look = player != null ? player.getRotationVec(1f) : Vec3d.of(context.getHorizontalPlayerFacing().getVector());
		double flat = Math.hypot(look.x, look.z);
		double dx = flat > 0.05 ? look.x / flat : context.getHorizontalPlayerFacing().getOffsetX();
		double dz = flat > 0.05 ? look.z / flat : context.getHorizontalPlayerFacing().getOffsetZ();
		int poured = 0;
		int y = start.getY();
		BlockPos last = null;
		for (int step = 0; poured < POUR && step < POUR * 2; step++) {
			BlockPos column = BlockPos.ofFloored(start.getX() + 0.5 + dx * step, y, start.getZ() + 0.5 + dz * step);
			if (column.equals(last)) {
				continue;
			}
			last = column;
			BlockPos at = null;
			// It runs down a step and laps up one
			for (int rise : new int[] {0, -1, 1}) {
				BlockPos tried = column.up(rise);
				if (world.getBlockState(tried).isOf(spill)) {
					at = tried;
					break;
				}
				if (spill.pours(world, tried) && (player == null || world.canPlayerModifyAt(player, tried))) {
					at = tried;
					if (!world.isClient) {
						world.setBlockState(tried, spill.getDefaultState());
					}
					poured++;
					break;
				}
			}
			if (at == null) {
				break;
			}
			y = at.getY();
		}
		if (poured == 0) {
			return ActionResult.PASS;
		}
		if (!world.isClient) {
			world.playSound(null, start, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 0.8f, 1.3f);
			if (player == null || !player.getAbilities().creativeMode) {
				context.getStack().decrement(1);
			}
		}
		return ActionResult.success(world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.golfgti.fuel_canister.tooltip.1").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("item.golfgti.fuel_canister.tooltip.2").formatted(Formatting.GRAY));
	}
}
