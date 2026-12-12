package dev.golfgti.tuning;

import dev.golfgti.entity.VehicleSpec;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/** Something the customs workshop takes in: a car, or a trailer, each with fittings packed in a long and a paint colour. */
public interface Tunable {
	Entity entity();

	/** The vehicle whose set of parts and rules it is dressed from. */
	VehicleSpec tuningSpec();

	/** What is really fitted, whatever is being tried on. */
	long getFittedMods();

	int getFittedColor();

	void fit(Tuning.Slot slot, int option);

	void respray(int color);

	/** In emeralds; 0 for what has nothing to mend. */
	int repairCost();

	void workshopRepair();

	/** Whether it is burning, which no repair can be bought for. */
	boolean isBurning();

	/** Why the workshop will not take it from this customer, as a message key; null if it will. */
	String refusal(PlayerEntity player);

	/** Client only: shows these fittings and this colour (negative for the real one) instead of the real ones, or the real ones again. */
	void tryOn(boolean on, long mods, int color);

	long previewMods();
}
