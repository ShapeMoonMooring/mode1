package dev.golfgti.village;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Voice;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.net.PlayChoicePayload;
import dev.golfgti.net.PlayStartPayload;
import dev.golfgti.net.PlayStatePayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/**
 * Consensual play between grown people, in a session the player is offered and the other agrees to: orders, a collar and a
 * leash, a hand with its marks, words on the skin, begging, and holding back the end. The other has the trait or does not; has a
 * limit for each play ({@link Consent}); has a trust in the player that gates how far it goes; and may stop it, as the player may
 * with the safeword. Nothing here is applied to a character who has not agreed in this session.
 */
public final class Play {
	/** Trust and what the player has learned of the limits, under the player's id, on the character. */
	public static final AttachmentType<Map<String, Integer>> TRUST = AttachmentRegistry.<Map<String, Integer>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).buildAndRegister(GolfGti.id("trust"));
	public static final AttachmentType<Map<String, Integer>> KNOWN = AttachmentRegistry.<Map<String, Integer>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).buildAndRegister(GolfGti.id("limits_known"));
	/** 1 on one who wears a collar. */
	public static final AttachmentType<Integer> COLLAR = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("collar"));
	/** How red the buttocks are, 1 to 5, and when it last changed. */
	public static final AttachmentType<Integer> MARK = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("marks"));
	public static final AttachmentType<Long> MARKED_AT = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("marked_at"));
	/** What is written on the skin: one character for each place, a digit for the phrase or '-'. */
	public static final AttachmentType<String> WRITING = AttachmentRegistry.<String>builder().persistent(Codec.STRING)
			.syncWith(PacketCodecs.STRING, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("writing"));
	public static final AttachmentType<Long> WRITTEN_AT = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("written_at"));
	/** The id of the player who holds the leash. */
	public static final AttachmentType<String> LEASH = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("leash"));
	/** On a player in a session: the id of the other, for the menu. */
	public static final AttachmentType<Integer> WITH = AttachmentRegistry.<Integer>builder().syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all())
			.buildAndRegister(GolfGti.id("playing_with"));

	public static final String[] PHRASES = {"MINE", "GOOD", "OWNED", "PLEASE", "LOVED", "NAUGHTY"};
	/** Chest, belly, back, buttocks, thigh. */
	public static final int PLACES = 5;

	public static final int ASK = 0, ORDER = 1, COLLAR_TOGGLE = 2, SPANK_ACT = 3, WRITE_ACT = 4, WASH = 5, BEG_ACT = 6, ANSWER = 7, DENY_ACT = 8, GRANT = 9, FINISH = 10,
			BIND = 11, UNBIND = 12, BLIND_ACT = 13, GAG_ACT = 14, WAX_ACT = 15, CLAMP_ACT = 16, EDGE_ACT = 17;
	/** What she may ask for, in {@link PlayStatePayload#ASK}: 0 nothing. */
	public static final int ASKS_SPANK = 1, ASKS_CRAWL = 2, ASKS_PRESENT = 3, ASKS_CLIMAX = 4;

	private static final int ASK_EVERY = 900;
	private static final Map<ServerPlayerEntity, Session> SESSIONS = new IdentityHashMap<>();

	private static final class Session {
		final ServerPlayerEntity player;
		final LivingEntity partner;
		final int[] refused = new int[Consent.PLAYS];
		int tolerated;
		int denied;
		int ask;
		int sinceAsk;
		boolean safeword;
		boolean stopped;
		boolean begged;
		boolean pleaded;
		boolean paid;
		long lastHit;
		Runnable done;
		int[] last;

		Session(ServerPlayerEntity player, LivingEntity partner) {
			this.player = player;
			this.partner = partner;
		}
	}

	private Play() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(PlayChoicePayload.ID, PlayChoicePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PlayStartPayload.ID, PlayStartPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PlayStatePayload.ID, PlayStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PlayChoicePayload.ID, (payload, context) -> act(context.player(), payload.action(), payload.arg()));
		ServerPlayNetworking.registerGlobalReceiver(PlayStartPayload.ID, (payload, context) -> offer(context.player(), payload.target()));
		ServerTickEvents.END_WORLD_TICK.register(Play::tick);
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			Session session = player instanceof ServerPlayerEntity server ? SESSIONS.get(server) : null;
			if (session == null || entity != session.partner) {
				return ActionResult.PASS;
			}
			// Inside a session nobody is struck: an open hand on one bent over is the play, anything else is nothing
			if (hand == Hand.MAIN_HAND && session.player.getMainHandStack().isEmpty()) {
				spank(session);
			}
			return ActionResult.SUCCESS;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && source.getAttacker() instanceof ServerPlayerEntity player) {
				Session session = SESSIONS.get(player);
				if (session != null && session.partner == entity) {
					stop(session, 2 * Consent.PUSHED, "play_stop_hurt");
				}
			}
		});
	}

	// ---------------------------------------------------------------- what is known of a character

	public static int trust(LivingEntity character, PlayerEntity player) {
		return character.getAttachedOrElse(TRUST, Map.<String, Integer>of()).getOrDefault(player.getUuidAsString(), Consent.START_TRUST);
	}

	/** Whether the player has been somewhere with this character before: a regular. */
	public static boolean acquainted(LivingEntity character, PlayerEntity player) {
		return character.getAttachedOrElse(TRUST, Map.<String, Integer>of()).containsKey(player.getUuidAsString());
	}

	public static void trustBy(LivingEntity character, PlayerEntity player, int delta) {
		Map<String, Integer> all = new HashMap<>(character.getAttachedOrElse(TRUST, Map.of()));
		all.put(player.getUuidAsString(), Consent.clamp(trust(character, player) + delta));
		character.setAttached(TRUST, all);
	}

	private static int known(LivingEntity character, PlayerEntity player) {
		return character.getAttachedOrElse(KNOWN, Map.<String, Integer>of()).getOrDefault(player.getUuidAsString(), 0);
	}

	private static void learn(LivingEntity character, PlayerEntity player, int play) {
		Map<String, Integer> all = new HashMap<>(character.getAttachedOrElse(KNOWN, Map.of()));
		all.put(player.getUuidAsString(), known(character, player) | 1 << play);
		character.setAttached(KNOWN, all);
	}

	public static boolean submissive(LivingEntity character) {
		return Consent.trait(Person.bits(character));
	}

	private static int attitude(LivingEntity character, int play) {
		return Consent.attitude(Person.bits(character), play);
	}

	/** What a play is to this character at the trust they now have in the player: a limit may be softened by full trust, never forced. */
	static int attitudeNow(LivingEntity character, PlayerEntity player, int play) {
		return Consent.attitudeAt(Person.bits(character), play, trust(character, player));
	}

	/** Whether the character in the player's session allows this play: it asks, and a no is a no (declined once, a second time ends it). */
	static boolean allow(ServerPlayerEntity player, int play) {
		Session session = SESSIONS.get(player);
		return session != null && live(session) && attempt(session, play);
	}

	/** The one the player is at play with calls a stop, for the line given: all of it ends at once. */
	static void partnerStops(ServerPlayerEntity player, int delta, String line) {
		Session session = SESSIONS.get(player);
		if (session != null) {
			stop(session, delta, line);
		}
	}

	public static int[] words(String written) {
		int[] words = new int[PLACES];
		for (int i = 0; i < PLACES; i++) {
			char c = written != null && i < written.length() ? written.charAt(i) : '-';
			words[i] = c >= '0' && c < '0' + PHRASES.length ? c - '0' : -1;
		}
		return words;
	}

	/** Whether the skin is bare, as what is on it is seen. */
	public static boolean bare(LivingEntity body) {
		return body instanceof DancerEntity dancer ? dancer.costume() == DancerEntity.NUDE : Holdup.bare(body);
	}

	private static void say(ServerPlayerEntity player, LivingEntity character, String key) {
		player.sendMessage(Text.translatable("message.golfgti." + key, character.getDisplayName()), true);
	}

	// ---------------------------------------------------------------- beginning

	/** The subject is raised with someone who does not have the trait: a polite no, and nothing begins. */
	public static void decline(ServerPlayerEntity player, LivingEntity character) {
		character.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, 1f);
		say(player, character, "play_declined");
	}

	/** The player offers this character a session, by whichever menu is theirs. */
	private static void offer(ServerPlayerEntity player, int target) {
		if (player.isSpectator()) {
			return;
		}
		if (player.getWorld().getEntityById(target) instanceof VillagerEntity villager) {
			// Villagers are offered through the courtship menu, which knows their liking
			player.sendMessage(Text.translatable("message.golfgti.play_menu", villager.getDisplayName()), true);
		} else if (player.getWorld().getEntityById(target) instanceof DancerEntity dancer && !(dancer instanceof StreetwalkerEntity)) {
			dancer.play(player);
		}
	}

	/**
	 * The session itself, once the way in has seen to what it asks (a liking, a price): the character must be grown, unafraid, in
	 * private, trust the player enough, and have the trait. {@code done} runs when it is over.
	 */
	public static boolean invite(ServerPlayerEntity player, LivingEntity character, Runnable done) {
		if (player.isSpectator()) {
			return false;
		}
		if (!player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			say(player, character, "court_rule");
			return false;
		}
		if (character.isBaby() || !character.isAlive()) {
			say(player, character, "play_adults");
			return false;
		}
		Item held = player.getMainHandStack().getItem();
		if (Holdup.cowed(character) || Kink.captive(character) || held instanceof ShotgunItem || held instanceof WeaponItem) {
			say(player, character, "play_afraid");
			return false;
		}
		if (!submissive(character)) {
			decline(player, character);
			return false;
		}
		if (trust(character, player) < Consent.START_MIN) {
			say(player, character, "play_distrust");
			return false;
		}
		if (character.getWorld().isSkyVisible(character.getBlockPos().up()) || player.getWorld().isSkyVisible(player.getBlockPos().up())) {
			say(player, character, "play_public");
			return false;
		}
		if (Intimacy.busy(player) || Intimacy.busy(character)) {
			say(player, character, "dancer_busy");
			return false;
		}
		Session session = new Session(player, character);
		session.done = done;
		if (!Intimacy.beginPlay(player, character, whole -> over(session))) {
			return false;
		}
		SESSIONS.put(player, session);
		player.setAttached(WITH, character.getId());
		say(player, character, "play_yes");
		character.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, 1f);
		send(session);
		return true;
	}

	/** A blow aimed at the one the player is at play with: a bare hand is the play, anything else ends it. False for anyone else. */
	public static boolean struck(ServerPlayerEntity player, LivingEntity body) {
		Session session = SESSIONS.get(player);
		if (session == null || session.partner != body) {
			return false;
		}
		if (player.getMainHandStack().isEmpty()) {
			spank(session);
		} else {
			stop(session, 2 * Consent.PUSHED, "play_stop_hurt");
		}
		return true;
	}

	public static boolean playing(ServerPlayerEntity player) {
		return SESSIONS.containsKey(player);
	}

	/** The safeword: no penalty at all. */
	static void safeword(ServerPlayerEntity player) {
		Session session = SESSIONS.get(player);
		if (session != null) {
			session.safeword = true;
		}
		Kink.safeword(player);
	}

	// ---------------------------------------------------------------- ending

	private static void over(Session session) {
		SESSIONS.remove(session.player, session);
		session.player.removeAttached(WITH);
		LivingEntity partner = session.partner;
		Kink.sceneEnded(session.player, partner);
		if (partner.hasAttached(COLLAR) && !(partner instanceof VillagerEntity)) {
			// A dancer does not keep it
			partner.removeAttached(COLLAR);
			session.player.getInventory().offerOrDrop(new ItemStack(GolfGti.COLLAR));
		}
		if (session.done != null) {
			session.done.run();
		}
		if (session.stopped || session.safeword || !session.player.isAlive()) {
			return;
		}
		if (Intimacy.lastRest >= 60) {
			trustBy(partner, session.player, Consent.AFTERCARE);
			say(session.player, partner, "play_after_good");
			if (partner.getWorld() instanceof ServerWorld world) {
				world.spawnParticles(net.minecraft.particle.ParticleTypes.HEART, partner.getX(), partner.getY() + 2.0, partner.getZ(), 6, 0.3, 0.2, 0.3, 0.0);
			}
		} else {
			trustBy(partner, session.player, Consent.WALKED_OFF);
			say(session.player, partner, "play_after_left");
		}
	}

	/** The other calls a stop: it ends at once, they dress, and trust falls by what was done. */
	private static void stop(Session session, int delta, String line) {
		if (session.stopped) {
			return;
		}
		session.stopped = true;
		trustBy(session.partner, session.player, delta);
		// One with a gag cannot say no: they tap out, and it ends all the same
		if (Kink.gagged(session.partner)) {
			Kink.tap(session.partner);
		} else {
			session.partner.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, 1f);
		}
		session.player.sendMessage(Text.translatable("message.golfgti." + line, session.partner.getDisplayName()), false);
		Will.stopped(session.partner);
		Intimacy.interrupt(session.partner);
		// A scene that has already gone leaves no callback to clear it
		if (SESSIONS.get(session.player) == session) {
			over(session);
		}
	}

	// ---------------------------------------------------------------- the plays

	private static boolean live(Session session) {
		LivingEntity partner = session.partner;
		if (Holdup.cowed(partner) || Kink.captive(partner)) {
			stop(session, 0, "play_stop_afraid");
			return false;
		}
		return partner.isAlive() && !partner.isBaby() && Intimacy.playPartner(session.player) == partner;
	}

	private static void act(ServerPlayerEntity player, int action, int arg) {
		if (player.isSpectator()) {
			return;
		}
		Session session = SESSIONS.get(player);
		if (session == null) {
			player.sendMessage(Text.translatable("message.golfgti.play_none"), true);
			return;
		}
		if (!live(session)) {
			return;
		}
		LivingEntity partner = session.partner;
		switch (action) {
			case ASK -> ask(session);
			case ORDER -> order(session, arg);
			case COLLAR_TOGGLE -> collar(session);
			case SPANK_ACT -> spank(session);
			case WRITE_ACT -> write(session, arg >> 3, arg & 7);
			case WASH -> {
				partner.removeAttached(WRITING);
				say(player, partner, "play_washed");
			}
			case BEG_ACT -> {
				if (session.ask != 0) {
					say(player, partner, "play_asked_already");
				} else if (attempt(session, Consent.BEG)) {
					request(session);
				}
			}
			case ANSWER -> answer(session, arg != 0);
			case DENY_ACT -> deny(session);
			case GRANT -> grant(session);
			case BIND -> Kink.bind(player, partner);
			case UNBIND -> Kink.unbind(player, partner);
			case BLIND_ACT -> Kink.gear(player, partner, 0);
			case GAG_ACT -> Kink.gear(player, partner, 1);
			case CLAMP_ACT -> Kink.gear(player, partner, 2);
			case WAX_ACT -> Kink.wax(player, partner);
			case EDGE_ACT -> Kink.edge(player, partner);
			case FINISH -> {
				if (Intimacy.finish(player, partner)) {
					say(player, partner, "play_finish");
				}
			}
			default -> {
			}
		}
		send(session);
	}

	/**
	 * One play, asked of the other: false, with the line it says, unless it is willing. A refused play is declined once, and
	 * pressed again it ends the session.
	 */
	private static boolean attempt(Session session, int play) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		int attitude = attitudeNow(partner, player, play);
		Consent.Verdict verdict = Consent.decide(attitude, trust(partner, player), play, session.refused[play], session.tolerated);
		if (verdict != Consent.Verdict.NOT_YET) {
			learn(partner, player, play);
		}
		switch (verdict) {
			case NOT_YET -> {
				say(player, partner, "play_notyet");
				return false;
			}
			case DECLINES -> {
				session.refused[play]++;
				partner.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, 1f);
				player.sendMessage(Text.translatable("message.golfgti.play_refuse_" + play, partner.getDisplayName()), true);
				return false;
			}
			case STOPS_PUSHED -> {
				stop(session, Consent.delta(verdict, attitude, session.tolerated), "play_stop_pushed");
				return false;
			}
			case STOPS_TIRED -> {
				stop(session, Consent.delta(verdict, attitude, session.tolerated), "play_stop_tired");
				return false;
			}
			default -> {
				if (attitude == Consent.TOLERATES) {
					session.tolerated++;
				}
				int delta = Consent.delta(verdict, attitude, attitude == Consent.TOLERATES ? session.tolerated - 1 : 0);
				if (delta != 0) {
					trustBy(partner, player, delta);
				}
				if (delta < 0) {
					say(player, partner, "play_strain");
				}
				Arousal.add(player, attitude == Consent.ENJOYS ? 5 : 2);
				if (attitude == Consent.ENJOYS && partner.getWorld() instanceof ServerWorld world) {
					world.spawnParticles(net.minecraft.particle.ParticleTypes.HEART, partner.getX(), partner.getY() + 1.9, partner.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
				}
				return true;
			}
		}
	}

	private static void ask(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (trust(partner, player) < 15) {
			say(player, partner, "play_ask_shy");
			return;
		}
		int play = Consent.revealNext(known(partner, player));
		if (play < 0) {
			say(player, partner, "play_ask_all");
			return;
		}
		learn(partner, player, play);
		player.sendMessage(Text.translatable("message.golfgti.play_asked", partner.getDisplayName(), Text.translatable("golfgti.play.name." + play),
				Text.translatable("golfgti.play.att." + attitudeNow(partner, player, play))), false);
	}

	private static void order(Session session, int order) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (order < 0 || order > 4 || !Intimacy.canChange(player, partner)) {
			say(player, partner, "play_notnow");
			return;
		}
		if (Kink.holdsStill(partner)) {
			say(player, partner, "kink_bound_acts");
			return;
		}
		if (!attempt(session, Consent.ORDER)) {
			return;
		}
		boolean done = order == 0 ? Intimacy.undressBoth(player, partner) : Intimacy.order(player, partner, order);
		if (done) {
			player.sendMessage(Text.translatable("message.golfgti.play_order_" + order, partner.getDisplayName()), true);
			Voice.cry(partner, Voice.Cry.GASP, 0.4f, 60);
		}
	}

	private static void collar(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (partner.hasAttached(COLLAR)) {
			takeOff(partner, player, true);
			say(player, partner, "play_collar_off");
			return;
		}
		if (!hasCollar(player)) {
			say(player, partner, "play_nocollar");
			return;
		}
		if (attempt(session, Consent.COLLAR)) {
			wear(partner, player);
			say(player, partner, "play_collar_on");
		}
	}

	static boolean hasCollar(ServerPlayerEntity player) {
		return player.getAbilities().creativeMode || player.getInventory().count(GolfGti.COLLAR) > 0;
	}

	static void wear(LivingEntity partner, ServerPlayerEntity player) {
		if (!player.getAbilities().creativeMode) {
			player.getInventory().remove(stack -> stack.isOf(GolfGti.COLLAR), 1, player.playerScreenHandler.getCraftingInput());
		}
		partner.setAttached(COLLAR, 1);
	}

	/** The collar comes off, and the leash with it: back to the player, or dropped where it fell. */
	static void takeOff(LivingEntity partner, ServerPlayerEntity player, boolean giveBack) {
		partner.removeAttached(COLLAR);
		partner.removeAttached(LEASH);
		ItemStack collar = new ItemStack(GolfGti.COLLAR);
		if (giveBack && player != null && !player.getAbilities().creativeMode) {
			player.getInventory().offerOrDrop(collar);
		} else if (!giveBack || player == null) {
			partner.dropStack(collar);
		}
	}

	private static void spank(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (!live(session)) {
			return;
		}
		long now = partner.getWorld().getTime();
		if (now - session.lastHit < 10) {
			return;
		}
		session.lastHit = now;
		if (!Intimacy.presenting(partner)) {
			say(player, partner, "play_spank_pose");
			return;
		}
		if (!attempt(session, Consent.SPANK)) {
			send(session);
			return;
		}
		int attitude = attitude(partner, Consent.SPANK);
		int level = Consent.markFaded(partner.getAttachedOrElse(MARK, 0), now - partner.getAttachedOrElse(MARKED_AT, now));
		partner.setAttached(MARK, Consent.markAfter(level));
		partner.setAttached(MARKED_AT, now);
		partner.getWorld().playSound(null, partner.getX(), partner.getY() + 0.8, partner.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, SoundCategory.PLAYERS, 0.9f, 1.5f);
		if (attitude == Consent.ENJOYS) {
			partner.getWorld().playSound(null, partner.getX(), partner.getY() + 1.2, partner.getZ(), Person.female(partner) ? GolfGti.LOVE_MOAN_F : GolfGti.LOVE_MOAN_M,
					SoundCategory.PLAYERS, 0.8f, 1.15f);
			Voice.cry(partner, Voice.Cry.GASP, 0.5f, 20);
		} else {
			Voice.cry(partner, attitude == Consent.TOLERATES ? Voice.Cry.GRUNT : Voice.Cry.WHIMPER, 0.5f, 20);
		}
		send(session);
	}

	private static void write(Session session, int place, int phrase) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (place < 0 || place >= PLACES || phrase < 0 || phrase >= PHRASES.length) {
			return;
		}
		if (!bare(partner)) {
			say(player, partner, "play_write_dressed");
			return;
		}
		if (!attempt(session, Consent.WRITE)) {
			return;
		}
		char[] words = new char[PLACES];
		int[] now = words(partner.getAttachedOrElse(WRITING, ""));
		for (int i = 0; i < PLACES; i++) {
			words[i] = now[i] < 0 ? '-' : (char) ('0' + now[i]);
		}
		words[place] = (char) ('0' + phrase);
		partner.setAttached(WRITING, new String(words));
		partner.setAttached(WRITTEN_AT, partner.getWorld().getTime());
		say(player, partner, "play_written");
	}

	/** She asks for something she enjoys, or to be let finish; the player answers. */
	private static void request(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		int trust = trust(partner, player);
		List<Integer> wants = new ArrayList<>();
		if (attitude(partner, Consent.SPANK) == Consent.ENJOYS && trust >= Consent.needs(Consent.SPANK)) {
			wants.add(ASKS_SPANK);
		}
		if (attitude(partner, Consent.ORDER) == Consent.ENJOYS) {
			wants.add(ASKS_CRAWL);
			wants.add(ASKS_PRESENT);
		}
		if (wants.isEmpty()) {
			say(player, partner, "play_begs_nothing");
			return;
		}
		session.ask = wants.get(partner.getRandom().nextInt(wants.size()));
		player.sendMessage(Text.translatable("message.golfgti.play_begs_" + session.ask, partner.getDisplayName()), false);
		Voice.cry(partner, Voice.Cry.WHIMPER, 0.4f, 40);
	}

	private static void answer(Session session, boolean grant) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		int ask = session.ask;
		session.ask = 0;
		if (ask == 0) {
			say(player, partner, "play_noask");
			return;
		}
		if (ask == ASKS_CLIMAX) {
			if (grant) {
				grant(session);
			} else {
				deny(session);
			}
			return;
		}
		if (!grant) {
			say(player, partner, "play_beg_refused");
			return;
		}
		switch (ask) {
			case ASKS_SPANK -> {
				if (!Intimacy.presenting(partner)) {
					if (Intimacy.canChange(player, partner) && attempt(session, Consent.ORDER)) {
						Intimacy.undressBoth(player, partner);
						Intimacy.order(player, partner, 3);
					}
					return;
				}
				spank(session);
			}
			case ASKS_CRAWL -> order(session, 2);
			default -> order(session, 3);
		}
	}

	private static void deny(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		if (Intimacy.edge(player) != 1) {
			say(player, partner, "play_deny_none");
			return;
		}
		int attitude = attitude(partner, Consent.DENY);
		if (attitude != Consent.REFUSES && session.denied >= Consent.denials(attitude)) {
			say(player, partner, "play_deny_enough");
			return;
		}
		if (attempt(session, Consent.DENY) && Intimacy.hold(player)) {
			session.denied++;
			session.pleaded = false;
			player.sendMessage(Text.translatable("message.golfgti.play_denied", partner.getDisplayName()), true);
			Voice.cry(partner, Voice.Cry.WHIMPER, 0.7f, 20);
		}
	}

	private static void grant(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		Kink.edgeEnds(player, partner);
		if (!Intimacy.release(player)) {
			say(player, partner, "play_grant_none");
			return;
		}
		if (session.denied > 0 && !session.paid) {
			session.paid = true;
			trustBy(partner, player, Consent.GRANTED);
		}
		Arousal.add(player, 6);
		say(player, partner, "play_granted");
	}

	// ---------------------------------------------------------------- the menu's state

	private static void send(Session session) {
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		int known = known(partner, player);
		int attitudes = 0;
		for (int play = 0; play < Consent.PLAYS; play++) {
			if ((known & 1 << play) != 0) {
				attitudes |= attitudeNow(partner, player, play) << 2 * play;
			}
		}
		int refused = 0;
		for (int play = 0; play < Consent.PLAYS; play++) {
			refused |= session.refused[play] > 0 ? 1 << play : 0;
		}
		int edge = Intimacy.edge(player);
		int flags = (bare(partner) ? PlayStatePayload.BARE : 0) | (partner.hasAttached(COLLAR) ? PlayStatePayload.COLLARED : 0)
				| (Intimacy.presenting(partner) ? PlayStatePayload.PRESENTING : 0) | (edge == 1 ? PlayStatePayload.WINDOW : 0) | (edge == 2 ? PlayStatePayload.HELD : 0)
				| (partner.hasAttached(WRITING) ? PlayStatePayload.WRITTEN : 0) | (hasCollar(player) ? PlayStatePayload.HAS_COLLAR : 0) | Kink.flags(player, partner);
		int[] state = new int[PlayStatePayload.LENGTH];
		state[PlayStatePayload.PARTNER] = partner.getId();
		state[PlayStatePayload.TRUST] = trust(partner, player);
		state[PlayStatePayload.KNOWN] = known;
		state[PlayStatePayload.ATTITUDES] = attitudes;
		state[PlayStatePayload.REFUSED] = refused;
		state[PlayStatePayload.FLAGS] = flags;
		state[PlayStatePayload.ASK] = session.ask;
		state[PlayStatePayload.DENIED] = session.denied;
		state[PlayStatePayload.MARK] = partner.getAttachedOrElse(MARK, 0);
		if (!Arrays.equals(state, session.last)) {
			session.last = state;
			ServerPlayNetworking.send(player, new PlayStatePayload(state));
		}
	}

	// ---------------------------------------------------------------- time

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (now % 10 == 0) {
			for (Session session : new ArrayList<>(SESSIONS.values())) {
				if (session.player.getWorld() == world) {
					tickSession(session);
				}
			}
		}
		if (now % 20 == 5) {
			for (ServerPlayerEntity player : world.getPlayers()) {
				if (!player.isSpectator()) {
					watch(world, player, now);
				}
			}
		}
	}

	private static void tickSession(Session session) {
		if (!live(session)) {
			return;
		}
		LivingEntity partner = session.partner;
		ServerPlayerEntity player = session.player;
		int edge = Intimacy.edge(player);
		if (edge == 1 && !session.begged && session.ask == 0 && attitude(partner, Consent.BEG) != Consent.REFUSES
				&& trust(partner, player) >= Consent.needs(Consent.BEG)) {
			session.begged = true;
			session.ask = ASKS_CLIMAX;
			player.sendMessage(Text.translatable("message.golfgti.play_begs_" + ASKS_CLIMAX, partner.getDisplayName()), false);
			Voice.cry(partner, Voice.Cry.WHIMPER, 0.6f, 20);
		} else if (edge == 0) {
			session.begged = false;
			if (session.ask == ASKS_CLIMAX) {
				session.ask = 0;
			}
		} else if (edge == 2) {
			if (!session.pleaded) {
				session.pleaded = true;
			}
			if (partner.getWorld().getTime() % 40 == 0) {
				Voice.cry(partner, Voice.Cry.WHIMPER, 0.5f, 30);
			}
			if (partner.getWorld().getTime() % 20 == 0) {
				Arousal.add(player, 1);
			}
		}
		Kink.session(player, partner);
		if (SESSIONS.get(player) != session) {
			return;
		}
		session.sinceAsk += 10;
		if (session.ask == 0 && edge == 0 && session.sinceAsk >= ASK_EVERY && Intimacy.canChange(player, partner) && attitude(partner, Consent.BEG) != Consent.REFUSES
				&& trust(partner, player) >= Consent.needs(Consent.BEG)) {
			session.sinceAsk = 0;
			request(session);
		}
		send(session);
	}

	/** What time does to those near a player: marks fade, writing washes off, a leash is held or let go, and the village looks. */
	private static void watch(ServerWorld world, ServerPlayerEntity player, long now) {
		for (LivingEntity body : world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(48),
				each -> (each instanceof VillagerEntity || each instanceof DancerEntity) && !each.isBaby() && each.isAlive()
						&& (each.hasAttached(COLLAR) || each.hasAttached(LEASH) || each.hasAttached(WRITING) || each.hasAttached(MARK) || each.hasAttached(Kink.WAX)))) {
			fade(world, body, now);
			if (!(body instanceof VillagerEntity villager) || Intimacy.busy(villager)) {
				continue;
			}
			int trust = trust(villager, player);
			boolean outdoors = world.isSkyVisible(villager.getBlockPos().up());
			boolean collared = villager.hasAttached(COLLAR);
			if (collared && (trust < 15 || outdoors && !Consent.publicOk(trust, Consent.bold(Person.bits(villager))) && !playing(player))) {
				takeOff(villager, player, false);
				trustBy(villager, player, trust < 15 ? 0 : -3);
				player.sendMessage(Text.translatable(trust < 15 ? "message.golfgti.play_distrust_off" : "message.golfgti.play_public_off", villager.getDisplayName()), true);
				continue;
			}
			leash(world, villager, player);
			boolean leashed = villager.hasAttached(LEASH);
			if (outdoors && (collared || leashed || Holdup.bare(villager) && villager.hasAttached(WRITING))) {
				Onlookers.display(world, villager, player);
			}
		}
	}

	private static void fade(ServerWorld world, LivingEntity body, long now) {
		Kink.fade(body, now);
		int mark = body.getAttachedOrElse(MARK, 0);
		if (mark > 0) {
			int level = Consent.markFaded(mark, now - body.getAttachedOrElse(MARKED_AT, now));
			if (level == 0) {
				body.removeAttached(MARK);
			} else if (level != mark) {
				body.setAttached(MARK, level);
				body.setAttached(MARKED_AT, now);
			}
		}
		if (body.hasAttached(WRITING) && Consent.washed(world.hasRain(body.getBlockPos()), body.isTouchingWater(), now - body.getAttachedOrElse(WRITTEN_AT, now))) {
			body.removeAttached(WRITING);
		}
	}

	/** The one on a leash walks close to the one who holds it, while it is held. */
	private static void leash(ServerWorld world, VillagerEntity villager, ServerPlayerEntity player) {
		String holder = villager.getAttached(LEASH);
		if (holder == null || !holder.equals(player.getUuidAsString())) {
			return;
		}
		boolean held = player.getMainHandStack().isOf(GolfGti.LEASH) || player.getOffHandStack().isOf(GolfGti.LEASH);
		if (!held || !villager.hasAttached(COLLAR) || Holdup.cowed(villager) || villager.squaredDistanceTo(player) > 20 * 20) {
			villager.removeAttached(LEASH);
			player.sendMessage(Text.translatable("message.golfgti.play_leash_off", villager.getDisplayName()), true);
			return;
		}
		if (villager.isSleeping()) {
			villager.wakeUp();
		}
		if (villager.squaredDistanceTo(player) > 6.25) {
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.6f, 2));
		}
	}

	// ---------------------------------------------------------------- the items

	/** A collar offered to a villager, outside any session: it must agree, or it says why not. */
	public static void collarOn(ServerPlayerEntity player, VillagerEntity villager) {
		if (player.isSpectator()) {
			return;
		}
		Session session = SESSIONS.get(player);
		if (session != null && session.partner == villager) {
			act(player, COLLAR_TOGGLE, 0);
			return;
		}
		if (villager.hasAttached(COLLAR)) {
			takeOff(villager, player, true);
			say(player, villager, "play_collar_off");
			return;
		}
		if (!player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			say(player, villager, "court_rule");
			return;
		}
		if (villager.isBaby() || !villager.isAlive()) {
			say(player, villager, "play_adults");
			return;
		}
		if (Holdup.cowed(villager) || Intimacy.busy(villager)) {
			say(player, villager, "play_afraid");
			return;
		}
		if (!submissive(villager) || Courtship.liking(villager, player) < Consent.FOR_PLAY) {
			decline(player, villager);
			return;
		}
		int attitude = attitude(villager, Consent.COLLAR);
		Consent.Verdict verdict = Consent.decide(attitude, trust(villager, player), Consent.COLLAR, 0, 0);
		if (verdict != Consent.Verdict.NOT_YET) {
			learn(villager, player, Consent.COLLAR);
		}
		if (verdict == Consent.Verdict.NOT_YET) {
			say(player, villager, "play_notyet");
		} else if (verdict != Consent.Verdict.OK) {
			villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, 1f);
			player.sendMessage(Text.translatable("message.golfgti.play_refuse_" + Consent.COLLAR, villager.getDisplayName()), true);
		} else {
			wear(villager, player);
			trustBy(villager, player, attitude == Consent.ENJOYS ? Consent.RESPECTED : 0);
			villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, 1f);
			say(player, villager, "play_collar_on");
		}
	}

	/** A leash taken up or let go of: only a collared villager that agreed to the collar is led. */
	public static void leashed(ServerPlayerEntity player, LivingEntity body) {
		if (player.isSpectator()) {
			return;
		}
		if (!(body instanceof VillagerEntity villager) || villager.isBaby() || !villager.hasAttached(COLLAR)) {
			player.sendMessage(Text.translatable("message.golfgti.play_leash_none", body.getDisplayName()), true);
			return;
		}
		if (Holdup.cowed(villager) || Intimacy.busy(villager)) {
			say(player, villager, "play_afraid");
			return;
		}
		if (player.getUuidAsString().equals(villager.getAttached(LEASH))) {
			villager.removeAttached(LEASH);
			say(player, villager, "play_leash_off");
			return;
		}
		boolean outdoors = villager.getWorld().isSkyVisible(villager.getBlockPos().up());
		if (outdoors && !Consent.publicOk(trust(villager, player), Consent.bold(Person.bits(villager)))) {
			say(player, villager, "play_public_no");
			return;
		}
		villager.setAttached(LEASH, player.getUuidAsString());
		say(player, villager, "play_leash_on");
	}
}
