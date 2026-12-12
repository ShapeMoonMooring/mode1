package dev.golfgti.entity;

/**
 * The arithmetic of two bodies meeting. Momentum decides who loses how much speed: the lighter one nearly all of
 * the closing speed, the heavier one little. How badly each is crushed goes with the energy it has to take up,
 * given as the speed into a wall that would do the same.
 */
final class Impact {
	/** Steel and flesh are not elastic: only a little of the closing speed comes back. */
	static final double RESTITUTION = 0.1;

	private Impact() {
	}

	/** The share of the closing speed that a body of this mass loses to the other. */
	static double share(double mine, double theirs) {
		return theirs / (mine + theirs);
	}

	/** The speed (m/s) taken out of a body of this mass. */
	static double loss(double mine, double theirs, double closing) {
		return (1 + RESTITUTION) * share(mine, theirs) * closing;
	}

	/** The speed into a wall that would crush a body of this mass as much as meeting the other does. */
	static double barrierSpeed(double mine, double theirs, double closing) {
		return closing * Math.sqrt(share(mine, theirs));
	}

	/** The closing speed that a barrier speed came from. */
	static double closing(double mine, double theirs, double barrierSpeed) {
		return barrierSpeed / Math.sqrt(share(mine, theirs));
	}

	/** The part of a vehicle that is crushed where it is struck weighs no more than this, times its stiffness. */
	static final double PANEL_MASS = 2500.0;

	private static double crushFactor(double mine, double theirs, double stiffness) {
		double reduced = mine * theirs / (mine + theirs);
		return Math.min(1.0, Math.sqrt(reduced / Math.min(mine, PANEL_MASS * stiffness)));
	}

	/**
	 * How hard a vehicle's bodywork is hit, as a speed into a wall. The energy of the meeting is taken up where the
	 * two touch, and that part of a bus is no heavier than a car: its side is stove in by a car that hardly moves
	 * the bus as a whole.
	 */
	static double crushSpeed(double mine, double theirs, double stiffness, double closing) {
		return closing * crushFactor(mine, theirs, stiffness);
	}

	/** The closing speed that a crush speed came from. */
	static double closingOfCrush(double mine, double theirs, double stiffness, double crushSpeed) {
		return crushSpeed / crushFactor(mine, theirs, stiffness);
	}

	/** Half the width of a tyre's tread on the road. */
	static final double TREAD = 0.16;

	/**
	 * The wheel (front left, front right, rear left, rear right) that goes over something lying under a vehicle, or
	 * -1 if it lies between or clear of them. Where it lies is given in the vehicle's frame; {@code reach} is half
	 * its own width, and {@code step} how far the vehicle moves in a tick, so that a fast one does not skip it.
	 */
	static int wheelOver(double across, double along, double track, double frontAxle, double rearAxle, double reach, double step) {
		for (int wheel = 0; wheel < 4; wheel++) {
			double side = wheel % 2 == 0 ? track : -track;
			double axle = wheel < 2 ? frontAxle : rearAxle;
			if (Math.abs(across - side) < TREAD + reach && Math.abs(along - axle) < 0.25 + reach * 0.5 + step) {
				return wheel;
			}
		}
		return -1;
	}

	/**
	 * What a creature weighs, from the room it takes up: some 85 kg for a player, 150 for a cow, 400 for a horse,
	 * a tonne for a ravager. One that cannot be knocked back stands like so much more.
	 */
	static double bodyMass(double width, double height, double knockbackResistance) {
		double mass = Math.max(3.0, Math.min(1500.0, 130.0 * width * width * height));
		return mass / Math.max(0.08, 1.0 - knockbackResistance);
	}
}
