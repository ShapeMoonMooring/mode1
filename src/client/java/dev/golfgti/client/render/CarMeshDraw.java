package dev.golfgti.client.render;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.golfgti.client.render.CarMesh.*;

/** Draws the selected car model: parts, lamp, paint and glass overlays, grime and flat tyres. */
final class CarMeshDraw {
	private CarMeshDraw() {
	}

	public static void draw(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float r, float g, float b, float a) {
		draw(part, entry, consumer, light, overlay, r, g, b, a, ALL, false);
	}

	/**
	 * Draws the lamp overlays of a part in the given quadrants. The front indicators live in the bumper: with it
	 * gone, the overlays low down on the nose are left out.
	 */
	public static void drawLamps(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float strength, int quadrants, boolean frontBumperLost) {
		draw(part, entry, consumer, light, overlay, strength, strength, strength, 1f, quadrants, frontBumperLost);
	}

	/** Lamp overlays lit by a bulb of some colour. */
	public static void drawLamps(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float r, float g, float b, int quadrants, boolean frontBumperLost) {
		draw(part, entry, consumer, light, overlay, r, g, b, 1f, quadrants, frontBumperLost);
	}

	// What the paint shop lays over the paint: finishes, mapped by where and which way a face lies, and liveries
	public static final int OVER_FLAKE = 0;
	public static final int OVER_CHROME = 1;
	public static final int OVER_FLAT = 2;
	public static final int OVER_PEARL = 3;
	/** Stripes laid from above, nose to tail. */
	public static final int OVER_STRIPES = 4;
	/** Artwork down each flank: the texture's upper half for the right-hand side, its lower half for the left. */
	public static final int OVER_SIDE = 5;
	public static final int OVER_ROOF = 6;
	/** The clear coat: what the lacquer throws back of the sky and the ground, by where it is seen from. */
	public static final int OVER_SHEEN = 7;

	/** Where the sun stands (a unit vector in the world) and how much day there is, 0 to 1; set before a sheen is drawn. */
	static float sunX, sunY = 1f, sunZ, daylight = 1f;

	public static void drawOverlay(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, int kind, float r, float g, float b, float a) {
		float[] data = part(part);
		if (data == null) {
			return;
		}
		float length = Math.max(1f, current.nose - current.tail);
		if (kind == OVER_SHEEN || kind == OVER_GLINT) {
			drawSheen(part, data, entry, consumer, light, overlay, a, kind == OVER_GLINT);
			return;
		}
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			if (hidden(part, data, q)) {
				continue;
			}
			float ny = data[q + 21];
			float ax = Math.abs(data[q + 20]);
			float ay = Math.abs(ny);
			float az = Math.abs(data[q + 22]);
			boolean flank = ax >= ay && ax >= az;
			if (kind == OVER_STRIPES && (flank || ny < -0.3f) || kind == OVER_SIDE && !flank || kind == OVER_ROOF && ny < 0.8f) {
				continue;
			}
			boolean skip = false;
			for (int v = 0; v < 4; v++) {
				float x = data[q + v * 5];
				float y = data[q + v * 5 + 1];
				float z = data[q + v * 5 + 2];
				float alpha = a;
				float u = 0.5f;
				float w = 0.5f;
				switch (kind) {
					case OVER_FLAKE -> {
						u = (flank ? z : x) * 3.1f;
						w = (flank || az >= ay ? -y : z) * 3.1f;
					}
					case OVER_CHROME -> {
						// Faces that look up show the sky, flanks the horizon and the road under it
						u = (flank ? z : x) * 0.21f + y * 0.07f;
						w = Math.min(0.98f, Math.max(0.02f, 0.47f - ny * 0.36f + (1.15f - y) * 0.11f));
					}
					case OVER_PEARL -> alpha = a * Math.min(1f, 0.2f + 0.8f * Math.max(0f, ny) + 0.3f * ax);
					case OVER_STRIPES -> {
						u = (x + 1f) * 0.5f;
						w = z * 0.5f;
					}
					case OVER_SIDE -> {
						float along = (z - current.tail) / length;
						float down = Math.min(1f, Math.max(0f, (1.70f - y) / 1.5f));
						u = x > 0f ? 1f - along : along;
						w = (x > 0f ? 0.5f : 0f) + 0.5f * Math.min(0.998f, Math.max(0.002f, down));
					}
					case OVER_ROOF -> {
						skip |= y < current.top - 0.09f;
						u = x * 0.75f;
						w = z * 0.75f;
					}
					default -> {
					}
				}
				CUSTOM_U[v] = u;
				CUSTOM_V[v] = w;
				CUSTOM_A[v] = alpha;
			}
			if (!skip) {
				emit(data, q, entry, consumer, light, overlay, r, g, b, 255, null, true);
			}
		}
	}

	private static final Vector3f SEEN = new Vector3f();
	private static final Vector3f FACING = new Vector3f();
	/** Drawn with {@link GolfRenderer#SHEEN}: the surroundings as the lacquer mirrors them. */
	public static final int OVER_GLINT = 8;
	/** Above 0, {@link #drawGlass} lays the sheen over the panes instead of drawing them, this strong. */
	static float glassSheen;
	static boolean glassGlint;

	/**
	 * The reflection in the lacquer. The eye's ray is thrown back off the surface at each corner and its height
	 * looked up in a strip of sky over ground (the texture's v), so the horizon runs as a crisp line along the
	 * flanks and over the bonnet; glancing faces reflect the most. The glint is the sun itself, where the ray meets it.
	 */
	private static void drawSheen(String part, float[] data, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float strength, boolean glint) {
		float[] smooth = CarMesh.smooth(data);
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			if (!hidden(part, data, q) && sheen(data, q, smooth, entry, strength, glint)) {
				tinted = true;
				emit(data, q, entry, consumer, light, overlay, 1f, 1f, 1f, 255, null, true);
				tinted = false;
			}
		}
	}

	/** Sets a quad's corners up for the sheen or the glint; false if nothing of it would show. */
	private static boolean sheen(float[] data, int q, float[] smooth, MatrixStack.Entry entry, float strength, boolean glint) {
		Matrix4f matrix = entry.getPositionMatrix();
		Matrix3f turn = entry.getNormalMatrix();
		float day = 0.22f + 0.78f * daylight;
		int n = q / QUAD_FLOATS * 12;
		float most = 0f;
		for (int v = 0; v < 4; v++) {
			matrix.transformPosition(data[q + v * 5], data[q + v * 5 + 1], data[q + v * 5 + 2], SEEN).normalize();
			turn.transform(smooth[n + v * 3], smooth[n + v * 3 + 1], smooth[n + v * 3 + 2], FACING).normalize();
			float facing = SEEN.dot(FACING);
			float rx = SEEN.x - 2f * facing * FACING.x;
			float ry = SEEN.y - 2f * facing * FACING.y;
			float rz = SEEN.z - 2f * facing * FACING.z;
			float alpha;
			if (facing > 0f) {
				// Seen from behind: the inside of a pane
				alpha = 0f;
			} else if (glint) {
				float sun = rx * sunX + ry * sunY + rz * sunZ;
				alpha = sun > 0.86f ? (sun - 0.86f) / 0.14f : 0f;
				alpha *= alpha * alpha * daylight * 0.85f;
			} else {
				float glance = 1f + facing;
				alpha = 0.30f + 0.70f * glance * glance;
			}
			alpha = Math.min(1f, alpha * strength);
			most = Math.max(most, alpha);
			CUSTOM_U[v] = 0.5f;
			CUSTOM_V[v] = glint ? 0.5f : Math.min(0.995f, Math.max(0.005f, 0.5f - 0.5f * ry));
			CUSTOM_A[v] = alpha;
			CUSTOM_RGB[v * 3] = glint ? 1f : day;
			CUSTOM_RGB[v * 3 + 1] = glint ? 1f : day;
			CUSTOM_RGB[v * 3 + 2] = glint ? 0.94f : Math.min(1f, day * 1.06f);
		}
		return most > 0.012f;
	}

	/** Draws the quads of a part that lie in the given quadrants of the car. */
	private static void draw(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float r, float g, float b, float a, int quadrants, boolean noBumperLamps) {
		float[] data = part(part);
		if (data == null || quadrants == 0) {
			return;
		}
		int alpha = (int) (a * 255f);
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			if (hidden(part, data, q)) {
				continue;
			}
			if (quadrants != ALL) {
				boolean left = data[q] + data[q + 10] > 0;
				boolean front = data[q + 2] + data[q + 12] > 0;
				if ((quadrants & (front ? left ? FRONT_LEFT : FRONT_RIGHT : left ? REAR_LEFT : REAR_RIGHT)) == 0) {
					continue;
				}
			}
			if (noBumperLamps && data[q + 2] + data[q + 12] > 2f * bumperLampZ && data[q + 1] + data[q + 11] < 1.3f) {
				continue;
			}
			emit(data, q, entry, consumer, light, overlay, r, g, b, alpha, null);
		}
	}

	/**
	 * Draws the chosen window panes of a glass part. With {@code cracks} the texture coordinates are replaced so
	 * that the shattered-glass texture is stretched over each whole pane.
	 */
	public static void drawGlass(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float shade, int panes, boolean cracks) {
		drawGlass(part, entry, consumer, light, overlay, shade, 1f, panes, cracks);
	}

	public static void drawGlass(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float shade, float alpha, int panes, boolean cracks) {
		float[] data = part(part);
		if (data == null || panes == 0) {
			return;
		}
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			if (hidden(part, data, q)) {
				continue;
			}
			int pane = paneOf(data, q);
			if ((panes & pane) != 0 && glassSheen > 0f) {
				if (sheen(data, q, CarMesh.smooth(data), entry, glassSheen, glassGlint)) {
					tinted = true;
					emit(data, q, entry, consumer, light, overlay, 1f, 1f, 1f, 255, null, true);
					tinted = false;
				}
			} else if ((panes & pane) != 0) {
				emit(data, q, entry, consumer, light, overlay, shade, shade, shade, (int) (alpha * 255f), cracks ? paneBounds[Integer.numberOfTrailingZeros(pane)] : null);
			}
		}
	}

	// Grime laid over the paint with its own repeating texture
	public static final int GRIME_DIRT = 0;
	public static final int GRIME_SCRAPES = 1;
	public static final int GRIME_BLOOD = 2;
	public static final int GRIME_GORE = 3;
	/** Blood all round a tyre, at the level in {@code a}. */
	public static final int GRIME_TYRE = 4;
	/** Panes of glass that {@link #drawGrime} is to leave alone; set only while glass is drawn. */
	public static int skipPanes;
	/** Blood thrown up by the wheels, low along the sides: laid with the rest of the blood while it is set. */
	public static float sillBlood;
	/** Where the mesh being drawn ends, for what is spattered on its nose and tail. */
	public static float frontZ = 2.3f;
	public static float rearZ = -2.3f;

	private static float smooth(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return t * t * (3f - 2f * t);
	}

	/**
	 * Draws mud (level in {@code a}) or scraped paint (roof, left and right levels in {@code a, b, c}) over a painted
	 * part. Each vertex gets its own opacity from where it is on the car; the texture is mapped by position.
	 */
	public static void drawGrime(String part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, int kind, float a, float b, float c) {
		float[] data = part(part);
		if (data == null) {
			return;
		}
		boolean blood = kind == GRIME_BLOOD || kind == GRIME_GORE;
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			if (hidden(part, data, q) || skipPanes != 0 && (CarMesh.paneOf(data, q) & skipPanes) != 0) {
				continue;
			}
			float nx = Math.abs(data[q + 20]);
			float ny = Math.abs(data[q + 21]);
			float nz = Math.abs(data[q + 22]);
			float most = 0f;
			for (int v = 0; v < 4; v++) {
				float x = data[q + v * 5];
				float y = data[q + v * 5 + 1];
				float z = data[q + v * 5 + 2];
				float alpha;
				if (kind == GRIME_TYRE) {
					// The tread wears clean on the road as fast as the blood goes; the walls keep theirs for longer
					alpha = nx > ny && nx > nz ? Math.min(1f, a * 2.5f) : a * a * (3f - 2f * a);
				} else if (kind == GRIME_DIRT) {
					// Thick along the sills and behind the wheels, thinning out towards the roof
					alpha = a * (1f - smooth((y - 0.5f) / 0.8f)) + Math.max(0f, a - 0.7f) * 0.8f;
				} else if (kind == GRIME_BLOOD || kind == GRIME_GORE) {
					// On the nose (a), up over the bonnet and the windscreen (b), and on the tail (c)
					float front = a * smooth((z - (frontZ - 1.2f)) / 0.9f);
					float top = b * smooth((y - 0.7f) / 0.3f) * smooth((z - (frontZ - 3.0f)) / 1.2f);
					float rear = c * smooth((rearZ + 1.2f - z) / 0.9f);
					// What the wheels throw up: thick along the sills and round the arches, gone by the door handles
					float low = sillBlood * (1f - smooth((y - 0.4f) / 0.55f)) * smooth((Math.abs(x) - 0.35f) / 0.3f);
					float level = Math.max(Math.max(front, low), Math.max(top, rear)) * 1.5f;
					// A light blow leaves spatter; the smear comes only where a good deal has landed
					alpha = kind == GRIME_BLOOD ? level * 2.2f : smooth((level - 0.3f) / 0.7f);
				} else {
					alpha = Math.max(a * smooth((y - 1.4f) / 0.2f), (x > 0f ? b : c) * smooth((Math.abs(x) - 0.75f) / 0.15f));
				}
				CUSTOM_A[v] = Math.min(1f, alpha);
				most = Math.max(most, alpha);
				if (nx >= ny && nx >= nz) {
					CUSTOM_U[v] = z * 0.5f;
					CUSTOM_V[v] = -y * 0.5f;
				} else if (nz >= ny) {
					CUSTOM_U[v] = x * 0.5f;
					CUSTOM_V[v] = -y * 0.5f;
				} else if (blood) {
					// On a bonnet or a roof the runs in the texture lie the way the wind drags them, rearwards
					CUSTOM_U[v] = x * 0.5f;
					CUSTOM_V[v] = -z * 0.5f;
				} else {
					CUSTOM_U[v] = z * 0.5f;
					CUSTOM_V[v] = x * 0.5f;
				}
				if (kind == GRIME_TYRE) {
					// A wheel is small: the texture is laid finer on it
					CUSTOM_U[v] *= 2.5f;
					CUSTOM_V[v] *= 2.5f;
				}
			}
			if (most > 0.03f) {
				emit(data, q, entry, consumer, light, overlay, 1f, 1f, 1f, 255, null, true);
			}
		}
	}

	/**
	 * Draws the tyre of a punctured wheel: turned by {@code spin} radians, then squashed flat against the ground
	 * {@code sag} below where its tread would be. Returns false if the mesh has no separate tyre.
	 */
	public static boolean drawFlatTyre(MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, float spin, float sag, float shade) {
		float[] data = part("tyre");
		if (data == null) {
			return false;
		}
		Matrix4f matrix = entry.getPositionMatrix();
		float cos = (float) Math.cos(spin);
		float sin = (float) Math.sin(spin);
		float floor = -(anchor("wheel_radius")[0] - sag);
		int tone = (int) (shade * 255f);
		for (int q = 0; q + QUAD_FLOATS <= data.length; q += QUAD_FLOATS) {
			float ny = data[q + 21] * cos - data[q + 22] * sin;
			float nz = data[q + 21] * sin + data[q + 22] * cos;
			for (int v = 0; v < 4; v++) {
				int i = q + v * 5;
				float x = data[i];
				float y = data[i + 1] * cos - data[i + 2] * sin;
				float z = data[i + 1] * sin + data[i + 2] * cos;
				if (y < floor + sag) {
					// The carcass bulges sideways where it is pressed against the road
					x += Math.signum(x) * 0.04f * Math.min(1f, (floor + sag - y) / sag);
					y = Math.max(y, floor);
				}
				consumer.vertex(matrix, x, y, z).color(tone, tone, tone, 255).texture(data[i + 3], data[i + 4]).overlay(overlay).light(light)
						.normal(entry, data[q + 20], ny, nz);
			}
		}
		return true;
	}

	private static final float[] POS = new float[12];
	private static final float[] SHADE = new float[4];
	private static final float[] CUSTOM_U = new float[4];
	private static final float[] CUSTOM_V = new float[4];
	private static final float[] CUSTOM_A = new float[4];
	private static final float[] CUSTOM_RGB = new float[12];
	/** Set while a quad takes its colour corner by corner from {@link #CUSTOM_RGB}. */
	private static boolean tinted;
	private static float[] smoothData;
	private static float[] smoothOf;

	private static void emit(float[] data, int q, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay,
			float r, float g, float b, int alpha, float[] pane) {
		emit(data, q, entry, consumer, light, overlay, r, g, b, alpha, pane, false);
	}

	private static void emit(float[] data, int q, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay,
			float r, float g, float b, int alpha, float[] pane, boolean custom) {
		Matrix4f matrix = entry.getPositionMatrix();
		float nx = data[q + 20];
		float ny = data[q + 21];
		float nz = data[q + 22];
		CrashDeform crash = deform;
		if (data != smoothData) {
			smoothData = data;
			smoothOf = CarMesh.smooth(data);
		}
		float[] smooth = crash == null ? smoothOf : null;
		int corner = q / QUAD_FLOATS * 12;
		for (int v = 0; v < 4; v++) {
			int i = q + v * 5;
			if (crash != null) {
				crash.apply(data[i], data[i + 1], data[i + 2]);
				POS[v * 3] = crash.x;
				POS[v * 3 + 1] = crash.y;
				POS[v * 3 + 2] = crash.z;
				SHADE[v] = crash.shade;
			} else {
				POS[v * 3] = data[i];
				POS[v * 3 + 1] = data[i + 1];
				POS[v * 3 + 2] = data[i + 2];
				SHADE[v] = 1f;
			}
		}
		if (crash != null) {
			// Crumpled panels catch the light differently: take the normal of the bent face
			float ax = POS[3] - POS[0];
			float ay = POS[4] - POS[1];
			float az = POS[5] - POS[2];
			float bx = POS[6] - POS[0];
			float by = POS[7] - POS[1];
			float bz = POS[8] - POS[2];
			float cx = ay * bz - az * by;
			float cy = az * bx - ax * bz;
			float cz = ax * by - ay * bx;
			float length = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
			if (length > 1.0e-6f) {
				float sign = cx * nx + cy * ny + cz * nz < 0 ? -1f / length : 1f / length;
				nx = cx * sign;
				ny = cy * sign;
				nz = cz * sign;
			}
		}
		for (int v = 0; v < 4; v++) {
			int i = q + v * 5;
			float u = data[i + 3];
			float w = data[i + 4];
			if (pane != null) {
				boolean side = Math.abs(data[q + 20]) > 0.7f;
				u = (data[i + (side ? 2 : 0)] - pane[0]) / (pane[1] - pane[0]);
				w = 1f - (data[i + 1] - pane[2]) / (pane[3] - pane[2]);
			}
			if (custom) {
				u = CUSTOM_U[v];
				w = CUSTOM_V[v];
			}
			float shade = SHADE[v] * 255f;
			if (tinted) {
				r = CUSTOM_RGB[v * 3];
				g = CUSTOM_RGB[v * 3 + 1];
				b = CUSTOM_RGB[v * 3 + 2];
			}
			if (smooth != null) {
				nx = smooth[corner + v * 3];
				ny = smooth[corner + v * 3 + 1];
				nz = smooth[corner + v * 3 + 2];
			}
			consumer.vertex(matrix, POS[v * 3], POS[v * 3 + 1], POS[v * 3 + 2])
					.color((int) (r * shade), (int) (g * shade), (int) (b * shade), custom ? (int) (CUSTOM_A[v] * 255f) : alpha)
					.texture(u, w)
					.overlay(overlay)
					.light(light)
					.normal(entry, nx, ny, nz);
		}
	}
}
