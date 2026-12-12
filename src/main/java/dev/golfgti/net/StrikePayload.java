package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * A weapon has met someone. The client says whom, whether it was a thrust, how fast the view was turning (degrees
 * a tick, and which way), and where on them it landed: how far up them (0 to 1) and how far to the attacker's
 * right of their middle (-1 to 1). The server decides what comes of it.
 */
public record StrikePayload(int target, boolean thrust, float speed, float height, float side, float turn, float drop) implements CustomPayload {
	public static final CustomPayload.Id<StrikePayload> ID = new CustomPayload.Id<>(GolfGti.id("strike"));
	public static final PacketCodec<RegistryByteBuf, StrikePayload> CODEC = PacketCodec.of(StrikePayload::write, StrikePayload::read);

	private static StrikePayload read(RegistryByteBuf buf) {
		return new StrikePayload(buf.readVarInt(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
	}

	private void write(RegistryByteBuf buf) {
		buf.writeVarInt(this.target);
		buf.writeBoolean(this.thrust);
		buf.writeFloat(this.speed);
		buf.writeFloat(this.height);
		buf.writeFloat(this.side);
		buf.writeFloat(this.turn);
		buf.writeFloat(this.drop);
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
