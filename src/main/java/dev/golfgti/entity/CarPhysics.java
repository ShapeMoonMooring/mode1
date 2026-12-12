package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.net.CarActionPayload;
import dev.golfgti.tuning.Tuning;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.MovementType;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import static dev.golfgti.entity.GolfEntity.*;

/** Driving physics: surface and grip, the simulation step, vaulting and tumbling, stop and server timing. */
final class CarPhysics {
	private final GolfEntity car;

	CarPhysics(GolfEntity car) {
		this.car = car;
	}

	Surface surfaceUnder() {
		World world = car.getWorld();
		BlockState feet = car.getBlockStateAtPos();
		if (feet.isOf(Blocks.SNOW) || feet.isOf(Blocks.POWDER_SNOW)) {
			return Surface.SNOW;
		}
		BlockState below = world.getBlockState(car.getVelocityAffectingPos());
		if (below.isOf(Blocks.MUD) || below.isOf(Blocks.MUDDY_MANGROVE_ROOTS)) {
			return Surface.MUD;
		}
		float slip = below.getBlock().getSlipperiness();
		if (slip > 0.9f) {
			return Surface.ICE;
		}
		if (slip > 0.7f) {
			return Surface.SLICK;
		}
		if (below.isIn(BlockTags.SNOW)) {
			return Surface.SNOW;
		}
		if (below.isIn(BlockTags.SAND) || below.isOf(Blocks.SOUL_SAND) || below.isOf(Blocks.SOUL_SOIL)) {
			return Surface.SAND;
		}
		if (below.isOf(Blocks.GRAVEL) || below.isOf(Blocks.SUSPICIOUS_GRAVEL)) {
			return Surface.GRAVEL;
		}
		if (below.isIn(BlockTags.DIRT) || below.isOf(Blocks.FARMLAND) || below.isOf(Blocks.DIRT_PATH)) {
			return Surface.DIRT;
		}
		return Surface.ROAD;
	}

	/** How far the ground under the wheels gives way: 0 for firm ground, 1 for a bog (mud, powder snow), deep snow in between. */
	double softness() {
		BlockState feet = car.getBlockStateAtPos();
		if (feet.isOf(Blocks.POWDER_SNOW)) {
			return 1.0;
		}
		if (feet.isOf(Blocks.SNOW)) {
			int layers = feet.get(net.minecraft.block.SnowBlock.LAYERS);
			return layers >= 4 ? 0.5 + 0.1 * (layers - 4) : 0.0;
		}
		BlockState below = car.getWorld().getBlockState(car.getVelocityAffectingPos());
		if (below.isOf(Blocks.MUD) || below.isOf(Blocks.MUDDY_MANGROVE_ROOTS)) {
			return 1.0;
		}
		if (below.isOf(Blocks.SNOW) && below.get(net.minecraft.block.SnowBlock.LAYERS) == 8) {
			return 0.9;
		}
		return below.isOf(Blocks.SOUL_SAND) ? 0.6 : 0.0;
	}

	/** Rain makes tarmac greasy and turns earth to mud. */
	double weatherGrip(Surface surface) {
		if ((surface == Surface.ROAD || surface == Surface.DIRT) && car.getWorld().hasRain(car.getBlockPos().up(2))) {
			return surface == Surface.ROAD ? 0.8 : 0.75;
		}
		return 1.0;
	}

	/** Share of the given wheels that are on the ground, never less than a quarter. */
	double contact(int from, int to) {
		int count = 0;
		for (int i = from; i < to; i++) {
			if (car.wheelContact[i]) {
				count++;
			}
		}
		return Math.max(0.25, count / (double) (to - from));
	}

	/**
	 * Which wheels have ground under them. The client works this out with the rest of the suspension; a car that
	 * the server moves itself, with nobody at the wheel, has to look for itself.
	 */
	/** Share of the given wheels that are on the ground, none of them included. */
	private double share(int from, int to) {
		int count = 0;
		for (int i = from; i < to; i++) {
			if (car.wheelContact[i]) {
				count++;
			}
		}
		return count / (double) (to - from);
	}

	/**
	 * What reaches the ground with differentials locked. An open differential lets a wheel in the air spin the drive
	 * away; locked, the wheels that still stand on something carry it: with the centre locked the better axle,
	 * with an axle's own lock either of its wheels.
	 */
	double lockedContact(int locks) {
		double front = share(0, 2);
		double rear = share(2, 4);
		if (locks >= 2 && rear > 0) {
			rear = 1;
		}
		if (locks >= 3 && front > 0) {
			front = 1;
		}
		return Math.max(0.25, Math.max(front, rear));
	}

	void feelForGround() {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		boolean ground = car.isOnGround();
		for (int i = 0; i < 4; i++) {
			double lx = i % 2 == 0 ? car.spec.track : -car.spec.track;
			double lz = i < 2 ? car.spec.frontAxle : car.spec.rearAxle;
			car.wheelGround[i] = car.client.groundHeight(car.getX() + fz * lx + fx * lz, car.getZ() - fx * lx + fz * lz);
			car.wheelContact[i] = ground && car.wheelGround[i] > car.getY() - 0.6;
		}
	}

	void simulate() {
		if (!car.getWorld().isClient) {
			feelForGround();
		}
		boolean running = car.isEngineRunning();
		boolean handbrake = car.hasSwitch(F_HANDBRAKE) || car.sceneHeld();
		boolean auto = car.hasSwitch(F_AUTO_SHIFT) && car.getControllingPassenger() != null;
		if (auto) {
			car.gearbox.autoShift(running);
		}
		// In reverse the automatic mode swaps the pedals so "back" keeps meaning "go backwards"
		boolean swapped = auto && car.gear < 0;
		float wantThrottle = swapped ? car.inBrake : car.inThrottle;
		float wantBrake = swapped ? car.inThrottle : car.inBrake;
		car.throttle += MathHelper.clamp(wantThrottle - car.throttle, -0.3f, 0.2f);
		car.brake += MathHelper.clamp(wantBrake - car.brake, -0.4f, 0.3f);
		float steerRate = car.inSteer == 0 || Math.signum(car.inSteer) != Math.signum(car.steer) ? 0.22f : 0.14f;
		car.steer += MathHelper.clamp(car.inSteer - car.steer, -steerRate, steerRate);

		if (car.getDataTracker().get(RIGHT_SEQ) != car.rightSeq) {
			car.rightSeq = car.getDataTracker().get(RIGHT_SEQ);
			if (car.isOverturned() && car.isOnGround()) {
				car.righting = true;
				car.tumbling = true;
			}
		}
		if (isUpset()) {
			simulateTumble();
			return;
		}

		Vec3d vel = car.getVelocity();
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double vF = (vel.x * fx + vel.z * fz) * 20;
		double vL = (vel.x * fz - vel.z * fx) * 20;
		boolean ground = car.isOnGround();
		boolean water = car.isTouchingWater();
		Surface surface = ground ? surfaceUnder() : Surface.ROAD;
		car.surface = surface;
		// Tracks and four-wheel drive find grip where road tyres do not
		long mods = car.getMods();
		double offroad = MathHelper.clamp(car.spec.offroad + Tuning.offroad(car.spec, mods), 0, 1);
		double base = surface.grip + (1 - surface.grip) * 0.7 * offroad;
		boolean aired = car.isAiredDown();
		boolean descent = car.isDescentControl();
		if (ground) {
			car.bog = (float) Bog.step(car.bog, Bog.depth(Bog.soft(softness(), offroad), aired), Math.abs(vF), car.isEngineRunning() && car.gear != 0 ? car.throttle : 0, aired);
		}
		if (surface.loose) {
			// Gravel tyres, long-travel suspension and a drivetrain tuned for it: a rally car keeps most of its road grip on dirt
			base += (1 - base) * car.spec.looseGrip;
		}
		double grip = ground ? base * weatherGrip(surface) * damagedGrip() * (0.5 + 0.5 * contact(0, 4))
				* Tuning.grip(car.spec, mods, Math.abs(vF)) : 0;
		double drivenContact = car.spec.drive == VehicleSpec.DRIVE_FRONT ? contact(0, 2) : car.spec.drive == VehicleSpec.DRIVE_REAR ? contact(2, 4) : contact(0, 4);
		int locks = car.lockLevel();
		if (locks > 0) {
			drivenContact = lockedContact(locks);
		}
		if (aired && !surface.loose && Math.abs(vF) > Bog.SOFT_TYRE_SPEED) {
			// Soft tyres squirm on a hard road
			grip *= 0.85;
		}
		// Shallow water holds back a vehicle built to wade far less than one that ploughs into it
		double waterDrag = water && car.spec.ford > 0.9 && car.getFluidHeight(FluidTags.WATER) <= car.spec.ford ? 0.3 : 1.0;
		// Hot brakes fade; worn pads never bite as they did
		double fade = (car.brakeHeat < 0.6f ? 1.0 : Math.max(0.35, 1.0 - (car.brakeHeat - 0.6f) * 1.3)) * Wear.padBite(car.getPadWear()) * Tuning.brakes(mods);
		boolean manual = car.isManualClutch() && car.getControllingPassenger() != null;
		car.clutch = manual ? car.clutch + MathHelper.clamp(1f - car.inClutch - car.clutch, -0.5f, 0.07f) : 1f;
		boolean stalled = false;
		boolean bumpStart = false;
		double thr = running ? car.throttle : 0;
		// A turbocharger needs revs and an open throttle, and a moment to come on song
		car.boost += (float) ((Tuning.boostTarget(mods, car.rpm, thr) - car.boost) * (Tuning.boostTarget(mods, car.rpm, thr) > car.boost ? Tuning.boostLag(mods) : 0.35));
		double power = car.gearbox.enginePower() * Tuning.enginePower(mods) * (1 + Tuning.boost(mods) * car.boost);
		double pull = steeringPull();
		double rolling = 0.013 * rollingDrag() * (1 + (surface.drag - 1) * (1 - 0.8 * offroad)) * (aired && !surface.loose ? 1.6 : 1.0);
		double airDrag = car.spec.drag * Tuning.drag(car.spec, mods);
		double cornering = Tuning.cornering(car.spec, mods);
		double r = car.rpm;
		int flags = car.brake > 0.1f ? D_BRAKE : 0;
		// Descent control: off the pedals, the vehicle holds a walking pace, on its brakes or, where it would stop, on its engine
		boolean holdBack = descent && ground && thr < 0.05 && car.brake < 0.05f && !handbrake;
		if (holdBack && Math.abs(vF) > Bog.DESCENT_SPEED) {
			flags |= D_BRAKE;
		} else if (holdBack && running && car.gear != 0) {
			thr = Math.min(0.4, (Bog.DESCENT_SPEED - Math.abs(vF)) * 0.6);
		}

		final int steps = 4;
		final double dt = 0.05 / steps;
		for (int i = 0; i < steps; i++) {
			double absV = Math.abs(vF);
			double total = car.gearbox.totalRatio(car.gear);
			double drive = 0;
			double hold = 0;
			if (car.shiftTimer > 0) {
				car.shiftTimer -= dt;
			}
			if (manual && car.gear != 0 && car.clutch > 0.02f) {
				double wheelRpm = vF / car.spec.tire * RPM_PER_RAD * total;
				if (car.clutch > 0.98f && Math.abs(wheelRpm - r) < car.spec.rpmSpan(200)) {
					// Clutch home: engine and wheels turn together, and a running engine that is dragged too low dies
					r = wheelRpm;
					if (running) {
						double torque = r >= car.spec.limitRpm ? -car.gearbox.engineBrakeTorque(r) : car.gearbox.torqueAt(r) * thr * power - car.gearbox.engineBrakeTorque(r) * (1 - thr);
						drive = torque * total * DRIVELINE_EFFICIENCY / car.spec.tire;
						stalled |= r < car.spec.rpm(450);
					} else {
						hold = (70 + 0.02 * Math.abs(r)) * car.spec.torque * Math.abs(total) / car.spec.tire;
						bumpStart |= r > car.spec.rpm(600);
					}
				} else {
					// Slipping: the clutch passes what its plates can carry, and the engine speeds up or bogs down
					double clutchTorque = car.clutch * 260 * car.spec.torque * MathHelper.clamp((r - wheelRpm) / car.spec.rpmSpan(150), -1, 1);
					double engineTorque;
					if (running) {
						double idle = MathHelper.clamp((car.spec.idleRpm + 100 - r) / 400, 0, 0.6);
						engineTorque = car.gearbox.torqueAt(Math.max(r, 0)) * Math.max(thr, idle) * power - car.gearbox.engineBrakeTorque(r) * (1 - thr);
					} else {
						engineTorque = -car.gearbox.engineBrakeTorque(r) - 20;
					}
					r = Math.max(0, r + (engineTorque - clutchTorque) / (0.16 * car.spec.torque) * dt * RPM_PER_RAD);
					if (r > car.spec.limitRpm) {
						r = car.spec.limitRpm - car.spec.rpmSpan(350);
					}
					drive = clutchTorque * total * DRIVELINE_EFFICIENCY / car.spec.tire;
					stalled |= running && r < car.spec.rpm(400);
					bumpStart |= !running && r > car.spec.rpm(600) && car.clutch > 0.9f;
				}
			} else if (!manual && car.gear != 0 && car.shiftTimer <= 0) {
				double wheelRpm = vF / car.spec.tire * RPM_PER_RAD * total;
				if (!running) {
					// Parked in gear: the wheels have to turn the dead engine over
					r = MathHelper.clamp(Math.abs(wheelRpm), 0, 7000);
					hold = (70 + 0.02 * r) * car.spec.torque * Math.abs(total) / car.spec.tire;
				} else if (wheelRpm < car.spec.rpm(1250)) {
					// Clutch slipping: pulling away, or coasting below idle speed
					if (thr > 0.02) {
						r += (car.spec.rpm(1300 + thr * 1700) - r) * Math.min(1, 8 * dt);
						drive = car.gearbox.torqueAt(r) * thr * power * total * DRIVELINE_EFFICIENCY / car.spec.tire;
					} else {
						r += (car.spec.idleRpm - r) * Math.min(1, 6 * dt);
					}
				} else {
					r = wheelRpm;
					double torque = r >= car.spec.limitRpm ? -car.gearbox.engineBrakeTorque(r) : car.gearbox.torqueAt(r) * thr * power - car.gearbox.engineBrakeTorque(r) * (1 - thr);
					drive = torque * total * DRIVELINE_EFFICIENCY / car.spec.tire;
				}
			} else {
				double target = running ? car.spec.idleRpm + thr * (car.spec.limitRpm + 300 - car.spec.idleRpm) : 0;
				double rate = (target > r ? 9000 * (0.3 + thr) : 3500) * car.spec.rev * dt;
				r += MathHelper.clamp(target - r, -rate, rate);
				if (r > car.spec.limitRpm) {
					r = car.spec.limitRpm - car.spec.rpmSpan(350);
				}
			}

			// Only the weight on the driven wheels gives traction: a little under 60% of it on a front-wheel-drive car
			double traction = grip * car.effectiveMass() * G * car.spec.drivenShare * drivenWheels() * drivenContact * (surface.loose ? 1 + 0.06 * locks : 1)
					* Bog.traction(car.bog, locks) * (aired && surface.loose ? Bog.SOFT_TYRE_TRACTION : 1.0);
			if (Math.abs(drive) > traction) {
				if (Math.abs(drive) > traction * 1.04 && absV < 14) {
					flags |= D_WHEELSPIN;
				}
				drive = Math.signum(drive) * traction;
			}
			double resist = airDrag * vF * vF;
			if (ground) {
				resist += rolling * car.effectiveMass() * G + car.brake * fade * grip * car.effectiveMass() * G + (handbrake ? 0.42 * grip * car.effectiveMass() * G : 0) + Math.min(hold, traction)
						+ car.bog * Bog.DRAG * car.effectiveMass() * G + (holdBack && absV > Bog.DESCENT_SPEED ? 0.6 * grip * car.effectiveMass() * G : 0);
			}
			if (water) {
				resist += (2500 + 600 * absV) * waterDrag;
			}
			vF += drive / car.effectiveMass() * dt;
			double dec = resist / car.effectiveMass() * dt;
			vF = Math.abs(vF) <= dec ? 0 : vF - Math.signum(vF) * dec;

			if (ground) {
				// Bent suspension and flat tyres drag the car to one side once it is rolling
				double wheel = MathHelper.clamp(car.steer + pull * Math.min(1, absV / 4), -1, 1);
				// Tracks slew the machine round, on the spot if need be, for as long as the engine drives them
				double yawRate = car.spec.tracked ? car.machinery.trackedYawRate(wheel, vF, running, grip)
						: vF * Math.tan(wheel * car.gearbox.maxSteerAngle(absV, grip)) / car.spec.wheelbase;
				if (locks > 0) {
					// Locked axles will not let their wheels turn at different speeds: the car pushes on in a bend
					yawRate *= 1 - 0.12 * locks;
				}
				boolean rearLoose = handbrake && absV > 3 && !car.spec.tracked;
				if (rearLoose && Math.abs(vL) > 0.5) {
					yawRate *= 1.6;
				}
				double d = yawRate * dt;
				yaw -= d;
				// The heading turned; the momentum did not. Whatever the tyres cannot pull back is a slide.
				double c = Math.cos(d);
				double s = Math.sin(d);
				double nf = vF * c + vL * s;
				vL = -vF * s + vL * c;
				vF = nf;
				double lateral = grip * cornering * G * (rearLoose ? 0.35 : 1.0) * dt;
				vL -= MathHelper.clamp(vL, -lateral, lateral);
				if (car.spec.tracked) {
					vF -= vF * car.machinery.trackScrub(wheel, absV) * dt;
				}
			}
		}
		if (car.autoShiftCooldown > 0) {
			car.autoShiftCooldown -= 0.05;
		}
		car.brakeHeat = MathHelper.clamp(car.brakeHeat + (ground ? car.brake * (float) Math.abs(vF) * 0.0003f * Tuning.brakeHeat(mods) : 0f)
				- 0.001f - (float) Math.abs(vF) * 0.00004f, 0f, 1.2f);
		if (car.engineRequestCooldown > 0) {
			car.engineRequestCooldown--;
		} else if (stalled || bumpStart) {
			car.engineRequestCooldown = 10;
			int action = stalled ? CarActionPayload.STALL : CarActionPayload.BUMP_START;
			if (car.getWorld().isClient) {
				clientActionSender.accept(action);
			} else {
				car.gearbox.handleEngineRequest(action);
			}
		}
		if (ground && Math.abs(vL) > 1.2) {
			flags |= D_SKID;
		}
		car.rpm = (float) r;
		car.speed = (float) vF;
		car.driveFlags = flags;

		if (car.spin != 0) {
			yaw += Math.toRadians(car.spin);
			car.spin = Math.abs(car.spin) < 0.1f ? 0 : car.spin * 0.78f;
		}
		fx = -Math.sin(yaw);
		fz = Math.cos(yaw);
		double vy = vel.y - (car.hasNoGravity() ? 0 : 0.08);
		if (water) {
			vy = Math.max(vy, -0.12);
		}
		if (descent && !ground && vy > -0.3 && Math.abs(vF) < 5) {
			// Crawling off a ledge, the wheels are let down onto the ground below instead of dropping onto it
			double under = car.client.groundHeight(car.getX(), car.getZ(), 2.3);
			if (under < car.getY() - 1.0e-3 && under > car.getY() - 2.3) {
				vy = Math.max(vy, -0.16);
			}
		}
		car.setYaw((float) Math.toDegrees(yaw));
		Vec3d motion = new Vec3d((fx * vF + fz * vL) / 20, vy, (fz * vF - fx * vL) / 20);
		motion = car.winch.pull(motion);
		motion = car.smash.smashThrough(motion);
		Vec3d limited = car.winch.lift(motion, car.collision.limitByOverhangs(motion, fx, fz));
		car.setVelocity(limited);
		double yBefore = car.getY();
		car.move(MovementType.SELF, car.getVelocity());
		car.smash.detectImpact(motion, limited, fx, fz, ground);
		if (ground && car.getY() - yBefore > 0.55) {
			vault(vF, vL);
		}
		Vec3d after = car.getVelocity();
		car.setVelocity(after.x, after.y * 0.98, after.z);
	}

	/**
	 * A block-high rock or ledge taken at speed does not lift the car gently: the front suspension takes the
	 * blow and the car is thrown into the air, turning over as it goes.
	 */
	void vault(double vF, double vL) {
		float travel = (float) Math.sqrt(vF * vF + vL * vL);
		if (travel < car.spec.vaultSpeed || car.impactCooldown > 0) {
			return;
		}
		Vec3d v = car.getVelocity();
		car.setVelocity(v.x * 0.6, v.y, v.z * 0.6);
		float pitchKick = (float) Math.signum(vF) * Math.min(16f, (travel - car.spec.vaultSpeed) * 0.4f + 2f);
		float rollKick = (float) vL * -2f + (car.getRandom().nextFloat() - 0.5f) * travel * 0.9f;
		upset(rollKick, pitchKick, 0.26 + travel * 0.006);
		car.impactCooldown = 5;
		report((float) -vF * 0.4f, (float) -vL * 0.4f, 0.9f + travel * 0.01f, 0f);
	}

	boolean isUpset() {
		return car.tumbling || Math.abs(car.roll) > 15f || Math.abs(car.tumblePitch) > 15f;
	}

	/** Throws the car off its wheels with the given spin (degrees per tick) and upward speed (blocks per tick). */
	void upset(float rollKick, float pitchKick, double lift) {
		car.tumbling = true;
		car.rollVel = MathHelper.clamp(car.rollVel + rollKick, -40f, 40f);
		car.pitchVel = MathHelper.clamp(car.pitchVel + pitchKick, -24f, 24f);
		Vec3d v = car.getVelocity();
		car.setVelocity(v.x, Math.max(v.y, lift), v.z);
		car.setOnGround(false);
	}

	void report(float forward, float lateral, float vertical, float roof) {
		report(forward, lateral, vertical, roof, null);
	}

	/** With another vehicle struck, forward and lateral say how hard this one was hit, as a speed into a wall. */
	void report(float forward, float lateral, float vertical, float roof, GolfEntity struck) {
		if (car.getWorld().isClient) {
			clientImpactSender.send(forward, lateral, vertical, roof, struck != null ? struck.getId() : -1);
		} else {
			car.crash.applyImpact(forward, lateral, vertical, roof, true, struck);
		}
	}

	static float approach(float value, float target, float step) {
		float delta = MathHelper.wrapDegrees(target - value);
		return Math.abs(delta) <= step ? target : value + Math.copySign(step, delta);
	}

	/** How far the car is from upright: 0 on its wheels, 1 on its roof. */
	float inverted() {
		return (1f - Math.min(MathHelper.cos(car.roll * MathHelper.RADIANS_PER_DEGREE), MathHelper.cos(car.tumblePitch * MathHelper.RADIANS_PER_DEGREE))) / 2f;
	}

	/**
	 * The car is off its wheels: no drive, no steering. It flies, rolls for as long as it is still travelling,
	 * scrapes to a halt on its bodywork and comes to rest on its wheels or its roof, whichever is nearer.
	 */
	void simulateTumble() {
		Vec3d vel = car.getVelocity();
		boolean ground = car.isOnGround();
		double vx = vel.x;
		double vz = vel.z;
		double vy = vel.y - (car.hasNoGravity() ? 0 : 0.08);
		double travel = Math.sqrt(vx * vx + vz * vz);
		if (car.isTouchingWater()) {
			vy = Math.max(vy, -0.12);
			vx *= 0.8;
			vz *= 0.8;
		}
		if (ground) {
			// Steel on the road: about one g of friction
			double keep = travel > 0.025 ? (travel - 0.025) / travel : 0;
			vx *= keep;
			vz *= keep;
			car.rollVel *= 0.86f;
			car.pitchVel *= 0.6f;
			if (Math.abs(car.rollVel) > 12f && travel > 0.15) {
				// Still rolling: the next edge of the body kicks it back into the air
				vy = 0.14 + travel * 0.12;
			}
		}
		car.driveFlags = ground && travel > 0.1 ? D_SKID : 0;
		car.roll = MathHelper.wrapDegrees(car.roll + car.rollVel);
		car.tumblePitch = MathHelper.wrapDegrees(car.tumblePitch + car.pitchVel);
		if (car.spin != 0) {
			car.setYaw(car.getYaw() + car.spin);
			car.spin = Math.abs(car.spin) < 0.1f ? 0 : car.spin * 0.9f;
		}

		if (ground && Math.abs(car.rollVel) < 5f && Math.abs(car.pitchVel) < 5f) {
			float pitchRest = Math.abs(car.tumblePitch) > 90f ? Math.copySign(180f, car.tumblePitch) : 0f;
			car.tumblePitch = approach(car.tumblePitch, pitchRest, 12f);
			if (Math.abs(car.tumblePitch) > 179.5f) {
				// On its roof pointing backwards is the same pose as rolled over and turned round
				car.tumblePitch = 0f;
				car.prevTumblePitch = 0f;
				car.roll = MathHelper.wrapDegrees(car.roll + 180f);
				car.prevRoll = car.roll;
				car.setYaw(car.getYaw() + 180f);
				car.prevYaw = car.getYaw();
				car.lastYaw = car.getYaw();
			}
			// A motorcycle comes to rest lying on its side, a car on its roof
			float rollRest = !car.righting && Math.abs(car.roll) > (car.spec.bike ? 40f : 90f) ? Math.copySign(car.spec.bike ? 90f : 180f, car.roll) : 0f;
			car.roll = approach(car.roll, rollRest, car.righting ? 7f : 10f);
			if (Math.abs(MathHelper.wrapDegrees(car.roll - rollRest)) < 0.01f && car.tumblePitch == 0f) {
				car.rollVel = 0f;
				car.pitchVel = 0f;
				if (travel < 0.02) {
					car.tumbling = false;
					car.righting = false;
				}
			}
		}

		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		car.rpm += ((car.isEngineRunning() ? car.spec.idleRpm : 0f) - car.rpm) * 0.2f;
		car.speed = (float) ((vx * fx + vz * fz) * 20);
		Vec3d motion = car.smash.smashThrough(new Vec3d(vx, vy, vz));
		Vec3d limited = car.collision.limitByOverhangs(motion, fx, fz);
		car.setVelocity(limited);
		car.move(MovementType.SELF, car.getVelocity());
		car.smash.detectImpact(motion, limited, fx, fz, ground);
		Vec3d after = car.getVelocity();
		double bounce = after.y;
		if (!ground && car.isOnGround() && motion.y < -0.2) {
			// Every landing takes speed out of it, and turns what is left into more rolling
			if (travel * 20 > 3 && Math.abs(car.rollVel) > 3f) {
				car.rollVel = Math.copySign(Math.min(34f, 0.5f * Math.abs(car.rollVel) + (float) travel * 26f), car.rollVel);
			}
			after = new Vec3d(after.x * 0.75, after.y, after.z * 0.75);
			bounce = motion.y < -0.35 ? -motion.y * 0.3 : after.y;
		}
		car.setVelocity(after.x, bounce * 0.98, after.z);
	}

	int flatTyres() {
		return Integer.bitCount(car.getParts() & P_TYRES);
	}

	int lostWheels() {
		return Integer.bitCount(car.getParts() & P_WHEELS);
	}

	/** Share of the driven wheels that is still on the car. */
	double drivenWheels() {
		int from = car.spec.drive == VehicleSpec.DRIVE_REAR ? 2 : 0;
		int to = car.spec.drive == VehicleSpec.DRIVE_FRONT ? 2 : 4;
		int lost = 0;
		for (int i = from; i < to; i++) {
			lost += car.isWheelLost(i) ? 1 : 0;
		}
		return (to - from - lost) / (double) (to - from);
	}

	double damagedGrip() {
		return Math.max(0.3, 1.0 - 0.2 * car.getBodyDamage() - 0.12 * flatTyres() - 0.2 * lostWheels()) * (1.0 - 0.3 * car.getTyreWear());
	}

	/** Rolling resistance multiplier: flat tyres and bodywork rubbing on the wheels. */
	double rollingDrag() {
		return 1.0 + 3.0 * flatTyres() + 9.0 * lostWheels()
				+ (car.isLoose(L_BUMPER_F) ? 0.8 : 0) + (car.isLoose(L_BUMPER_R) ? 0.8 : 0) + (car.isLoose(L_EXHAUST_HANGING) ? 0.4 : 0)
				+ 6.0 * Math.max(car.getZoneDamage(Z_FRONT_L), car.getZoneDamage(Z_FRONT_R))
				+ 3.0 * Math.max(car.getZoneDamage(Z_REAR_L), car.getZoneDamage(Z_REAR_R));
	}

	/** Steering offset from bent suspension and flat tyres, positive to the left. */
	double steeringPull() {
		double pull = (car.getZoneDamage(Z_FRONT_L) - car.getZoneDamage(Z_FRONT_R)) * 0.15;
		pull += (car.isTyreFlat(0) ? 0.12 : 0) - (car.isTyreFlat(1) ? 0.12 : 0);
		pull += (car.isTyreFlat(2) ? 0.05 : 0) - (car.isTyreFlat(3) ? 0.05 : 0);
		pull += (car.isWheelLost(0) ? 0.3 : 0) - (car.isWheelLost(1) ? 0.3 : 0);
		pull += (car.isWheelLost(2) ? 0.12 : 0) - (car.isWheelLost(3) ? 0.12 : 0);
		return pull;
	}

	/** A bus lets its air off as it comes to rest, with its doors opening, and again as it sets off and they shut. */
	void busTick() {
		if (!car.spec.passengerDoors) {
			return;
		}
		boolean still = Math.abs(car.speed) < 0.6f;
		if (still != car.atStop) {
			car.atStop = still;
			car.playSound(GolfGti.AIR_BRAKE, 1.0f, still ? 1.0f : 1.3f);
		}
	}

	static String lapTime(long ticks) {
		long hundredths = ticks * 5;
		return String.format(java.util.Locale.ROOT, "%d:%02d.%02d", hundredths / 6000, hundredths / 100 % 60, hundredths % 100);
	}

	/**
	 * Lap timing. Crossing a timing line starts a lap and ends the one before it; sector blocks on the way give split
	 * times. A lap only counts with a driver at the wheel, and, where the track has sector blocks, with one crossed.
	 */
	void tickTiming() {
		World world = car.getWorld();
		BlockState under = world.getBlockState(BlockPos.ofFloored(car.getX(), car.getY() - 0.3, car.getZ()));
		Block on = under.isOf(GolfGti.TIMING_LINE) ? GolfGti.TIMING_LINE : under.isOf(GolfGti.TIMING_SECTOR) ? GolfGti.TIMING_SECTOR : null;
		Block was = car.timedOn;
		car.timedOn = on;
		if (!(car.getControllingPassenger() instanceof ServerPlayerEntity driver)) {
			car.lapStart = -1;
			car.rally.reset();
			return;
		}
		car.rally.tick(driver, under, on == GolfGti.TIMING_SECTOR && on != was && !isUpset());
		if (on == null || on == was || isUpset()) {
			return;
		}
		long now = world.getTime();
		if (on == GolfGti.TIMING_SECTOR) {
			if (car.lapStart >= 0) {
				car.sectors++;
				driver.sendMessage(Text.translatable("golfgti.msg.sector", car.sectors, lapTime(now - car.sectorStart), lapTime(now - car.lapStart)), true);
				car.sectorStart = now;
			}
			return;
		}
		long lap = now - car.lapStart;
		// Rolling back and forth over the line is not a lap
		if (car.lapStart >= 0 && lap >= 100) {
			car.laps++;
			boolean best = car.bestLap < 0 || lap < car.bestLap;
			if (best) {
				car.bestLap = lap;
			}
			driver.sendMessage(Text.translatable(best ? "golfgti.msg.lap_best" : "golfgti.msg.lap", car.laps, lapTime(lap), lapTime(car.bestLap))
					.formatted(best ? Formatting.GREEN : Formatting.WHITE), false);
			car.playSound(GolfGti.SWITCH, 0.9f, best ? 1.6f : 1.2f);
		} else if (car.lapStart < 0) {
			driver.sendMessage(Text.translatable("golfgti.msg.lap_start"), true);
		} else {
			return;
		}
		car.lapStart = now;
		car.sectorStart = now;
		car.sectors = 0;
	}
}
