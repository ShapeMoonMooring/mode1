package dev.golfgti.client.render;

import dev.golfgti.entity.GolfEntity;
import dev.golfgti.tuning.Tuning;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import static dev.golfgti.client.render.GolfRenderer.FULL_BRIGHT;
import static dev.golfgti.client.render.GolfRenderer.NO_OVERLAY;

/** Draws the additive lamp overlays: parking, beams, brake, reverse and indicator lamps. */
final class CarLamps {
	private static final float[] WARM = {1f, 0.93f, 0.78f};
	private static final float[] RED = {1f, 0.12f, 0.08f};
	private static final float[] WHITE = {1f, 1f, 0.97f};
	private static final float[] AMBER = {1f, 0.58f, 0.08f};
	private static final float[] BLUE = {0.25f, 0.45f, 1f};

	private boolean frontBumperLost;
	/** Where a bike's fork has turned to: its lamps are in parts named <lamp>_fork. */
	private MatrixStack.Entry fork;

	/** Additive overlays for every lamp that is lit, plus the headlight beams. */
	void drawLamps(GolfEntity car, MatrixStack.Entry body, VertexConsumer glow, int light, MatrixStack.Entry pods, MatrixStack.Entry fork) {
		this.fork = fork;
		int lights = car.getLights();
		boolean blink = car.isBlinkLit();
		int bulb = Tuning.LAMP_COLORS[Tuning.Slot.HEADLIGHTS.of(car.getMods())];
		this.frontBumperLost = car.isBroken(GolfEntity.P_BUMPER_F) || car.isLoose(GolfEntity.L_BUMPER_F);
		// A smashed lamp cluster stays dark
		int intact = (car.isBroken(GolfEntity.P_HEAD_L) ? 0 : CarMesh.FRONT_LEFT) | (car.isBroken(GolfEntity.P_HEAD_R) ? 0 : CarMesh.FRONT_RIGHT)
				| (car.isBroken(GolfEntity.P_TAIL_L) ? 0 : CarMesh.REAR_LEFT) | (car.isBroken(GolfEntity.P_TAIL_R) ? 0 : CarMesh.REAR_RIGHT);
		float night = 0.25f + 0.75f * LampGlow.darkness(light, car.getWorld());
		float[] bulbColour = {(bulb >> 16 & 255) / 255f, (bulb >> 8 & 255) / 255f, (bulb & 255) / 255f};
		if (lights >= GolfEntity.LIGHTS_PARKING) {
			halo("lt_park", body, intact, WARM, RED, 0.26f, 0.4f * night);
			lamp("lt_park", body, glow, 0.75f, intact);
			lamp("lt_dash", body, glow, 0.55f, CarMesh.ALL);
		}
		if (lights == GolfEntity.LIGHTS_LOW) {
			lamp("lt_low", body, glow, 1f, intact, bulb);
			halo("lt_low", body, intact, bulbColour, null, 0.5f, 0.9f * night);
			if (pods != null) {
				lamp("pod_lt", pods, glow, 1f, intact, bulb);
				halo("pod_lt", pods, intact, bulbColour, null, 0.55f, night);
			}
			roadLight(car, body, light, bulbColour);
		}
		if (car.isHighBeamOn()) {
			lamp("lt_high", body, glow, 1f, intact, bulb);
			halo("lt_high", body, intact, bulbColour, null, 0.7f, night);
		}
		if (car.hasDriveFlag(GolfEntity.D_BRAKE)) {
			lamp("lt_brake", body, glow, 1f, intact);
			halo("lt_brake", body, intact, null, RED, 0.5f, 1.1f * night);
		}
		if (car.isReverseLightOn()) {
			lamp("lt_rev", body, glow, 1f, intact);
			halo("lt_rev", body, intact, null, WHITE, 0.36f, 0.9f * night);
		}
		if (blink && car.isSignalling(true)) {
			lamp("lt_left", body, glow, 1f, intact);
			halo("lt_left", body, intact, AMBER, AMBER, 0.34f, night);
		}
		if (blink && car.isSignalling(false)) {
			lamp("lt_right", body, glow, 1f, intact);
			halo("lt_right", body, intact, AMBER, AMBER, 0.34f, night);
		}
		if (car.spec.siren && car.hasSwitch(GolfEntity.F_TOOL) && !car.isBroken(GolfEntity.P_ROOF) && car.getChar() < 0.5f) {
			lightBar(car, body, glow, light);
		}
		for (int lock = 1; lock <= car.lockLevel(); lock++) {
			// The lamp in each differential-lock switch
			CarMeshDraw.drawLamps("lt_lock_" + lock, body, glow, FULL_BRIGHT, NO_OVERLAY, 1f, CarMesh.ALL, false);
		}
		if (lights == GolfEntity.LIGHTS_LOW) {
			// Beams are faint in daylight and strong in the dark
			float sky = LightmapTextureManager.getSkyLightCoordinates(light) / 15f;
			float day = car.getWorld() instanceof ClientWorld world ? world.getSkyBrightness(1f) : 1f;
			float strength = 0.10f + 0.34f * (1f - sky * day);
			lamp("beam_low", body, glow, strength, intact, bulb);
			if (car.isHighBeamOn()) {
				lamp("beam_high", body, glow, strength, intact, bulb);
			}
		}
	}

	/**
	 * The light bar: each half flashes twice, then the other, eight ticks a side. Its lenses glow at full strength by
	 * day too; the light they throw on the road shows in the dark.
	 */
	private static void lightBar(GolfEntity car, MatrixStack.Entry body, VertexConsumer glow, int light) {
		int step = Math.floorMod(car.age, 16);
		if (step % 4 >= 2) {
			return;
		}
		boolean left = step < 8;
		String side = left ? "l" : "r";
		CarMeshDraw.drawLamps("lt_siren_" + side, body, glow, FULL_BRIGHT, NO_OVERLAY, 1f, CarMesh.ALL, false);
		LampGlow.flare("lt_siren_" + side, body, CarMesh.ALL, left ? RED : BLUE, left ? RED : BLUE, 0.9f, 1f);
		float sky = LightmapTextureManager.getSkyLightCoordinates(light) / 15f;
		float day = car.getWorld() instanceof ClientWorld world ? world.getSkyBrightness(1f) : 1f;
		float strength = 0.12f + 0.88f * (1f - sky * day);
		CarMeshDraw.drawLamps("beam_siren_" + side, body, glow, FULL_BRIGHT, NO_OVERLAY, strength * (left ? 1f : 0.2f), strength * (left ? 0.12f : 0.4f),
				strength * (left ? 0.1f : 1f), CarMesh.ALL, false);
	}

	/** The halo of a lamp part, on the fork too when the part has a copy there. */
	private void halo(String part, MatrixStack.Entry body, int quadrants, float[] front, float[] rear, float size, float strength) {
		LampGlow.flare(part, body, quadrants, front, rear, size, strength);
		if (this.fork != null && body != this.fork && CarMesh.has(part + "_fork")) {
			LampGlow.flare(part + "_fork", this.fork, quadrants, front, rear, size, strength);
		}
	}

	/** The pool of light the dipped (and main) beam throws on the road ahead. */
	private void roadLight(GolfEntity car, MatrixStack.Entry body, int light, float[] colour) {
		float dark = LampGlow.darkness(light, car.getWorld());
		float z0 = LampGlow.frontZ("lt_low");
		if (dark < 0.15f || Float.isNaN(z0) || !car.isOnGround() || car.isOverturned()) {
			return;
		}
		float y = (float) (car.getY() - MinecraftClient.getInstance().gameRenderer.getCamera().getPos().y + 0.05);
		LampGlow.pool(body, y, z0 - 0.1f, z0 + 9f, 0.6f, 2.4f, colour, 0.5f * dark);
		if (car.isHighBeamOn()) {
			LampGlow.pool(body, y, z0, z0 + 18f, 0.5f, 3.4f, colour, 0.4f * dark);
		}
	}

	private void lamp(String part, MatrixStack.Entry body, VertexConsumer glow, float strength, int quadrants, int bulb) {
		CarMeshDraw.drawLamps(part, body, glow, FULL_BRIGHT, NO_OVERLAY, strength * (bulb >> 16 & 255) / 255f, strength * (bulb >> 8 & 255) / 255f, strength * (bulb & 255) / 255f,
				quadrants, this.frontBumperLost);
		if (this.fork != null && body != this.fork && CarMesh.has(part + "_fork")) {
			lamp(part + "_fork", this.fork, glow, strength, quadrants, bulb);
		}
	}

	private void lamp(String part, MatrixStack.Entry body, VertexConsumer glow, float strength, int quadrants) {
		CarMeshDraw.drawLamps(part, body, glow, FULL_BRIGHT, NO_OVERLAY, strength, quadrants, this.frontBumperLost);
		if (this.fork != null && body != this.fork && CarMesh.has(part + "_fork")) {
			lamp(part + "_fork", this.fork, glow, strength, quadrants);
		}
	}
}
