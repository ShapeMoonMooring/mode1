package dev.golfgti.village;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.block.VillageDecorBlock;
import dev.golfgti.combat.Voice;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * The harder side of consensual play, inside a session of {@link Play}: tying the other to the bed frame, the cross or the
 * stocks, a blindfold, a gag, wax, clamps, a hold kept to a clock, and rough acts at the menu of positions. Each is a play with
 * a limit of the other's ({@link Consent}), asked of them first; none is applied to anyone who has not said yes in this
 * session. Everything is undone at once by the safeword, by the other's stop, on any harm, when trust or the time they bear runs
 * out, when the player is far off or gone, and with the end of the session: none of it is saved, so nobody is left tied.
 */
public final class Kink {
	/** What the player puts on the other, as bits ({@link Restraint#BLINDFOLD}, {@link Restraint#GAG}, {@link Restraint#CLAMPS}); shown, not saved. */
	public static final AttachmentType<Integer> GEAR = AttachmentRegistry.<Integer>builder().syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(GolfGti.id("gear"));
	/** How much candle wax is on the skin, 1 to 5, and when it last changed. */
	public static final AttachmentType<Integer> WAX = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(GolfGti.id("wax"));
	public static final AttachmentType<Long> WAXED_AT = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("waxed_at"));
	/** The rough act in the middle of being done, as its kind plus one; shown, not saved. */
	public static final AttachmentType<Integer> ROUGH = AttachmentRegistry.<Integer>builder().syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(GolfGti.id("rough"));

	public static final Item RESTRAINTS = Registry.register(Registries.ITEM, GolfGti.id("restraints"), new Item(new Item.Settings().maxCount(4)));
	public static final Item BLINDFOLD = Registry.register(Registries.ITEM, GolfGti.id("blindfold"), new Item(new Item.Settings().maxCount(4)));
	public static final Item GAG_ITEM = Registry.register(Registries.ITEM, GolfGti.id("gag"), new Item(new Item.Settings().maxCount(4)));
	public static final Item CLAMPS_ITEM = Registry.register(Registries.ITEM, GolfGti.id("clamps"), new Item(new Item.Settings().maxCount(4)));
	public static final Item CANDLE = Registry.register(Registries.ITEM, GolfGti.id("wax_candle"), new Item(new Item.Settings().maxCount(1).maxDamage(16)));

	private static AbstractBlock.Settings wood() {
		return AbstractBlock.Settings.create().strength(2.0f, 4.0f).sounds(BlockSoundGroup.WOOD).nonOpaque();
	}

	/** A cross of two beams stood against a plate, and a pair of boards with holes for the neck and wrists; boxes as the models have them. */
	public static final Block CROSS = Registry.register(Registries.BLOCK, GolfGti.id("st_andrews_cross"),
			new VillageDecorBlock(wood(), false, new double[][] {{0, 0, 5, 16, 24, 8}}));
	public static final Item CROSS_ITEM = Registry.register(Registries.ITEM, GolfGti.id("st_andrews_cross"), new BlockItem(CROSS, new Item.Settings()));
	public static final Block STOCKS = Registry.register(Registries.BLOCK, GolfGti.id("stocks"),
			new VillageDecorBlock(wood(), false, new double[][] {{0, 0, 5, 16, 22, 9}}));
	public static final Item STOCKS_ITEM = Registry.register(Registries.ITEM, GolfGti.id("stocks"), new BlockItem(STOCKS, new Item.Settings()));

	private static final int[] GEAR_PLAY = {Consent.BLIND, Consent.GAG, Consent.CLAMP};
	private static final int[] GEAR_BIT = {Restraint.BLINDFOLD, Restraint.GAG, Restraint.CLAMPS};
	private static final Item[] GEAR_ITEM = {BLINDFOLD, GAG_ITEM, CLAMPS_ITEM};
	private static final String[] GEAR_KEY = {"blind", "gag", "clamps"};

	/** One partner's restraints in a session: who, what they are tied to, and since when. */
	private static final class Rig {
		final ServerPlayerEntity player;
		final LivingEntity partner;
		int kind;
		BlockPos block;
		long boundAt;
		final long[] gearAt = new long[3];
		int edges;
		boolean damaged;

		Rig(ServerPlayerEntity player, LivingEntity partner) {
			this.player = player;
			this.partner = partner;
		}
	}

	/** A hold kept to a clock: when it began, what it is to come to and where it is called. */
	private record Edge(long start, int target, int limit, int attitude) {
	}

	/** A rough act under way: who does it, its kind, when it began. */
	private static final class Roughing {
		final ServerPlayerEntity player;
		final VillagerEntity villager;
		final int kind;
		final long start;
		boolean damaged;

		Roughing(ServerPlayerEntity player, VillagerEntity villager, int kind, long start) {
			this.player = player;
			this.villager = villager;
			this.kind = kind;
			this.start = start;
		}
	}

	private static final Map<LivingEntity, Rig> RIGS = new IdentityHashMap<>();
	private static final Map<ServerPlayerEntity, Edge> EDGES = new IdentityHashMap<>();
	private static final Map<VillagerEntity, Roughing> ROUGHINGS = new IdentityHashMap<>();

	private Kink() {
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, GolfGti.id("main"))).register(entries -> {
			entries.add(RESTRAINTS);
			entries.add(BLINDFOLD);
			entries.add(GAG_ITEM);
			entries.add(CLAMPS_ITEM);
			entries.add(CANDLE);
			entries.add(CROSS_ITEM);
			entries.add(STOCKS_ITEM);
		});
		ServerTickEvents.END_WORLD_TICK.register(Kink::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			for (Rig rig : new ArrayList<>(RIGS.values())) {
				if (rig.player == handler.player) {
					release(rig, Restraint.Release.OFFLINE);
				}
			}
			EDGES.remove(handler.player);
			ROUGHINGS.values().removeIf(each -> each.player == handler.player);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken <= 0f) {
				return;
			}
			Rig rig = RIGS.get(entity);
			if (rig == null && entity instanceof ServerPlayerEntity player) {
				rig = RIGS.values().stream().filter(each -> each.player == player).findFirst().orElse(null);
			}
			if (rig != null) {
				rig.damaged = true;
			}
			if (entity instanceof VillagerEntity villager && ROUGHINGS.containsKey(villager)) {
				ROUGHINGS.get(villager).damaged = true;
			}
		});
	}

	// ---------------------------------------------------------------- what is true of a partner

	public static boolean bound(LivingEntity partner) {
		Rig rig = RIGS.get(partner);
		return rig != null && rig.kind != Restraint.NONE;
	}

	/** Tied to the cross or the stocks: nothing else may be asked of them until they are let go. */
	static boolean holdsStill(LivingEntity partner) {
		Rig rig = RIGS.get(partner);
		return rig != null && Restraint.furniture(rig.kind);
	}

	public static boolean gagged(LivingEntity body) {
		return (body.getAttachedOrElse(GEAR, 0) & Restraint.GAG) != 0;
	}

	/** Held by another system (a rope, the boot of a car): never to be taken up here. */
	static boolean captive(LivingEntity body) {
		return body.hasAttached(dev.golfgti.entity.Drag.ROPED_TO) || dev.golfgti.crime.Captive.held(body);
	}

	private static boolean eligible(LivingEntity partner) {
		return partner.getWorld() instanceof ServerWorld world
				&& Restraint.eligible(partner.isBaby(), partner.isAlive(), Holdup.cowed(partner), captive(partner), world.getGameRules().getBoolean(Village.ADULT_RULE));
	}

	/** The state flags of the menu: what is on the partner, and what the player holds to put on. */
	static int flags(ServerPlayerEntity player, LivingEntity partner) {
		int gear = partner.getAttachedOrElse(GEAR, 0);
		return (bound(partner) ? dev.golfgti.net.PlayStatePayload.BOUND : 0) | ((gear & Restraint.BLINDFOLD) != 0 ? dev.golfgti.net.PlayStatePayload.BLINDED : 0)
				| ((gear & Restraint.GAG) != 0 ? dev.golfgti.net.PlayStatePayload.GAGGED : 0) | ((gear & Restraint.CLAMPS) != 0 ? dev.golfgti.net.PlayStatePayload.CLAMPED : 0)
				| (partner.getAttachedOrElse(WAX, 0) > 0 ? dev.golfgti.net.PlayStatePayload.WAXED : 0) | (has(player, BLINDFOLD) ? dev.golfgti.net.PlayStatePayload.HAS_BLIND : 0)
				| (has(player, GAG_ITEM) ? dev.golfgti.net.PlayStatePayload.HAS_GAG : 0) | (has(player, CLAMPS_ITEM) ? dev.golfgti.net.PlayStatePayload.HAS_CLAMPS : 0)
				| (has(player, CANDLE) ? dev.golfgti.net.PlayStatePayload.HAS_CANDLE : 0);
	}

	private static boolean has(ServerPlayerEntity player, Item item) {
		return player.getAbilities().creativeMode || player.getInventory().count(item) > 0;
	}

	private static void take(ServerPlayerEntity player, Item item) {
		if (!player.getAbilities().creativeMode) {
			player.getInventory().remove(stack -> stack.isOf(item), 1, player.playerScreenHandler.getCraftingInput());
		}
	}

	private static void giveBack(Rig rig, Item item) {
		if (rig.player.getAbilities().creativeMode) {
			return;
		}
		if (rig.player.isRemoved()) {
			rig.partner.dropStack(new ItemStack(item));
		} else {
			rig.player.getInventory().offerOrDrop(new ItemStack(item));
		}
	}

	private static void say(ServerPlayerEntity player, LivingEntity partner, String key) {
		player.sendMessage(Text.translatable("message.golfgti." + key, partner.getDisplayName()), true);
	}

	private static Rig rig(ServerPlayerEntity player, LivingEntity partner) {
		return RIGS.computeIfAbsent(partner, key -> new Rig(player, partner));
	}

	/** A cry from one who may be gagged: through a gag it is only a muffled sound. */
	private static void voice(LivingEntity partner, Voice.Cry cry, float volume, int cooldown) {
		if (gagged(partner)) {
			Voice.cry(partner, Voice.Cry.GRUNT, volume * 0.5f, cooldown);
		} else {
			Voice.cry(partner, cry, volume, cooldown);
		}
	}

	private static void hearts(LivingEntity partner, int count) {
		if (partner.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, partner.getX(), partner.getY() + 1.9, partner.getZ(), count, 0.3, 0.2, 0.3, 0.0);
		}
	}

	/** What the play brings: the partner's reaction by how they take it, and the arousal of both. */
	private static void reacted(ServerPlayerEntity player, LivingEntity partner, int play, int gain) {
		int attitude = Play.attitudeNow(partner, player, play);
		Arousal.add(partner, attitude == Consent.ENJOYS ? gain : gain / 3);
		if (attitude == Consent.ENJOYS) {
			voice(partner, Voice.Cry.GASP, 0.5f, 30);
			hearts(partner, 2);
		} else {
			voice(partner, Voice.Cry.GRUNT, 0.4f, 30);
		}
	}

	// ---------------------------------------------------------------- tying

	/** The cross or the stocks nearest to the player that nobody is tied to. */
	private static BlockPos furniture(ServerWorld world, BlockPos around) {
		return BlockPos.findClosest(around, 4, 2, pos -> {
			BlockState state = world.getBlockState(pos);
			return (state.isOf(CROSS) || state.isOf(STOCKS)) && RIGS.values().stream().noneMatch(rig -> pos.equals(rig.block));
		}).orElse(null);
	}

	/** Ties the partner to the nearest furniture, or to the bed frame where the session is on a bed and the player has restraints. */
	static void bind(ServerPlayerEntity player, LivingEntity partner) {
		if (bound(partner)) {
			say(player, partner, "kink_already");
			return;
		}
		if (!eligible(partner)) {
			say(player, partner, "play_afraid");
			return;
		}
		ServerWorld world = player.getServerWorld();
		BlockPos block = furniture(world, player.getBlockPos());
		int kind;
		Vec3d at = Vec3d.ZERO;
		float yaw = 0f;
		if (block != null) {
			BlockState state = world.getBlockState(block);
			kind = state.isOf(CROSS) ? Restraint.CROSS : Restraint.STOCKS;
			Direction front = state.get(HorizontalFacingBlock.FACING);
			Restraint.Spot spot = Restraint.anchor(block.getX() + 0.5, block.getZ() + 0.5, front.getOffsetX(), front.getOffsetZ());
			at = new Vec3d(spot.x(), block.getY(), spot.z());
			yaw = spot.yaw();
		} else if (Intimacy.onBed(player)) {
			kind = Restraint.BED;
			if (!has(player, RESTRAINTS)) {
				say(player, partner, "kink_no_restraints");
				return;
			}
		} else {
			say(player, partner, "kink_bind_none");
			return;
		}
		if (!Play.allow(player, Consent.BOND)) {
			return;
		}
		if (!Intimacy.bind(player, partner, kind, at, yaw)) {
			say(player, partner, "play_notnow");
			return;
		}
		Rig rig = rig(player, partner);
		rig.kind = kind;
		rig.block = block;
		rig.boundAt = world.getTime();
		if (kind == Restraint.BED) {
			take(player, RESTRAINTS);
		}
		player.sendMessage(Text.translatable("message.golfgti.kink_tied_" + kind, partner.getDisplayName()), true);
		world.playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.PLAYERS, 0.8f, 1.0f);
		reacted(player, partner, Consent.BOND, 6);
	}

	/** Lets the partner go, whenever the player wishes. */
	static void unbind(ServerPlayerEntity player, LivingEntity partner) {
		Rig rig = RIGS.get(partner);
		if (rig == null || rig.kind == Restraint.NONE) {
			say(player, partner, "kink_not_tied");
			return;
		}
		free(rig);
		say(player, partner, "kink_untied");
	}

	private static void free(Rig rig) {
		if (rig.kind == Restraint.BED) {
			giveBack(rig, RESTRAINTS);
		}
		boolean was = rig.kind != Restraint.NONE;
		rig.kind = Restraint.NONE;
		rig.block = null;
		if (was) {
			Intimacy.unbind(rig.player, rig.partner);
		}
	}

	// ---------------------------------------------------------------- gear

	static void gear(ServerPlayerEntity player, LivingEntity partner, int which) {
		int bit = GEAR_BIT[which];
		int now = partner.getAttachedOrElse(GEAR, 0);
		Rig rig = rig(player, partner);
		if ((now & bit) != 0) {
			strip(rig, which);
			say(player, partner, "kink_off_" + GEAR_KEY[which]);
			return;
		}
		if (!has(player, GEAR_ITEM[which])) {
			say(player, partner, "kink_noitem");
			return;
		}
		if (!eligible(partner)) {
			say(player, partner, "play_afraid");
			return;
		}
		if (which == 2 && !Play.bare(partner)) {
			say(player, partner, "kink_clamps_dressed");
			return;
		}
		if (!Play.allow(player, GEAR_PLAY[which])) {
			return;
		}
		take(player, GEAR_ITEM[which]);
		partner.setAttached(GEAR, now | bit);
		rig.gearAt[which] = partner.getWorld().getTime();
		say(player, partner, "kink_on_" + GEAR_KEY[which]);
		partner.getWorld().playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.ITEM_ARMOR_EQUIP_LEATHER.value(), SoundCategory.PLAYERS, 0.8f, 0.9f);
		reacted(player, partner, GEAR_PLAY[which], 4);
	}

	private static void strip(Rig rig, int which) {
		int now = rig.partner.getAttachedOrElse(GEAR, 0);
		if ((now & GEAR_BIT[which]) == 0) {
			return;
		}
		now &= ~GEAR_BIT[which];
		if (now == 0) {
			rig.partner.removeAttached(GEAR);
		} else {
			rig.partner.setAttached(GEAR, now);
		}
		giveBack(rig, GEAR_ITEM[which]);
	}

	// ---------------------------------------------------------------- wax

	static void wax(ServerPlayerEntity player, LivingEntity partner) {
		if (!eligible(partner)) {
			say(player, partner, "play_afraid");
			return;
		}
		ItemStack candle = player.getInventory().main.stream().filter(stack -> stack.isOf(CANDLE)).findFirst().orElse(null);
		if (candle == null && !player.getAbilities().creativeMode) {
			say(player, partner, "kink_noitem");
			return;
		}
		if (!Play.bare(partner)) {
			say(player, partner, "kink_wax_dressed");
			return;
		}
		if (!Play.allow(player, Consent.WAX)) {
			return;
		}
		long now = partner.getWorld().getTime();
		int level = Consent.markFaded(partner.getAttachedOrElse(WAX, 0), now - partner.getAttachedOrElse(WAXED_AT, now));
		partner.setAttached(WAX, Consent.markAfter(level));
		partner.setAttached(WAXED_AT, now);
		if (candle != null && !player.getAbilities().creativeMode) {
			candle.setDamage(candle.getDamage() + 1);
			if (candle.getDamage() >= candle.getMaxDamage()) {
				candle.decrement(1);
			}
		}
		if (partner.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.FLAME, partner.getX(), partner.getY() + 1.5, partner.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
			world.playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.BLOCK_CANDLE_AMBIENT, SoundCategory.PLAYERS, 0.8f, 1.2f);
		}
		say(player, partner, "kink_waxed");
		reacted(player, partner, Consent.WAX, 5);
	}

	/** Wax cools and flakes off: a level for each {@link Consent#MARK_STEP}, as a hand's marks do. */
	static void fade(LivingEntity body, long now) {
		int wax = body.getAttachedOrElse(WAX, 0);
		if (wax <= 0) {
			return;
		}
		int level = Consent.markFaded(wax, now - body.getAttachedOrElse(WAXED_AT, now));
		if (level == 0) {
			body.removeAttached(WAX);
		} else if (level != wax) {
			body.setAttached(WAX, level);
			body.setAttached(WAXED_AT, now);
		}
	}

	// ---------------------------------------------------------------- the hold against a clock

	/** Holds the end off for a time the partner is willing to be held back; the player sees the clock and lets go when it is up. */
	static void edge(ServerPlayerEntity player, LivingEntity partner) {
		if (Intimacy.edge(player) != 1) {
			say(player, partner, "play_deny_none");
			return;
		}
		Rig rig = rig(player, partner);
		int attitude = Play.attitudeNow(partner, player, Consent.EDGE);
		if (attitude != Consent.REFUSES && rig.edges >= Consent.denials(attitude)) {
			say(player, partner, "play_deny_enough");
			return;
		}
		if (!Play.allow(player, Consent.EDGE) || !Intimacy.hold(player)) {
			return;
		}
		int target = Edging.target(attitude, Play.trust(partner, player));
		rig.edges++;
		EDGES.put(player, new Edge(partner.getWorld().getTime(), target, Edging.limit(target), attitude));
		player.sendMessage(Text.translatable("message.golfgti.kink_edge_start", partner.getDisplayName(), Edging.clock(target)), true);
		voice(partner, Voice.Cry.WHIMPER, 0.7f, 20);
	}

	/** The hold ends, by the player's hand or by the partner's call: what it comes to is paid out in arousal, trust and memory. */
	static void edgeEnds(ServerPlayerEntity player, LivingEntity partner) {
		Edge edge = EDGES.remove(player);
		if (edge == null) {
			return;
		}
		int held = (int) (partner.getWorld().getTime() - edge.start());
		Edging.Outcome outcome = Edging.outcome(held, edge.target(), edge.limit());
		Arousal.add(player, Edging.arousal(outcome, edge.attitude()));
		Arousal.add(partner, Edging.arousal(outcome, edge.attitude()));
		int trust = Edging.trustDelta(outcome, edge.attitude());
		if (trust != 0) {
			Play.trustBy(partner, player, trust);
		}
		if (Edging.satisfying(outcome) && partner instanceof VillagerEntity villager) {
			Will.pleased(villager);
		}
		player.sendMessage(Text.translatable("message.golfgti.kink_edge_" + outcome.name().toLowerCase(), partner.getDisplayName(), Edging.clock(held)), false);
		if (outcome == Edging.Outcome.SUCCESS) {
			hearts(partner, 5);
		}
	}

	// ---------------------------------------------------------------- rough acts

	/** The player asks for a rough act in the scene they are in: the villager's taste, bond and trust decide. */
	static void rough(ServerPlayerEntity player, int kind) {
		LivingEntity other = Intimacy.roughPartner(player);
		if (other == null) {
			return;
		}
		if (!(other instanceof VillagerEntity villager) || villager.isBaby() || !villager.isAlive() || !player.getServerWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			player.sendMessage(Text.translatable("message.golfgti.rough_not_her"), true);
			return;
		}
		if (Holdup.cowed(villager) || captive(villager)) {
			return;
		}
		int taste = Taste.rough(Person.bits(villager), kind);
		Rough.Verdict verdict = Rough.decide(kind, taste, Will.level(villager, player), Play.trust(villager, player), Will.roughPressed(villager), Will.roughDone(villager), villager.isBaby());
		switch (verdict) {
			case LOCKED -> say(player, villager, "rough_locked");
			case NOT_YET -> say(player, villager, "rough_notyet");
			case ENOUGH -> say(player, villager, "rough_enough");
			case DECLINES -> {
				Will.roughDeclined(villager);
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
				player.sendMessage(Text.translatable("message.golfgti.rough_refuse_" + kind, villager.getDisplayName()), true);
			}
			case STOPS -> Will.roughStops(player, villager);
			default -> {
				if (kind == Taste.CHOKE && (villager.getAttachedOrElse(GEAR, 0) != 0 || bound(villager) || ROUGHINGS.containsKey(villager))) {
					say(player, villager, "rough_choke_mix");
					return;
				}
				if (ROUGHINGS.containsKey(villager)) {
					return;
				}
				roughNow(player, villager, kind, taste);
			}
		}
	}

	private static void roughNow(ServerPlayerEntity player, VillagerEntity villager, int kind, int taste) {
		ServerWorld world = player.getServerWorld();
		villager.setAttached(ROUGH, kind + 1);
		ROUGHINGS.put(villager, new Roughing(player, villager, kind, world.getTime()));
		Will.roughTaken(villager, taste == Taste.LIKES);
		Arousal.add(villager, Rough.arousal(kind, taste));
		Arousal.add(player, 2);
		boolean woman = Person.female(villager);
		if (kind == Taste.SLAP) {
			world.playSound(null, villager.getX(), villager.getY() + 0.9, villager.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, SoundCategory.PLAYERS, 0.9f, 1.4f);
		}
		if (taste == Taste.LIKES) {
			world.playSound(null, villager.getX(), villager.getY() + 1.2, villager.getZ(), woman ? GolfGti.LOVE_MOAN_F : GolfGti.LOVE_MOAN_M, SoundCategory.PLAYERS, 0.8f, 1.1f);
			Courtship.like(villager, player, Rough.liking(taste));
			Play.trustBy(villager, player, Rough.trust(taste));
			hearts(villager, 3);
		} else {
			Voice.cry(villager, kind == Taste.CHOKE ? Voice.Cry.GASP : Voice.Cry.GRUNT, 0.5f, 20);
		}
		player.sendMessage(Text.translatable("message.golfgti.rough_" + kind + (taste == Taste.LIKES ? "_likes" : "_ok"), villager.getDisplayName()), true);
	}

	/** Ends every rough act this player is doing. */
	private static void easeOff(ServerPlayerEntity player) {
		ROUGHINGS.values().removeIf(each -> {
			if (each.player != player) {
				return false;
			}
			each.villager.removeAttached(ROUGH);
			return true;
		});
	}

	// ---------------------------------------------------------------- letting go

	/** The word: everything is undone at this moment, and nothing is held against the player. */
	static void safeword(ServerPlayerEntity player) {
		for (Rig rig : new ArrayList<>(RIGS.values())) {
			if (rig.player == player) {
				release(rig, Restraint.Release.SAFEWORD);
			}
		}
		EDGES.remove(player);
		easeOff(player);
	}

	/** Everything off the partner, for this reason, and the player told why. Nothing is left on. */
	private static void release(Rig rig, Restraint.Release reason) {
		LivingEntity partner = rig.partner;
		for (int which = 0; which < GEAR_BIT.length; which++) {
			strip(rig, which);
		}
		partner.removeAttached(GEAR);
		free(rig);
		RIGS.remove(partner, rig);
		if (reason != Restraint.Release.NONE && reason != Restraint.Release.OFFLINE && !rig.player.isRemoved()) {
			rig.player.sendMessage(Text.translatable("message.golfgti.kink_release_" + reason.name().toLowerCase(), partner.getDisplayName()), false);
		}
	}

	/** A body leaves the scene it was in: whatever was on it comes off. */
	static void sceneEnded(LivingEntity his, LivingEntity hers) {
		for (LivingEntity body : new LivingEntity[] {his, hers}) {
			Rig rig = RIGS.get(body);
			if (rig != null) {
				release(rig, Restraint.Release.NONE);
			}
			body.removeAttached(GEAR);
			if (body instanceof VillagerEntity villager && ROUGHINGS.remove(villager) != null) {
				villager.removeAttached(ROUGH);
			}
			if (body instanceof ServerPlayerEntity player) {
				EDGES.remove(player);
			}
		}
	}

	/** The partner calls it. A gagged one taps out and drops a token, which is the same as the word and as final. */
	static void signal(ServerPlayerEntity player, LivingEntity partner, String line) {
		if (Restraint.signal(partner.getAttachedOrElse(GEAR, 0)) == Restraint.Signal.TAP) {
			tap(partner);
		}
		Play.partnerStops(player, 0, line);
	}

	/** The nonverbal signal: three knocks and a token dropped where they stand. */
	static void tap(LivingEntity partner) {
		partner.getWorld().playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.BLOCK_WOOD_HIT, SoundCategory.PLAYERS, 1.2f, 1.0f);
		partner.getWorld().playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.BLOCK_WOOD_HIT, SoundCategory.PLAYERS, 1.2f, 1.2f);
		partner.getWorld().playSound(null, partner.getX(), partner.getY() + 1.0, partner.getZ(), SoundEvents.BLOCK_WOOD_HIT, SoundCategory.PLAYERS, 1.2f, 1.4f);
		partner.dropStack(new ItemStack(Items.STICK));
	}

	// ---------------------------------------------------------------- time

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (!ROUGHINGS.isEmpty()) {
			ROUGHINGS.values().removeIf(each -> {
				if (each.villager.getWorld() != world) {
					return false;
				}
				int age = (int) (now - each.start);
				boolean over = each.kind == Taste.CHOKE ? Rough.chokeReleased(age, each.damaged, false, each.player.isSneaking() || each.villager.isSneaking())
						: age >= Rough.ticks(each.kind) || each.damaged;
				if (over || !each.villager.isAlive() || !Intimacy.busy(each.villager)) {
					each.villager.removeAttached(ROUGH);
				}
				return over || !each.villager.isAlive() || !Intimacy.busy(each.villager);
			});
		}
		if (now % 20 == 11) {
			for (Rig rig : new ArrayList<>(RIGS.values())) {
				if (rig.player.getWorld() == world && Intimacy.playPartner(rig.player) != rig.partner) {
					release(rig, Restraint.Release.NONE);
				}
			}
		}
	}

	/** Every half second of a session: the hold's clock is shown, and each limit, each bar of trust and the distance are checked. */
	static void session(ServerPlayerEntity player, LivingEntity partner) {
		long now = partner.getWorld().getTime();
		Edge edge = EDGES.get(player);
		if (edge != null) {
			if (Intimacy.edge(player) != 2) {
				edgeEnds(player, partner);
			} else {
				int held = (int) (now - edge.start());
				if (held > edge.limit()) {
					Intimacy.release(player);
					edgeEnds(player, partner);
					voice(partner, Voice.Cry.GASP, 0.6f, 20);
				} else {
					player.sendMessage(Text.translatable("message.golfgti.kink_edge_clock", Edging.clock(held), Edging.clock(edge.target()), held >= edge.target()
							? Text.translatable("message.golfgti.kink_edge_ready") : Text.empty()), true);
				}
			}
		}
		Rig rig = RIGS.get(partner);
		if (rig == null) {
			return;
		}
		int gear = partner.getAttachedOrElse(GEAR, 0);
		if (rig.kind == Restraint.NONE && gear == 0) {
			RIGS.remove(partner, rig);
			return;
		}
		int trust = Play.trust(partner, player);
		boolean gone = rig.kind == Restraint.CROSS && !partner.getWorld().getBlockState(rig.block).isOf(CROSS)
				|| rig.kind == Restraint.STOCKS && !partner.getWorld().getBlockState(rig.block).isOf(STOCKS)
				|| rig.kind == Restraint.BED && !Intimacy.tied(partner);
		Restraint.Release why = Restraint.release(new Restraint.State(false, false, false, trust, 0, partner.squaredDistanceTo(player), rig.damaged, player.isRemoved(),
				Holdup.cowed(partner) || captive(partner), gone, 0, 0));
		if (why != Restraint.Release.NONE) {
			release(rig, why);
			if (why == Restraint.Release.DAMAGE || why == Restraint.Release.AFRAID) {
				Play.partnerStops(player, 0, "kink_stop_" + why.name().toLowerCase());
			}
			return;
		}
		// What each has been on for against what they bear and what trust it needs: the partner's call is a signal
		if (rig.kind != Restraint.NONE && over(partner, player, rig.boundAt, Consent.BOND, trust, now)) {
			signal(player, partner, "kink_stop_time");
			return;
		}
		for (int which = 0; which < GEAR_BIT.length; which++) {
			if ((gear & GEAR_BIT[which]) != 0 && over(partner, player, rig.gearAt[which], GEAR_PLAY[which], trust, now)) {
				signal(player, partner, "kink_stop_time");
				return;
			}
		}
		if ((gear & Restraint.CLAMPS) != 0 && now % 100 < 10 && Play.attitudeNow(partner, player, Consent.CLAMP) == Consent.ENJOYS) {
			Arousal.add(partner, 1);
		}
	}

	/** Whether one thing on the partner has gone on for their limit, or their trust no longer allows it. */
	private static boolean over(LivingEntity partner, ServerPlayerEntity player, long since, int play, int trust, long now) {
		int attitude = Play.attitudeNow(partner, player, play);
		Restraint.Release why = Restraint.release(new Restraint.State(false, false, false, trust, Consent.needs(play), 0, false, false, false, false, now - since,
				Restraint.limitTicks(play, attitude)));
		return why == Restraint.Release.TRUST || why == Restraint.Release.TIME;
	}
}
