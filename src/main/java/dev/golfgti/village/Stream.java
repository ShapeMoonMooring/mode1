package dev.golfgti.village;

/**
 * Where a jet of droplets goes. The client's droplets fall by the game's own rule each tick (gravity first, then the
 * move, then a little drag), and the same rule is run here to find the speed that carries one from where it leaves to
 * where it is to land in a given number of ticks, so that a stream starts at the body and ends on the other.
 */
public final class Stream {
	/** How many ticks a droplet is in the air, and what the game takes off its fall each tick and keeps of its speed. */
	public static final int FLIGHT = 7;
	public static final double GRAVITY = 0.04, DRAG = 0.98;

	private Stream() {
	}

	/** How far a droplet launched at one unit a tick has gone after this many ticks, along a line with no gravity. */
	private static double carried(int ticks) {
		double sum = 0;
		double speed = 1;
		for (int i = 0; i < ticks; i++) {
			sum += speed;
			speed *= DRAG;
		}
		return sum;
	}

	/** How far gravity has dropped one launched level, after this many ticks. */
	private static double dropped(int ticks) {
		double y = 0;
		double v = 0;
		for (int i = 0; i < ticks; i++) {
			v -= GRAVITY;
			y += v;
			v *= DRAG;
		}
		return y;
	}

	/** The velocity, a tick's worth, that takes a droplet from one point to another in this many ticks. */
	public static double[] launch(double[] from, double[] to, int ticks) {
		double reach = carried(ticks);
		return new double[] {(to[0] - from[0]) / reach, (to[1] - from[1] - dropped(ticks)) / reach, (to[2] - from[2]) / reach};
	}

	/** Where a droplet launched so is after these ticks: the game's rule, run to check {@link #launch}. */
	public static double[] fly(double[] from, double[] velocity, int ticks) {
		double[] at = from.clone();
		double[] v = velocity.clone();
		for (int i = 0; i < ticks; i++) {
			v[1] -= GRAVITY;
			for (int axis = 0; axis < 3; axis++) {
				at[axis] += v[axis];
				v[axis] *= DRAG;
			}
		}
		return at;
	}
}
