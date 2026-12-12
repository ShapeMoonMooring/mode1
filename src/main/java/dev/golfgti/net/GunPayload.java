package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** What the hands do with the gun held: the attack button (fire, or work the slide), or a shell or a round into it. */
public record GunPayload(boolean load) implements CustomPayload {
	public static final CustomPayload.Id<GunPayload> ID = new CustomPayload.Id<>(GolfGti.id("gun"));
	public static final PacketCodec<RegistryByteBuf, GunPayload> CODEC = PacketCodec.of(GunPayload::write, GunPayload::read);

	private static GunPayload read(RegistryByteBuf buf) {
		return new GunPayload(buf.readBoolean());
	}

	private void write(RegistryByteBuf buf) {
		buf.writeBoolean(this.load);
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
