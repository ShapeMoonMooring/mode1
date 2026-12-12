package dev.golfgti.net;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.BloodTracks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * Stretches of tread printed in blood on the road of the world the player is in. With {@code reset} they are all
 * there are, and what the client had is forgotten; without, they are added to it.
 */
public record BloodTrackPayload(boolean reset, List<BloodTracks.Segment> segments) implements CustomPayload {
	public static final CustomPayload.Id<BloodTrackPayload> ID = new CustomPayload.Id<>(GolfGti.id("blood_tracks"));
	public static final PacketCodec<RegistryByteBuf, BloodTrackPayload> CODEC = PacketCodec.of(BloodTrackPayload::write, BloodTrackPayload::read);

	private static BloodTrackPayload read(RegistryByteBuf buf) {
		boolean reset = buf.readBoolean();
		int count = buf.readVarInt();
		List<BloodTracks.Segment> segments = new ArrayList<>(Math.min(count, 1024));
		for (int i = 0; i < count; i++) {
			segments.add(new BloodTracks.Segment(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readLong()));
		}
		return new BloodTrackPayload(reset, segments);
	}

	private void write(RegistryByteBuf buf) {
		buf.writeBoolean(this.reset);
		buf.writeVarInt(this.segments.size());
		for (BloodTracks.Segment s : this.segments) {
			buf.writeFloat(s.x0());
			buf.writeFloat(s.z0());
			buf.writeFloat(s.x1());
			buf.writeFloat(s.z1());
			buf.writeFloat(s.y());
			buf.writeFloat(s.along());
			buf.writeFloat(s.strength());
			buf.writeLong(s.born());
		}
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
