package dev.golfgti.net;

import dev.golfgti.GolfGti;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** What a directing player has selected and the instruction they would give, for their own marks and line of text. */
public record DirectStatePayload(int mode, List<Integer> selected) implements CustomPayload {
	public static final CustomPayload.Id<DirectStatePayload> ID = new CustomPayload.Id<>(GolfGti.id("direct_state"));
	public static final PacketCodec<RegistryByteBuf, DirectStatePayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, DirectStatePayload::mode,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), DirectStatePayload::selected, DirectStatePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
