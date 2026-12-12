package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Which of her services a client asks of a woman of the street: the server sees whether he can pay. */
public record ChooseServicePayload(int walker, int service) implements CustomPayload {
	public static final CustomPayload.Id<ChooseServicePayload> ID = new CustomPayload.Id<>(GolfGti.id("choose_service"));
	public static final PacketCodec<RegistryByteBuf, ChooseServicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ChooseServicePayload::walker, PacketCodecs.VAR_INT, ChooseServicePayload::service, ChooseServicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
