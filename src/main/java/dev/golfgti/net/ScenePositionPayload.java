package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** How a player in a scene would have the two of them go on with it: one of the positions of {@code Intimacy}. */
public record ScenePositionPayload(int position) implements CustomPayload {
	public static final CustomPayload.Id<ScenePositionPayload> ID = new CustomPayload.Id<>(GolfGti.id("scene_position"));
	public static final PacketCodec<RegistryByteBuf, ScenePositionPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ScenePositionPayload::position, ScenePositionPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
