package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** What the player's menu of play shows, as varints: see the indices. */
public record PlayStatePayload(int[] v) implements CustomPayload {
	public static final int PARTNER = 0, TRUST = 1, KNOWN = 2, ATTITUDES = 3, REFUSED = 4, FLAGS = 5, ASK = 6, DENIED = 7, DENY_MAX = 8, MARK = 9, LENGTH = 10;
	/** Bits of {@link #FLAGS}. */
	public static final int BARE = 1, COLLARED = 2, PRESENTING = 4, WINDOW = 8, HELD = 16, WRITTEN = 32, HAS_COLLAR = 64,
			BOUND = 128, BLINDED = 256, GAGGED = 512, CLAMPED = 1024, WAXED = 2048, HAS_BLIND = 4096, HAS_GAG = 8192, HAS_CLAMPS = 16384, HAS_CANDLE = 32768;

	public static final CustomPayload.Id<PlayStatePayload> ID = new CustomPayload.Id<>(GolfGti.id("play_state"));
	public static final PacketCodec<RegistryByteBuf, PlayStatePayload> CODEC = PacketCodec.of((payload, buf) -> {
		for (int i = 0; i < LENGTH; i++) {
			buf.writeVarInt(payload.v[i]);
		}
	}, buf -> {
		int[] v = new int[LENGTH];
		for (int i = 0; i < LENGTH; i++) {
			v[i] = buf.readVarInt();
		}
		return new PlayStatePayload(v);
	});

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
