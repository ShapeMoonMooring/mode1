package dev.golfgti.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.golfgti.GolfGti;
import dev.golfgti.client.config.GolfGtiConfig;
import dev.golfgti.entity.GolfEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Instrument cluster shown to the driver: rev counter, speedometer, fuel, gear and warning lamps. */
public final class DashHud {
	private static final Identifier TEXTURE = GolfGti.id("textures/gui/cluster.png");
	private static final float SCALE = 0.62f;
	private static final int WIDTH = 256;
	private static final int HEIGHT = 112;
	private static final int SHEET = 512;
	// Sheet layout, mirrored from tools/gen_gui.py: face 2 texels per unit, glare under it, needle sprites, lamp cells of 48 texels
	private static final int GLARE_V = 224;
	private static final int LAMP_V = 336;
	private static final int LAMP_CELL = 48;
	// Needle sprites: u, v, texel width, texel height, unit width, unit height, pivot unit y from the sprite top
	private static final int[] BIG = {256, 224, 24, 106, 12, 53, 42};
	private static final int[] FUEL = {312, 224, 16, 52, 8, 26, 19};
	private static final int[] TEMP = {352, 224, 16, 42, 8, 21, 14};

	private DashHud() {
	}

	public static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		GolfGtiConfig config = GolfGtiConfig.get();
		if (client.player == null || client.options.hudHidden || !config.hud || !(client.player.getVehicle() instanceof GolfEntity car)
				|| car.getControllingPassenger() != client.player) {
			return;
		}
		float delta = tickCounter.getTickDelta(false);
		TextRenderer text = client.textRenderer;
		MatrixStack matrices = context.getMatrices();
		matrices.push();
		float scale = SCALE * config.hudScale / 100f;
		boolean right = config.hudCorner == GolfGtiConfig.Corner.BOTTOM_RIGHT || config.hudCorner == GolfGtiConfig.Corner.TOP_RIGHT;
		boolean bottom = config.hudCorner == GolfGtiConfig.Corner.BOTTOM_RIGHT || config.hudCorner == GolfGtiConfig.Corner.BOTTOM_LEFT;
		// The lamp row and radio line sit above the cluster, so a top corner leaves room for them
		matrices.translate(right ? context.getScaledWindowWidth() - WIDTH * scale - 4 : 4, bottom ? context.getScaledWindowHeight() - HEIGHT * scale - 4 : 20, 0);
		matrices.scale(scale, scale, 1f);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		context.drawTexture(TEXTURE, 0, 0, WIDTH, HEIGHT, 0f, 0f, WIDTH * 2, HEIGHT * 2, SHEET, SHEET);

		boolean ignitionOn = car.getEngineState() != GolfEntity.ENGINE_OFF;
		float rpm = MathHelper.lerp(delta, car.prevRpm, car.getRpm());
		float kmh = Math.abs(car.getSpeed()) * 3.6f;
		needle(context, 58, 56, BIG, -135f + 270f * MathHelper.clamp(rpm / 7000f, 0f, 1f));
		needle(context, 198, 56, BIG, -135f + 270f * MathHelper.clamp(kmh / 220f, 0f, 1f));
		needle(context, 128, 84, FUEL, -60f + 120f * MathHelper.clamp(car.getFuel() / car.spec.tank, 0f, 1f));
		needle(context, 128, 105, TEMP, -50f + 100f * car.getTemp());
		context.drawTexture(TEXTURE, 0, 0, WIDTH, HEIGHT, 0f, GLARE_V, WIDTH, HEIGHT, SHEET, SHEET);
		// The readouts go above anything the hotbar drew under the cluster: its items fill the depth buffer there
		matrices.translate(0f, 0f, 900f);

		// Warning lamps for the things that wear out or get forgotten, in a row above the cluster
		boolean slow = car.age % 16 < 8;
		int lampX = WIDTH - 14;
		if (!car.spec.bike && !car.isBelted(client.player) && (Math.abs(car.getSpeed()) < 3f || slow)) {
			lamp(context, 3, lampX, -15, 1);
		}
		if (car.getTyreWear() > 0.8f || (car.getParts() & (GolfEntity.P_TYRE * 15 | GolfEntity.P_WHEEL * 15)) != 0) {
			lamp(context, 4, lampX - 14, -15, 1);
		}
		// Lit for hot brakes, blinking for pads nearly gone
		if (car.brakeHeat > 0.6f || car.getPadWear() >= dev.golfgti.entity.Wear.PADS_LOW && slow) {
			lamp(context, 2, lampX - 28, -15, 1);
		}
		// Blinking when it boils, lit when the coolant is low
		if (car.getTemp() > 0.85f && slow || car.getTemp() <= 0.85f && car.getCoolant() < 0.4f) {
			lamp(context, 1, lampX - 42, -15, 1);
		}
		if (car.getEngineState() == GolfEntity.ENGINE_CRANKING || car.isEngineRunning() && (car.getEngineHealth() < 0.3f || car.getRpm() < car.spec.idleRpm * 0.67f)) {
			lamp(context, 0, lampX - 56, -15, 1);
		}

		boolean blink = car.isBlinkLit();
		if (car.isSignalling(true) && blink) {
			lamp(context, 0, 109, 5, 0);
		}
		if (car.isSignalling(false) && blink) {
			lamp(context, 1, 135, 5, 0);
		}
		if (car.isHighBeamOn()) {
			lamp(context, 2, 122, 5, 0);
		} else if (car.getLights() != GolfEntity.LIGHTS_OFF) {
			lamp(context, 3, 122, 5, 0);
		}
		if (car.hasSwitch(GolfEntity.F_HANDBRAKE)) {
			lamp(context, 4, 109, 19, 0);
		}
		if (car.getFuel() < 7f) {
			lamp(context, 5, 135, 19, 0);
		}
		// The engine lamp flickers once the engine is hurt or losing coolant
		boolean engineFault = car.getEngineHealth() < 0.6f || car.isBroken(GolfEntity.P_RADIATOR);
		if (!car.isEngineRunning() || engineFault && car.age % 12 < 6) {
			lamp(context, 6, 122, 19, 0);
		}
		if (car.hasSwitch(GolfEntity.F_HAZARD) && blink) {
			lamp(context, 7, 109, 34, 0);
		}
		if (car.hasSwitch(GolfEntity.F_WIPERS)) {
			lamp(context, 8, 135, 34, 0);
		}

		int gear = car.getGear();
		String gearName = gear < 0 ? "R" : gear == 0 ? "N" : Integer.toString(gear);
		matrices.push();
		matrices.translate(128, 35, 0);
		matrices.scale(1.6f, 1.6f, 1f);
		context.drawCenteredTextWithShadow(text, gearName, 0, 0, gear < 0 ? 0xFFFF5040 : ignitionOn ? 0xFFFFFFFF : 0xFF909090);
		matrices.pop();
		if (car.isManualClutch()) {
			context.drawCenteredTextWithShadow(text, Text.translatable("golfgti.hud.manual"), 128, 50, 0xFFFFB84A);
		}
		if (car.hasSwitch(GolfEntity.F_AUTO_SHIFT)) {
			context.drawCenteredTextWithShadow(text, Text.translatable("golfgti.hud.auto"), 128, 50, 0xFF60DC5A);
		}
		// What the off-road gear is doing, over the dials
		java.util.List<Text> gear4x4 = new java.util.ArrayList<>();
		if (car.isLowRange()) {
			gear4x4.add(Text.translatable(car.isDescentControl() ? "golfgti.hud.descent" : "golfgti.hud.low"));
		}
		if (car.lockLevel() > 0) {
			gear4x4.add(Text.translatable("golfgti.hud.locks", car.lockLevel()));
		}
		if (car.isAiredDown()) {
			gear4x4.add(Text.translatable("golfgti.hud.soft"));
		}
		if (car.isWinching()) {
			gear4x4.add(Text.translatable("golfgti.hud.winch"));
		}
		if (car.getBog() > 0.25f) {
			gear4x4.add(Text.translatable("golfgti.hud.bogged"));
		}
		int at = 252;
		for (int i = gear4x4.size() - 1; i >= 0; i--) {
			at -= text.getWidth(gear4x4.get(i));
			context.drawTextWithShadow(text, gear4x4.get(i), at, -11, i == gear4x4.size() - 1 && car.getBog() > 0.25f ? 0xFFFF5040 : 0xFF60DC5A);
			at -= 8;
		}
		boolean mph = config.units == GolfGtiConfig.Units.MPH;
		context.drawCenteredTextWithShadow(text, Integer.toString(Math.round(mph ? kmh * 0.621371f : kmh)), 198, 84, 0xFFE8E8E0);
		context.drawCenteredTextWithShadow(text, odometer(car.getOdometer(), mph), 56, 84, 0xFFA8A8B0);
		if (!car.getRadioTrack().isEmpty()) {
			String playing = text.trimToWidth(dev.golfgti.client.radio.TrackLibrary.displayName(car.getRadioTrack()), 160);
			context.drawTextWithShadow(text, Text.translatable("golfgti.radio.now_playing", playing), 4, -11, 0xFFFFB84A);
		}
		matrices.pop();
	}

	private static int odometerTenths = Integer.MIN_VALUE;
	private static boolean odometerMph;
	private static String odometerText = "";

	/** The odometer text changes only every tenth of a unit, so it is formatted only then. */
	private static String odometer(float km, boolean mph) {
		float value = mph ? km * 0.621371f : km;
		int tenths = Math.round(value * 10f);
		if (tenths != odometerTenths || mph != odometerMph) {
			odometerTenths = tenths;
			odometerMph = mph;
			odometerText = String.format(mph ? "%06.1f mi" : "%06.1f km", value);
		}
		return odometerText;
	}

	/** A textured needle turning about its hub at (cx, cy); the shadow falls down and right whatever the angle. */
	private static void needle(DrawContext context, int cx, int cy, int[] sprite, float degrees) {
		MatrixStack matrices = context.getMatrices();
		for (int pass = 0; pass < 2; pass++) {
			matrices.push();
			matrices.translate(cx + (pass == 0 ? 0.9f : 0f), cy + (pass == 0 ? 1.4f : 0f), 0);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
			int u = sprite[0] + (pass == 0 ? sprite[2] + 4 : 0);
			context.drawTexture(TEXTURE, -sprite[4] / 2, -sprite[6], sprite[4], sprite[5], (float) u, (float) sprite[1], sprite[2], sprite[3], SHEET, SHEET);
			matrices.pop();
		}
	}

	/** Lamp cells are 48 texels (16 units, a 12 unit symbol inside a glow margin) in two rows of the sheet. */
	private static void lamp(DrawContext context, int index, int x, int y, int row) {
		context.drawTexture(TEXTURE, x - 2, y - 2, 16, 16, index * (float) LAMP_CELL, (float) (LAMP_V + row * LAMP_CELL), LAMP_CELL, LAMP_CELL, SHEET, SHEET);
	}
}
