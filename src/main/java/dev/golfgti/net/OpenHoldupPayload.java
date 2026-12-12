package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A villager has been held at the point of a weapon long enough: the client shows what may be done with them. */
public record OpenHoldupPayload(int villager, int may) implements CustomPayload {
	public static final CustomPayload.Id<OpenHoldupPayload> ID = new CustomPayload.Id<>(GolfGti.id("open_holdup"));
	public static final PacketCodec<RegistryByteBuf, OpenHoldupPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, OpenHoldupPayload::villager, PacketCodecs.VAR_INT, OpenHoldupPayload::may, OpenHoldupPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
