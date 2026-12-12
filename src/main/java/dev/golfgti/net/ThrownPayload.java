package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Someone a vehicle has hit and not killed: for this many ticks they tumble through the air and lie where they land. */
public record ThrownPayload(int entity, int ticks) implements CustomPayload {
	public static final CustomPayload.Id<ThrownPayload> ID = new CustomPayload.Id<>(GolfGti.id("thrown"));
	public static final PacketCodec<RegistryByteBuf, ThrownPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, ThrownPayload::entity,
			PacketCodecs.VAR_INT, ThrownPayload::ticks, ThrownPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
