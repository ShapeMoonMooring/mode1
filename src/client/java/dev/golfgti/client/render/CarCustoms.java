package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.tuning.Tuning;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import static dev.golfgti.client.render.CarPanels.*;
import static dev.golfgti.client.render.GolfRenderer.FULL_BRIGHT;
import static dev.golfgti.client.render.GolfRenderer.NO_OVERLAY;
import static dev.golfgti.client.render.GolfRenderer.WHITE;

/** What the customs workshop has fitted this frame: bolt-on parts, paintwork finishes and glowing fittings. */
final class CarCustoms {
	private static final Identifier FLAKE = GolfGti.id("textures/entity/customs_flake.png");
	private static final Identifier CHROME = GolfGti.id("textures/entity/customs_chrome.png");
	private static final Identifier GLOW = GolfGti.id("textures/entity/customs_glow.png");
	private static final Identifier[] LIVERIES = {null, GolfGti.id("textures/entity/livery_1.png"), GolfGti.id("textures/entity/livery_2.png"),
			GolfGti.id("textures/entity/livery_3.png"), GolfGti.id("textures/entity/livery_4.png"), GolfGti.id("textures/entity/livery_5.png")};
	private static final int[] LIVERY_KINDS = {0, CarMeshDraw.OVER_STRIPES, CarMeshDraw.OVER_STRIPES, CarMeshDraw.OVER_SIDE, CarMeshDraw.OVER_SIDE, CarMeshDraw.OVER_ROOF};

	/** Parts the customs workshop has bolted to the shell this frame, and what each hangs on. */
	final List<String> fitted = new ArrayList<>();
	final List<MatrixStack.Entry> fittedAt = new ArrayList<>();
	/** Where pop-up headlamps are this frame, or null if the car has none. */
	MatrixStack.Entry pods;
	MatrixStack.Entry toolAt;

	/**
	 * A blade or tipper body is drawn unbent, so what rides on it must be too: sets the crash deformation aside for a
	 * part on the tool and returns what was in force, to be put back after the part is drawn.
	 */
	CrashDeform unbend(MatrixStack.Entry at) {
		CrashDeform bent = CarMesh.deform();
		if (bent != null && at == this.toolAt) {
			CarMesh.setDeform(null);
		}
		return bent;
	}

	void fit(String part, int option, MatrixStack.Entry at) {
		if (option != 0) {
			this.fitted.add(part + option);
			this.fittedAt.add(at);
		}
	}

	/** The paint shop's work over the colour coat: metallic flake, pearl, a flat or a chromed finish, and liveries. */
	void drawPaintwork(long mods, MatrixStack.Entry body, MatrixStack.Entry[] at, boolean[] stock, VertexConsumerProvider vertexConsumers, int light,
			float red, float green, float blue) {
		switch (Tuning.Slot.FINISH.of(mods)) {
			case 1 -> overlay(FLAKE, CarMeshDraw.OVER_FLAKE, 1f, 1f, 1f, 0.42f, body, at, stock, vertexConsumers, light);
			case 2 -> {
				// Pearl throws back another colour where the light falls across it
				overlay(WHITE, CarMeshDraw.OVER_PEARL, 0.35f + 0.65f * green, 0.35f + 0.65f * blue, 0.35f + 0.65f * red, 0.42f, body, at, stock, vertexConsumers, light);
				overlay(FLAKE, CarMeshDraw.OVER_FLAKE, 1f, 1f, 1f, 0.22f, body, at, stock, vertexConsumers, light);
			}
			case 3 -> overlay(WHITE, CarMeshDraw.OVER_FLAT, red * 0.8f, green * 0.8f, blue * 0.8f, 0.75f, body, at, stock, vertexConsumers, light);
			case 4 -> overlay(CHROME, CarMeshDraw.OVER_CHROME, 0.5f + 0.5f * red, 0.5f + 0.5f * green, 0.5f + 0.5f * blue, 0.9f, body, at, stock, vertexConsumers, light);
			default -> {
			}
		}
		int livery = Tuning.Slot.LIVERY.of(mods);
		if (livery != 0 && !CarMesh.has("mod_livery_" + livery)) {
			// White on a dark car, black on a pale one; the flames keep their own colours
			float ink = livery == 4 || 0.3f * red + 0.59f * green + 0.11f * blue < 0.62f ? 0.96f : 0.07f;
			overlay(LIVERIES[livery], LIVERY_KINDS[livery], ink, ink, ink, 1f, body, at, stock, vertexConsumers, light);
		}
	}

	/** The lacquer's reflections over the paint; none on a flat finish, and chrome has its own. */
	void drawSheen(long mods, float strength, MatrixStack.Entry body, MatrixStack.Entry[] at, boolean[] stock, VertexConsumerProvider vertexConsumers, int light) {
		int finish = Tuning.Slot.FINISH.of(mods);
		if (finish != 3 && finish != 4 && strength > 0.02f) {
			overlay(GolfRenderer.SHEEN, CarMeshDraw.OVER_SHEEN, 1f, 1f, 1f, strength, body, at, stock, vertexConsumers, light);
			if (CarMeshDraw.daylight > 0.05f) {
				overlay(WHITE, CarMeshDraw.OVER_GLINT, 1f, 1f, 1f, strength, body, at, stock, vertexConsumers, light);
			}
		}
	}

	private static boolean sharedByFittings(int kind) {
		return kind <= CarMeshDraw.OVER_PEARL || kind >= CarMeshDraw.OVER_SHEEN;
	}

	private void overlay(Identifier texture, int kind, float r, float g, float b, float a, MatrixStack.Entry body, MatrixStack.Entry[] at, boolean[] stock,
			VertexConsumerProvider vertexConsumers, int light) {
		VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentCull(texture));
		CarMeshDraw.drawOverlay("body_paint", body, consumer, light, NO_OVERLAY, kind, r, g, b, a);
		if (this.pods != null && sharedByFittings(kind)) {
			CarMeshDraw.drawOverlay("pod_paint", this.pods, consumer, light, NO_OVERLAY, kind, r, g, b, a);
		}
		if (this.toolAt != null && sharedByFittings(kind)) {
			// The finish covers a tipper's body and a blade's back as it does the cab
			CrashDeform bent = unbend(this.toolAt);
			CarMeshDraw.drawOverlay("tool_paint", this.toolAt, consumer, light, NO_OVERLAY, kind, r, g, b, a);
			CarMesh.setDeform(bent);
		}
		for (int i = 0; i < PANELS.length; i++) {
			// Artwork on the flanks stops short of the bumpers
			if (stock[i] && (kind != CarMeshDraw.OVER_SIDE || i != 1 && i != 2)) {
				CarMeshDraw.drawOverlay(PANELS[i] + "_paint", at[i], consumer, light, NO_OVERLAY, kind, r, g, b, a);
			}
		}
		if (!this.fitted.isEmpty() && sharedByFittings(kind)) {
			consumer = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(texture));
			for (int i = 0; i < this.fitted.size(); i++) {
				CrashDeform bent = unbend(this.fittedAt.get(i));
				CarMeshDraw.drawOverlay(this.fitted.get(i) + "_paint", this.fittedAt.get(i), consumer, light, NO_OVERLAY, kind, r, g, b, a);
				CarMesh.setDeform(bent);
			}
		}
	}

	/** Light the workshop's fittings give off: rally lamps on main beam, and neon tubes with their pool of colour on the road. */
	void drawGlows(GolfEntity car, long mods, int frontBumper, MatrixStack.Entry body, MatrixStack.Entry bumper, VertexConsumerProvider vertexConsumers, float road) {
		if (frontBumper == 3 && car.isHighBeamOn()) {
			CarMeshDraw.draw("mod_bumper_front_3_glow", bumper, vertexConsumers.getBuffer(RenderLayer.getEyes(CarMesh.CUSTOMS)), FULL_BRIGHT, NO_OVERLAY, 1f, 1f, 1f, 1f);
		}
		String pod = "mod_bonnet_" + Tuning.Slot.BONNET.of(mods);
		int podAt = this.fitted.indexOf(pod);
		if (podAt >= 0 && car.isHighBeamOn() && CarMesh.has(pod + "_glow")) {
			// A lamp pod on the bonnet burns with the main beam, and lifts with the bonnet
			CarMeshDraw.draw(pod + "_glow", this.fittedAt.get(podAt), vertexConsumers.getBuffer(RenderLayer.getEyes(CarMesh.CUSTOMS)), FULL_BRIGHT, NO_OVERLAY, 1f, 1f, 1f, 1f);
		}
		int neon = Tuning.NEON_COLORS[Tuning.Slot.NEON.of(mods)];
		if (neon == 0) {
			return;
		}
		float r = (neon >> 16 & 255) / 255f;
		float g = (neon >> 8 & 255) / 255f;
		float b = (neon & 255) / 255f;
		CarMeshDraw.draw("mod_neon", body, vertexConsumers.getBuffer(RenderLayer.getEyes(CarMesh.CUSTOMS)), FULL_BRIGHT, NO_OVERLAY, r, g, b, 1f);
		if (car.isOnGround() && !car.isOverturned()) {
			VertexConsumer pool = vertexConsumers.getBuffer(RenderLayer.getEyes(GLOW));
			float y = road + 0.03f;
			float[][] corners = {{-1.8f, -3.1f, 0f, 1f}, {-1.8f, 3.1f, 0f, 0f}, {1.8f, 3.1f, 1f, 0f}, {1.8f, -3.1f, 1f, 1f}};
			for (float[] corner : corners) {
				pool.vertex(body.getPositionMatrix(), corner[0], y, corner[1]).color((int) (r * 200f), (int) (g * 200f), (int) (b * 200f), 255)
						.texture(corner[2], corner[3]).overlay(NO_OVERLAY).light(FULL_BRIGHT).normal(body, 0f, 1f, 0f);
			}
		}
	}
}
