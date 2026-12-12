package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What is not shown: the client's screen goes dark for so many ticks and comes back. */
public record InterludePayload(int ticks) implements CustomPayload {
	public static final CustomPayload.Id<InterludePayload> ID = new CustomPayload.Id<>(GolfGti.id("interlude"));
	public static final PacketCodec<RegistryByteBuf, InterludePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, InterludePayload::ticks, InterludePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
