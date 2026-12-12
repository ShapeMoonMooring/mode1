package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.net.CarActionPayload;
import dev.golfgti.tuning.Tuning;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.MathHelper;
import static dev.golfgti.entity.GolfEntity.*;

/** Gearbox: torque curve, gear ratios, gate and shift logic, engine power. */
final class Gearbox {
	private final GolfEntity car;

	Gearbox(GolfEntity car) {
		this.car = car;
	}

	double torqueAt(double rpm) {
		return DriveMath.torqueAt(car.spec, rpm);
	}

	double engineBrakeTorque(double rpm) {
		return DriveMath.engineBrakeTorque(car.spec, rpm);
	}

	double maxSteerAngle(double absSpeed, double grip) {
		return DriveMath.maxSteerAngle(car.spec, absSpeed, grip);
	}

	double totalRatio(int g) {
		return DriveMath.totalRatio(car.spec, Tuning.finalDrive(car.getMods()), g) * (car.isLowRange() ? car.spec.lowRange : 1.0);
	}

	/** Whether the lever will go into the given gear right now. */
	public int gearGate(int target) {
		if (target == 0 || target == car.gear) {
			return GATE_OPEN;
		}
		if (target > car.spec.topGear) {
			// A slot this gearbox does not have
			return GATE_BAULKED;
		}
		if (car.isManualClutch() && car.clutch > 0.35f) {
			return GATE_NEEDS_CLUTCH;
		}
		if (target < 0 && car.speed > 1.5f || target > 0 && car.speed < -1.5f) {
			return GATE_BAULKED;
		}
		if (target > 0 && Math.abs(car.speed) / car.spec.tire * RPM_PER_RAD * totalRatio(target) > car.spec.rpm(7200)) {
			return GATE_BAULKED;
		}
		return GATE_OPEN;
	}

	/** Puts the gear lever into a gear, if the box will take it. Called on the simulating side. */
	public boolean selectGear(int gear) {
		if (gear > car.spec.topGear) {
			return false;
		}
		int target = MathHelper.clamp(gear, -1, car.spec.topGear);
		if (target == car.gear || gearGate(target) != GATE_OPEN) {
			return false;
		}
		car.gear = target;
		car.shiftTimer = target != 0 && Math.abs(car.speed) > 1 ? 0.22 * Tuning.shiftTime(car.getMods()) : 0.05;
		car.autoShiftCooldown = 0.6;
		return true;
	}

	void autoShift(boolean running) {
		float absSpeed = Math.abs(car.speed);
		if (car.gear <= 0) {
			boolean wantsForward = car.gear == 0 ? car.inThrottle > 0 : car.inThrottle > 0 && absSpeed < 0.5f;
			if (wantsForward) {
				car.gear = 1;
				car.reverseHold = 0;
			} else if (car.gear == 0 && car.inBrake > 0 && absSpeed < 0.5f && ++car.reverseHold > 8) {
				car.gear = -1;
			}
			return;
		}
		if (car.inBrake > 0 && car.inThrottle == 0 && absSpeed < 0.3f) {
			if (++car.reverseHold > 8) {
				car.gear = -1;
			}
			return;
		}
		car.reverseHold = 0;
		if (!running || car.autoShiftCooldown > 0) {
			return;
		}
		if (car.gear < car.spec.topGear && car.rpm > car.spec.rpm(2600 + 3900 * car.throttle)) {
			selectGear(car.gear + 1);
		} else if (car.gear > 1) {
			double lowerRpm = car.rpm * car.spec.ratios[car.gear - 1] / car.spec.ratios[car.gear];
			if (car.rpm < car.spec.rpm(1500) || car.throttle > 0.9f && car.rpm < car.spec.rpm(3200) && lowerRpm < car.spec.rpm(5600)) {
				selectGear(car.gear - 1);
			}
		}
	}

	/** Stalling and bump starting come from the driving physics, so the simulating side asks for them. */
	public void handleEngineRequest(int action) {
		if (action == CarActionPayload.STALL && car.isEngineRunning()) {
			car.getDataTracker().set(ENGINE, ENGINE_OFF);
			car.playSound(GolfGti.STALL, 0.9f, 1.0f);
		} else if (action == CarActionPayload.BUMP_START && car.getEngineState() == ENGINE_OFF && car.getFuel() > 0f && car.getEngineHealth() > 0.05f
				&& Math.abs(car.speed) > 1.5f && car.getFluidHeight(FluidTags.WATER) < car.spec.ford && !car.isBroken(P_FIRE)) {
			car.getDataTracker().set(ENGINE, ENGINE_RUNNING);
		}
	}

	/** Share of its torque a damaged engine still delivers this tick; a badly hurt one misfires. */
	double enginePower() {
		float health = car.getEngineHealth();
		if (health <= 0.05f) {
			return 0;
		}
		double power = 0.3 + 0.7 * health;
		if (health < 0.55f && car.getRandom().nextFloat() < (0.55f - health) * 0.6f) {
			power *= 0.1;
		}
		return power;
	}
}
