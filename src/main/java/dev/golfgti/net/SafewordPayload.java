package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The player pressed the safeword key: whatever they are in ends at once. */
public record SafewordPayload() implements CustomPayload {
	public static final CustomPayload.Id<SafewordPayload> ID = new CustomPayload.Id<>(GolfGti.id("safeword"));
	public static final PacketCodec<RegistryByteBuf, SafewordPayload> CODEC = PacketCodec.unit(new SafewordPayload());

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
