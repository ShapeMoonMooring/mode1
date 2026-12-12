package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * Each player's arousal and stamina, kept with the player and sent to their own client. Watching a dancer builds the
 * first, the scenes build it and a climax spends the second; {@link Desire} has the numbers.
 */
public final class Arousal {
	public static final AttachmentType<Integer> AROUSAL = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(GolfGti.id("arousal"));
	public static final AttachmentType<Integer> STAMINA = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(GolfGti.id("stamina"));
	private static final double SIGHT = 9.0;

	private Arousal() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Arousal::tick);
	}

	public static int arousal(LivingEntity body) {
		return body.getAttachedOrElse(AROUSAL, 0);
	}

	public static int stamina(LivingEntity body) {
		return body.getAttachedOrElse(STAMINA, Desire.MAX);
	}

	public static void add(LivingEntity body, int amount) {
		if (body instanceof ServerPlayerEntity player && !player.isSpectator()) {
			player.setAttached(AROUSAL, Desire.clamp(arousal(player) + amount));
		}
	}

	/** The arousal that shapes a scene: a player's if there is one in it, otherwise the middle, which changes nothing. */
	static int of(LivingEntity one, LivingEntity other) {
		if (one instanceof ServerPlayerEntity) {
			return arousal(one);
		}
		return other instanceof ServerPlayerEntity ? arousal(other) : 50;
	}

	/** False, with a word to the player, if one of the two is too spent to begin. */
	static boolean ready(LivingEntity... bodies) {
		for (LivingEntity body : bodies) {
			if (body instanceof ServerPlayerEntity player && !Desire.canStart(stamina(player))) {
				player.sendMessage(Text.translatable("message.golfgti.too_tired"), true);
				return false;
			}
		}
		return true;
	}

	static void climax(LivingEntity body) {
		if (body instanceof ServerPlayerEntity player) {
			player.setAttached(STAMINA, Desire.afterClimax(stamina(player)));
			player.setAttached(AROUSAL, Desire.AFTERGLOW);
			player.sendMessage(Text.translatable("message.golfgti.spent"), true);
		}
	}

	private static void tick(MinecraftServer server) {
		if (server.getTicks() % 20 != 0) {
			return;
		}
		int second = (int) (server.getTicks() / 20);
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (!player.isAlive() || player.isSpectator()) {
				continue;
			}
			int gain = Intimacy.busy(player) ? 0 : watching(player);
			int arousal = arousal(player);
			if (gain > 0) {
				arousal = Desire.clamp(arousal + gain);
			} else if (!Intimacy.busy(player)) {
				arousal = Desire.faded(arousal, false, second);
			}
			if (arousal != arousal(player)) {
				player.setAttached(AROUSAL, arousal);
			}
			int stamina = stamina(player);
			if (stamina < Desire.MAX) {
				player.setAttached(STAMINA, Desire.recovered(stamina, player.isSleeping(), player.getHungerManager().getFoodLevel() >= 18));
			}
		}
	}

	/** What the dancers within sight do for a player in a second: a pole a little, a dance for him more. */
	private static int watching(ServerPlayerEntity player) {
		if (!player.getServerWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			return 0;
		}
		int gain = 0;
		for (DancerEntity dancer : player.getServerWorld().getEntitiesByClass(DancerEntity.class, player.getBoundingBox().expand(SIGHT), each -> each.isAlive() && !each.isBaby())) {
			int mode = dancer.mode();
			if ((mode == DancerEntity.ON_POLE || mode == DancerEntity.PRIVATE || mode == DancerEntity.LAP) && player.canSee(dancer)) {
				gain += mode == DancerEntity.ON_POLE ? 1 : 3;
			}
		}
		return Math.min(gain, 4);
	}
}
