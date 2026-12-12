package dev.golfgti.net;

import dev.golfgti.GolfGti;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * The VIP room's dancer has been asked who is to dance: the client shows the choice. The names are those of
 * the looks, in their order; lingerie is offered only where the world allows it.
 */
public record OpenDancerChoicePayload(int dancer, int look, int costume, boolean adult, List<String> names) implements CustomPayload {
	public static final CustomPayload.Id<OpenDancerChoicePayload> ID = new CustomPayload.Id<>(GolfGti.id("open_dancer_choice"));
	public static final PacketCodec<RegistryByteBuf, OpenDancerChoicePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, OpenDancerChoicePayload::dancer, PacketCodecs.VAR_INT, OpenDancerChoicePayload::look,
			PacketCodecs.VAR_INT, OpenDancerChoicePayload::costume, PacketCodecs.BOOL, OpenDancerChoicePayload::adult,
			PacketCodecs.STRING.collect(PacketCodecs.toList()), OpenDancerChoicePayload::names, OpenDancerChoicePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
