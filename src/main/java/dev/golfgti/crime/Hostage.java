package dev.golfgti.crime;

import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.village.FightBack;
import dev.golfgti.village.Person;
import java.util.ArrayList;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Kidnap and ransom. A note is written on a captive (the price is set from what it is worth), then handed to someone of its people,
 * where the player stands being the place of the handover. After a while the family answers: it will pay, haggle, refuse, or
 * set a trap. At the place, with the captive there, it goes as {@link Ransom#handover} has it. Every case is kept with the
 * world and moves on by the clock, so it survives a restart.
 */
public final class Hostage {
	private static final String VICTIM = "Victim", DEMAND = "Demand";

	private Hostage() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Hostage::tick);
	}

	/** Whether a ransom for this captive is still being dealt with. */
	static boolean open(MinecraftServer server, UUID victim) {
		for (CrimeState.Case c : CrimeState.of(server).cases) {
			if (c.victim.equals(victim) && c.stage != Ransom.CLOSED) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- the note

	private static NbtCompound data(ItemStack stack) {
		return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
	}

	/** The note used on a villager: written for a captive, or handed to a free one as the family. */
	static void note(ServerPlayerEntity player, VillagerEntity villager, ItemStack stack) {
		NbtCompound data = data(stack);
		if (Captive.held(villager)) {
			int level = villager.getVillagerData().getLevel();
			int demand = Ransom.demand(Resolve.wealth(level, Person.bits(villager)));
			data.putUuid(VICTIM, villager.getUuid());
			data.putInt(DEMAND, demand);
			stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
			player.sendMessage(Text.translatable("golfgti.msg.note_written", demand), true);
			return;
		}
		if (!data.containsUuid(VICTIM)) {
			player.sendMessage(Text.translatable("golfgti.msg.note_blank"), true);
			return;
		}
		ServerWorld world = player.getServerWorld();
		UUID victimId = data.getUuid(VICTIM);
		Entity found = find(world.getServer(), victimId);
		if (villager.isBaby() || !villager.isAlive() || !(found instanceof VillagerEntity victim) || !Captive.held(victim) || victim == villager || open(world.getServer(), victimId)) {
			player.sendMessage(Text.translatable("golfgti.msg.note_useless"), true);
			return;
		}
		BlockPos origin = BlockPos.fromLong(victim.getAttachedOrElse(Captive.ORIGIN, victim.getBlockPos().asLong()));
		if (!Ransom.family(villager.squaredDistanceTo(Vec3d.ofCenter(origin)))) {
			player.sendMessage(Text.translatable("golfgti.msg.note_stranger"), true);
			return;
		}
		CrimeState state = CrimeState.of(world.getServer());
		CrimeState.Case c = new CrimeState.Case();
		c.player = player.getUuid();
		c.victim = victimId;
		c.family = villager.getUuid();
		c.spot = player.getBlockPos();
		c.demand = data.getInt(DEMAND);
		c.stage = Ransom.DELIVERED;
		c.answerAt = world.getServer().getOverworld().getTime() + Ransom.answerDelay(Person.bits(villager));
		state.cases.add(c);
		state.markDirty();
		if (!player.getAbilities().creativeMode) {
			stack.decrement(1);
		}
		villager.playSound(net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch() * 0.8f);
		player.sendMessage(Text.translatable("golfgti.msg.note_delivered"), true);
	}

	// ---------------------------------------------------------------- the case

	private static Entity find(MinecraftServer server, UUID id) {
		for (ServerWorld world : server.getWorlds()) {
			Entity entity = world.getEntity(id);
			if (entity != null) {
				return entity;
			}
		}
		return null;
	}

	private static void tick(ServerWorld world) {
		MinecraftServer server = world.getServer();
		if (world != server.getOverworld() || world.getTime() % 20 != 0) {
			return;
		}
		CrimeState state = CrimeState.of(server);
		if (state.cases.isEmpty()) {
			return;
		}
		long now = world.getTime();
		for (CrimeState.Case c : new ArrayList<>(state.cases)) {
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(c.player);
			Entity victimEntity = find(server, c.victim);
			if (victimEntity instanceof VillagerEntity victim) {
				if (!victim.isAlive()) {
					dead(server, state, c, player);
					continue;
				}
				if (!Captive.held(victim)) {
					close(state, c);
					continue;
				}
			}
			VillagerEntity family = find(server, c.family) instanceof VillagerEntity f && f.isAlive() ? f : null;
			if (c.stage == Ransom.DELIVERED && now >= c.answerAt && family != null) {
				answer(world, state, c, family, victimEntity instanceof VillagerEntity v ? v : null, player, now);
			}
			if (c.stage == Ransom.ANSWERED) {
				if (!c.told && player != null) {
					told(player, c);
				}
				meet(world, state, c, family, victimEntity instanceof VillagerEntity v ? v : null, player, now);
			}
		}
	}

	private static void close(CrimeState state, CrimeState.Case c) {
		state.cases.remove(c);
		state.markDirty();
	}

	/** The captive died: no ransom, and the worst for the player's word. */
	private static void dead(MinecraftServer server, CrimeState state, CrimeState.Case c, ServerPlayerEntity player) {
		CrimeState.Player data = state.player(c.player);
		data.word = Ransom.word(data.word, Ransom.wordChange(Ransom.Outcome.NO_SHOW, true));
		close(state, c);
		if (player != null) {
			player.sendMessage(Text.translatable("golfgti.msg.ransom_dead"), false);
			Dread.add(player.getServerWorld(), player, c.spot, Fear.gain(Fear.Act.KILLING, 6));
		}
	}

	private static void answer(ServerWorld world, CrimeState state, CrimeState.Case c, VillagerEntity family, VillagerEntity victim, ServerPlayerEntity player, long now) {
		boolean alive = victim != null && victim.isAlive();
		float share = victim == null ? 1f : victim.getHealth() / victim.getMaxHealth();
		int hunger = victim == null ? 0 : Ransom.hunger(now - victim.getAttachedOrElse(Captive.FED, now));
		int condition = Ransom.condition(share, hunger, alive);
		int familyWealth = Resolve.wealth(family.getVillagerData().getLevel(), Person.bits(family));
		int fear = Dread.effective(world.getServer(), c.player, c.spot);
		int word = state.player(c.player).word;
		Ransom.Decision decision = Ransom.decide(c.demand, familyWealth, condition, fear, word, Resolve.courage(Person.bits(family)), world.random.nextInt(100));
		c.decision = decision.ordinal();
		c.offered = Ransom.offer(decision, c.demand, familyWealth);
		c.stage = decision == Ransom.Decision.REFUSE ? Ransom.CLOSED : Ransom.ANSWERED;
		c.meetAt = now + Ransom.MEET_AFTER;
		c.told = false;
		state.markDirty();
		if (c.stage == Ransom.CLOSED) {
			if (player != null) {
				player.sendMessage(Text.translatable("golfgti.msg.ransom_refused"), false);
			}
			close(state, c);
		}
	}

	private static void told(ServerPlayerEntity player, CrimeState.Case c) {
		c.told = true;
		Ransom.Decision decision = Ransom.Decision.values()[c.decision];
		// An ambush is announced as a payment: the family does not say it is coming
		if (decision == Ransom.Decision.HAGGLE) {
			player.sendMessage(Text.translatable("golfgti.msg.ransom_haggle", c.offered, c.spot.toShortString()), false);
		} else {
			player.sendMessage(Text.translatable("golfgti.msg.ransom_pay", c.offered == 0 ? c.demand : c.offered, c.spot.toShortString()), false);
		}
	}

	private static void meet(ServerWorld world, CrimeState state, CrimeState.Case c, VillagerEntity family, VillagerEntity victim, ServerPlayerEntity player, long now) {
		if (Ransom.timedOut(now, c.meetAt)) {
			if (player != null) {
				player.sendMessage(Text.translatable("golfgti.msg.ransom_no_show"), false);
			}
			close(state, c);
			return;
		}
		if (now < c.meetAt || family == null) {
			return;
		}
		Vec3d spot = Vec3d.ofBottomCenter(c.spot);
		if (family.squaredDistanceTo(spot) > 16) {
			family.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(spot, 0.7f, 2));
			return;
		}
		if (player == null || player.getWorld() != world || player.squaredDistanceTo(spot) > 49 || victim == null || victim.squaredDistanceTo(spot) > 81) {
			return;
		}
		boolean armed = player.getMainHandStack().getItem() instanceof WeaponItem || player.getMainHandStack().getItem() instanceof ShotgunItem;
		Ransom.Decision decision = Ransom.Decision.values()[c.decision];
		Ransom.Outcome outcome = Ransom.handover(decision, true, armed, world.random.nextInt(100));
		CrimeState.Player data = state.player(c.player);
		data.word = Ransom.word(data.word, Ransom.wordChange(outcome, false));
		switch (outcome) {
			case PAID, SHORT -> {
				int paid = Ransom.paid(outcome, decision, c.demand, c.offered);
				drop(world, c.spot, paid);
				Captive.release(victim, null);
				player.sendMessage(Text.translatable(outcome == Ransom.Outcome.PAID ? "golfgti.msg.ransom_paid" : "golfgti.msg.ransom_short", paid), false);
			}
			case SNATCHED -> {
				Captive.release(victim, null);
				family.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(spot.add(family.getPos().subtract(spot).normalize().multiply(30)), 0.9f, 2));
				player.sendMessage(Text.translatable("golfgti.msg.ransom_snatched"), false);
			}
			case AMBUSHED -> {
				ambush(world, player, spot);
				player.sendMessage(Text.translatable("golfgti.msg.ransom_ambush"), false);
			}
			default -> {
			}
		}
		close(state, c);
	}

	private static void drop(ServerWorld world, BlockPos at, int emeralds) {
		for (int left = emeralds; left > 0; left -= 64) {
			world.spawnEntity(new ItemEntity(world, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, new ItemStack(Items.EMERALD, Math.min(64, left))));
		}
	}

	/** Armed villagers who were lying in wait come out, and so do the golems. */
	private static void ambush(ServerWorld world, ServerPlayerEntity player, Vec3d spot) {
		int came = 0;
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, Box.of(spot, 60, 20, 60), each -> each.isAlive() && !each.isBaby() && !Captive.held(each))) {
			if (came < 5 && FightBack.mob(world, villager, player)) {
				came++;
			}
		}
		for (IronGolemEntity golem : world.getEntitiesByClass(IronGolemEntity.class, Box.of(spot, 80, 30, 80), IronGolemEntity::isAlive)) {
			golem.setTarget(player);
		}
	}
}
