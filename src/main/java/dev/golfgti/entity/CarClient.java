package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.tuning.Tuning;
import net.minecraft.block.BlockState;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import static dev.golfgti.entity.GolfEntity.*;

/** Client-side effects: wheels, particles, sounds and body animation. */
final class CarClient {
	private final GolfEntity car;

	CarClient(GolfEntity car) {
		this.car = car;
	}

	void clientTick() {
		car.prevWheelRot = car.wheelRot;
		car.prevWiperPhase = car.wiperPhase;
		car.prevBodyPitch = car.bodyPitch;
		car.prevBodyRoll = car.bodyRoll;
		car.prevTerrainPitch = car.terrainPitch;

		float spin = car.speed;
		if (car.hasDriveFlag(D_WHEELSPIN)) {
			spin += 9f * Math.signum(car.gear);
		}
		car.wheelRot += spin / 20f / car.spec.wheelRadius;
		car.machinery.clientTick();

		// Wipers always finish their sweep before parking
		if (car.hasSwitch(F_WIPERS) || car.wiperPhase > 0) {
			car.wiperPhase += 1f / 22f;
			if (car.wiperPhase >= 1f) {
				car.wiperPhase = car.hasSwitch(F_WIPERS) ? car.wiperPhase - 1f : 0f;
				car.prevWiperPhase = car.wiperPhase;
			}
		}

		// Locking or unlocking blinks the lamps twice
		int lockedNow = car.isLocked() ? 1 : 0;
		if (car.lockSeen >= 0 && lockedNow != car.lockSeen) {
			car.lockFlash = 12;
		}
		car.lockSeen = lockedNow;
		if (car.lockFlash > 0) {
			car.lockFlash--;
		}
		boolean signalling = car.hasSwitch(F_LEFT) || car.hasSwitch(F_RIGHT) || car.hasSwitch(F_HAZARD);
		if (signalling && !car.wasSignalling) {
			car.blinkStart = car.age;
		}
		car.wasSignalling = signalling;
		// The relay's tick, heard by everyone near the car and not only by its driver
		boolean lit = signalling && car.isBlinkLit();
		if (signalling && lit != car.blinkSoundLit) {
			car.getWorld().playSound(car.getX(), car.getY(), car.getZ(), lit ? GolfGti.BLINKER_ON : GolfGti.BLINKER_OFF, SoundCategory.NEUTRAL, 0.35f, 1.0f, false);
		}
		car.blinkSoundLit = lit;

		// Suspension: squat and dive from acceleration, roll from cornering
		float accel = (car.speed - car.animSpeed) * 20f;
		car.animSpeed = car.speed;
		float lateral = (float) -Math.toRadians(car.yawDelta * 20f) * car.speed;
		// Stiffer springs hold the body flatter
		float stiff = Tuning.bodyRoll(car.spec, car.getMods());
		car.bodyPitch += (MathHelper.clamp(accel * 0.28f, -2.6f, 2.6f) * stiff - car.bodyPitch) * 0.3f;
		if (car.spec.bike) {
			// A motorcycle leans into the corner until its weight and the centrifugal force line up: tan(angle) = a / g
			float lean = -(float) Math.toDegrees(Math.atan(lateral / 9.81f));
			car.bodyRoll += (MathHelper.clamp(lean, -BIKE_MAX_LEAN, BIKE_MAX_LEAN) - car.bodyRoll) * 0.18f;
		} else {
			car.bodyRoll += (MathHelper.clamp(lateral * 0.42f, -4.5f, 4.5f) * stiff - car.bodyRoll) * 0.3f;
		}

		// Each wheel follows the ground under it; the body rides on the plane through the four of them
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		boolean ground = car.isOnGround();
		for (int i = 0; i < 4; i++) {
			double lx = i % 2 == 0 ? car.spec.track : -car.spec.track;
			double lz = i < 2 ? car.spec.frontAxle : car.spec.rearAxle;
			car.wheelGround[i] = groundHeight(car.getX() + fz * lx + fx * lz, car.getZ() - fx * lx + fz * lz);
		}
		double front = (car.wheelGround[0] + car.wheelGround[1]) / 2;
		double rear = (car.wheelGround[2] + car.wheelGround[3]) / 2;
		double left = (car.wheelGround[0] + car.wheelGround[2]) / 2;
		double right = (car.wheelGround[1] + car.wheelGround[3]) / 2;
		double targetY = (front + rear) / 2;
		float targetPitch = ground ? (float) Math.toDegrees(Math.atan2(front - rear, car.spec.wheelbase)) : 0f;
		float targetRoll = ground ? (float) Math.toDegrees(Math.atan2(left - right, 2 * car.spec.track)) : 0f;
		car.prevVisualY = car.visualY;
		if (Double.isNaN(car.visualY) || Math.abs(car.visualY - car.getY()) > 1.6) {
			car.visualY = car.getY();
			car.prevVisualY = car.getY();
		} else {
			car.visualY += (MathHelper.clamp(targetY, car.getY() - 0.8, car.getY() + 0.3) - Bog.SINK * car.bog - car.visualY) * 0.4;
		}
		car.terrainPitch += (MathHelper.clamp(targetPitch, -30f, 30f) - car.terrainPitch) * 0.35f;
		car.prevTerrainRoll = car.terrainRoll;
		car.terrainRoll += (MathHelper.clamp(targetRoll, -22f, 22f) - car.terrainRoll) * 0.35f;

		// Springs: the body dips when the car lands, and each wheel takes up what the plane cannot
		car.prevHeave = car.heave;
		if (ground && !car.wasOnGround && car.lastVy < -0.15f) {
			car.heaveVel += Math.max(-0.14f, car.lastVy * 0.3f);
		}
		car.wasOnGround = ground;
		car.lastVy = (float) (car.getY() - car.prevY);
		car.heaveVel = (car.heaveVel - car.heave * 0.3f) * 0.72f;
		car.heave = MathHelper.clamp(car.heave + car.heaveVel, -0.15f, 0.07f);
		for (int i = 0; i < 4; i++) {
			car.prevWheelTravel[i] = car.wheelTravel[i];
			double plane = targetY + (i < 2 ? 0.5 : -0.5) * (front - rear) + (i % 2 == 0 ? 0.5 : -0.5) * (left - right);
			float target = ground ? (float) MathHelper.clamp(car.wheelGround[i] - plane, -car.spec.travel, car.spec.travel) : -0.75f * car.spec.travel;
			car.wheelTravel[i] += (target - car.wheelTravel[i]) * 0.5f;
			car.wheelContact[i] = ground && car.wheelGround[i] > car.getY() - 0.6;
		}

		// Loose panels flap: the wind lifts the bonnet, cornering and braking swing the doors, bumps lift the tailgate
		float airflow = Math.max(0f, car.speed);
		flap(0, car.isLoose(L_BONNET) && !car.isBroken(P_BONNET), Math.min(72f, 3f + airflow * 2.6f));
		flap(1, car.isLoose(L_DOOR_L) && !car.isBroken(P_DOOR_L), MathHelper.clamp(9f - lateral * 5f - accel * 2.5f - airflow * 0.5f, 3f, 62f));
		flap(2, car.isLoose(L_DOOR_R) && !car.isBroken(P_DOOR_R), MathHelper.clamp(9f + lateral * 5f - accel * 2.5f - airflow * 0.5f, 3f, 62f));
		flap(3, car.isLoose(L_HATCH) && !car.isBroken(P_HATCH), MathHelper.clamp(6f + Math.abs(accel) * 3f + airflow * 0.3f, 3f, 45f));
		flap(4, car.isLoose(L_DOOR_RL) && !car.isBroken(P_DOOR_RL), MathHelper.clamp(8f - lateral * 5f - accel * 2.5f - airflow * 0.5f, 3f, 58f));
		flap(5, car.isLoose(L_DOOR_RR) && !car.isBroken(P_DOOR_RR), MathHelper.clamp(8f + lateral * 5f - accel * 2.5f - airflow * 0.5f, 3f, 58f));

		spawnEffects(fx, fz);
		tunedEffects(fx, fz);
	}

	/** What a tuned car adds as the driver lifts off: the blow-off valve sneezes, an open exhaust crackles and spits flame. */
	void tunedEffects(double fx, double fz) {
		long mods = car.getMods();
		World world = car.getWorld();
		boolean lifted = car.lastThrottle > 0.6f && car.throttle < 0.35f && car.isEngineRunning();
		if (car.getControllingPassenger() == null) {
			// Nobody is simulating the engine here: follow the boost from what the server relays
			car.boost += (float) ((Tuning.boostTarget(mods, car.rpm, car.throttle) - car.boost) * 0.2);
		}
		if (lifted && Tuning.Slot.TURBO.of(mods) != 0 && car.boostPeak > 0.45f) {
			world.playSound(car.getX(), car.getY() + 0.8, car.getZ(), GolfGti.TURBO_BLOWOFF, SoundCategory.NEUTRAL, 0.5f + 0.4f * car.boostPeak, Tuning.Slot.TURBO.of(mods) == 2 ? 0.85f : 1.05f, false);
			car.boostPeak = 0f;
		}
		car.boostPeak = Math.max(car.boostPeak * 0.9f, car.boost);
		if (lifted && car.spec.antiLag && car.rpm > 3800f) {
			// Anti-lag: the turbo flutters as the throttle shuts, and the exhaust crackles through the overrun
			world.playSound(car.getX(), car.getY() + 0.8, car.getZ(), GolfGti.TURBO_BLOWOFF, SoundCategory.NEUTRAL, 0.85f, 1.2f, false);
			car.popTicks = 14 + car.getRandom().nextInt(14);
		}
		if (lifted && Tuning.Slot.EXHAUST.of(mods) == 3 && car.rpm > 3800f) {
			car.popTicks = 6 + car.getRandom().nextInt(10);
		}
		if (car.popTicks > 0 && (--car.popTicks % 3 == 0 || car.getRandom().nextInt(4) == 0) && car.isEngineRunning() && !car.isLoose(L_EXHAUST_LOST)) {
			Vec3d p = toWorld(car.spec.exhaust[0], car.spec.exhaust[1] + 0.03, car.spec.exhaust[2] - 0.08);
			world.playSound(p.x, p.y, p.z, GolfGti.EXHAUST_POP, SoundCategory.NEUTRAL, 0.55f + car.getRandom().nextFloat() * 0.3f, 0.85f + car.getRandom().nextFloat() * 0.4f, false);
			// A short jet of flame, blue at the root, and a spark or two
			world.addParticle(GolfGti.BACKFIRE, p.x, p.y, p.z, -fx * 0.16 + car.getVelocity().x, 0.005, -fz * 0.16 + car.getVelocity().z);
			for (int i = 0; i < 2; i++) {
				world.addParticle(GolfGti.FLAME, p.x, p.y, p.z, -fx * (0.05 + car.getRandom().nextFloat() * 0.1) + car.getVelocity().x,
						0.01, -fz * (0.05 + car.getRandom().nextFloat() * 0.1) + car.getVelocity().z);
			}
			world.addParticle(GolfGti.SPARK, p.x, p.y, p.z, -fx * (0.1 + car.getRandom().nextFloat() * 0.2) + car.getRandom().nextGaussian() * 0.03 + car.getVelocity().x,
					0.02 + car.getRandom().nextFloat() * 0.05, -fz * (0.1 + car.getRandom().nextFloat() * 0.2) + car.getRandom().nextGaussian() * 0.03 + car.getVelocity().z);
		}
		car.lastThrottle = car.throttle;
	}

	void flap(int panel, boolean loose, float target) {
		car.prevFlap[panel] = car.flap[panel];
		if (!loose) {
			car.flap[panel] = 0f;
			car.flapVel[panel] = 0f;
			return;
		}
		float shake = (float) car.getRandom().nextGaussian() * Math.min(3f, Math.abs(car.speed) * 0.12f);
		car.flapVel[panel] = (car.flapVel[panel] + (target - car.flap[panel]) * 0.25f + shake) * 0.8f;
		float angle = car.flap[panel] + car.flapVel[panel];
		if (angle < 0f || angle > 75f) {
			// It bangs against its frame or its stop
			car.flapVel[panel] *= -0.3f;
		}
		car.flap[panel] = MathHelper.clamp(angle, 0f, 75f);
	}

	double groundHeight(double x, double z) {
		return groundHeight(x, z, 1.3);
	}

	/** The ground under a point, looked for as far down as given. */
	double groundHeight(double x, double z, double down) {
		Vec3d from = new Vec3d(x, car.getY() + Math.max(1.1, car.spec.step + 0.1), z);
		Vec3d to = new Vec3d(x, car.getY() - down, z);
		BlockHitResult hit = car.getWorld().raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, car));
		if (car.spec.approach > 0 && hit.getType() != HitResult.Type.MISS && hit.getPos().y >= from.y - 1e-6) {
			// The ray began inside a block: a wall, not a step. A climber must not take it for ground to lift its nose onto.
			return car.getY();
		}
		return hit.getType() == HitResult.Type.MISS ? car.getY() - (car.isOnGround() ? 1.0 : 0.0) : hit.getPos().y;
	}

	/** Where the front of the engine is: the nose, unless something is carried ahead of it. */
	double bonnetZ() {
		return Math.min(car.spec.nose, car.spec.frontAxle + 0.93);
	}

	Vec3d toWorld(double x, double y, double z) {
		return new Vec3d(x, y, z).rotateY((float) -Math.toRadians(car.getYaw())).add(car.getPos());
	}

	void spawnEffects(double fx, double fz) {
		World world = car.getWorld();
		int engine = car.getEngineState();
		if (engine != ENGINE_OFF) {
			float load = engine == ENGINE_CRANKING ? 0.6f : 0.12f + car.throttle * 0.5f + car.rpm / 20000f;
			if (car.getRandom().nextFloat() < load) {
				Vec3d p = toWorld(car.spec.exhaust[0], car.spec.exhaust[1], car.spec.exhaust[2]);
				double back = -(0.04 + car.throttle * 0.08) + car.speed / 40.0;
				world.addParticle(GolfGti.EXHAUST, p.x, p.y, p.z,
						fx * back + car.getRandom().nextGaussian() * 0.01, 0.01 + car.getRandom().nextFloat() * 0.02, fz * back + car.getRandom().nextGaussian() * 0.01);
			}
		}
		float health = car.getEngineHealth();
		if (car.isBroken(P_FIRE)) {
			// The fire starts under the bonnet and takes the whole car as it burns
			float charred = car.getChar();
			double reach = 0.5 + 3.9 * Math.min(1f, charred * 1.6f);
			int flames = 2 + (int) (charred * 7f);
			for (int i = 0; i < flames; i++) {
				Vec3d p = toWorld((car.getRandom().nextFloat() - 0.5f) * 1.6, 0.8 + car.getRandom().nextFloat() * 0.7, bonnetZ() - 0.36 - car.getRandom().nextFloat() * reach);
				world.addParticle(GolfGti.FLAME, p.x, p.y, p.z,
						car.getRandom().nextGaussian() * 0.01, 0.03 + car.getRandom().nextFloat() * 0.05, car.getRandom().nextGaussian() * 0.01);
			}
			if (car.getRandom().nextInt(6) == 0) {
				Vec3d p = toWorld((car.getRandom().nextFloat() - 0.5f) * 1.2, 1.2, bonnetZ() - 0.76 - car.getRandom().nextFloat() * reach);
				world.addParticle(GolfGti.SPARK, p.x, p.y, p.z, car.getRandom().nextGaussian() * 0.04, 0.1 + car.getRandom().nextFloat() * 0.12, car.getRandom().nextGaussian() * 0.04);
			}
			Vec3d p = toWorld((car.getRandom().nextFloat() - 0.5f) * 0.8, 1.5, bonnetZ() - 0.76 - car.getRandom().nextFloat() * reach);
			world.addParticle(GolfGti.SMOKE_DARK, p.x, p.y, p.z, car.getRandom().nextGaussian() * 0.01, 0.07, car.getRandom().nextGaussian() * 0.01);
			if (car.age % 3 == 0) {
				// A column of black smoke that can be seen from far away
				world.addParticle(GolfGti.SMOKE_DARK, true, p.x, p.y + 0.4, p.z, 0, 0.09, 0);
			}
		} else if (health < 0.45f && car.getRandom().nextFloat() < (0.5f - health) * 1.4f) {
			// Oil smoke seeping out around the bonnet
			Vec3d p = toWorld((car.getRandom().nextBoolean() ? 0.55 : -0.55) + car.getRandom().nextGaussian() * 0.1, 1.1, bonnetZ() - 1.06 + car.getRandom().nextFloat() * 0.8);
			world.addParticle(health < 0.15f ? GolfGti.SMOKE_DARK : GolfGti.EXHAUST, p.x, p.y, p.z, 0, health < 0.15f ? 0.05 : 0.03, 0);
		}
		if (car.physics.isUpset() && car.isOnGround() && car.hasDriveFlag(D_SKID)) {
			clientScrape.accept(car);
		}
		if (car.isBroken(P_RADIATOR) && engine == ENGINE_RUNNING && health > 0f && car.getRandom().nextFloat() < 0.6f) {
			Vec3d p = toWorld((car.getRandom().nextFloat() - 0.5f) * 0.9, 0.95, bonnetZ() - 0.36);
			world.addParticle(GolfGti.STEAM, p.x, p.y, p.z, car.getRandom().nextGaussian() * 0.01, 0.06 + car.getRandom().nextFloat() * 0.04, car.getRandom().nextGaussian() * 0.01);
		}
		if (car.isBroken(P_FUEL_LEAK) && car.getFuel() > 0f && car.age % 3 == 0) {
			Vec3d p = toWorld(-0.5 + car.getRandom().nextGaussian() * 0.05, 0.3, car.spec.tail + 0.47);
			world.addParticle(ParticleTypes.FALLING_HONEY, p.x, p.y, p.z, 0, 0, 0);
		}
		boolean spin = car.hasDriveFlag(D_WHEELSPIN);
		boolean sliding = spin || car.hasDriveFlag(D_SKID);
		float absSpeed = Math.abs(car.speed);
		if (car.isOnGround() && !car.physics.isUpset()) {
			Surface surface = car.physics.surfaceUnder();
			car.surface = surface;
			BlockState below = world.getBlockState(car.getVelocityAffectingPos());
			// Wheelspin is at the driven front wheels, a slide shows at the rear
			int first = spin ? 0 : 2;
			if (car.getDataTracker().get(TYRE_BLOOD) != 0 && absSpeed > 3f && !car.isTouchingWater()) {
				// Tyres that have been through blood throw it off behind them, the more the wetter and the faster they are
				for (int wheel = 0; wheel < 4; wheel++) {
					float blood = car.getTyreBlood(wheel);
					if (blood >= 0.2f && !car.isWheelLost(wheel) && car.getRandom().nextFloat() < blood * Math.min(1f, absSpeed / 14f)) {
						Vec3d p = toWorld(car.wheelAcross(wheel) * 1.04, 0.12 + car.getRandom().nextFloat() * 0.25, car.wheelAlong(wheel) - Math.signum(car.speed) * 0.3);
						double back = -car.speed * 0.012;
						world.addParticle(GolfGti.BLOOD, p.x, p.y, p.z, fx * back + car.getVelocity().x * 0.6 + car.getRandom().nextGaussian() * 0.04,
								0.08 + car.getRandom().nextFloat() * 0.14, fz * back + car.getVelocity().z * 0.6 + car.getRandom().nextGaussian() * 0.04);
					}
				}
			}
			if (sliding && !surface.loose) {
				for (int wheel = first; wheel < first + 2; wheel++) {
					if (car.isWheelLost(wheel)) {
						continue;
					}
					Vec3d p = toWorld(wheel % 2 == 0 ? car.spec.track : -car.spec.track, 0.08, (wheel < 2 ? car.spec.frontAxle : car.spec.rearAxle) - 0.2);
					Vec3d wake = car.getVelocity();
					world.addParticle(GolfGti.TIRE_SMOKE, p.x, p.y, p.z,
							wake.x * 0.5 + car.getRandom().nextGaussian() * 0.03, 0.03 + car.getRandom().nextFloat() * 0.03, wake.z * 0.5 + car.getRandom().nextGaussian() * 0.03);
					if (surface == Surface.ROAD) {
						clientSkid.mark(car, wheel, p.x, car.wheelGround[wheel] + 0.02, p.z);
					}
				}
			}
			if (surface.loose && (sliding || absSpeed > 4f) && !below.isAir()) {
				// Loose ground is thrown up behind the wheels in a cloud of dust, and the tyres roar on it
				float push = Math.min(1f, absSpeed / 14f);
				int count = sliding ? 3 : 1 + (int) (absSpeed / 14f);
				for (int i = 0; i < count; i++) {
					Vec3d p = toWorld(car.getRandom().nextBoolean() ? car.spec.track : -car.spec.track, 0.1, (first == 0 ? car.spec.frontAxle : car.spec.rearAxle) - 0.35);
					double back = -car.speed * 0.012;
					boolean snow = surface == Surface.SNOW;
					world.addParticle(GolfGti.DUST, p.x, p.y + 0.05, p.z,
							fx * back + car.getRandom().nextGaussian() * 0.025, 0.02 + car.getRandom().nextFloat() * 0.04 * (0.5f + push), fz * back + car.getRandom().nextGaussian() * 0.025);
					if (sliding || car.getRandom().nextInt(2) == 0) {
						world.addParticle(GolfGti.MUD, p.x, p.y, p.z,
								fx * back * 1.6 + car.getRandom().nextGaussian() * 0.05, 0.12 + car.getRandom().nextFloat() * 0.18, fz * back * 1.6 + car.getRandom().nextGaussian() * 0.05);
					}
					if (snow) {
						world.addParticle(ParticleTypes.SNOWFLAKE, p.x, p.y + 0.1, p.z, car.getRandom().nextGaussian() * 0.04, 0.05 + car.getRandom().nextFloat() * 0.05, car.getRandom().nextGaussian() * 0.04);
					}
				}
			}
			if (absSpeed > 7f && world.hasRain(car.getBlockPos().up(2))) {
				// Spray off a wet road
				for (int side = -1; side <= 1; side += 2) {
					Vec3d p = toWorld(side * car.spec.track, 0.12, car.spec.rearAxle - 0.4);
					double back = -(0.03 + absSpeed * 0.003);
					world.addParticle(GolfGti.MIST, p.x, p.y, p.z, fx * back + side * 0.02, 0.025 + car.getRandom().nextFloat() * 0.02, fz * back + side * 0.02);
					if (car.getRandom().nextInt(2) == 0) {
						world.addParticle(GolfGti.DROPLET, p.x, p.y + 0.05, p.z, fx * back * 2 + side * 0.06 + car.getRandom().nextGaussian() * 0.03,
								0.1 + car.getRandom().nextFloat() * 0.12, fz * back * 2 + car.getRandom().nextGaussian() * 0.03);
					}
				}
			}
			if ((car.isLoose(L_BUMPER_F) && !car.isBroken(P_BUMPER_F) || car.isLoose(L_BUMPER_R) && !car.isBroken(P_BUMPER_R) || car.isLoose(L_EXHAUST_HANGING)) && absSpeed > 2f) {
				// Something is dragging on the road
				clientScrape.accept(car);
			}
		}
		if (car.isOnGround() && car.age % 9 == 0 && (car.physics.isUpset() && car.hasDriveFlag(D_SKID)
				|| !car.physics.isUpset() && absSpeed > 2f && (car.isLoose(L_BUMPER_F) && !car.isBroken(P_BUMPER_F) || car.isLoose(L_BUMPER_R) && !car.isBroken(P_BUMPER_R) || car.isLoose(L_EXHAUST_HANGING)))) {
			world.playSound(car.getX(), car.getY(), car.getZ(), GolfGti.SCRAPE, SoundCategory.NEUTRAL, 0.7f, 0.85f + car.getRandom().nextFloat() * 0.3f, false);
		}
	}
}
