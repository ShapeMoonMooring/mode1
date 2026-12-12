package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A key of the directing player: press (select, or send what is selected), next instruction, or clear the selection. */
public record DirectPayload(int action) implements CustomPayload {
	public static final int PRESS = 0, CYCLE = 1, CLEAR = 2;
	public static final CustomPayload.Id<DirectPayload> ID = new CustomPayload.Id<>(GolfGti.id("direct"));
	public static final PacketCodec<RegistryByteBuf, DirectPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, DirectPayload::action, DirectPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
