package dev.golfgti.village;

import dev.golfgti.net.SafewordPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** The player's way out of anything: a scene, a dominance session, a wall. At once, with their clothes and their feet, and nothing taken for it. */
public final class Safeword {
	private Safeword() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(SafewordPayload.ID, SafewordPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SafewordPayload.ID, (payload, context) -> use(context.player()));
	}

	public static void use(ServerPlayerEntity player) {
		boolean led = Will.safeword(player);
		boolean was = led || Intimacy.busy(player) || Dominance.active(player);
		Play.safeword(player);
		Dominance.stop(player);
		Intimacy.interrupt(player);
		if (was) {
			player.removeStatusEffect(StatusEffects.SLOWNESS);
			player.sendMessage(Text.translatable("message.golfgti.safeword"), true);
		}
	}
}
