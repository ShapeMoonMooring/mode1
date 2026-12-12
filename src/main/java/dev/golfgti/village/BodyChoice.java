package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.net.BodyChoicePayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.codec.PacketCodecs;

/**
 * A player's own choices for the body drawn for them undressed ({@link Body.Options}), kept on the player, saved with
 * them, kept through death and seen by everyone who sees them. A player who never chose has none, which is the body they had before.
 */
public final class BodyChoice {
	public static final AttachmentType<Integer> OPTIONS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("body_options"));

	private BodyChoice() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(BodyChoicePayload.ID, BodyChoicePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BodyChoicePayload.ID, (payload, context) -> {
			int bits = Body.Options.unpack(payload.bits()).pack();
			context.player().setAttached(OPTIONS, bits);
		});
	}

	public static Body.Options of(Entity player) {
		return Body.Options.unpack(player.getAttachedOrElse(OPTIONS, 0));
	}

	/** The body of a player in a scene, as a man or as a woman: the one they had before unless they chose another. */
	public static Body body(Entity player, boolean man) {
		return Body.player(!man).with(of(player), !man);
	}
}
