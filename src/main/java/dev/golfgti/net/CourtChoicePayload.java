package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What a player has chosen to say to or do with a villager it is courting. */
public record CourtChoicePayload(int villager, int action) implements CustomPayload {
	public static final CustomPayload.Id<CourtChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("court_choice"));
	public static final PacketCodec<RegistryByteBuf, CourtChoicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, CourtChoicePayload::villager, PacketCodecs.VAR_INT, CourtChoicePayload::action, CourtChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
