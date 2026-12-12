package dev.golfgti.client.render;

import java.util.ArrayDeque;
import java.util.Arrays;

import static dev.golfgti.client.render.ShellNoise.*;
import static dev.golfgti.client.render.ShellTear.*;
/** The cutting pass over one part: clips and triangulates its faces along tear lines and lays down the curled lips. */
final class ShellWork {
	/** A torn edge is cut about this finely, however long the faces it crosses. */
	private static final float TOOTH = 0.05f;

	private float[] data;
	private byte[] sections;
	private byte[] ruptures;
	private int count;
	private final ShellExtra extra;

	private float[] out;
	private byte[] of;
	private byte[] rup;
	private int n;
	/** After {@link #cut}: whether the first of its two faces lies on the positive side. */
	private boolean cutPositive;

	private final float[] g = new float[4];
	private final float[] into = new float[3];
	private final float[] toGap = new float[3];

	ShellWork(float[] source, ShellExtra extra) {
		this.data = source;
		this.count = source.length / QUAD;
		this.sections = new byte[this.count];
		this.ruptures = new byte[this.count];
		this.extra = extra;
	}

	Torn done() {
		return new Torn(Arrays.copyOf(this.data, this.count * QUAD), Arrays.copyOf(this.sections, this.count), Arrays.copyOf(this.ruptures, this.count));
	}

	void append(ShellExtra more) {
		this.data = Arrays.copyOf(this.data, (this.count + more.count) * QUAD);
		this.sections = Arrays.copyOf(this.sections, this.count + more.count);
		this.ruptures = Arrays.copyOf(this.ruptures, this.count + more.count);
		System.arraycopy(more.data, 0, this.data, this.count * QUAD, more.count * QUAD);
		System.arraycopy(more.sections, 0, this.sections, this.count, more.count);
		System.arraycopy(more.ruptures, 0, this.ruptures, this.count, more.count);
		this.count += more.count;
	}

	private void begin() {
		this.out = new float[Math.max(1, this.count) * QUAD * 2];
		this.of = new byte[Math.max(1, this.count) * 2];
		this.rup = new byte[Math.max(1, this.count) * 2];
		this.n = 0;
	}

	private void end() {
		this.data = this.out;
		this.sections = this.of;
		this.ruptures = this.rup;
		this.count = this.n;
	}

	private void room(int quads) {
		if ((this.n + quads) * QUAD > this.out.length) {
			this.out = Arrays.copyOf(this.out, Math.max(this.out.length * 2, (this.n + quads) * QUAD));
			this.of = Arrays.copyOf(this.of, this.out.length / QUAD);
			this.rup = Arrays.copyOf(this.rup, this.out.length / QUAD);
		}
	}

	private void put(float[] from, int q, int section, int rupture) {
		room(1);
		System.arraycopy(from, q, this.out, this.n * QUAD, QUAD);
		this.of[this.n] = (byte) section;
		this.rup[this.n++] = (byte) rupture;
	}

	/**
	 * Parts what lies beyond a line from what is left of the cabin.
	 *
	 * @param sign      1 if beyond the line is what tears off, -1 if it is what lies short of it
	 * @param skin      the painted skin, whose curls are painted outside and bare inside
	 * @param level     if a number, faces are not cut but go whole by the height of their middle
	 * @param pillars   with {@code level}: faces out at the pillars are cut along the line all the same
	 */
	void rip(ShellRip rip, float sign, int section, boolean lips, boolean skin, float level, boolean pillars) {
		if (this.extra != null) {
			// The steel inside a curl rides on whatever the curl does
			for (int i = 0; i < this.extra.count; i++) {
				int q = i * QUAD;
				if ((this.extra.sections[i] & LIP) != 0 && (this.extra.sections[i] & 7) == 0 && sign * (rip.beyond(this.extra.data[q], this.extra.data[q + 1], this.extra.data[q + 2])
						+ rip.beyond(this.extra.data[q + 5], this.extra.data[q + 6], this.extra.data[q + 7])) > 0f) {
					this.extra.sections[i] |= (byte) section;
				}
			}
		}
		begin();
		float[] strip = new float[QUAD];
		for (int i = 0; i < this.count; i++) {
			int q = i * QUAD;
			int was = this.sections[i];
			if ((was & LIP) != 0) {
				// A lip rides on whatever its edge belongs to
				if ((was & 7) == 0 && sign * (rip.beyond(this.data[q], this.data[q + 1], this.data[q + 2])
						+ rip.beyond(this.data[q + 5], this.data[q + 6], this.data[q + 7])) > 0f) {
					was |= section;
				}
				put(this.data, q, was, 0);
				continue;
			}
			if (was != 0) {
				put(this.data, q, was, 0);
				continue;
			}
			if (!Float.isNaN(level)) {
				float x = (this.data[q] + this.data[q + 5] + this.data[q + 10] + this.data[q + 15]) / 4f;
				if (!pillars || Math.abs(x) <= PILLAR_X) {
					float y = (this.data[q + 1] + this.data[q + 6] + this.data[q + 11] + this.data[q + 16]) / 4f;
					put(this.data, q, y > level ? section : 0, 0);
					continue;
				}
			}
			int first = -1;
			int beyond = 0;
			for (int v = 0; v < 4; v++) {
				this.g[v] = sign * rip.beyond(this.data[q + v * 5], this.data[q + v * 5 + 1], this.data[q + v * 5 + 2]);
			}
			if (Math.abs(this.data[q + (rip.axis == 2 ? 22 : 21)]) > 0.85f) {
				// A face that lies in the plane of the tear is not combed into strips by it: a bulkhead goes whole
				put(this.data, q, this.g[0] + this.g[1] + this.g[2] + this.g[3] > 0f ? section : 0, 0);
				continue;
			}
			for (int v = 0; v < 4; v++) {
				boolean here = this.g[v] > 0f;
				beyond += here ? 1 : 0;
				// The corner that starts a pair lying on one side, the one before it being on the other
				if (here == this.g[(v + 1) % 4] > 0f && here != this.g[(v + 3) % 4] > 0f) {
					first = v;
				}
			}
			if (beyond != 2 || first < 0) {
				// Not crossed from edge to opposite edge: it goes whole with the side most of it is on
				put(this.data, q, this.g[0] + this.g[1] + this.g[2] + this.g[3] > 0f ? section : 0, 0);
				continue;
			}
			// a and b lie on one side, c and d on the other; the tear runs across from the edge b-c to the edge d-a.
			// The face is taken in strips along it, each torn at its own place.
			int a = q + first * 5;
			int b = q + (first + 1) % 4 * 5;
			int c = q + (first + 2) % 4 * 5;
			int d = q + (first + 3) % 4 * 5;
			float run = (float) Math.sqrt(square(this.data[b] - this.data[a]) + square(this.data[b + 1] - this.data[a + 1]) + square(this.data[b + 2] - this.data[a + 2]));
			int strips = Math.max(1, Math.min(14, Math.round(run / TOOTH)));
			System.arraycopy(this.data, q + 20, strip, 20, 3);
			for (int s = 0; s < strips; s++) {
				between(strip, 0, a, b, s, strips);
				between(strip, 5, a, b, s + 1, strips);
				between(strip, 10, d, c, s + 1, strips);
				between(strip, 15, d, c, s, strips);
				tear(strip, rip, sign, section, lips, skin);
			}
		}
		end();
	}

	private static float square(float value) {
		return value * value;
	}

	/** A point so many steps along from one corner to another; the corners themselves exactly, so that neighbours agree. */
	private void between(float[] into, int at, int from, int to, int step, int steps) {
		int source = step == 0 ? from : step == steps ? to : -1;
		for (int k = 0; k < 5; k++) {
			into[at + k] = source >= 0 ? this.data[source + k] : this.data[from + k] + (this.data[to + k] - this.data[from + k]) * step / steps;
		}
	}

	/**
	 * Cuts a face in two where a quantity, given at its corners, changes sign, if that is along a line from one
	 * edge to the opposite one: the two faces are added to the output, and their common edge is the third and
	 * fourth corner of the first.
	 */
	private boolean cut(float[] face, float[] at) {
		int first = -1;
		int positive = 0;
		for (int v = 0; v < 4; v++) {
			boolean here = at[v] > 0f;
			positive += here ? 1 : 0;
			if (here == at[(v + 1) % 4] > 0f && here != at[(v + 3) % 4] > 0f) {
				first = v;
			}
		}
		if (positive != 2 || first < 0) {
			return false;
		}
		int a = first * 5;
		int b = (first + 1) % 4 * 5;
		int c = (first + 2) % 4 * 5;
		int d = (first + 3) % 4 * 5;
		float ga = at[first];
		float gb = at[(first + 1) % 4];
		float gc = at[(first + 2) % 4];
		float gd = at[(first + 3) % 4];
		float tb = gb / (gb - gc);
		float td = gd / (gd - ga);
		if (!(tb > 0.03f && tb < 0.97f && td > 0.03f && td < 0.97f)) {
			// So near a corner that one of the two would be a sliver
			return false;
		}
		room(2);
		int one = this.n * QUAD;
		int two = one + QUAD;
		for (int k = 0; k < 5; k++) {
			float p = face[b + k] + (face[c + k] - face[b + k]) * tb;
			float r = face[d + k] + (face[a + k] - face[d + k]) * td;
			this.out[one + k] = face[a + k];
			this.out[one + 5 + k] = face[b + k];
			this.out[one + 10 + k] = p;
			this.out[one + 15 + k] = r;
			this.out[two + k] = r;
			this.out[two + 5 + k] = p;
			this.out[two + 10 + k] = face[c + k];
			this.out[two + 15 + k] = face[d + k];
		}
		System.arraycopy(face, 20, this.out, one + 20, 3);
		System.arraycopy(face, 20, this.out, two + 20, 3);
		this.rup[this.n] = 0;
		this.rup[this.n + 1] = 0;
		this.n += 2;
		this.cutPositive = ga > 0f;
		return true;
	}

	/** Tears one strip of a face at the place where the line crosses it. */
	private void tear(float[] strip, ShellRip rip, float sign, int section, boolean lips, boolean skin) {
		for (int v = 0; v < 4; v++) {
			this.g[v] = sign * rip.beyond(strip[v * 5], strip[v * 5 + 1], strip[v * 5 + 2]);
		}
		int at = this.n;
		if (!cut(strip, this.g)) {
			// The ragged line has stepped clear of this strip: a tooth, or the gap beside one
			put(strip, 0, this.g[0] + this.g[1] + this.g[2] + this.g[3] > 0f ? section : 0, 0);
			return;
		}
		int near = this.cutPositive ? section : 0;
		int far = section - near;
		this.of[at] = (byte) near;
		this.of[at + 1] = (byte) far;
		if (lips) {
			// Each side of the tear keeps its own curled edge; it shows once the other side has gone
			float gap = sign * (near != 0 ? -1f : 1f);
			int p = at * QUAD + 10;
			int r = at * QUAD + 15;
			float[] normal = {strip[20], strip[21], strip[22]};
			for (int side = 0; side < 2; side++) {
				float way = side == 0 ? gap : -gap;
				this.toGap[0] = 0f;
				this.toGap[1] = rip.axis == 2 ? 0f : way;
				this.toGap[2] = rip.axis == 2 ? way : 0f;
				lip(p, r, rip, normal, LIP | (side == 0 ? near : far) | section << 3, 0, skin);
			}
		}
	}

	/**
	 * Opens a split in a crushed panel: the faces it crosses are cut up small, those inside it are marked as
	 * swallowed by it, and the edge left round it is curled.
	 *
	 * @param number which rupture this is, from 1
	 */
	void rupture(ShellRupture rupture, int number, boolean skin) {
		begin();
		ArrayDeque<float[]> todo = new ArrayDeque<>();
		for (int i = 0; i < this.count; i++) {
			int q = i * QUAD;
			int section = this.sections[i];
			if ((section & LIP) != 0 || this.ruptures[i] != 0 || !rupture.takes(this.data, q)) {
				put(this.data, q, section, this.ruptures[i]);
				continue;
			}
			todo.push(Arrays.copyOfRange(this.data, q, q + QUAD));
			while (!todo.isEmpty()) {
				float[] face = todo.pop();
				if (!rupture.reaches(face, 0)) {
					put(face, 0, section, 0);
					continue;
				}
				float one = (distance(face, 0, 5) + distance(face, 15, 10)) / 2f;
				float other = (distance(face, 5, 10) + distance(face, 0, 15)) / 2f;
				if (Math.max(one, other) > rupture.cell()) {
					// Halved across its longer way
					float[] left = face.clone();
					float[] right = face.clone();
					int[] corners = one >= other ? new int[] {0, 5, 10, 15} : new int[] {5, 10, 15, 0};
					for (int k = 0; k < 5; k++) {
						float m1 = (face[corners[0] + k] + face[corners[1] + k]) / 2f;
						float m2 = (face[corners[3] + k] + face[corners[2] + k]) / 2f;
						left[corners[1] + k] = m1;
						left[corners[2] + k] = m2;
						right[corners[0] + k] = m1;
						right[corners[3] + k] = m2;
					}
					todo.push(left);
					todo.push(right);
					continue;
				}
				int inside = 0;
				for (int v = 0; v < 4; v++) {
					this.g[v] = rupture.inside(face[v * 5], face[v * 5 + 1], face[v * 5 + 2]);
					inside += this.g[v] > 0f ? 1 : 0;
				}
				int at = this.n;
				if (inside == 4 || inside == 0 || !cut(face, this.g)) {
					put(face, 0, section, this.g[0] + this.g[1] + this.g[2] + this.g[3] > 0f || inside == 4 ? number : 0);
					continue;
				}
				this.of[at] = (byte) section;
				this.of[at + 1] = (byte) section;
				this.rup[at] = (byte) (this.cutPositive ? number : 0);
				this.rup[at + 1] = (byte) (this.cutPositive ? 0 : number);
				// The edge that is left curls back from the opening
				int p = at * QUAD + 10;
				int r = at * QUAD + 15;
				rupture.towards(this.out[p], this.out[p + 1], this.out[p + 2], this.toGap);
				lip(p, r, rupture, new float[] {face[20], face[21], face[22]}, section, number | RUPTURE_LIP, skin);
			}
		}
		end();
	}

	private static float distance(float[] face, int a, int b) {
		return distance(face, a, face, b);
	}

	private static float distance(float[] one, int a, float[] other, int b) {
		return (float) Math.sqrt(square(one[a] - other[b]) + square(one[a + 1] - other[b + 1]) + square(one[a + 2] - other[b + 2]));
	}

	/**
	 * The metal along a torn edge between two points of the output. Where a seam let go it is a short flange
	 * turned in; where sheet tore, a tongue that curls round in two bends, into the car or out of it, by amounts
	 * that change along the tear as they would with the blow that made it.
	 *
	 * {@link #toGap} must hold which way the opening lies from the edge.
	 */
	private void lip(int p, int r, ShellEdge edge, float[] normal, int section, int rupture, boolean skin) {
		lip(Arrays.copyOfRange(this.out, p, p + 5), Arrays.copyOfRange(this.out, r, r + 5), edge, normal, section, rupture, skin);
	}

	private void lip(float[] from, float[] to, ShellEdge edge, float[] normal, int section, int rupture, boolean skin) {
		if (distance(from, 0, to, 0) > 0.075f) {
			// A long edge curls piece by piece, not as one flat flap
			float[] middle = new float[5];
			for (int k = 0; k < 5; k++) {
				middle[k] = (from[k] + to[k]) / 2f;
			}
			lip(from, middle, edge, normal, section, rupture, skin);
			lip(middle, to, edge, normal, section, rupture, skin);
			return;
		}
		float[] gap = this.toGap.clone();
		int folds = Math.max(edge.folds(from[0], from[1], from[2]), edge.folds(to[0], to[1], to[2]));
		if (folds > 0) {
			// Pushed along ahead of what tore it, the sheet stands up in pleats, one side showing and then the other
			edge.inward(from[0], from[1], from[2], this.into);
			float[] a = from;
			float[] b = to;
			for (int k = 1; k <= folds; k++) {
				float[] nextA = pleat(from, gap, k, edge.salt());
				float[] nextB = pleat(to, gap, k, edge.salt());
				flap(a, b, nextA, nextB, normal, gap, section, rupture, skin);
				a = nextA;
				b = nextB;
			}
			return;
		}
		float[] curlFrom = curl(from, edge);
		float[] curlTo = curl(to, edge);
		if (curlFrom[6] + curlTo[6] == 0f) {
			flap(from, to, moved(from, curlFrom, 3), moved(to, curlTo, 3), normal, gap, section, rupture, skin);
			return;
		}
		float[] midFrom = moved(from, curlFrom, 0);
		float[] midTo = moved(to, curlTo, 0);
		flap(from, to, midFrom, midTo, normal, gap, section, rupture, skin);
		flap(midFrom, midTo, moved(from, curlFrom, 3), moved(to, curlTo, 3), normal, gap, section, rupture, skin);
	}

	/** Where the {@code k}th fold of a pleated edge lies over a point of it; {@link #into} must be set. */
	private float[] pleat(float[] point, float[] gap, int k, int salt) {
		float out = k * (0.012f + 0.008f * hash(point[0], point[1], point[2], salt + 31));
		float over = k % 2 == 1 ? 0.03f + 0.035f * hash(point[0], point[1], point[2], salt + 32 + k) : 0.006f * k;
		return new float[] {point[0] - this.into[0] * out + gap[0] * over, point[1] - this.into[1] * out + gap[1] * over,
				point[2] - this.into[2] * out + gap[2] * over, point[3], point[4]};
	}

	private static float[] moved(float[] point, float[] by, int at) {
		return new float[] {point[0] + by[at], point[1] + by[at + 1], point[2] + by[at + 2], point[3], point[4]};
	}

	/** Where a point of a torn edge is bent to: half way round the curl, and all the way; and whether it curls at all. */
	private float[] curl(float[] point, ShellEdge edge) {
		float x = point[0];
		float y = point[1];
		float z = point[2];
		float u = edge.along(x, y, z);
		float weight = edge.weight(x, y, z);
		int salt = edge.salt();
		float each = hash(x, y, z, salt + 17);
		float flange = 0.02f + 0.015f * each;
		float tongue = (0.05f + 0.11f * noise(u * 6f, salt + 21)) * (0.6f + 0.4f * each) * edge.scale();
		float laid = edge.tongue(x, y, z);
		float length = laid >= 0f ? laid : flange + (tongue - flange) * weight;
		float angle = 1.5f + (edge.bend(noise(u * 4f, salt + 22)) - 1.5f) * weight;
		float way = noise(u * 1.1f, salt + 23) > edge.flare() ? -1f : 1f;
		edge.inward(x, y, z, this.into);
		float[] bent = new float[7];
		float c1 = (float) Math.cos(angle * 0.5f);
		float s1 = (float) Math.sin(angle * 0.5f) * way;
		float c2 = (float) Math.cos(angle * 1.2f);
		float s2 = (float) Math.sin(angle * 1.2f) * way;
		for (int k = 0; k < 3; k++) {
			bent[k] = length * 0.5f * (this.toGap[k] * c1 + this.into[k] * s1);
			bent[3 + k] = bent[k] + length * 0.5f * (this.toGap[k] * c2 + this.into[k] * s2);
		}
		bent[6] = weight > 0.3f ? 1f : 0f;
		return bent;
	}

	/**
	 * One face of a curl, from an edge to where it is bent to. Skin is painted on the side that was outside before
	 * it was bent, and bare steel on the other.
	 */
	private void flap(float[] p, float[] r, float[] p2, float[] r2, float[] normal, float[] gap, int section, int rupture, boolean skin) {
		float ex = r[0] - p[0];
		float ey = r[1] - p[1];
		float ez = r[2] - p[2];
		float bx = p2[0] - p[0];
		float by = p2[1] - p[1];
		float bz = p2[2] - p[2];
		float nx = ey * bz - ez * by;
		float ny = ez * bx - ex * bz;
		float nz = ex * by - ey * bx;
		float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0e-7f) {
			return;
		}
		nx /= length;
		ny /= length;
		nz /= length;
		float[][] round = {p, r, r2, p2};
		if (!skin) {
			face(round, false, nx, ny, nz, section, rupture);
			return;
		}
		// Bent through an angle about the edge, the outside of the sheet turns from the face's normal towards
		// the way back from the gap
		float along = bx * gap[0] + by * gap[1] + bz * gap[2];
		float up = bx * normal[0] + by * normal[1] + bz * normal[2];
		float painted = nx * (normal[0] * along - gap[0] * up) + ny * (normal[1] * along - gap[1] * up) + nz * (normal[2] * along - gap[2] * up);
		boolean turned = painted < 0f;
		float turn = turned ? -1f : 1f;
		face(round, turned, nx * turn, ny * turn, nz * turn, section, rupture);
		if (this.extra == null || this.extra.metalUv == null) {
			face(round, !turned, -nx * turn, -ny * turn, -nz * turn, section, rupture);
			return;
		}
		// The steel lies a hair inside the paint, so that each shows from its own side
		float[] steel = new float[QUAD];
		for (int v = 0; v < 4; v++) {
			float[] corner = round[turned ? v : 3 - v];
			steel[v * 5] = corner[0] - nx * turn * 0.003f;
			steel[v * 5 + 1] = corner[1] - ny * turn * 0.003f;
			steel[v * 5 + 2] = corner[2] - nz * turn * 0.003f;
			steel[v * 5 + 3] = this.extra.metalUv[0];
			steel[v * 5 + 4] = this.extra.metalUv[1];
		}
		steel[20] = -nx * turn;
		steel[21] = -ny * turn;
		steel[22] = -nz * turn;
		this.extra.add(steel, section, rupture);
	}

	private void face(float[][] round, boolean reversed, float nx, float ny, float nz, int section, int rupture) {
		room(1);
		int q = this.n * QUAD;
		for (int v = 0; v < 4; v++) {
			System.arraycopy(round[reversed ? 3 - v : v], 0, this.out, q + v * 5, 5);
		}
		this.out[q + 20] = nx;
		this.out[q + 21] = ny;
		this.out[q + 22] = nz;
		this.of[this.n] = (byte) section;
		this.rup[this.n++] = (byte) rupture;
	}
}
