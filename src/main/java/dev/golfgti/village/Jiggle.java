package dev.golfgti.village;

/**
 * A soft part of a body on a spring: a weight that lags a body's push up and down and to and fro, and settles. Lengths are
 * in sixteenths of a block and time in ticks. It is driven by the acceleration of what it hangs from, and is advanced by
 * absolute time, so that a second draw of the same moment (a shadow, a reflection, a second view) changes nothing.
 */
public final class Jiggle {
	/** The longest step taken at once, so that a stiff spring stays stable at any frame rate. */
	private static final double STEP = 0.25;
	/** A gap of this many ticks, or a jump back in time, starts again from rest. */
	private static final double GAP = 10;
	private final double stiffness;
	private final double damping;
	private final double limit;
	private double up;
	private double upSpeed;
	private double out;
	private double outSpeed;
	private double last = Double.NaN;

	/**
	 * @param stiffness the pull to rest, per tick squared (0.1 is a swing of about 20 ticks, 0.5 about 9)
	 * @param damping the drag, per tick (about 0.2 is a body that settles in a few swings)
	 * @param limit the most the weight may be away from rest, in sixteenths of a block
	 */
	public Jiggle(double stiffness, double damping, double limit) {
		this.stiffness = stiffness;
		this.damping = damping;
		this.limit = limit;
	}

	/**
	 * Brings the weight to this time. {@code accelUp} and {@code accelOut} are what the anchor has been doing since the last
	 * call, in sixteenths of a block per tick squared (up and forward); the weight is thrown the other way.
	 */
	public void advance(double time, double accelUp, double accelOut) {
		if (Double.isNaN(this.last) || time < this.last - 1e-6 || time - this.last > GAP) {
			reset();
			this.last = time;
			return;
		}
		double left = time - this.last;
		if (left <= 1e-9) {
			return;
		}
		this.last = time;
		int steps = (int) Math.ceil(left / STEP);
		double dt = left / steps;
		for (int i = 0; i < steps; i++) {
			this.upSpeed += (-this.stiffness * this.up - this.damping * this.upSpeed - accelUp) * dt;
			this.outSpeed += (-this.stiffness * this.out - this.damping * this.outSpeed - accelOut) * dt;
			this.up = bound(this.up + this.upSpeed * dt);
			this.out = bound(this.out + this.outSpeed * dt);
		}
	}

	private double bound(double v) {
		if (v > this.limit) {
			return this.limit;
		}
		return v < -this.limit ? -this.limit : v;
	}

	/** Away from rest: up is positive. */
	public float up() {
		return (float) this.up;
	}

	/** Away from rest: forward is positive. */
	public float out() {
		return (float) this.out;
	}

	public void reset() {
		this.up = 0;
		this.upSpeed = 0;
		this.out = 0;
		this.outSpeed = 0;
		this.last = Double.NaN;
	}

	/** Whether it is so nearly still that it need not be moved. */
	public boolean resting() {
		return Math.abs(this.up) + Math.abs(this.out) + Math.abs(this.upSpeed) + Math.abs(this.outSpeed) < 1e-3;
	}
}
