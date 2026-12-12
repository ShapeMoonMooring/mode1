package dev.golfgti.entity;

/** The arithmetic of what a car uses up: brake pads and coolant. */
public final class Wear {
	/** Pad wear for each tick of braking, for each block a second of speed: a set lasts about half an hour of hard driving. */
	static final float PAD_RATE = 1.5e-5f;
	/** From here on the lining is gone and steel rubs on the disc. */
	public static final float PADS_GONE = 0.85f;
	/** From here on the lamp is lit. */
	public static final float PADS_LOW = 0.7f;
	/** Below this much coolant the engine runs hotter than the thermostat can hold. */
	static final float COOLANT_ENOUGH = 0.6f;
	/** From here down the bottle is worth pouring in. */
	public static final float COOLANT_TOP_UP = 0.9f;

	private Wear() {
	}

	/** How much of their bite the brakes keep: a little is lost as the pads wear, and most of the rest once they are gone. */
	public static double padBite(float wear) {
		double w = Math.max(0, Math.min(1, wear));
		double gone = Math.max(0, (w - PADS_GONE) / (1 - PADS_GONE));
		return 1.0 - 0.3 * w - 0.4 * gone;
	}

	/** How much hotter the engine runs for the coolant it lacks: nothing down to {@link #COOLANT_ENOUGH}, then up to boiling. */
	public static float shortageHeat(float level) {
		float l = Math.max(0f, Math.min(1f, level));
		return l >= COOLANT_ENOUGH ? 0f : (COOLANT_ENOUGH - l) / COOLANT_ENOUGH * 0.55f;
	}

	/** What boils off in a tick of running: slowly at an idle, four times as fast flat out, and faster again once it runs hot. */
	public static float boilOff(float load, float temp) {
		return 4.0e-6f * (1f + 3f * Math.max(0f, Math.min(1f, load))) * (temp > 0.8f ? 3f : 1f);
	}
}
