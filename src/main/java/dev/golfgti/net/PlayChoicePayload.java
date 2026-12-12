package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What the player in a session of play has chosen: an action and what goes with it. */
public record PlayChoicePayload(int action, int arg) implements CustomPayload {
	public static final CustomPayload.Id<PlayChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("play_choice"));
	public static final PacketCodec<RegistryByteBuf, PlayChoicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PlayChoicePayload::action, PacketCodecs.VAR_INT, PlayChoicePayload::arg, PlayChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
