package dev.golfgti.village;

/**
 * A soft weight hung by a spring from a point that is carried about: it lags behind the point, overshoots and
 * settles, and hangs a little below it. Lengths are sixteenths of a block, time is ticks, and y is up.
 */
public final class Bounce {
	/** The longest step worked out in one go: a frame longer than this is taken in parts. */
	private static final float STEP = 0.25f;
	/** A gap in time or a leap of the point beyond these is no motion to follow: the weight is put at rest. */
	private static final float MAX_GAP = 10f;
	private static final float LEAP = 24f;

	private final float stiffness;
	private final float damping;
	private final float sag;
	private final float limit;
	private float x, y, z;
	private float vx, vy, vz;
	private float ax, ay, az;
	private boolean started;

	/**
	 * @param stiffness pull back to the point for each unit away from it, per tick squared
	 * @param damping loss of speed against the point, per tick
	 * @param sag how far below the point the weight hangs at rest
	 * @param limit the furthest it may get from the point
	 */
	public Bounce(float stiffness, float damping, float sag, float limit) {
		this.stiffness = stiffness;
		this.damping = damping;
		this.sag = sag;
		this.limit = limit;
	}

	/** The point has moved to here over this many ticks. */
	public void follow(float px, float py, float pz, float ticks) {
		float mx = px - this.ax;
		float my = py - this.ay;
		float mz = pz - this.az;
		if (!this.started || ticks > MAX_GAP || mx * mx + my * my + mz * mz > LEAP * LEAP) {
			rest(px, py, pz);
			return;
		}
		if (ticks <= 0f) {
			return;
		}
		int steps = Math.max(1, (int) Math.ceil(ticks / STEP));
		float h = ticks / steps;
		// The point's own speed: the damping is against it, so that being carried steadily costs nothing
		float ux = mx / ticks;
		float uy = my / ticks;
		float uz = mz / ticks;
		float gravity = this.sag * this.stiffness;
		for (int i = 0; i < steps; i++) {
			// The pull is reckoned from where both are as the step begins
			float f = (float) i / steps;
			float cx = this.ax + mx * f;
			float cy = this.ay + my * f;
			float cz = this.az + mz * f;
			this.vx += (-this.stiffness * (this.x - cx) - this.damping * (this.vx - ux)) * h;
			this.vy += (-this.stiffness * (this.y - cy) - this.damping * (this.vy - uy) - gravity) * h;
			this.vz += (-this.stiffness * (this.z - cz) - this.damping * (this.vz - uz)) * h;
			this.x += this.vx * h;
			this.y += this.vy * h;
			this.z += this.vz * h;
		}
		this.ax = px;
		this.ay = py;
		this.az = pz;
		float dx = this.x - px;
		float dy = this.y - py;
		float dz = this.z - pz;
		float far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (far > this.limit) {
			// Held at the end of its tether, and carried along with the point from there
			float k = this.limit / far;
			this.x = px + dx * k;
			this.y = py + dy * k;
			this.z = pz + dz * k;
			this.vx = ux;
			this.vy = uy;
			this.vz = uz;
		}
	}

	/** Something has struck the weight: so much is added to its speed, in sixteenths a tick. */
	public void push(float px, float py, float pz) {
		this.vx += px;
		this.vy += py;
		this.vz += pz;
	}

	private void rest(float px, float py, float pz) {
		this.ax = this.x = px;
		this.ay = py;
		this.y = py - this.sag;
		this.az = this.z = pz;
		this.vx = this.vy = this.vz = 0f;
		this.started = true;
	}

	/** Where the weight is from the point. At rest that is {@link #sag()} straight down. */
	public float dx() {
		return this.x - this.ax;
	}

	public float dy() {
		return this.y - this.ay;
	}

	public float dz() {
		return this.z - this.az;
	}

	public float sag() {
		return this.sag;
	}
}
