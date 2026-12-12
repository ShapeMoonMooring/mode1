package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** The guest of the VIP room pays its dancer to let him touch her breast, or, with {@code more}, to have her. */
public record TouchDancerPayload(int dancer, boolean more) implements CustomPayload {
	public static final CustomPayload.Id<TouchDancerPayload> ID = new CustomPayload.Id<>(GolfGti.id("touch_dancer"));
	public static final PacketCodec<RegistryByteBuf, TouchDancerPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, TouchDancerPayload::dancer, PacketCodecs.BOOL, TouchDancerPayload::more, TouchDancerPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
