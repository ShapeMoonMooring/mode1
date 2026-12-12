package dev.golfgti.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.golfgti.GolfGti;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.entity.TrailerEntity;
import dev.golfgti.tuning.Tuning;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Quaternionf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The car trailer, drawn from the mesh tools/gen_trailer.py generates (models/entity/car_trailer.json): chassis, deck,
 * mudguards, drawbar and the rest as they stand; two wheels that turn with the distance run; two ramps that lie
 * out behind when empty and stand up against the tail when a car is aboard; a jockey wheel that folds away once it is
 * hitched; and lamp overlays lit from the vehicle towing it.
 */
public class TrailerRenderer extends EntityRenderer<TrailerEntity> {
	private static final Logger LOGGER = LoggerFactory.getLogger("golfgti");
	private static final Identifier TEXTURE = GolfGti.id("textures/entity/car_trailer.png");
	private static final Identifier MODEL = GolfGti.id("models/entity/car_trailer.json");
	private static final int NO_OVERLAY = OverlayTexture.DEFAULT_UV;
	private static final int FULL_BRIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
	private static final int QUAD_FLOATS = 23;
	// Parts the renderer places itself; every other part is drawn where it stands, the lamp overlays apart
	private static final String WHEEL_L = "wheel_l";
	private static final String WHEEL_R = "wheel_r";
	private static final String RAMP_L = "ramp_l";
	private static final String RAMP_R = "ramp_r";
	private static final String JOCKEY = "jockey";

	private static final Identifier CUSTOMS_MODEL = GolfGti.id("models/entity/car_trailer_customs.json");
	private static final Identifier FLAKE = GolfGti.id("textures/entity/customs_flake.png");
	private static final Identifier CHROME = GolfGti.id("textures/entity/customs_chrome.png");
	private static final Identifier GLOW = GolfGti.id("textures/entity/customs_glow.png");
	// The steelwork that takes the paint; the rest keeps its own colours
	private static final List<String> PAINTED = List.of("chassis", "deck", "headboard", "mudguards", "drawbar");

	private static final Map<String, float[]> PARTS = new HashMap<>();
	private static final Map<String, float[]> FITTINGS = new HashMap<>();
	private static final Map<String, float[]> ANCHORS = new HashMap<>();
	private static ResourceManager loadedFor;

	public TrailerRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 1.6f;
	}

	@Override
	public Identifier getTexture(TrailerEntity entity) {
		return TEXTURE;
	}

	private static void ensureLoaded(ResourceManager manager) {
		if (manager == loadedFor) {
			return;
		}
		loadedFor = manager;
		PARTS.clear();
		FITTINGS.clear();
		ANCHORS.clear();
		try (Reader reader = manager.openAsReader(MODEL)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("parts").entrySet()) {
				PARTS.put(entry.getKey(), floats(entry.getValue().getAsJsonArray()));
			}
			for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("anchors").entrySet()) {
				JsonElement value = entry.getValue();
				ANCHORS.put(entry.getKey(), value.isJsonArray() ? floats(value.getAsJsonArray()) : new float[] {value.getAsFloat()});
			}
		} catch (Exception e) {
			LOGGER.error("Could not load trailer mesh {}", MODEL, e);
		}
		if (manager.getResource(CUSTOMS_MODEL).isPresent()) {
			try (Reader reader = manager.openAsReader(CUSTOMS_MODEL)) {
				for (Map.Entry<String, JsonElement> entry : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("parts").entrySet()) {
					FITTINGS.put(entry.getKey(), floats(entry.getValue().getAsJsonArray()));
				}
			} catch (Exception e) {
				LOGGER.error("Could not load trailer parts {}", CUSTOMS_MODEL, e);
			}
		}
	}

	private static float[] floats(JsonArray array) {
		float[] out = new float[array.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = array.get(i).getAsFloat();
		}
		return out;
	}

	@Override
	public void render(TrailerEntity trailer, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		ensureLoaded(MinecraftClient.getInstance().getResourceManager());
		if (PARTS.isEmpty()) {
			return;
		}
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(tickDelta, trailer.prevYaw, trailer.getYaw())));
		VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		long mods = trailer.getMods();
		int finish = Tuning.Slot.FINISH.of(mods);
		int colour = trailer.getColor();
		// Painted steel is darker in the atlas than the galvanised it covers, so the colour is lifted to match
		float lift = colour == TrailerEntity.BARE_COLOR && finish == 0 ? 1f : 1.45f * (finish == 3 ? 0.8f : 1f);
		float red = Math.min(1f, (colour >> 16 & 255) / 255f * lift);
		float green = Math.min(1f, (colour >> 8 & 255) / 255f * lift);
		float blue = Math.min(1f, (colour & 255) / 255f * lift);
		boolean mudguards = Tuning.Slot.BONNET.of(mods) != 0 && has("bonnet_" + Tuning.Slot.BONNET.of(mods));
		boolean wheels = Tuning.Slot.WHEELS.of(mods) != 0 || Tuning.Slot.TYRES.of(mods) != 0;
		int skirts = Tuning.Slot.SKIRTS.of(mods);
		boolean ramps = skirts != 0 && FITTINGS.containsKey("ramp_" + skirts + "_l");
		for (Map.Entry<String, float[]> part : PARTS.entrySet()) {
			String name = part.getKey();
			if (name.startsWith("lt_") || name.equals(WHEEL_L) || name.equals(WHEEL_R) || name.equals(RAMP_L) || name.equals(RAMP_R) || name.equals(JOCKEY)
					|| mudguards && name.equals("mudguards")) {
				continue;
			}
			if (PAINTED.contains(name)) {
				draw(part.getValue(), matrices.peek(), out, light, red, green, blue);
			} else {
				draw(part.getValue(), matrices.peek(), out, light, 1f, 1f, 1f);
			}
		}

		float spin = MathHelper.lerp(tickDelta, trailer.prevWheelSpin, trailer.wheelSpin);
		if (!wheels) {
			for (String name : new String[] {WHEEL_L, WHEEL_R}) {
				placed(PARTS, name, matrices, out, light, RotationAxis.POSITIVE_X.rotation(spin));
			}
		}
		// Ramps swing from lying out behind (down angle) to standing at the tail (up angle); a positive turn lifts the foot
		float up = MathHelper.lerp(tickDelta, trailer.prevRamp, trailer.ramp);
		float down = ANCHORS.getOrDefault("ramp_down_deg", new float[] {-20f})[0];
		float raised = ANCHORS.getOrDefault("ramp_up_deg", new float[] {90f})[0];
		float angle = MathHelper.lerp(up, down, raised);
		if (!ramps) {
			for (String side : new String[] {"l", "r"}) {
				placed(PARTS, "ramp_" + side, matrices, out, light, RotationAxis.POSITIVE_X.rotationDegrees(angle));
			}
		}
		placed(PARTS, JOCKEY, matrices, out, light, RotationAxis.POSITIVE_X.rotationDegrees(trailer.isHitched() ? 90f : 0f));
		// Asking for another layer's buffer ends the one before it, so each layer is filled in one go
		if (!FITTINGS.isEmpty() && mods != 0L) {
			VertexConsumer custom = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(CarMesh.CUSTOMS));
			if (ramps) {
				for (String side : new String[] {"l", "r"}) {
					placed(FITTINGS, "ramp_" + skirts + "_" + side, ANCHORS.get("ramp_" + side), matrices, custom, light, RotationAxis.POSITIVE_X.rotationDegrees(angle));
				}
			}
			drawFittings(trailer, mods, spin, red, green, blue, matrices, consumers, custom, light);
		}
		if (finish != 0 && finish != 3) {
			overlay(finish, colour, matrices, consumers, light);
		}

		if (trailer.isHitched()) {
			GolfEntity tractor = tractorOf(trailer);
			if (tractor != null) {
				drawLamps(tractor, matrices.peek(), consumers.getBuffer(RenderLayer.getEyes(TEXTURE)));
			}
		}
		matrices.pop();
	}

	/** Draws a part turned about its anchor. */
	private static void placed(Map<String, float[]> from, String name, MatrixStack matrices, VertexConsumer out, int light, Quaternionf turn) {
		placed(from, name, ANCHORS.get(name), matrices, out, light, turn);
	}

	private static void placed(Map<String, float[]> from, String name, float[] at, MatrixStack matrices, VertexConsumer out, int light, Quaternionf turn) {
		float[] data = from.get(name);
		if (data == null || at == null) {
			return;
		}
		matrices.push();
		matrices.translate(at[0], at[1], at[2]);
		matrices.multiply(turn);
		draw(data, matrices.peek(), out, light, 1f, 1f, 1f);
		matrices.pop();
	}

	private static boolean has(String fitting) {
		return FITTINGS.containsKey(fitting);
	}

	/** What the workshop has bolted on: front and rear fittings, the deck, mudguards, wheels, the livery and underglow. */
	private static void drawFittings(TrailerEntity trailer, long mods, float spin, float red, float green, float blue, MatrixStack matrices,
			VertexConsumerProvider consumers, VertexConsumer custom, int light) {
		MatrixStack.Entry body = matrices.peek();
		String[] fitted = {"bumper_front_" + Tuning.Slot.FRONT_BUMPER.of(mods), "bumper_rear_" + Tuning.Slot.REAR_BUMPER.of(mods),
				"spoiler_" + Tuning.Slot.SPOILER.of(mods), "bonnet_" + Tuning.Slot.BONNET.of(mods), "livery_" + Tuning.Slot.LIVERY.of(mods)};
		for (String name : fitted) {
			if (!name.endsWith("_0")) {
				draw(FITTINGS.get(name), body, custom, light, 1f, 1f, 1f);
			}
		}
		int rimColour = Tuning.RIM_COLORS[Tuning.Slot.RIM_COLOR.of(mods)];
		float rr = (rimColour >> 16 & 255) / 255f;
		float rg = (rimColour >> 8 & 255) / 255f;
		float rb = (rimColour & 255) / 255f;
		if (Tuning.Slot.WHEELS.of(mods) != 0 || Tuning.Slot.TYRES.of(mods) != 0) {
			for (String side : new String[] {"wheel_l", "wheel_r"}) {
				float[] at = ANCHORS.get(side);
				if (at == null) {
					continue;
				}
				boolean left = side.equals("wheel_l");
				matrices.push();
				matrices.translate(at[0], at[1], at[2]);
				if (!left) {
					matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f));
				}
				matrices.multiply(RotationAxis.POSITIVE_X.rotation(left ? spin : -spin));
				draw(FITTINGS.get("rim_" + Tuning.Slot.WHEELS.of(mods)), matrices.peek(), custom, light, rr, rg, rb);
				draw(FITTINGS.get("tyre_" + Tuning.Slot.TYRES.of(mods)), matrices.peek(), custom, light, 1f, 1f, 1f);
				matrices.pop();
			}
		}
		VertexConsumer paint = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(CarMesh.CUSTOMS_PAINT));
		for (String name : fitted) {
			if (!name.endsWith("_0")) {
				draw(FITTINGS.get(name + "_paint"), body, paint, light, red, green, blue);
			}
		}
		int neon = Tuning.NEON_COLORS[Tuning.Slot.NEON.of(mods)];
		if (neon != 0 && FITTINGS.containsKey("neon")) {
			float r = (neon >> 16 & 255) / 255f;
			float g = (neon >> 8 & 255) / 255f;
			float b = (neon & 255) / 255f;
			draw(FITTINGS.get("neon"), body, consumers.getBuffer(RenderLayer.getEyes(CarMesh.CUSTOMS)), FULL_BRIGHT, r, g, b);
			if (trailer.isOnGround()) {
				VertexConsumer pool = consumers.getBuffer(RenderLayer.getEyes(GLOW));
				float[][] corners = {{-2.0f, -4.4f, 0f, 1f}, {-2.0f, 4.6f, 0f, 0f}, {2.0f, 4.6f, 1f, 0f}, {2.0f, -4.4f, 1f, 1f}};
				for (float[] corner : corners) {
					pool.vertex(body.getPositionMatrix(), corner[0], 0.03f, corner[1]).color((int) (r * 200f), (int) (g * 200f), (int) (b * 200f), 255)
							.texture(corner[2], corner[3]).overlay(NO_OVERLAY).light(FULL_BRIGHT).normal(body, 0f, 1f, 0f);
				}
			}
		}
	}

	/** Metallic flake, pearl or chrome over the painted steelwork. */
	private static void overlay(int finish, int colour, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		float r = (colour >> 16 & 255) / 255f;
		float g = (colour >> 8 & 255) / 255f;
		float b = (colour & 255) / 255f;
		Identifier texture = finish == 4 ? CHROME : FLAKE;
		float alpha = finish == 4 ? 0.85f : finish == 2 ? 0.3f : 0.4f;
		float or = finish == 4 ? 0.5f + 0.5f * r : finish == 2 ? 0.35f + 0.65f * g : 1f;
		float og = finish == 4 ? 0.5f + 0.5f * g : finish == 2 ? 0.35f + 0.65f * b : 1f;
		float ob = finish == 4 ? 0.5f + 0.5f * b : finish == 2 ? 0.35f + 0.65f * r : 1f;
		VertexConsumer over = consumers.getBuffer(RenderLayer.getEntityTranslucentCull(texture));
		for (String name : PAINTED) {
			drawPlanar(PARTS.get(name), matrices.peek(), over, light, or, og, ob, alpha);
		}
	}

	/** The vehicle whose hitch this trailer hangs on: the nearest one that can tow, around the drawbar's tip. */
	private static GolfEntity tractorOf(TrailerEntity trailer) {
		Vec3d tip = new Vec3d(0, 0.6, TrailerEntity.DRAWBAR).rotateY((float) -Math.toRadians(trailer.getYaw())).add(trailer.getPos());
		List<GolfEntity> near = trailer.getWorld().getEntitiesByClass(GolfEntity.class, trailer.getBoundingBox().expand(8), car -> TrailerEntity.canTow(car.spec));
		GolfEntity best = null;
		double bestDistance = 9;
		for (GolfEntity car : near) {
			double d = car.bodyToWorld(0, 0.6, car.spec.tail - 0.15).squaredDistanceTo(tip);
			if (d < bestDistance) {
				bestDistance = d;
				best = car;
			}
		}
		return best;
	}

	private static void drawLamps(GolfEntity car, MatrixStack.Entry entry, VertexConsumer glow) {
		if (car.getLights() >= GolfEntity.LIGHTS_PARKING) {
			draw(PARTS.get("lt_park"), entry, glow, FULL_BRIGHT, 0.75f);
		}
		if (car.hasDriveFlag(GolfEntity.D_BRAKE)) {
			draw(PARTS.get("lt_brake"), entry, glow, FULL_BRIGHT, 1f);
		}
		if (car.isBlinkLit()) {
			if (car.isSignalling(true)) {
				draw(PARTS.get("lt_left"), entry, glow, FULL_BRIGHT, 1f);
			}
			if (car.isSignalling(false)) {
				draw(PARTS.get("lt_right"), entry, glow, FULL_BRIGHT, 1f);
			}
		}
	}

	private static void draw(float[] data, MatrixStack.Entry entry, VertexConsumer out, int light, float strength) {
		draw(data, entry, out, light, strength, strength, strength);
	}

	private static void draw(float[] data, MatrixStack.Entry entry, VertexConsumer out, int light, float r, float g, float b) {
		if (data == null) {
			return;
		}
		int cr = (int) (r * 255f);
		int cg = (int) (g * 255f);
		int cb = (int) (b * 255f);
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			for (int v = 0; v < 4; v++) {
				int i = q + v * 5;
				out.vertex(entry.getPositionMatrix(), data[i], data[i + 1], data[i + 2])
						.color(cr, cg, cb, 255)
						.texture(data[i + 3], data[i + 4])
						.overlay(NO_OVERLAY)
						.light(light)
						.normal(entry, data[q + 20], data[q + 21], data[q + 22]);
			}
		}
	}

	/** A part drawn again with an overlay texture mapped across it by position, the way the finishes lie over a car's paint. */
	private static void drawPlanar(float[] data, MatrixStack.Entry entry, VertexConsumer out, int light, float r, float g, float b, float a) {
		if (data == null) {
			return;
		}
		int cr = (int) (r * 255f);
		int cg = (int) (g * 255f);
		int cb = (int) (b * 255f);
		int ca = (int) (a * 255f);
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			float nx = Math.abs(data[q + 20]);
			float ny = Math.abs(data[q + 21]);
			float nz = Math.abs(data[q + 22]);
			for (int v = 0; v < 4; v++) {
				int i = q + v * 5;
				float x = data[i];
				float y = data[i + 1];
				float z = data[i + 2];
				float u = nx >= ny && nx >= nz ? z : x;
				float w = ny >= nx && ny >= nz ? z : y;
				out.vertex(entry.getPositionMatrix(), x, y, z)
						.color(cr, cg, cb, ca)
						.texture(u * 0.8f, w * 0.8f)
						.overlay(NO_OVERLAY)
						.light(light)
						.normal(entry, data[q + 20], data[q + 21], data[q + 22]);
			}
		}
	}
}
