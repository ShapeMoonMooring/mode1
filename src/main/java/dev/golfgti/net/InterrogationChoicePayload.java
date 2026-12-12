package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What the player has decided to do to the captive in front of them. */
public record InterrogationChoicePayload(int villager, int action) implements CustomPayload {
	public static final CustomPayload.Id<InterrogationChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("interrogation_choice"));
	public static final PacketCodec<RegistryByteBuf, InterrogationChoicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, InterrogationChoicePayload::villager, PacketCodecs.VAR_INT, InterrogationChoicePayload::action, InterrogationChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
