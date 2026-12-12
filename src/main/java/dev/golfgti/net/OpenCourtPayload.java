package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** A grown villager has been spoken to: the client shows what may be said and done, how well it likes the player, and how things stand between them. */
public record OpenCourtPayload(int villager, int liking, int state) implements CustomPayload {
	public static final CustomPayload.Id<OpenCourtPayload> ID = new CustomPayload.Id<>(GolfGti.id("open_court"));
	public static final PacketCodec<RegistryByteBuf, OpenCourtPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, OpenCourtPayload::villager, PacketCodecs.VAR_INT, OpenCourtPayload::liking, PacketCodecs.VAR_INT, OpenCourtPayload::state, OpenCourtPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
