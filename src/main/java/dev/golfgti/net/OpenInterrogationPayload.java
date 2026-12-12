package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A player has come to a villager tied to a chair: the client shows what may be done to get something out of it. */
public record OpenInterrogationPayload(int villager, int may) implements CustomPayload {
	public static final CustomPayload.Id<OpenInterrogationPayload> ID = new CustomPayload.Id<>(GolfGti.id("open_interrogation"));
	public static final PacketCodec<RegistryByteBuf, OpenInterrogationPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, OpenInterrogationPayload::villager, PacketCodecs.VAR_INT, OpenInterrogationPayload::may, OpenInterrogationPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
