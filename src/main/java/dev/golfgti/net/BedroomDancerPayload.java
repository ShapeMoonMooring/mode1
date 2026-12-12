package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** The guest of the VIP room pays its dancer to take him to the bedroom. */
public record BedroomDancerPayload(int dancer) implements CustomPayload {
	public static final CustomPayload.Id<BedroomDancerPayload> ID = new CustomPayload.Id<>(GolfGti.id("bedroom_dancer"));
	public static final PacketCodec<RegistryByteBuf, BedroomDancerPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, BedroomDancerPayload::dancer, BedroomDancerPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
