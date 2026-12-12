package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A woman of the street has been asked what she offers: the client shows her list. */
public record OpenServicesPayload(int walker) implements CustomPayload {
	public static final CustomPayload.Id<OpenServicesPayload> ID = new CustomPayload.Id<>(GolfGti.id("open_services"));
	public static final PacketCodec<RegistryByteBuf, OpenServicesPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, OpenServicesPayload::walker, OpenServicesPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
