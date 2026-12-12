package dev.golfgti.village;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.entity.GolfEntity;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BedBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillageGossipType;

/**
 * Villagers with a will of their own: what each likes and refuses ({@link Taste}), what it remembers of the player
 * ({@link Memory}) and so how things stand ({@link Bond}), the first move it makes ({@link Initiative}), the lead a partner
 * may take when the player lets it ({@link Lead}), a partner's jealousy, moving in, and riding along in the player's car.
 * Only grown villagers, only where the world allows adult play, and the safeword ends all of it at once.
 */
public final class Will {
	/** What a villager remembers of each player, under the player's id. */
	public static final AttachmentType<Map<String, String>> MEMORY = AttachmentRegistry.<Map<String, String>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.STRING)).buildAndRegister(GolfGti.id("memory"));
	/** Where a partner who has moved in lives: x, y, z and the world. */
	public static final AttachmentType<String> HOME = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("home"));
	/** 1 on a partner who rides in the player's car. */
	public static final AttachmentType<Integer> RIDES = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("rides"));
	/** On a player: the orders ruled out, one bit for each kind of {@link Lead}. */
	public static final AttachmentType<Integer> LIMITS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath().buildAndRegister(GolfGti.id("lead_limits"));
	/** On a player: the id of the partner who lives with them. */
	public static final AttachmentType<String> LIVE_IN = AttachmentRegistry.<String>builder().persistent(Codec.STRING).copyOnDeath().buildAndRegister(GolfGti.id("live_in"));

	private static final String[] KINDS = {"come", "hold", "kneel", "kiss"};
	private static final double SEEN = 10;
	private static final double NEAR = 16;
	private static final int LINES = 3;
	private static final long JEALOUS_WAIT = 2400;

	/** What is on offer to a player: a villager's advance, or its offer to lead. */
	private static final class Offer {
		final VillagerEntity villager;
		final boolean lead;
		final int act;
		long expires;
		boolean accepted;

		Offer(VillagerEntity villager, boolean lead, int act, long expires) {
			this.villager = villager;
			this.lead = lead;
			this.act = act;
			this.expires = expires;
		}
	}

	/** What passed in a scene, for the villager to remember. */
	private static final class Tally {
		int liked;
		int pressed;
		int suggested;
		int rough;
		int roughPressed;
		boolean safeword;
		boolean stopped;
	}

	/** A partner giving orders. */
	private static final class Led {
		final ServerPlayerEntity player;
		final VillagerEntity villager;
		int kind = -1;
		int last = -1;
		long given;
		long nextAt;
		int held;
		Vec3d from;
		int orders;
		int obeyed;
		int defied;
		int row;
		boolean kissing;

		Led(ServerPlayerEntity player, VillagerEntity villager) {
			this.player = player;
			this.villager = villager;
		}
	}

	private static final Map<ServerPlayerEntity, Offer> OFFERS = new IdentityHashMap<>();
	private static final Map<ServerPlayerEntity, Led> LEADS = new IdentityHashMap<>();
	private static final Map<ServerPlayerEntity, Long> PLAYER_NEXT = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> VILLAGER_NEXT = new WeakHashMap<>();
	private static final Map<VillagerEntity, Tally> TALLIES = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> JEALOUS = new WeakHashMap<>();
	private static final Map<VillagerEntity, Map<String, Integer>> GREETED = new WeakHashMap<>();

	private Will() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Will::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			OFFERS.remove(handler.player);
			LEADS.remove(handler.player);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && entity instanceof VillagerEntity villager && source.getAttacker() instanceof ServerPlayerEntity player) {
				Led led = LEADS.get(player);
				if (led != null && led.villager == villager) {
					finish(led, false);
				}
				Offer offer = OFFERS.get(player);
				if (offer != null && offer.villager == villager) {
					OFFERS.remove(player);
				}
			}
		});
	}

	// ---------------------------------------------------------------- what is known

	private static int day(ServerWorld world) {
		return (int) (world.getTimeOfDay() / 24000L);
	}

	public static Memory memory(VillagerEntity villager, ServerPlayerEntity player) {
		return Memory.decode(villager.getAttachedOrElse(MEMORY, Map.<String, String>of()).get(player.getUuidAsString()));
	}

	private static void remember(VillagerEntity villager, ServerPlayerEntity player, Memory memory) {
		Map<String, String> all = new HashMap<>(villager.getAttachedOrElse(MEMORY, Map.of()));
		all.put(player.getUuidAsString(), memory.encode());
		villager.setAttached(MEMORY, all);
	}

	public static int level(VillagerEntity villager, ServerPlayerEntity player) {
		return Bond.level(memory(villager, player), Courtship.partner(villager, player));
	}

	static boolean notToday(VillagerEntity villager, ServerPlayerEntity player) {
		return Bond.refusesToday(memory(villager, player), day(player.getServerWorld()));
	}

	static int loveNeeds(VillagerEntity villager, ServerPlayerEntity player) {
		return Bond.loveNeeds(level(villager, player), memory(villager, player), day(player.getServerWorld()));
	}

	/** The acts of a first scene: the villager's own choice, with the act it proposed first. */
	static List<Integer> plan(VillagerEntity villager, ServerPlayerEntity player, int first) {
		int bits = Person.bits(villager);
		int level = level(villager, player);
		List<Integer> plan = new ArrayList<>(Taste.plan(bits, level, villager.getRandom().nextInt(64), 3));
		if (first >= 0) {
			plan.remove((Integer) first);
			plan.add(0, first);
			while (plan.size() > 3) {
				plan.remove(plan.size() - 1);
			}
		}
		return plan;
	}

	private static boolean adult(ServerWorld world) {
		return world.getGameRules().getBoolean(Village.ADULT_RULE);
	}

	/** Grown, alive, awake, not afraid and not busy: one who can be spoken to, asked or answered. */
	private static boolean free(VillagerEntity villager) {
		return !villager.isBaby() && villager.isAlive() && !villager.isSleeping() && !villager.hasCustomer() && !Holdup.cowed(villager) && !Intimacy.busy(villager)
				&& !FightBack.fighting(villager);
	}

	private static Initiative.Gate gate(ServerPlayerEntity player, VillagerEntity villager) {
		Item held = player.getMainHandStack().getItem();
		return new Initiative.Gate(adult(player.getServerWorld()), villager.isBaby(), villager.isAlive(), Holdup.cowed(villager), Intimacy.busy(villager),
				villager.isSleeping(), villager.hasCustomer(), FightBack.fighting(villager) || villager.getAttacker() != null,
				Intimacy.busy(player) || Play.playing(player) || Dominance.active(player) || LEADS.containsKey(player) || player.isSpectator() || !player.isAlive()
						|| Trauma.bloody(player) >= Trauma.FRIGHTENS,
				player.hasVehicle(), held instanceof ShotgunItem || held instanceof WeaponItem, OFFERS.containsKey(player));
	}

	private static boolean sheltered(LivingEntity body) {
		return !body.getWorld().isSkyVisible(body.getBlockPos().up());
	}

	private static MutableText line(String topic, VillagerEntity villager, Object... more) {
		Object[] args = new Object[more.length + 1];
		args[0] = villager.getDisplayName();
		System.arraycopy(more, 0, args, 1, more.length);
		return Text.translatable("message.golfgti.will_" + topic + "_" + villager.getRandom().nextInt(LINES), args);
	}

	private static void hearts(VillagerEntity villager, int count) {
		if (villager.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 2.0, villager.getZ(), count, 0.3, 0.2, 0.3, 0.0);
		}
	}

	private static MutableText button(String key, String command, Formatting color) {
		return Text.translatable("message.golfgti.will_" + key).styled(style -> style.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
	}

	// ---------------------------------------------------------------- preferences in a scene

	/** Whether the villager takes up the act the player asks for: a refused one is declined, and pressed again it ends the scene. */
	static boolean allows(ServerPlayerEntity player, VillagerEntity villager, int position) {
		if (position < 0 || position >= Taste.ACTS) {
			return true;
		}
		Tally tally = TALLIES.computeIfAbsent(villager, key -> new Tally());
		Taste.Reaction reaction = Taste.react(Taste.of(Person.bits(villager), position), Taste.available(level(villager, player), position), tally.pressed);
		switch (reaction) {
			case OK -> {
				return true;
			}
			case LOCKED -> {
				player.sendMessage(line("locked", villager), true);
			}
			case DECLINES -> {
				tally.pressed++;
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				player.sendMessage(line("refuse", villager, Text.translatable("golfgti.act." + position)), true);
			}
			case STOPS -> {
				tally.stopped = true;
				Play.trustBy(villager, player, Consent.PUSHED);
				Courtship.like(villager, player, -3);
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				player.sendMessage(line("stops", villager), false);
				Intimacy.interrupt(villager);
			}
		}
		return false;
	}

	/** The rough acts this villager has been asked for in the scene, and how many it has refused. */
	static int roughDone(VillagerEntity villager) {
		return TALLIES.computeIfAbsent(villager, key -> new Tally()).rough;
	}

	static int roughPressed(VillagerEntity villager) {
		return TALLIES.computeIfAbsent(villager, key -> new Tally()).roughPressed;
	}

	/** A rough act declined: asked again it ends the scene. */
	static void roughDeclined(VillagerEntity villager) {
		TALLIES.computeIfAbsent(villager, key -> new Tally()).roughPressed++;
	}

	/** A rough act taken: one it likes counts among what pleased it. */
	static void roughTaken(VillagerEntity villager, boolean liked) {
		Tally tally = TALLIES.computeIfAbsent(villager, key -> new Tally());
		tally.rough++;
		if (liked) {
			tally.liked++;
		}
	}

	/** Pressed on after a no: it stops, trusts the player less and thinks less of them. */
	static void roughStops(ServerPlayerEntity player, VillagerEntity villager) {
		TALLIES.computeIfAbsent(villager, key -> new Tally()).stopped = true;
		Play.trustBy(villager, player, Consent.PUSHED);
		Courtship.like(villager, player, -3);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
		player.sendMessage(line("stops", villager), false);
		Intimacy.interrupt(villager);
	}

	/** A scene that was stopped by the villager or ended with the word has nothing worth keeping. */
	static boolean spoiled(LivingEntity body) {
		Tally tally = body instanceof VillagerEntity villager ? TALLIES.get(villager) : null;
		return tally != null && (tally.stopped || tally.safeword);
	}

	/** Something done to the villager that it will not forgive soon: the memory of the player keeps the hurt and a bad meeting. */
	static void wronged(VillagerEntity villager, ServerPlayerEntity player, int hurt) {
		int day = day(player.getServerWorld());
		Memory memory = memory(villager, player);
		remember(villager, player, memory.hurtBy(hurt, day).after(Memory.Outcome.BAD, day));
	}

	/** A night's hold kept to the clock counts among what pleased it. */
	static void pleased(VillagerEntity villager) {
		TALLIES.computeIfAbsent(villager, key -> new Tally()).liked++;
	}

	/** An act has been taken up: one the villager likes pleases it. */
	static void chose(ServerPlayerEntity player, VillagerEntity villager, int position) {
		if (position < 0 || position >= Taste.ACTS || Taste.of(Person.bits(villager), position) != Taste.LIKES) {
			return;
		}
		TALLIES.computeIfAbsent(villager, key -> new Tally()).liked++;
		Courtship.like(villager, player, 2);
		hearts(villager, 3);
		Play.trustBy(villager, player, 1);
	}

	static void stopped(LivingEntity body) {
		if (body instanceof VillagerEntity villager) {
			TALLIES.computeIfAbsent(villager, key -> new Tally()).stopped = true;
		}
	}

	/** A scene is over: what the villager remembers of it, and whether they are more now than they were. */
	static void ended(LivingEntity his, LivingEntity hers, boolean intimate, boolean whole, boolean climax, int rest) {
		VillagerEntity villager = his instanceof VillagerEntity v ? v : hers instanceof VillagerEntity v ? v : null;
		ServerPlayerEntity player = his instanceof ServerPlayerEntity p ? p : hers instanceof ServerPlayerEntity p ? p : null;
		if (villager == null || player == null) {
			return;
		}
		Tally tally = TALLIES.remove(villager);
		if (!intimate || villager.isBaby() || !(villager.getWorld() instanceof ServerWorld world)) {
			return;
		}
		if (tally == null) {
			tally = new Tally();
		}
		Memory before = memory(villager, player);
		int levelBefore = Bond.level(before, Courtship.partner(villager, player));
		Memory.Outcome outcome = Memory.outcome(whole || rest >= 60, climax, tally.safeword, tally.liked, tally.pressed, tally.stopped);
		Memory after = before.after(outcome, day(world));
		remember(villager, player, after);
		if (outcome == Memory.Outcome.GOOD) {
			Play.trustBy(villager, player, 2);
		} else if (tally.safeword) {
			Play.trustBy(villager, player, 1);
		}
		int levelAfter = Bond.level(after, Courtship.partner(villager, player));
		if (levelAfter > levelBefore) {
			player.sendMessage(Text.translatable("message.golfgti.will_level_" + levelAfter, villager.getDisplayName()), false);
			hearts(villager, 6);
		}
	}

	// ---------------------------------------------------------------- the world's time

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % 10 == 0) {
			for (Led led : new ArrayList<>(LEADS.values())) {
				if (led.player.getWorld() == world) {
					lead(led, now);
				}
			}
		}
		if (now % 20 != 3) {
			return;
		}
		List<ServerPlayerEntity> players = world.getPlayers();
		if (players.isEmpty()) {
			return;
		}
		jealousy(world, now);
		for (ServerPlayerEntity player : players) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			Offer offer = OFFERS.get(player);
			if (offer != null) {
				watchOffer(player, offer, now);
			}
			ride(player);
			List<VillagerEntity> near = world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(NEAR), each -> each.isAlive() && !each.isBaby());
			if (near.isEmpty()) {
				continue;
			}
			for (VillagerEntity villager : near) {
				greet(world, player, villager);
				if (villager.hasAttached(RIDES) && villager.getVehicle() instanceof GolfEntity car && car.getPassengerList().stream().noneMatch(rider -> rider instanceof ServerPlayerEntity)) {
					villager.stopRiding();
				}
			}
			suggest(player, now);
			if ((now / 20 + player.getId()) % 5 == 0) {
				advance(world, player, near, now);
				home(world, player, now);
			}
		}
	}

	// ---------------------------------------------------------------- greetings

	private static void greet(ServerWorld world, ServerPlayerEntity player, VillagerEntity villager) {
		if (villager.squaredDistanceTo(player) > 36 || !free(villager) || !adult(world)) {
			return;
		}
		Memory memory = memory(villager, player);
		int today = day(world);
		int hurt = memory.hurtAt(today);
		if (memory.count() == 0 && hurt == 0) {
			return;
		}
		boolean partner = Courtship.partner(villager, player);
		// A partner's own welcome is the one of the courtship, unless it is cold
		if (partner && hurt < 20) {
			return;
		}
		Map<String, Integer> days = GREETED.computeIfAbsent(villager, key -> new HashMap<>());
		if (days.getOrDefault(player.getUuidAsString(), -1) >= today) {
			return;
		}
		days.put(player.getUuidAsString(), today);
		int level = Bond.level(memory, partner);
		villager.getLookControl().lookAt(player, 60f, 60f);
		if (hurt >= 20) {
			player.sendMessage(line("greet_cold", villager), true);
			villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.8f, villager.getSoundPitch());
			return;
		}
		if (level < Bond.ACQUAINTANCE) {
			return;
		}
		player.sendMessage(line("greet_" + level, villager), true);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 0.8f, villager.getSoundPitch());
		if (level >= Bond.LOVER) {
			hearts(villager, 2);
			villager.getGossip().startGossip(player.getUuid(), VillageGossipType.MAJOR_POSITIVE, Bond.tradeGossip(level));
		}
	}

	/** The villager in the scene says what it would like, now and then, as the player chooses. */
	private static void suggest(ServerPlayerEntity player, long now) {
		if (now % 100 != 3 || !(Intimacy.choicePartner(player) instanceof VillagerEntity villager) || villager.isBaby()) {
			return;
		}
		Tally tally = TALLIES.computeIfAbsent(villager, key -> new Tally());
		if (tally.suggested >= 2) {
			return;
		}
		int act = Taste.suggest(Person.bits(villager), level(villager, player), villager.getRandom().nextInt(64));
		if (act >= 0) {
			tally.suggested++;
			player.sendMessage(line("suggest", villager, Text.translatable("golfgti.act." + act)), true);
		}
	}

	// ---------------------------------------------------------------- the first move

	private static void advance(ServerWorld world, ServerPlayerEntity player, List<VillagerEntity> near, long now) {
		if (OFFERS.containsKey(player) || now < PLAYER_NEXT.getOrDefault(player, 0L)) {
			return;
		}
		near.sort(Comparator.comparingDouble(each -> each.squaredDistanceTo(player)));
		int today = day(world);
		for (VillagerEntity villager : near) {
			if (villager.squaredDistanceTo(player) > SEEN * SEEN || villager.hasAttached(Couples.SPOUSE) || Courtship.taken(villager) && !Courtship.partner(villager, player)
					|| villager.getReputation(player) < -5 || !Initiative.ready(now, VILLAGER_NEXT.getOrDefault(villager, 0L), PLAYER_NEXT.getOrDefault(player, 0L))
					|| !Initiative.free(gate(player, villager))) {
				continue;
			}
			int liking = Courtship.liking(villager, player);
			if (liking < Courtship.FOR_KISS || !Onlookers.sees(world, villager.getEyePos(), player.getEyePos())) {
				continue;
			}
			Memory memory = memory(villager, player);
			if (Bond.refusesToday(memory, today)) {
				continue;
			}
			int level = Bond.level(memory, Courtship.partner(villager, player));
			int bits = Person.bits(villager);
			int score = Initiative.score(liking, Play.trust(villager, player), Arousal.arousal(villager), level, memory.mood() + Initiative.temperament(Onlookers.temperament(bits)),
					memory.hurtAt(today));
			if (!Initiative.speaks(Initiative.chance(score, level), villager.getRandom().nextInt(100))) {
				continue;
			}
			boolean lead = Initiative.offersLead(Lead.willing(level, Lead.dominant(bits), Play.trust(villager, player), liking, villager.isBaby(), Holdup.cowed(villager))
					&& Lead.pick(player.getAttachedOrElse(LIMITS, 0), Play.trust(villager, player), sheltered(player), Consent.bold(bits), -1, 0) >= 0, villager.getRandom().nextInt(100));
			int act = lead ? -1 : Taste.suggest(bits, level, villager.getRandom().nextInt(64));
			if (!lead && act < 0) {
				continue;
			}
			propose(player, villager, lead, act, now);
			return;
		}
	}

	private static void propose(ServerPlayerEntity player, VillagerEntity villager, boolean lead, int act, long now) {
		OFFERS.put(player, new Offer(villager, lead, act, now + Initiative.OFFER_LIFE));
		PLAYER_NEXT.put(player, now + Initiative.PLAYER_WAIT);
		VILLAGER_NEXT.put(villager, now + Initiative.VILLAGER_WAIT);
		villager.getLookControl().lookAt(player, 60f, 60f);
		villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.6f, 2));
		villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, villager.getSoundPitch());
		hearts(villager, 2);
		MutableText text = lead ? line("offer_lead", villager) : line(Initiative.needsPrivacy(sheltered(villager)) && Initiative.needsPrivacy(sheltered(player)) ? "propose_open" : "propose", villager,
				Text.translatable("golfgti.act." + act));
		player.sendMessage(text.append(" ").append(button("accept", "/golfgti will accept", Formatting.GREEN)).append(" ").append(button("decline", "/golfgti will decline", Formatting.RED)), false);
	}

	/** An advance stands only so long; one that is not answered is let go with a short wait and no hard feelings. */
	private static void watchOffer(ServerPlayerEntity player, Offer offer, long now) {
		VillagerEntity villager = offer.villager;
		if (!villager.isAlive() || villager.isBaby() || villager.getWorld() != player.getWorld() || player.squaredDistanceTo(villager) > 48 * 48 || Holdup.cowed(villager)) {
			OFFERS.remove(player);
			return;
		}
		if (now >= offer.expires) {
			OFFERS.remove(player);
			VILLAGER_NEXT.put(villager, now + Initiative.IGNORED_WAIT);
			if (!offer.accepted) {
				return;
			}
			player.sendMessage(line("private_gave_up", villager), true);
			return;
		}
		if (offer.accepted && free(villager) && !Intimacy.busy(player) && sheltered(villager) && sheltered(player) && villager.squaredDistanceTo(player) < 64) {
			OFFERS.remove(player);
			begin(player, villager, offer.act);
		} else if (offer.accepted) {
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.6f, 2));
		}
	}

	private static void answer(ServerPlayerEntity player, boolean yes) {
		Offer offer = OFFERS.get(player);
		if (offer == null || offer.accepted) {
			player.sendMessage(Text.translatable("message.golfgti.will_nothing"), true);
			return;
		}
		VillagerEntity villager = offer.villager;
		long now = player.getServerWorld().getTime();
		if (!yes) {
			OFFERS.remove(player);
			VILLAGER_NEXT.put(villager, now + Initiative.DECLINED_WAIT);
			Courtship.like(villager, player, -1);
			villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 0.8f, villager.getSoundPitch());
			player.sendMessage(line("declined", villager), true);
			return;
		}
		Initiative.Gate gate = gate(player, villager);
		if (!Initiative.free(new Initiative.Gate(gate.adultRule(), gate.baby(), gate.alive(), gate.afraid(), gate.busy(), gate.asleep(), gate.trading(), gate.fighting(),
				gate.playerBusy(), gate.playerRiding(), gate.armed(), false)) || villager.squaredDistanceTo(player) > 20 * 20) {
			OFFERS.remove(player);
			player.sendMessage(Text.translatable("message.golfgti.will_busy", villager.getDisplayName()), true);
			return;
		}
		if (offer.lead) {
			OFFERS.remove(player);
			startLead(player, villager);
		} else if (sheltered(villager) && sheltered(player) && villager.squaredDistanceTo(player) < 64) {
			OFFERS.remove(player);
			begin(player, villager, offer.act);
		} else {
			offer.accepted = true;
			offer.expires = now + Initiative.PRIVATE_LIFE;
			player.sendMessage(line("private", villager), false);
		}
	}

	private static void begin(ServerPlayerEntity player, VillagerEntity villager, int act) {
		if (!adult(player.getServerWorld()) || Intimacy.busy(player) || Intimacy.busy(villager)) {
			return;
		}
		if (!Courtship.love(player, villager, plan(villager, player, act))) {
			player.sendMessage(Text.translatable("message.golfgti.will_not_now", villager.getDisplayName()), true);
		}
	}

	// ---------------------------------------------------------------- jealousy

	private static void jealousy(ServerWorld world, long now) {
		List<Intimacy.Sighting> seen = Intimacy.sightings(world);
		if (seen.isEmpty() || !adult(world)) {
			return;
		}
		for (Intimacy.Sighting sighting : seen) {
			ServerPlayerEntity player = sighting.his() instanceof ServerPlayerEntity p ? p : sighting.hers() instanceof ServerPlayerEntity p ? p : null;
			if (player == null) {
				continue;
			}
			LivingEntity other = sighting.his() == player ? sighting.hers() : sighting.his();
			for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, new net.minecraft.util.math.Box(sighting.at(), sighting.at()).expand(16),
					each -> each != other && Courtship.partner(each, player))) {
				if (!free(villager) || now - JEALOUS.getOrDefault(villager, -JEALOUS_WAIT) < JEALOUS_WAIT
						|| !Onlookers.sees(world, villager.getEyePos(), sighting.at().add(0, 1, 0))) {
					continue;
				}
				JEALOUS.put(villager, now);
				jealous(world, player, villager);
			}
		}
	}

	private static void jealous(ServerWorld world, ServerPlayerEntity player, VillagerEntity villager) {
		int bits = Person.bits(villager);
		Bond.Jealousy kind = Bond.jealousy(level(villager, player), Onlookers.temperament(bits), bits);
		if (kind == Bond.Jealousy.SHRUG) {
			return;
		}
		villager.getLookControl().lookAt(player, 60f, 60f);
		Courtship.like(villager, player, -Bond.likingLoss(kind));
		Play.trustBy(villager, player, -Bond.trustLoss(kind));
		if (Bond.hurtGain(kind) > 0) {
			remember(villager, player, memory(villager, player).hurtBy(Bond.hurtGain(kind), day(world)));
		}
		switch (kind) {
			case HURT -> {
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch() * 0.8f);
				player.sendMessage(line("jealous_hurt", villager), false);
			}
			case ANGRY -> {
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, villager.getX(), villager.getY() + 2.0, villager.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
				villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.7f, 3));
				player.sendMessage(line("jealous_angry", villager), false);
			}
			case TURNED_ON -> {
				Arousal.add(villager, 10);
				hearts(villager, 3);
				player.sendMessage(line("jealous_hot", villager), false);
			}
			default -> {
			}
		}
	}

	/** A gift or a kind word eases a hurt: time does the rest. */
	static void gifted(VillagerEntity villager, ServerPlayerEntity player, int worth) {
		mend(villager, player, worth * 3);
	}

	static void talked(VillagerEntity villager, ServerPlayerEntity player) {
		mend(villager, player, 20);
	}

	private static void mend(VillagerEntity villager, ServerPlayerEntity player, int amount) {
		int today = day(player.getServerWorld());
		Memory memory = memory(villager, player);
		if (memory.hurtAt(today) > 0) {
			remember(villager, player, memory.mended(amount, today));
			player.sendMessage(line(memory.hurtAt(today) - amount <= 0 ? "forgives" : "softens", villager), true);
		}
	}

	// ---------------------------------------------------------------- moving in and riding along

	/** The partner is asked to move in or out, ride along, or take the lead. */
	static void court(ServerPlayerEntity player, VillagerEntity villager, int action) {
		switch (action) {
			case Courtship.MOVE_IN -> moveIn(player, villager);
			case Courtship.RIDE -> {
				if (villager.hasAttached(RIDES)) {
					villager.removeAttached(RIDES);
					player.sendMessage(Text.translatable("message.golfgti.will_ride_off", villager.getDisplayName()), true);
				} else {
					villager.setAttached(RIDES, 1);
					villager.setAttached(Courtship.FOLLOWS, 1);
					player.sendMessage(Text.translatable("message.golfgti.will_ride_on", villager.getDisplayName()), true);
				}
			}
			case Courtship.LEAD -> askLead(player, villager);
			default -> {
			}
		}
	}

	private static void moveIn(ServerPlayerEntity player, VillagerEntity villager) {
		if (villager.hasAttached(HOME)) {
			villager.removeAttached(HOME);
			if (villager.getUuidAsString().equals(player.getAttached(LIVE_IN))) {
				player.removeAttached(LIVE_IN);
			}
			player.sendMessage(Text.translatable("message.golfgti.will_moved_out", villager.getDisplayName()), true);
			return;
		}
		ServerWorld world = player.getServerWorld();
		var bed = BlockPos.findClosest(player.getBlockPos(), 5, 3, pos -> world.getBlockState(pos).getBlock() instanceof BedBlock);
		if (bed.isEmpty()) {
			player.sendMessage(Text.translatable("message.golfgti.will_nobed"), true);
			return;
		}
		String before = player.getAttached(LIVE_IN);
		if (before != null && !before.equals(villager.getUuidAsString())) {
			for (VillagerEntity other : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(128), each -> each.getUuidAsString().equals(before))) {
				other.removeAttached(HOME);
			}
		}
		BlockPos at = bed.get();
		villager.setAttached(HOME, Bond.packHome(at.getX(), at.getY(), at.getZ(), world.getRegistryKey().getValue().toString()));
		villager.getBrain().remember(MemoryModuleType.HOME, GlobalPos.create(world.getRegistryKey(), at));
		player.setAttached(LIVE_IN, villager.getUuidAsString());
		hearts(villager, 6);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_CELEBRATE, 1f, villager.getSoundPitch());
		player.sendMessage(Text.translatable("message.golfgti.will_moved_in", villager.getDisplayName()), false);
	}


	/** A partner who has moved in goes home at night; one that no longer is the player's partner, or no longer the one who lives with them, does not. */
	private static void home(ServerWorld world, ServerPlayerEntity player, long now) {
		long time = world.getTimeOfDay() % 24000L;
		boolean night = time >= 12500L && time < 23000L;
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(48), each -> each.hasAttached(HOME) && Courtship.partner(each, player))) {
			if (!villager.getUuidAsString().equals(player.getAttached(LIVE_IN))) {
				villager.removeAttached(HOME);
				continue;
			}
			int[] spot = Bond.unpackHome(villager.getAttached(HOME), world.getRegistryKey().getValue().toString());
			BlockPos home = spot == null ? null : new BlockPos(spot[0], spot[1], spot[2]);
			if (home == null || !night || villager.getAttachedOrElse(Courtship.FOLLOWS, 0) != 0 || Direct.ordered(villager) || !free(villager) || villager.hasVehicle()
					|| villager.getBlockPos().getSquaredDistance(home) < 9) {
				continue;
			}
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(Vec3d.ofBottomCenter(home), 0.6f, 1));
		}
	}

	/** A partner told to ride along gets in when the player is in a car with a seat free, and out when they get out ({@link #tick}). */
	private static void ride(ServerPlayerEntity player) {
		if (!(player.getVehicle() instanceof GolfEntity car) || !car.getPassengerList().contains(player)) {
			return;
		}
		for (VillagerEntity villager : player.getServerWorld().getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(12),
				each -> each.hasAttached(RIDES) && Courtship.partner(each, player) && !each.hasVehicle())) {
			if (car.hasFreeSeat() && free(villager)) {
				villager.startRiding(car, true);
			}
		}
	}

	// ---------------------------------------------------------------- taking the lead

	private static void askLead(ServerPlayerEntity player, VillagerEntity villager) {
		ServerWorld world = player.getServerWorld();
		int bits = Person.bits(villager);
		long now = world.getTime();
		if (!adult(world)) {
			player.sendMessage(Text.translatable("message.golfgti.court_rule", villager.getDisplayName()), true);
		} else if (!Lead.willing(level(villager, player), Lead.dominant(bits), Play.trust(villager, player), Courtship.liking(villager, player), villager.isBaby(), Holdup.cowed(villager))) {
			player.sendMessage(Text.translatable("message.golfgti.will_lead_no", villager.getDisplayName()), true);
		} else if (Lead.pick(player.getAttachedOrElse(LIMITS, 0), Play.trust(villager, player), sheltered(player), Consent.bold(bits), -1, 0) < 0) {
			player.sendMessage(Text.translatable("message.golfgti.will_lead_limits", villager.getDisplayName()), true);
		} else if (!Initiative.free(gate(player, villager))) {
			player.sendMessage(Text.translatable("message.golfgti.will_busy", villager.getDisplayName()), true);
		} else {
			OFFERS.put(player, new Offer(villager, true, -1, now + Initiative.OFFER_LIFE));
			player.sendMessage(line("offer_lead", villager).append(" ").append(button("accept", "/golfgti will accept", Formatting.GREEN)).append(" ")
					.append(button("decline", "/golfgti will decline", Formatting.RED)), false);
		}
	}

	private static void startLead(ServerPlayerEntity player, VillagerEntity villager) {
		Led led = new Led(player, villager);
		led.nextAt = player.getServerWorld().getTime() + 40;
		LEADS.put(player, led);
		villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, villager.getSoundPitch());
		player.sendMessage(line("lead_start", villager), false);
	}

	private static void lead(Led led, long now) {
		ServerPlayerEntity player = led.player;
		VillagerEntity villager = led.villager;
		boolean fine = player.isAlive() && !player.isRemoved() && !player.isSpectator() && villager.isAlive() && !villager.isRemoved() && !villager.isBaby()
				&& adult(player.getServerWorld()) && villager.getWorld() == player.getWorld() && player.squaredDistanceTo(villager) <= 24 * 24 && !Holdup.cowed(villager);
		if (!fine) {
			finish(led, false);
			return;
		}
		if (led.kissing) {
			if (!Intimacy.busy(villager)) {
				led.kissing = false;
				led.nextAt = now + 100;
			}
			return;
		}
		if (Intimacy.busy(player) || Intimacy.busy(villager)) {
			return;
		}
		int trust = Play.trust(villager, player);
		if (led.kind < 0) {
			if (now < led.nextAt) {
				return;
			}
			int bits = Person.bits(villager);
			int kind = led.orders >= Lead.MAX_ORDERS || Lead.letRest(led.row) ? -1
					: Lead.pick(player.getAttachedOrElse(LIMITS, 0), trust, sheltered(player) && sheltered(villager), Consent.bold(bits), led.last, villager.getRandom().nextInt(64));
			if (kind < 0) {
				finish(led, true);
				return;
			}
			led.kind = kind;
			led.last = kind;
			led.given = now;
			led.held = 0;
			led.from = player.getPos();
			villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
			villager.getLookControl().lookAt(player, 60f, 60f);
			player.sendMessage(Text.translatable("message.golfgti.will_order_" + KINDS[kind], villager.getDisplayName()).append(" ")
					.append(button("not_that", "/golfgti will refuse", Formatting.GRAY)), false);
			return;
		}
		villager.getLookControl().lookAt(player, 60f, 60f);
		double apart = player.squaredDistanceTo(villager);
		if (led.kind == Lead.HOLD) {
			if (player.squaredDistanceTo(led.from) <= 0.6) {
				led.held += 10;
			} else {
				led.held = 0;
				led.from = player.getPos();
			}
		} else if (led.kind == Lead.KNEEL) {
			led.held = apart <= 9 && player.isSneaking() ? led.held + 10 : 0;
		}
		Lead.Result result = Lead.judge(led.kind, apart, led.held, (int) (now - led.given));
		if (result == Lead.Result.OBEYED && led.kind == Lead.KISS) {
			if (!Intimacy.begin(player, villager, List.of(Intimacy.kiss(70)), false, true, null)) {
				return;
			}
			led.kissing = true;
		}
		if (result != Lead.Result.PENDING) {
			settle(led, result, now);
		}
	}

	private static void settle(Led led, Lead.Result result, long now) {
		VillagerEntity villager = led.villager;
		Play.trustBy(villager, led.player, Lead.trustDelta(result));
		led.orders++;
		led.kind = -1;
		led.nextAt = now + 100;
		if (result == Lead.Result.OBEYED) {
			led.obeyed++;
			led.row = 0;
			Courtship.like(villager, led.player, Lead.OBEYED_LIKING);
			hearts(villager, 2);
			led.player.sendMessage(line("lead_praise", villager), true);
		} else {
			led.defied++;
			led.row++;
			led.player.sendMessage(line("lead_tease", villager), true);
		}
	}

	private static void finish(Led led, boolean aftercare) {
		if (LEADS.get(led.player) != led) {
			return;
		}
		LEADS.remove(led.player);
		VillagerEntity villager = led.villager;
		if (!aftercare || led.orders == 0) {
			if (led.player.isAlive()) {
				led.player.sendMessage(Text.translatable("message.golfgti.will_lead_over", villager.getDisplayName()), true);
			}
			return;
		}
		boolean well = Lead.wentWell(led.obeyed, led.defied);
		if (well) {
			Play.trustBy(villager, led.player, Lead.AFTERCARE_TRUST);
			hearts(villager, 5);
		}
		if (villager.getWorld() instanceof ServerWorld world) {
			remember(villager, led.player, memory(villager, led.player).after(well ? Memory.Outcome.GOOD : Memory.Outcome.NEUTRAL, day(world)));
		}
		led.player.sendMessage(Text.translatable("message.golfgti.will_lead_end_" + (well ? "good" : "plain"), villager.getDisplayName()), false);
	}

	/** The safeword: whoever leads stops at once, with no penalty, and what was on offer is withdrawn. True if the player was being led. */
	static boolean safeword(ServerPlayerEntity player) {
		OFFERS.remove(player);
		LivingEntity other = Intimacy.partnerOf(player);
		if (other instanceof VillagerEntity villager) {
			TALLIES.computeIfAbsent(villager, key -> new Tally()).safeword = true;
		}
		Led led = LEADS.remove(player);
		if (led == null) {
			return false;
		}
		led.villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, led.villager.getSoundPitch());
		player.sendMessage(Text.translatable("message.golfgti.will_lead_safeword", led.villager.getDisplayName()), false);
		return true;
	}

	static boolean leading(ServerPlayerEntity player) {
		return LEADS.containsKey(player);
	}

	// ---------------------------------------------------------------- commands

	static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		LiteralArgumentBuilder<ServerCommandSource> will = CommandManager.literal("will");
		will.then(CommandManager.literal("accept").executes(context -> {
			answer(context.getSource().getPlayerOrThrow(), true);
			return 1;
		}));
		will.then(CommandManager.literal("decline").executes(context -> {
			answer(context.getSource().getPlayerOrThrow(), false);
			return 1;
		}));
		will.then(CommandManager.literal("refuse").executes(context -> {
			ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
			Led led = LEADS.get(player);
			if (led != null && led.kind >= 0) {
				settle(led, Lead.Result.DEFIED, player.getServerWorld().getTime());
			}
			return 1;
		}));
		will.then(CommandManager.literal("stop").executes(context -> {
			Safeword.use(context.getSource().getPlayerOrThrow());
			return 1;
		}));
		will.then(CommandManager.literal("limits").executes(context -> {
			ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
			int mask = player.getAttachedOrElse(LIMITS, 0);
			for (int kind = 0; kind < Lead.KINDS; kind++) {
				player.sendMessage(Text.translatable("message.golfgti.will_limit_" + (Lead.allowed(mask, kind) ? "allowed" : "ruled_out"), Text.translatable("golfgti.lead." + KINDS[kind])), false);
			}
			return 1;
		}));
		LiteralArgumentBuilder<ServerCommandSource> limit = CommandManager.literal("limit");
		for (int kind = 0; kind < Lead.KINDS; kind++) {
			int each = kind;
			LiteralArgumentBuilder<ServerCommandSource> node = CommandManager.literal(KINDS[kind]);
			for (boolean allow : new boolean[] {true, false}) {
				node.then(CommandManager.literal(allow ? "allow" : "forbid").executes(context -> {
					ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
					player.setAttached(LIMITS, Lead.toggle(player.getAttachedOrElse(LIMITS, 0), each, allow));
					player.sendMessage(Text.translatable("message.golfgti.will_limit_" + (allow ? "allowed" : "ruled_out"), Text.translatable("golfgti.lead." + KINDS[each])), false);
					return 1;
				}));
			}
			limit.then(node);
		}
		will.then(limit);
		dispatcher.register(CommandManager.literal("golfgti").then(will));
	}
}
