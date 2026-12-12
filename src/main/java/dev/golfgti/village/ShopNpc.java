package dev.golfgti.village;

import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.util.math.BlockPos;

/** What the car dealer and the garage mechanic have in common: they keep to their shop and cannot be hurt. */
final class ShopNpc {
	/** How far from where he was first put a shopkeeper strolls. */
	private static final int RANGE = 4;
	private static final String HOME = "Home";

	private ShopNpc() {
	}

	static DefaultAttributeContainer.Builder attributes() {
		return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.45);
	}

	static void goals(PathAwareEntity npc, GoalSelector goals) {
		goals.add(0, new SwimGoal(npc));
		goals.add(1, new LookAtEntityGoal(npc, PlayerEntity.class, 6.0f, 0.2f));
		goals.add(2, new WanderAroundGoal(npc, 0.5, 240));
		goals.add(3, new LookAroundGoal(npc));
	}

	/** Only the void and a creative player's hand remove a shopkeeper. */
	static boolean immune(DamageSource source) {
		return !source.isOf(DamageTypes.OUT_OF_WORLD) && !source.isOf(DamageTypes.GENERIC_KILL) && !source.isSourceCreativePlayer();
	}

	/** The shop is wherever the shopkeeper first stood: a template cannot say, since it is turned when it is placed. */
	static void keepHome(PathAwareEntity npc) {
		if (!npc.hasPositionTarget()) {
			npc.setPositionTarget(npc.getBlockPos(), RANGE);
		}
	}

	static void write(PathAwareEntity npc, NbtCompound nbt) {
		if (npc.hasPositionTarget()) {
			nbt.put(HOME, NbtHelper.fromBlockPos(npc.getPositionTarget()));
		}
	}

	static void read(PathAwareEntity npc, NbtCompound nbt) {
		NbtHelper.toBlockPos(nbt, HOME).ifPresent((BlockPos home) -> npc.setPositionTarget(home, RANGE));
	}
}
