package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * A crash detected by the driver's client: the velocity the collision took out of the car, in m/s along the
 * car's forward and left axes, the downward speed of a hard landing on its wheels in blocks per tick, and how
 * hard it came down on its roof (0 to 0.5). If it was another vehicle that was struck, that vehicle by its network id
 * (otherwise -1), and forward and lateral give how hard this car was hit, as a speed into a wall.
 */
public record CarImpactPayload(float forward, float lateral, float vertical, float roof, int struck) implements CustomPayload {
	public static final CustomPayload.Id<CarImpactPayload> ID = new CustomPayload.Id<>(GolfGti.id("car_impact"));
	public static final PacketCodec<RegistryByteBuf, CarImpactPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.FLOAT, CarImpactPayload::forward,
			PacketCodecs.FLOAT, CarImpactPayload::lateral,
			PacketCodecs.FLOAT, CarImpactPayload::vertical,
			PacketCodecs.FLOAT, CarImpactPayload::roof,
			PacketCodecs.VAR_INT, CarImpactPayload::struck,
			CarImpactPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
