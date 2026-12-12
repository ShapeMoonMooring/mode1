package dev.golfgti.client.render;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Where a body shell parts when a crash tears a section off it, and where its panels split when they are crushed.
 *
 * A real shell does not come apart along a ruled line, nor along an evenly jagged one. Photographs and crash
 * investigators' accounts of severed cars show a mixture: stretches where the spot welds of a seam have let go one
 * after another, leaving a straight edge with a step where the tear jumped to the next seam; open sheet (roof, floor,
 * wings) torn into tongues that curl back; box members (sills, pillars) snapped short, each at its own place; the
 * inner structure parting somewhere else than the skin over it; bare steel inside every curl; and the wiring loom
 * hanging out of both halves. This cuts a shell's mesh along such lines, one set of them for each of a few variants
 * so that two cars do not tear alike, and adds the curled metal and the wires.
 *
 * Plain arithmetic on the mesh arrays of {@link CarMesh}, with nothing of the game in it.
 */
final class ShellTear {
	/** How many different ways a shell can tear. */
	static final int VARIANTS = 6;
	/** Marks a face that is a torn lip: with it, the section it rides on (bits 0-2) and the tear that bares it (bits 3-5). */
	static final int LIP = 0x40;
	static final int FRONT = 1;
	static final int REAR = 2;
	static final int ROOF = 4;
	/** In a face's rupture marking: an edge curled back from the rupture, there only once it has opened. */
	static final int RUPTURE_LIP = 0x80;
	/** Ruptures to each crush zone; the second opens at a deeper crush than the first. */
	static final int RUPTURES_PER_ZONE = 2;
	static final int ZONES = 7;

	static final int QUAD = 23;
	/** Trim further out than this is the lining of a pillar, and parts with the skin over it. */
	static final float PILLAR_X = 0.78f;

	/**
	 * A part cut up; for each of its faces the section it belongs to, or its {@link #LIP} marking; and the number
	 * (from 1) of the rupture that swallows it, or with {@link #RUPTURE_LIP} of the one that bares it.
	 */
	record Torn(float[] data, byte[] sections, byte[] ruptures) {
	}

	private ShellTear() {
	}

	/**
	 * @param parts   body_paint (the skin), body (trim and structure) and glass, those that there are
	 * @param cuts    where the shell parts: front, rear, the waist under the roof, and the lining over the heads
	 * @param metalUv where in the texture bare steel is, for the inside of torn skin; null leaves it painted
	 * @param wireUv  where black is, for the wiring that hangs out of a tear; null leaves the wiring out
	 */
	static Map<String, Torn> tear(Map<String, float[]> parts, float[] cuts, int variant, float[] metalUv, float[] wireUv) {
		Random random = new Random(7919L * variant + 13);
		ShellRip front = new ShellRip(random, 2, cuts[0], 1f);
		ShellRip rear = new ShellRip(random, 2, cuts[1], 0.7f);
		// The pillars snap some way above the waist
		ShellRip roof = new ShellRip(random, 1, cuts[2] + 0.2f, 1f);
		float[] skin = parts.get("body_paint");
		float half = 0f;
		float top = 0f;
		float roofBack = Float.MAX_VALUE;
		float roofFront = -Float.MAX_VALUE;
		for (int pass = 0; skin != null && pass < 2; pass++) {
			for (int at = 0; at + QUAD <= skin.length; at += QUAD) {
				for (int v = 0; v < 4; v++) {
					half = Math.max(half, Math.abs(skin[at + v * 5]));
					top = Math.max(top, skin[at + v * 5 + 1]);
					// Second time round, with the height of the roof known: how far along the car it reaches
					if (pass == 1 && skin[at + v * 5 + 1] > top - 0.1f && skin[at + 21] > 0.8f) {
						roofBack = Math.min(roofBack, skin[at + v * 5 + 2]);
						roofFront = Math.max(roofFront, skin[at + v * 5 + 2]);
					}
				}
			}
		}
		if (roofBack > roofFront) {
			roofBack = cuts[1];
			roofFront = cuts[0];
		}
		ShellRupture[] ruptures = skin != null ? ShellRupture.all(random, cuts, half, top, roofBack, roofFront) : new ShellRupture[0];
		boolean structure = parts.containsKey("body");
		ShellExtra extra = new ShellExtra(structure ? metalUv : null);
		Map<String, Torn> out = new LinkedHashMap<>();
		if (skin != null) {
			ShellWork work = new ShellWork(skin, extra);
			work.rip(front, 1f, FRONT, true, true, Float.NaN, false);
			work.rip(rear, -1f, REAR, true, true, Float.NaN, false);
			work.rip(roof, 1f, ROOF, true, true, Float.NaN, false);
			for (int i = 0; i < ruptures.length; i++) {
				work.rupture(ruptures[i], i + 1, true);
			}
			out.put("body_paint", work.done());
		}
		if (structure) {
			// The structure parts a little way from where the skin over it does
			ShellWork work = new ShellWork(parts.get("body"), null);
			work.rip(front.inner(), 1f, FRONT, true, false, Float.NaN, false);
			work.rip(rear.inner(), -1f, REAR, true, false, Float.NaN, false);
			// Inside, only the pillar linings tear with the skin; the rest stays unless it is over the heads
			work.rip(roof.inner(), 1f, ROOF, true, false, cuts[3], true);
			for (int i = 0; i < ruptures.length; i++) {
				work.rupture(ruptures[i].inner(), i + 1, false);
			}
			if (wireUv != null) {
				wires(extra, new Random(104729L * variant + 7), cuts[0], 1f, FRONT, wireUv);
				wires(extra, new Random(104729L * variant + 8), cuts[1], -1f, REAR, wireUv);
			}
			work.append(extra);
			out.put("body", work.done());
		}
		if (parts.containsKey("glass")) {
			// Glass does not tear: a pane goes whole with whichever section holds most of it
			ShellWork work = new ShellWork(parts.get("glass"), null);
			work.rip(new ShellRip(cuts[0]), 1f, FRONT, false, false, Float.NaN, false);
			work.rip(new ShellRip(cuts[1]), -1f, REAR, false, false, Float.NaN, false);
			work.rip(roof, 1f, ROOF, false, false, cuts[2], false);
			out.put("glass", work.done());
		}
		return out;
	}

	/**
	 * The wiring loom, pulled out of both sides of a tear: a few strands from the cabin's side and a few from the
	 * section's, each sagging towards the road.
	 *
	 * @param dir which way along the car the section lies from the cabin
	 */
	private static void wires(ShellExtra extra, Random random, float base, float dir, int section, float[] uv) {
		float[] quad = new float[QUAD];
		for (int side = 0; side < 2; side++) {
			// From the cabin towards the section, or back from the section
			float out = side == 0 ? dir : -dir;
			int marking = LIP | (side == 0 ? 0 : section) | section << 3;
			for (int strand = 0; strand < 5; strand++) {
				float x = (random.nextBoolean() ? 1f : -1f) * (strand == 0 ? 0.08f : 0.35f + random.nextFloat() * 0.5f);
				float y = 0.42f + random.nextFloat() * 0.5f;
				float start = base - out * (0.10f + random.nextFloat() * 0.08f);
				float length = 0.26f + random.nextFloat() * 0.32f;
				float drop = Math.min(y - 0.13f, 0.15f + random.nextFloat() * 0.5f);
				float sway = (random.nextFloat() - 0.5f) * 0.16f;
				float phase = random.nextFloat() * 3f;
				float thick = 0.006f + random.nextFloat() * 0.004f;
				float[] last = null;
				for (int k = 0; k <= 5; k++) {
					float s = k / 5f;
					float[] at = {x + sway * (float) Math.sin(s * 2.4f + phase) * s, y - drop * s * s, start + out * length * (float) Math.pow(s, 0.8)};
					if (last != null) {
						// Two ribbons crossed, so that the strand has some thickness from wherever it is seen
						for (int turn = 0; turn < 2; turn++) {
							float wx = turn == 0 ? thick : 0f;
							float wy = turn == 0 ? 0f : thick;
							float[][] corners = {{last[0] - wx, last[1] - wy, last[2]}, {last[0] + wx, last[1] + wy, last[2]},
									{at[0] + wx, at[1] + wy, at[2]}, {at[0] - wx, at[1] - wy, at[2]}};
							for (int v = 0; v < 4; v++) {
								System.arraycopy(corners[v], 0, quad, v * 5, 3);
								quad[v * 5 + 3] = uv[0];
								quad[v * 5 + 4] = uv[1];
							}
							quad[20] = turn == 0 ? 0f : 1f;
							quad[21] = turn == 0 ? 1f : 0f;
							quad[22] = 0f;
							extra.add(quad, marking, 0);
						}
					}
					last = at;
				}
			}
		}
	}
}
