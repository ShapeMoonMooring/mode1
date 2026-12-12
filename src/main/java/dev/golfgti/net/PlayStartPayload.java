package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** The player offers a character a session of play: it is for the character to agree. */
public record PlayStartPayload(int target) implements CustomPayload {
	public static final CustomPayload.Id<PlayStartPayload> ID = new CustomPayload.Id<>(GolfGti.id("play_start"));
	public static final PacketCodec<RegistryByteBuf, PlayStartPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, PlayStartPayload::target, PlayStartPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
