package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What the one holding the weapon has decided to do with the villager in front of it. */
public record HoldupChoicePayload(int villager, int action) implements CustomPayload {
	public static final CustomPayload.Id<HoldupChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("holdup_choice"));
	public static final PacketCodec<RegistryByteBuf, HoldupChoicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HoldupChoicePayload::villager, PacketCodecs.VAR_INT, HoldupChoicePayload::action, HoldupChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
