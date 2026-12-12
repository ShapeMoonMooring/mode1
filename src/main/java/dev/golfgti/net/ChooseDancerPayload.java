package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** The guest of the VIP room has chosen who dances there, and in what. */
public record ChooseDancerPayload(int dancer, int look, int costume) implements CustomPayload {
	public static final CustomPayload.Id<ChooseDancerPayload> ID = new CustomPayload.Id<>(GolfGti.id("choose_dancer"));
	public static final PacketCodec<RegistryByteBuf, ChooseDancerPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ChooseDancerPayload::dancer, PacketCodecs.VAR_INT, ChooseDancerPayload::look,
			PacketCodecs.VAR_INT, ChooseDancerPayload::costume, ChooseDancerPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
