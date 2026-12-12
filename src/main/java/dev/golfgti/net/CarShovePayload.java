package dev.golfgti.net;

import dev.golfgti.GolfGti;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * Something struck the car that its driver's client is driving: the velocity it is given, in m/s along the world's
 * axes, and the turn it is set into, in degrees per tick.
 */
public record CarShovePayload(int car, float dvx, float dvz, float spin) implements CustomPayload {
	public static final CustomPayload.Id<CarShovePayload> ID = new CustomPayload.Id<>(GolfGti.id("car_shove"));
	public static final PacketCodec<RegistryByteBuf, CarShovePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, CarShovePayload::car,
			PacketCodecs.FLOAT, CarShovePayload::dvx,
			PacketCodecs.FLOAT, CarShovePayload::dvz,
			PacketCodecs.FLOAT, CarShovePayload::spin,
			CarShovePayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
