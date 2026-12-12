package dev.golfgti.client.render;

import dev.golfgti.client.GearLever;
import dev.golfgti.entity.GolfEntity;
import net.minecraft.util.math.MathHelper;

/** Smoothed cockpit animation state, one per car; lives only on the render thread. */
final class CabinState {
	/**
	 * Gear lever positions in the 020 five-speed H pattern: column (+1 = driver's side, the 1-2 column) and row
	 * (+1 = forward row 1-3-5, -1 = back row 2-4). Reverse lies beyond first, towards the driver and forward.
	 * Neutral rests in the middle of the gate between 3 and 4.
	 */
	static final int[][] GEAR_CELLS = {
			{2, 1},     // reverse, beyond first: left and forward
			{0, 0},     // neutral
			{1, 1},     // first
			{1, -1},    // second
			{0, 1},     // third
			{0, -1},    // fourth
			{-1, 1},    // fifth
	};

	static final float RPM_MAX = 7000f;
	static final float KMH_MAX = 220f;

		float time = Float.NaN;
		float kmh;
		float rpm;
		float fuel;
		float leverX;
		float leverZ;
		float handbrake;
		float throttle;
		float brake;
		float windowL;
		float windowR;
		float tool;
		float door;
		/** Who was aboard at the last frame, and when the door of each flap last let somebody in or out. */
		java.util.List<net.minecraft.entity.Entity> riders;
		final float[] entered = {Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN};
		/** Dozer blade tilt, -1 to 1. */
		float bladeTilt;
		float pods;
		final WindscreenRain.State rain = new WindscreenRain.State();

	static final float ENTRY_TICKS = 18f;
	private static final String[] DOOR_HINGES = {null, "door_l_hinge", "door_r_hinge", null, "door_rl_hinge", "door_rr_hinge"};

	private static final float BOOT_TICKS = 30f;

	/** Swings open, and shut again, the door beside a seat somebody has just taken or left. */
	static void boardingDoors(CabinState cabin, GolfEntity car, float tickDelta, float[] flap) {
		float now = car.age + tickDelta;
		java.util.List<net.minecraft.entity.Entity> aboard = car.getPassengerList();
		if (cabin.riders != null && !car.spec.passengerDoors) {
			for (int seat = 0; seat < aboard.size(); seat++) {
				if (!cabin.riders.contains(aboard.get(seat))) {
					swing(cabin, car, seat, now);
				}
			}
			// Those left behind move up a seat, so the one who got out is looked up where they sat
			for (int seat = 0; seat < cabin.riders.size(); seat++) {
				if (!aboard.contains(cabin.riders.get(seat))) {
					swing(cabin, car, seat, now);
				}
			}
		}
		// The tailgate goes up for what is lifted into the boot, and comes down after it
		float lifted = (now - car.bootOpenedAt) / BOOT_TICKS;
		if (lifted >= 0f && lifted < 1f) {
			flap[3] = Math.max(flap[3], 64f * smoothDoor(MathHelper.sin(MathHelper.PI * lifted)));
		}
		cabin.riders = java.util.List.copyOf(aboard);
		for (int door = 1; door < 6; door++) {
			float t = (now - cabin.entered[door]) / ENTRY_TICKS;
			if (t >= 0f && t < 1f) {
				flap[door] = Math.max(flap[door], 58f * smoothDoor(MathHelper.sin(MathHelper.PI * t)));
			}
		}
	}

	private static void swing(CabinState cabin, GolfEntity car, int seat, float now) {
		int door = car.seat(seat)[0] > 0 ? 1 : 2;
		if (seat >= 2 && CarMesh.hasAnchor(DOOR_HINGES[door + 3])) {
			door += 3;
		}
		if (CarMesh.hasAnchor(DOOR_HINGES[door])) {
			cabin.entered[door] = now;
		}
	}

	/** Eases the cockpit state towards the car's current state and returns the elapsed ticks since the last frame. */
	static float advance(CabinState cabin, GolfEntity car, float tickDelta) {
		float now = car.age + tickDelta;
		boolean fresh = Float.isNaN(cabin.time);
		float dt = fresh ? 0f : MathHelper.clamp(now - cabin.time, 0f, 4f);
		cabin.time = now;

		// The dials read against their own scales where the mesh gives them
		float kmh = Math.abs(car.getSpeed()) * 3.6f * (CarMesh.hasAnchor("kmh_max") ? KMH_MAX / CarMesh.anchor("kmh_max")[0] : 1f);
		float rpm = MathHelper.lerp(tickDelta, car.prevRpm, car.getRpm()) * RPM_MAX / (CarMesh.hasAnchor("rpm_max") ? CarMesh.anchor("rpm_max")[0] : RPM_MAX * (float) car.spec.rev);
		float fuel = MathHelper.clamp(car.getFuel() / car.spec.tank, 0f, 1f);
		float hand = car.hasSwitch(GolfEntity.F_HANDBRAKE) ? 1f : 0f;
		float brake = car.hasDriveFlag(GolfEntity.D_BRAKE) ? 1f : 0f;
		float throttle = MathHelper.clamp(car.getThrottle(), 0f, 1f);
		// A bus opens its doors when it is at rest and shuts them as it sets off, in about a second
		boolean doorsOpen = car.spec.passengerDoors && Math.abs(car.getSpeed()) < 0.6f;
		cabin.door = fresh ? (doorsOpen ? 1f : 0f) : MathHelper.clamp(cabin.door + (doorsOpen ? dt : -dt) / 22f, 0f, 1f);
		if (fresh) {
			cabin.kmh = kmh;
			cabin.rpm = rpm;
			cabin.fuel = fuel;
			cabin.handbrake = hand;
			cabin.brake = brake;
			cabin.throttle = throttle;
			cabin.windowL = car.hasSwitch(GolfEntity.F_WINDOW_L) ? 1f : 0f;
			cabin.windowR = car.hasSwitch(GolfEntity.F_WINDOW_R) ? 1f : 0f;
			cabin.tool = car.hasSwitch(GolfEntity.F_TOOL) ? 1f : 0f;
			cabin.bladeTilt = car.hasSwitch(GolfEntity.F_TOOL) ? car.machinery.tilt() : 0f;
			cabin.pods = car.getLights() == GolfEntity.LIGHTS_LOW ? 1f : 0f;
			int[] cell = GEAR_CELLS[MathHelper.clamp(car.getGear() + 1, 0, GEAR_CELLS.length - 1)];
			cabin.leverX = cell[0] * CarMesh.anchor("gear_pattern")[0];
			cabin.leverZ = cell[1] * CarMesh.anchor("gear_pattern")[1];
			return dt;
		}
		cabin.kmh = approach(cabin.kmh, kmh, 0.45f, dt);
		cabin.rpm = approach(cabin.rpm, rpm, 0.55f, dt);
		cabin.fuel = approach(cabin.fuel, fuel, 0.06f, dt);
		cabin.handbrake = approach(cabin.handbrake, hand, 0.30f, dt);
		cabin.brake = approach(cabin.brake, brake, 0.55f, dt);
		cabin.throttle = approach(cabin.throttle, throttle, 0.45f, dt);
		// Pop-up lamps rise in well under a second
		cabin.pods = MathHelper.clamp(cabin.pods + (car.getLights() == GolfEntity.LIGHTS_LOW ? dt : -dt) / 12f, 0f, 1f);
		// Hydraulics take a couple of seconds
		cabin.tool = MathHelper.clamp(cabin.tool + (car.hasSwitch(GolfEntity.F_TOOL) ? dt : -dt) / 45f, 0f, 1f);
		cabin.bladeTilt = approach(cabin.bladeTilt, car.hasSwitch(GolfEntity.F_TOOL) ? car.machinery.tilt() : 0f, 0.05f, dt);
		// About two seconds on the winder
		cabin.windowL = MathHelper.clamp(cabin.windowL + (car.hasSwitch(GolfEntity.F_WINDOW_L) ? dt : -dt) / 40f, 0f, 1f);
		cabin.windowR = MathHelper.clamp(cabin.windowR + (car.hasSwitch(GolfEntity.F_WINDOW_R) ? dt : -dt) / 40f, 0f, 1f);

		float[] pattern = CarMesh.anchor("gear_pattern");
		if (GearLever.isHeld(car)) {
			cabin.leverX = GearLever.x() * pattern[0];
			cabin.leverZ = GearLever.z() * pattern[1];
			return dt;
		}
		// Gear lever travels through the neutral gate when it changes column
		int[] cell = GEAR_CELLS[MathHelper.clamp(car.getGear() + 1, 0, GEAR_CELLS.length - 1)];
		float targetX = cell[0] * pattern[0];
		float targetZ = cell[1] * pattern[1];
		if (Math.abs(cabin.leverX - targetX) > 0.0005f) {
			cabin.leverZ = approach(cabin.leverZ, 0f, 0.6f, dt);
			if (Math.abs(cabin.leverZ) < 0.12f * pattern[1]) {
				cabin.leverX = approach(cabin.leverX, targetX, 0.5f, dt);
			}
		} else {
			cabin.leverX = targetX;
			cabin.leverZ = approach(cabin.leverZ, targetZ, 0.6f, dt);
		}
		return dt;
	}

	static float smoothDoor(float t) {
		return t * t * (3f - 2f * t);
	}

	static float approach(float current, float target, float rate, float dt) {
		return current + (target - current) * (1f - (float) Math.exp(-rate * dt));
	}
}
