package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What a player chose on the body screen, packed as {@code Body.Options.pack} has it: the server clamps it and keeps it on the player. */
public record BodyChoicePayload(int bits) implements CustomPayload {
	public static final CustomPayload.Id<BodyChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("body_choice"));
	public static final PacketCodec<RegistryByteBuf, BodyChoicePayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, BodyChoicePayload::bits, BodyChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
