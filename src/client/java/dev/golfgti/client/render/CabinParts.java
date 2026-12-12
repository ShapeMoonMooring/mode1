package dev.golfgti.client.render;

import dev.golfgti.client.GearLever;
import dev.golfgti.entity.GolfEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import static dev.golfgti.client.render.CabinState.*;
import static dev.golfgti.client.render.GolfRenderer.NO_OVERLAY;

/** Draws the animated cockpit: steering wheel, dials, gear lever, handbrake, pedals and wipers. */
final class CabinParts {
	/** Dial sweeps matching the cluster art: rev counter 0-7000 rpm, speedometer 0-220 km/h, fuel gauge E-F. */
	static final float DIAL_START = -135f;
	static final float DIAL_SWEEP = 270f;
	static final float FUEL_START = -60f;
	static final float FUEL_SWEEP = 120f;
	/** Handbrake lever rests at 12 degrees and rises another 26 when applied. */
	static final float HANDBRAKE_REST = 12f;
	static final float HANDBRAKE_TRAVEL = 26f;
	static final float THROTTLE_PEDAL_TRAVEL = 14f;
	static final float BRAKE_PEDAL_TRAVEL = 10f;

	/** Turns what follows about a bike's raked steering head, as far as the front wheel is steered. */
	static void turnFork(MatrixStack matrices, GolfEntity car, float tickDelta) {
		float[] column = CarMesh.anchor("steering");
		float tilt = CarMesh.anchor("steering_tilt")[0];
		matrices.translate(column[0], column[1], column[2]);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tilt));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-car.getWheelAngle(tickDelta)));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-tilt));
		matrices.translate(-column[0], -column[1], -column[2]);
	}

	static void drawCabinParts(CabinState cabin, GolfEntity car, float tickDelta, MatrixStack matrices, VertexConsumer consumer, int light) {
		advance(cabin, car, tickDelta);

		float[] column = CarMesh.anchor("steering");
		matrices.push();
		matrices.translate(column[0], column[1], column[2]);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(CarMesh.anchor("steering_tilt")[0]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(car.spec.bike ? -car.getWheelAngle(tickDelta) : -MathHelper.lerp(tickDelta, car.prevSteer, car.getSteer()) * 130f));
		CarMeshDraw.draw("steering", matrices.peek(), consumer, light, NO_OVERLAY, 1f, 1f, 1f, 1f);
		matrices.pop();

		// A bike's clocks sit on the fork
		matrices.push();
		if (car.spec.bike) {
			turnFork(matrices, car, tickDelta);
		}
		drawNeedles(cabin, matrices, consumer, light);
		needle("needle_temp", "dial_temp", CarMesh.anchor("dial_tilt")[0], -50f + 100f * car.getTemp(), matrices, consumer, light);
		matrices.pop();
		drawGearLever(car, cabin, matrices, consumer, light);
		hinge("handbrake", "handbrake_pivot", -(HANDBRAKE_REST + HANDBRAKE_TRAVEL * cabin.handbrake), matrices, consumer, light);
		hinge("pedal_throttle", "pedal_throttle_pivot", THROTTLE_PEDAL_TRAVEL * cabin.throttle, matrices, consumer, light);
		hinge("pedal_brake", "pedal_brake_pivot", -BRAKE_PEDAL_TRAVEL * cabin.brake, matrices, consumer, light);
		hinge("pedal_clutch", "pedal_clutch_pivot", -BRAKE_PEDAL_TRAVEL * 1.4f * (1f - car.clutch), matrices, consumer, light);

		// Parked flat along the scuttle; one sweep goes up and back
		float phase = MathHelper.lerp(tickDelta, car.prevWiperPhase, car.wiperPhase);
		float angle = WindscreenRain.wiperAngle(phase);
		for (int i = 0; i < 2 && !car.isBroken(GolfEntity.P_FRONT_CLIP | GolfEntity.P_ROOF); i++) {
			float[] pivot = CarMesh.anchor("wipers." + i);
			matrices.push();
			matrices.translate(pivot[0], pivot[1], pivot[2]);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(CarMesh.anchor("wiper_tilt")[0]));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
			CarMeshDraw.draw("wiper", matrices.peek(), consumer, light, NO_OVERLAY, 1f, 1f, 1f, 1f);
			matrices.pop();
		}
	}

	static void drawNeedles(CabinState cabin, MatrixStack matrices, VertexConsumer consumer, int light) {
		float tilt = CarMesh.anchor("dial_tilt")[0];
		needle("needle_rpm", "dial_rpm", tilt, DIAL_START + DIAL_SWEEP * MathHelper.clamp(cabin.rpm / RPM_MAX, 0f, 1f), matrices, consumer, light);
		needle("needle_speed", "dial_speed", tilt, DIAL_START + DIAL_SWEEP * MathHelper.clamp(cabin.kmh / KMH_MAX, 0f, 1f), matrices, consumer, light);
		needle("needle_fuel", "dial_fuel", tilt, FUEL_START + FUEL_SWEEP * cabin.fuel, matrices, consumer, light);
	}

	/** Needles are modelled in the dial plane pointing up; positive angles sweep clockwise as the driver sees it. */
	static void needle(String part, String anchor, float tilt, float angle, MatrixStack matrices, VertexConsumer consumer, int light) {
		float[] pivot = CarMesh.anchor(anchor);
		matrices.push();
		matrices.translate(pivot[0], pivot[1], pivot[2]);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tilt));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
		CarMeshDraw.draw(part, matrices.peek(), consumer, light, NO_OVERLAY, 1f, 1f, 1f, 1f);
		matrices.pop();
	}

	static void drawGearLever(GolfEntity car, CabinState cabin, MatrixStack matrices, VertexConsumer consumer, int light) {
		float[] pivot = CarMesh.anchor("gear_pivot");
		float length = CarMesh.anchor("gear_len")[0];
		matrices.push();
		matrices.translate(pivot[0], pivot[1], pivot[2]);
		boolean lit = GearLever.look(car, matrices.peek(), cabin.leverX, length, cabin.leverZ);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.toDegrees(Math.atan2(-cabin.leverX, length))));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.toDegrees(Math.atan2(cabin.leverZ, length))));
		// Under the driver's eye the lever stands out from the dark of the cabin
		CarMeshDraw.draw("gear_lever", matrices.peek(), consumer, lit ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light, NO_OVERLAY, 1f, 1f, 1f, 1f);
		matrices.pop();
	}

	/** Parts hinged about a horizontal axis across the car: handbrake and pedals. */
	static void hinge(String part, String anchor, float degrees, MatrixStack matrices, VertexConsumer consumer, int light) {
		float[] pivot = CarMesh.anchor(anchor);
		matrices.push();
		matrices.translate(pivot[0], pivot[1], pivot[2]);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(degrees));
		CarMeshDraw.draw(part, matrices.peek(), consumer, light, NO_OVERLAY, 1f, 1f, 1f, 1f);
		matrices.pop();
	}
}
