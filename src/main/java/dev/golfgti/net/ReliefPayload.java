package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** The relief key went down (true) or up (false): the player takes out his sex and goes, or puts it away. */
public record ReliefPayload(boolean on) implements CustomPayload {
	public static final CustomPayload.Id<ReliefPayload> ID = new CustomPayload.Id<>(GolfGti.id("relief"));
	public static final PacketCodec<RegistryByteBuf, ReliefPayload> CODEC = PacketCodecs.BOOL.xmap(ReliefPayload::new, ReliefPayload::on).cast();

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
