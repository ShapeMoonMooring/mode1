package dev.golfgti.crime;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.village.Holdup;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.HorizontalFacingBlock;

/**
 * A villager tied up: hands bound so that it can be led and put in a car, or tied to an {@link InterrogationChairBlock}. It is
 * rooted where it is held, fed by hand or it weakens, and let go, running, by whoever unties it; one nobody has come back for
 * works itself free. {@link #held} is what every intimacy check defers to: a captive is never a partner.
 */
public final class Captive {
	/** {@link Restraint#BOUND} or {@link Restraint#CHAIR}, nothing when free. */
	public static final AttachmentType<Integer> STATE = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("captive"));
	public static final AttachmentType<String> OWNER = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("captor"));
	/** When its owner was last near, and when it last ate, by the world's clock. */
	public static final AttachmentType<Long> SINCE = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("captive_since"));
	public static final AttachmentType<Long> FED = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("captive_fed"));
	/** The chair it is tied to, and where it was taken from, as block positions. */
	public static final AttachmentType<Long> CHAIR = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("captive_chair"));
	public static final AttachmentType<Long> ORIGIN = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("captive_origin"));

	private static final Map<VillagerEntity, Boolean> TRACK = new WeakHashMap<>();

	private Captive() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager && held(villager)) {
				TRACK.put(villager, Boolean.TRUE);
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(Captive::tick);
	}

	public static int state(Entity entity) {
		return entity == null ? Restraint.FREE : entity.getAttachedOrElse(STATE, Restraint.FREE);
	}

	/** Whether this is tied up: the one question the courtship, play, scene, stall and relief code asks. */
	public static boolean held(Entity entity) {
		return Restraint.held(state(entity));
	}

	public static UUID owner(Entity entity) {
		String id = entity.getAttached(OWNER);
		try {
			return id == null ? null : UUID.fromString(id);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	// ---------------------------------------------------------------- tying

	/** The rope used on a villager. */
	static void rope(ServerPlayerEntity player, VillagerEntity villager, ItemStack stack) {
		int state = state(villager);
		if (state == Restraint.FREE) {
			float share = villager.getHealth() / villager.getMaxHealth();
			if (villager.isBaby() || !Restraint.mayTie(false, villager.isAlive(), state, Restraint.subdued(Holdup.afraid(villager), share, villager.isSleeping()))) {
				player.sendMessage(Text.translatable(villager.isBaby() ? "golfgti.msg.tie_child" : "golfgti.msg.tie_fails"), true);
				return;
			}
			tie(player, villager, stack);
		} else if (player.isSneaking()) {
			release(villager, player);
			player.sendMessage(Text.translatable("golfgti.msg.untied"), true);
		} else if (state == Restraint.BOUND) {
			BlockPos chair = chairNear(villager);
			if (chair == null) {
				player.sendMessage(Text.translatable("golfgti.msg.no_chair"), true);
			} else {
				seat(villager, chair);
				player.sendMessage(Text.translatable("golfgti.msg.seated"), true);
			}
		} else {
			player.sendMessage(Text.translatable("golfgti.msg.untie_hint"), true);
		}
	}

	private static void tie(ServerPlayerEntity player, VillagerEntity villager, ItemStack rope) {
		ServerWorld world = player.getServerWorld();
		long now = world.getTime();
		Holdup.dropHold(villager);
		villager.setAttached(STATE, Restraint.BOUND);
		villager.setAttached(OWNER, player.getUuidAsString());
		villager.setAttached(SINCE, now);
		villager.setAttached(FED, now);
		villager.setAttached(ORIGIN, villager.getBlockPos().asLong());
		villager.removeAttached(Interrogate.QUIZ);
		villager.removeAttached(Interrogate.OUT_UNTIL);
		TRACK.put(villager, Boolean.TRUE);
		if (villager.isSleeping()) {
			villager.wakeUp();
		}
		if (!player.getAbilities().creativeMode) {
			rope.decrement(1);
		}
		world.playSound(null, villager.getX(), villager.getY(), villager.getZ(), SoundEvents.ENTITY_LEASH_KNOT_PLACE, SoundCategory.PLAYERS, 1f, 0.8f);
		BlockPos chair = chairNear(villager);
		if (chair != null) {
			seat(villager, chair);
		}
		player.sendMessage(Text.translatable(chair != null ? "golfgti.msg.tied_chair" : "golfgti.msg.tied"), true);
		Dread.witnessed(world, player, villager.getPos(), Fear.Act.KIDNAP, villager);
		Scars.remember(villager, player);
	}

	private static BlockPos chairNear(VillagerEntity villager) {
		BlockPos centre = villager.getBlockPos();
		BlockPos best = null;
		double least = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.iterate(centre.add(-2, -1, -2), centre.add(2, 1, 2))) {
			if (villager.getWorld().getBlockState(pos).getBlock() instanceof InterrogationChairBlock) {
				double d = pos.getSquaredDistance(centre);
				if (d < least) {
					least = d;
					best = pos.toImmutable();
				}
			}
		}
		return best;
	}

	private static void seat(VillagerEntity villager, BlockPos chair) {
		villager.stopRiding();
		villager.setAttached(STATE, Restraint.CHAIR);
		villager.setAttached(CHAIR, chair.asLong());
		place(villager, chair);
	}

	private static void place(VillagerEntity villager, BlockPos chair) {
		float yaw = villager.getWorld().getBlockState(chair).contains(HorizontalFacingBlock.FACING) ? villager.getWorld().getBlockState(chair).get(HorizontalFacingBlock.FACING).asRotation() : villager.getYaw();
		villager.refreshPositionAndAngles(chair.getX() + 0.5, chair.getY(), chair.getZ() + 0.5, yaw, 0f);
		villager.setHeadYaw(yaw);
		villager.setBodyYaw(yaw);
		villager.setVelocity(Vec3d.ZERO);
	}

	/** Lets a captive go: it runs, it remembers who held it, and the rope goes back to whoever undid it or lies where it was. */
	public static void release(VillagerEntity villager, ServerPlayerEntity by) {
		if (!held(villager)) {
			return;
		}
		UUID owner = owner(villager);
		villager.removeAttached(STATE);
		villager.removeAttached(OWNER);
		villager.removeAttached(SINCE);
		villager.removeAttached(FED);
		villager.removeAttached(CHAIR);
		villager.removeAttached(Interrogate.QUIZ);
		villager.removeAttached(Interrogate.OUT_UNTIL);
		TRACK.remove(villager);
		villager.stopRiding();
		if (owner != null && !Scars.hasGrudge(villager)) {
			Scars.remember(villager, owner);
		}
		dev.golfgti.combat.Trauma.frighten(villager);
		dev.golfgti.combat.Voice.cry(villager, dev.golfgti.combat.Voice.Cry.FRIGHT, 1f, 60);
		if (by == null || !by.getAbilities().creativeMode) {
			ItemStack rope = new ItemStack(Crime.ROPE);
			if (by != null) {
				by.getInventory().offerOrDrop(rope);
			} else {
				villager.getWorld().spawnEntity(new ItemEntity(villager.getWorld(), villager.getX(), villager.getY() + 0.3, villager.getZ(), rope));
			}
		}
	}

	/** Feeds a captive; it eats once and is the stronger for it. */
	static boolean feed(ServerPlayerEntity player, VillagerEntity villager, ItemStack stack) {
		if (!stack.getComponents().contains(DataComponentTypes.FOOD)) {
			return false;
		}
		if (!player.getAbilities().creativeMode) {
			stack.decrement(1);
		}
		villager.setAttached(FED, player.getServerWorld().getTime());
		villager.heal(2f);
		villager.playSound(SoundEvents.ENTITY_GENERIC_EAT, 0.8f, 1f);
		player.sendMessage(Text.translatable("golfgti.msg.fed"), true);
		return true;
	}

	// ---------------------------------------------------------------- keeping hold

	private static void tick(ServerWorld world) {
		if (TRACK.isEmpty()) {
			return;
		}
		long now = world.getTime();
		for (VillagerEntity villager : new ArrayList<>(TRACK.keySet())) {
			if (villager.getWorld() != world) {
				continue;
			}
			if (!villager.isAlive() || villager.isRemoved() || !held(villager)) {
				TRACK.remove(villager);
				continue;
			}
			if (villager.isBaby()) {
				release(villager, null);
				continue;
			}
			keep(world, villager, now);
		}
	}

	private static void keep(ServerWorld world, VillagerEntity villager, long now) {
		UUID owner = owner(villager);
		ServerPlayerEntity master = owner == null ? null : world.getServer().getPlayerManager().getPlayer(owner);
		boolean near = master != null && master.getWorld() == world && master.squaredDistanceTo(villager) < 64 * 64;
		if (near) {
			villager.setAttached(SINCE, now);
		}
		if (Restraint.abandoned(now - villager.getAttachedOrElse(SINCE, now), near, Hostage.open(world.getServer(), villager.getUuid()))) {
			release(villager, null);
			return;
		}
		if ((now + villager.getId()) % 100 == 0) {
			hunger(world, villager, now);
			if (!villager.isAlive()) {
				return;
			}
		}
		if (state(villager) == Restraint.CHAIR) {
			BlockPos chair = BlockPos.fromLong(villager.getAttachedOrElse(CHAIR, 0L));
			if (!(world.getBlockState(chair).getBlock() instanceof InterrogationChairBlock)) {
				release(villager, null);
				return;
			}
			if (villager.hasVehicle()) {
				villager.stopRiding();
			}
			if (villager.squaredDistanceTo(chair.getX() + 0.5, chair.getY(), chair.getZ() + 0.5) > 0.3) {
				place(villager, chair);
			}
			root(villager);
			return;
		}
		if (villager.getVehicle() instanceof GolfEntity car) {
			if (master == null || !car.getPassengerList().contains(master)) {
				villager.stopRiding();
			}
			return;
		}
		if (master != null && master.getWorld() == world && master.getVehicle() instanceof GolfEntity car && car.getFirstPassenger() == master && villager.distanceTo(car) < 6
				&& car.hasFreeSeat()) {
			villager.startRiding(car, true);
			return;
		}
		if (master != null && master.getWorld() == world && leads(master) && Restraint.follows(master.squaredDistanceTo(villager))) {
			villager.getNavigation().startMovingTo(master, 1.0);
			return;
		}
		root(villager);
	}

	/** A player leads a bound captive by holding a rope. */
	private static boolean leads(ServerPlayerEntity player) {
		return player.getMainHandStack().isOf(Crime.ROPE) || player.getOffHandStack().isOf(Crime.ROPE);
	}

	private static void root(VillagerEntity villager) {
		villager.getNavigation().stop();
		villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		villager.setVelocity(0, Math.min(villager.getVelocity().y, 0), 0);
	}

	/** Hunger: weak after half a day without food, hurt after a day, dead after three. */
	private static void hunger(ServerWorld world, VillagerEntity villager, long now) {
		int stage = Ransom.hunger(now - villager.getAttachedOrElse(FED, now));
		if (stage == 0) {
			return;
		}
		if (stage == 1) {
			villager.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 160, 0, false, false));
		} else if (stage == 2 && villager.getHealth() > 2f && now % 1200 < 100) {
			villager.damage(world.getDamageSources().starve(), 1f);
		} else if (stage == 3) {
			villager.damage(world.getDamageSources().starve(), 1000f);
			if (villager.isDead()) {
				CorpseEntity.leave(villager, Vec3d.ZERO, 0.4f, 0f);
			}
		}
	}
}
