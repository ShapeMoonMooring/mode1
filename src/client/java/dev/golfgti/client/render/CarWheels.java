package dev.golfgti.client.render;

import dev.golfgti.entity.GolfEntity;
import dev.golfgti.tuning.Tuning;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import static dev.golfgti.client.render.GolfRenderer.NO_OVERLAY;

/** Draws the road wheels, and the sprockets and tracks of crawlers. */
final class CarWheels {
	/** Set while {@link #drawTyreBlood} runs: only what is on the tyres is drawn, into a buffer of its own. */
	private static boolean bloodPass;

	/** Blood on the tyres that have been through it, over the wheels already drawn. */
	static void drawTyreBlood(GolfEntity car, float tickDelta, MatrixStack matrices, VertexConsumer consumer, int light, float heave, long mods, float wheelScale) {
		bloodPass = true;
		try {
			drawWheels(car, tickDelta, matrices, consumer, light, 1f, heave, mods, false, wheelScale);
		} finally {
			bloodPass = false;
		}
	}

	/**
	 * @param fittedPass draws only the wheels that wear the workshop's alloys, which have another atlas; otherwise all
	 *                   the rest
	 */
	static void drawWheels(GolfEntity car, float tickDelta, MatrixStack matrices, VertexConsumer consumer, int light, float dull, float heave, long mods, boolean fittedPass, float wheelScale) {
		int rims = Tuning.Slot.WHEELS.of(mods);
		int rimColor = Tuning.RIM_COLORS[Tuning.Slot.RIM_COLOR.of(mods)];
		float rimR = (rimColor >> 16 & 255) / 255f * dull;
		float rimG = (rimColor >> 8 & 255) / 255f * dull;
		float rimB = (rimColor & 255) / 255f * dull;
		float spin = (float) Math.toDegrees(MathHelper.lerp(tickDelta, car.prevWheelRot, car.wheelRot));
		float steer = car.getWheelAngle(tickDelta);
		// The tyres burn away in a fire
		boolean bare = car.getChar() > 0.6f && CarMesh.has("wheel_bare");
		if (!CarMesh.has("wheel")) {
			if (!fittedPass && !bloodPass) {
				drawTracks(car, tickDelta, matrices, consumer, light, dull);
			}
			return;
		}
		boolean rigid = CarMesh.hasAnchor("rigid_axles");
		if (rigid && !fittedPass && !bloodPass) {
			drawAxles(car, tickDelta, matrices, consumer, light, dull, heave, wheelScale);
		}
		int count = 4;
		while (CarMesh.hasAnchor("wheels." + count)) {
			count++;
		}
		for (int axle = 0; axle < count; axle++) {
			// The wheels of a second rear axle share the fate of the ones in front of them
			int i = axle < 4 ? axle : 2 + axle % 2;
			String whole = axle >= 2 && CarMesh.has("wheel_rear") ? "wheel_rear" : "wheel";
			if (car.isBroken(axle < 2 ? GolfEntity.P_FRONT_CLIP : GolfEntity.P_REAR_CLIP) && (axle < 2 ? car.frontWheelsGo() : car.rearWheelsGo())) {
				// The hubs went with that end of the car
				continue;
			}
			float[] at = CarMesh.anchor("wheels." + axle);
			boolean left = at[0] > 0;
			boolean flat = !bare && car.isTyreFlat(i) && !car.isWheelLost(i) && CarMesh.has("tyre");
			boolean alloy = rims != 0 && !bare && !flat && !car.isWheelLost(i);
			float blood = bloodPass ? car.getTyreBlood(i) : 0f;
			if (bloodPass ? blood < 0.03f || bare || flat || car.isWheelLost(i) : alloy != fittedPass) {
				continue;
			}
			float sag = flat ? 0.075f : 0f;
			// Each wheel rides the ground under it while the body moves on its springs
			float travel = MathHelper.lerp(tickDelta, car.prevWheelTravel[i], car.wheelTravel[i]) - heave;
			matrices.push();
			boolean forked = axle < 2 && car.spec.bike && CarMesh.hasAnchor("steering");
			if (forked) {
				// A bike's front wheel swings about the raked steering head with the fork, not about its own centre
				CabinParts.turnFork(matrices, car, tickDelta);
			}
			matrices.translate(at[0], at[1] * wheelScale + travel - sag, at[2]);
			if (wheelScale != 1f) {
				matrices.scale(wheelScale, wheelScale, wheelScale);
			}
			if (rigid && axle < 4) {
				// Both wheels of a rigid axle lean with its beam
				matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(axleTilt(car, tickDelta, axle / 2)));
			}
			if (axle < 2 && !forked) {
				matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(steer));
			}
			if (!left) {
				// The mesh has its outer face on +X; turn it round for the right-hand side
				matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
			}
			float turn = left ? spin : -spin;
			if (bloodPass) {
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(turn));
				String tyre = alloy ? "mod_tyre" + (axle >= 2 && CarMesh.has("wheel_rear") && CarMesh.has("mod_tyre_rear") ? "_rear" : "") : CarMesh.has("tyre") && whole.equals("wheel") ? "tyre" : whole;
				CarMeshDraw.drawGrime(tyre, matrices.peek(), consumer, light, NO_OVERLAY, CarMeshDraw.GRIME_TYRE, blood, 0f, 0f);
			} else if (alloy) {
				// The brake stays put behind the spokes while the wheel turns
				CarMeshDraw.draw("mod_brake_" + Tuning.Slot.BRAKES.of(mods), matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(turn));
				// Twin rear wheels, and those of a second rear axle, have a pair of their own: the outer one dished, the inner beside it
				String pair = axle >= 2 && CarMesh.has("wheel_rear") && CarMesh.has("mod_tyre_rear") ? "_rear" : "";
				CarMeshDraw.draw("mod_rim_" + rims + pair, matrices.peek(), consumer, light, NO_OVERLAY, rimR, rimG, rimB, 1f);
				CarMeshDraw.draw("mod_tyre" + pair, matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
			} else if (car.isWheelLost(i)) {
				// Only the brake disc is left on the hub
				CarMeshDraw.draw("brake", matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
			} else if (flat) {
				// The rim turns inside a tyre that stays squashed against the road
				CarMeshDraw.drawFlatTyre(matrices.peek(), consumer, light, NO_OVERLAY, turn * MathHelper.RADIANS_PER_DEGREE, sag, dull);
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(turn));
				CarMeshDraw.draw("wheel_bare", matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
			} else {
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(turn));
				if (!bare && rimColor != 0xFFFFFF && whole.equals("wheel") && CarMesh.has("tyre")) {
					// Standard wheels resprayed: the rim takes the colour, the tyre does not
					CarMeshDraw.draw("wheel_bare", matrices.peek(), consumer, light, NO_OVERLAY, rimR, rimG, rimB, 1f);
					CarMeshDraw.draw("tyre", matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
				} else {
					CarMeshDraw.draw(bare ? "wheel_bare" : whole, matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
				}
			}
			matrices.pop();
		}
	}

	/** How far a rigid axle is tipped by the ground under its two wheels, in degrees; positive with the left wheel up. */
	static float axleTilt(GolfEntity car, float tickDelta, int pair) {
		float left = MathHelper.lerp(tickDelta, car.prevWheelTravel[pair * 2], car.wheelTravel[pair * 2]);
		float right = MathHelper.lerp(tickDelta, car.prevWheelTravel[pair * 2 + 1], car.wheelTravel[pair * 2 + 1]);
		return (float) Math.toDegrees(Math.atan2(left - right, 2 * car.spec.track));
	}

	/**
	 * Rigid axles (parts axle_0 and axle_1, each with an anchor at the middle of its beam): the whole axle, with its
	 * springs and dampers, rises and falls with its two wheels and swings about its middle between them.
	 */
	private static void drawAxles(GolfEntity car, float tickDelta, MatrixStack matrices, VertexConsumer consumer, int light, float dull, float heave, float wheelScale) {
		for (int pair = 0; pair < 2; pair++) {
			String part = "axle_" + pair;
			if (!CarMesh.has(part) || !CarMesh.hasAnchor(part)) {
				continue;
			}
			if (car.isBroken(pair == 0 ? GolfEntity.P_FRONT_CLIP : GolfEntity.P_REAR_CLIP) && (pair == 0 ? car.frontWheelsGo() : car.rearWheelsGo())) {
				continue;
			}
			float[] at = CarMesh.anchor(part);
			float left = MathHelper.lerp(tickDelta, car.prevWheelTravel[pair * 2], car.wheelTravel[pair * 2]);
			float right = MathHelper.lerp(tickDelta, car.prevWheelTravel[pair * 2 + 1], car.wheelTravel[pair * 2 + 1]);
			float lift = (left + right) / 2f - heave + CarMesh.anchor("wheel_radius")[0] * (wheelScale - 1f);
			matrices.push();
			matrices.translate(at[0], at[1] + lift, at[2]);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(axleTilt(car, tickDelta, pair)));
			matrices.translate(-at[0], -at[1], -at[2]);
			CarMeshDraw.draw(part, matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
			matrices.pop();
		}
	}

	/** Crawler tracks: the pads are carried round the sprockets as the machine moves. */
	private static void drawTracks(GolfEntity car, float tickDelta, MatrixStack matrices, VertexConsumer consumer, int light, float dull) {
		if (!CarMesh.has("track_pad") || !CarMesh.hasAnchor("track")) {
			return;
		}
		// Across, height of the sprocket centres, front and rear centres, radius
		float[] track = CarMesh.anchor("track");
		float radius = track[4];
		float run = track[2] - track[3];
		float arc = MathHelper.PI * radius;
		float loop = 2f * (run + arc);
		int pads = Math.max(1, Math.round(loop / CarMesh.anchor("track_pitch")[0]));
		for (int side = 0; side < 2; side++) {
			float moved = side == 0 ? MathHelper.lerp(tickDelta, car.machinery.prevTrackL, car.machinery.trackL) : MathHelper.lerp(tickDelta, car.machinery.prevTrackR, car.machinery.trackR);
			float x = side == 0 ? track[0] : -track[0];
			for (int pad = 0; pad < pads; pad++) {
				// On the ground a pad stays where it is, so against the machine it travels backwards
				float s = MathHelper.floorMod(pad * loop / pads + moved, loop);
				float y;
				float z;
				float turn;
				if (s < run) {
					y = track[1] - radius;
					z = track[2] - s;
					turn = 0f;
				} else if (s < run + arc) {
					turn = (s - run) / radius;
					y = track[1] - radius * MathHelper.cos(turn);
					z = track[3] - radius * MathHelper.sin(turn);
				} else if (s < 2f * run + arc) {
					y = track[1] + radius;
					z = track[3] + (s - run - arc);
					turn = MathHelper.PI;
				} else {
					float round = (s - 2f * run - arc) / radius;
					turn = MathHelper.PI + round;
					y = track[1] + radius * MathHelper.cos(round);
					z = track[2] + radius * MathHelper.sin(round);
				}
				matrices.push();
				matrices.translate(x, y, z);
				matrices.multiply(RotationAxis.POSITIVE_X.rotation(turn));
				CarMeshDraw.draw("track_pad", matrices.peek(), consumer, light, NO_OVERLAY, dull, dull, dull, 1f);
				matrices.pop();
			}
		}
	}
}
