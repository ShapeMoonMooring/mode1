package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.net.ThrownPayload;
import dev.golfgti.tuning.Tuning;
import dev.golfgti.net.CarImpactPayload;
import dev.golfgti.net.CarShovePayload;
import dev.golfgti.net.CrashFxPayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.golfgti.entity.GolfEntity.*;

/** Crash impacts: damage per zone, parts thrown off, debris, riders thrown, run-over. */
final class CrashDamage {
	private final GolfEntity car;

	CrashDamage(GolfEntity car) {
		this.car = car;
	}

	/** Whom the car last met, whom it knocked down in front of its wheels, and whom the wheels last went over. */
	private final Map<LivingEntity, Integer> met = new WeakHashMap<>();
	private final Map<LivingEntity, Integer> felled = new WeakHashMap<>();
	private final Map<LivingEntity, Integer> crushed = new WeakHashMap<>();
	/** The wheel that last went over each of them, or -2 for the floor. */
	private final Map<LivingEntity, Integer> crushedBy = new WeakHashMap<>();
	/** Set while the car takes its share of a blow that another vehicle dealt, which it must not hand on again. */
	private boolean struckNow;
	/** A creature no taller than this goes under the bumper instead of being struck by it. */
	private static final double LOW_BODY = 0.6;

	/** Whether this creature is where the car passes over it: knocked down a moment ago, or small enough. */
	boolean liesUnder(Entity entity) {
		if (!(entity instanceof LivingEntity living) || car.getWorld().isClient) {
			return false;
		}
		Integer when = this.felled.get(living);
		return entity.getHeight() <= LOW_BODY && Math.abs(car.speed) > 3f || when != null && car.age - when < 30;
	}

	/**
	 * Whoever is in the way is hit by the leading end, by weight: a player or a sheep is thrown down the road and the
	 * car hardly slows, a horse or a ravager stops a small car and wrecks its nose, and a lorry notices none of them.
	 * A low bonnet scoops a tall body up over itself and into the windscreen; an upright front throws it down ahead,
	 * where the wheels go over it next, as they do over anything too small for the bumper to catch.
	 */
	void runOver(float absSpeed) {
		double yaw = Math.toRadians(car.getYaw());
		double hx = -Math.sin(yaw);
		double hz = Math.cos(yaw);
		double dir = Math.signum(car.speed);
		double lead = dir >= 0 ? car.body.outlineNose() : -car.body.outlineTail();
		double trail = dir >= 0 ? -car.body.outlineTail() : car.body.outlineNose();
		double reach = Math.max(lead, trail) + 2.0;
		Box zone = new Box(car.getX() - reach, car.getY() - 0.5, car.getZ() - reach, car.getX() + reach, car.getY() + 3.0, car.getZ() + reach);
		for (Entity entity : car.getWorld().getOtherEntities(car, zone, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !car.isConnectedThroughVehicle(e) && !car.aboard.containsKey(e))) {
			LivingEntity body = (LivingEntity) entity;
			double rx = body.getX() - car.getX();
			double rz = body.getZ() - car.getZ();
			// Ahead in the way the car is going, and to its left
			double along = (rx * hx + rz * hz) * dir;
			double across = rx * hz - rz * hx;
			double r = body.getWidth() / 2;
			double feet = body.getY() - car.getY();
			if (Math.abs(across) > car.spec.halfWidth + r || feet > 1.2 || feet + body.getHeight() < 0.1) {
				continue;
			}
			if (liesUnder(body)) {
				if (along < lead - 0.2 && along > -trail + 0.2) {
					underWheels(body, across, along * dir);
				}
			} else if (along < lead + r + 0.25 && along > lead - 1.2 - absSpeed / 20) {
				strikeBody(body, hx * dir, hz * dir, dir, lead, absSpeed);
			}
		}
	}

	private DamageSource runOverSource() {
		return new DamageSource(car.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(GolfGti.RUN_OVER), car, car.getControllingPassenger());
	}

	private void strikeBody(LivingEntity body, double fx, double fz, double dir, double lead, float absSpeed) {
		Integer last = this.met.get(body);
		if (last != null && car.age - last < 10) {
			return;
		}
		Vec3d moving = body.getVelocity();
		double closing = absSpeed - (moving.x * fx + moving.z * fz) * 20;
		if (closing < 1.5) {
			return;
		}
		double mine = car.effectiveMass();
		double theirs = Impact.bodyMass(body.getWidth(), body.getHeight(), body.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE));
		double gain = Impact.loss(theirs, mine, closing);
		double loss = Impact.loss(mine, theirs, closing);
		// A bonnet below the body's middle takes the legs away, and the rest comes over the top
		double edge = car.sliceAt(dir >= 0 ? lead - 0.4 : 0.4 - lead)[3];
		boolean scooped = !car.spec.bike && body.getHeight() > 1.0 && edge < body.getHeight() * 0.6;
		boolean screen = scooped && dir > 0 && closing >= 11 && (car.getParts() & P_WINDSCREEN) == 0;
		float harm = (float) Math.max(0, (gain - 2.5) * 1.4) + (screen ? 3f : 0f);
		if (gain >= 19) {
			// From some 70 km/h nobody who is thrown that fast gets up again, whatever they wear
			harm = Math.max(harm, body.getMaxHealth() * 4f + 40f);
		}
		if (harm > 0 && !body.damage(runOverSource(), harm)) {
			return;
		}
		this.met.put(body, car.age);
		double thrown = gain / 20 * (scooped ? 0.6 : 0.85);
		double up = scooped ? 0.3 + Math.min(0.4, closing * 0.016) : 0.1 + Math.min(0.12, closing * 0.004);
		body.setVelocity(moving.x * 0.2 + fx * thrown, Math.max(moving.y, up), moving.z * 0.2 + fz * thrown);
		body.velocityModified = true;
		if (harm > 0) {
			CorpseEntity.bleed(car.getWorld(), body.getPos().add(0, body.getHeight() * 0.6, 0), harm);
			if (body.isOnGround()) {
				// Some of it stays where they stood
				CorpseEntity.splash(car.getWorld(), body.getX(), body.getY(), body.getZ(), Math.min(0.5f, harm / 40f));
			}
			float stain = Math.min(0.6f, harm / 30f) * Math.min(1.5f, body.getWidth() + 0.4f);
			car.addBlood(dir >= 0 ? BLOOD_NOSE : BLOOD_TAIL, stain);
			if (scooped && dir >= 0) {
				car.addBlood(BLOOD_TOP, stain * (screen ? 1.2f : 0.7f));
			}
		}
		if (harm > 0) {
			body.getWorld().playSound(null, body.getX(), body.getY(), body.getZ(), GolfGti.BODY_HIT, body.getSoundCategory(), (float) Math.min(1.0, 0.4 + closing / 25), 0.9f + car.getRandom().nextFloat() * 0.2f);
		}
		if (body.isDead()) {
			CorpseEntity.leave(body, body.getVelocity(), harm / 20f, (float) closing);
		} else {
			Wounds.open(body, harm);
			// From some 45 km/h a bumper may take off what it meets first
			if (closing >= 12.5 && harm >= 6f && car.getRandom().nextFloat() < 0.35f) {
				dev.golfgti.combat.Trauma.sever(body, dev.golfgti.combat.Trauma.underWheel(body, car.getRandom().nextBoolean(), car.getRandom().nextFloat()), body.getVelocity().multiply(0.6));
			}
		}
		if (gain > 5) {
			body.removeAllPassengers();
		}
		if (gain > 3.5 && body.isAlive()) {
			// Whoever gets up again does so slowly
			int ticks = MathHelper.clamp((int) (gain * 9), 30, 200);
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, gain > 9 ? 4 : 2, false, false));
			if (body instanceof PlayerEntity && gain > 8) {
				body.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, ticks, 0, false, false));
			}
			if (!scooped) {
				this.felled.put(body, car.age);
			}
			// Everyone who can see them sees them go head over heels and lie where they land
			ThrownPayload thrownOff = new ThrownPayload(body.getId(), MathHelper.clamp(ticks / 2, 25, 70));
			for (ServerPlayerEntity watcher : PlayerLookup.tracking(body)) {
				ServerPlayNetworking.send(watcher, thrownOff);
			}
			if (body instanceof ServerPlayerEntity self) {
				ServerPlayNetworking.send(self, thrownOff);
			}
		}
		// Before a motorbike's rider is thrown off by the blow: the speed is lost by whoever is driving it, and with
		// nobody left on it the whole loss would be taken from a vehicle that stands still on the server
		if (loss > 0.4) {
			shove(-fx * loss, -fz * loss, 0f);
		}
		// A body is softer than a wall, but a heavy one dents the panel it lands on all the same
		float blow = (float) Math.min(14.0, Impact.barrierSpeed(mine, theirs, closing) * 0.55);
		if (blow >= MIN_IMPACT) {
			applyImpact((float) -dir * blow, (car.getRandom().nextFloat() - 0.5f) * blow * 0.4f, 0, 0, false);
		}
		if (screen) {
			car.getDataTracker().set(PARTS, car.getParts() | P_WINDSCREEN);
			car.playSound(SoundEvents.BLOCK_GLASS_BREAK, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
			sendFx(car.client.toWorld(0, 1.1, lead * 0.45), new Vec3d(fx * thrown, 0, fz * thrown), (float) closing, FX_GLASS);
		}
		if (car.spec.bike && loss >= 3.5) {
			throwRiders((float) (-dir * loss), 0f, (float) Math.max(loss, BIKE_FALL));
		}
	}

	/**
	 * A body under the car: the wheel that goes over it bears the car's weight, each in its turn, and between the
	 * wheels a low car scrapes it.
	 */
	private void underWheels(LivingEntity body, double across, double along) {
		int over = -1;
		boolean wheel;
		if (car.spec.tracked) {
			wheel = Math.abs(across) > car.spec.track - 0.6;
		} else {
			over = Impact.wheelOver(across, along, car.spec.track, car.spec.frontAxle, car.spec.rearAxle, body.getWidth() / 2, Math.hypot(car.stepX(), car.stepZ()));
			wheel = over >= 0 && !car.isWheelLost(over);
		}
		Integer last = this.crushed.get(body);
		Integer by = this.crushedBy.get(body);
		// The rear wheel follows the front one at once; the same wheel, or the floor, not again so soon
		if (last != null && car.age - last < (wheel && by != null && by != over ? 2 : 12)) {
			return;
		}
		float harm = wheel ? (float) MathHelper.clamp(car.effectiveMass() / 220, 3, 40) : car.spec.wheelRadius < 0.45f ? 2f : 0f;
		if (harm <= 0 || !body.damage(runOverSource(), harm)) {
			return;
		}
		this.crushed.put(body, car.age);
		this.crushedBy.put(body, wheel ? over : -2);
		CorpseEntity.bleed(car.getWorld(), body.getPos().add(0, 0.2, 0), harm);
		CorpseEntity.splash(car.getWorld(), body.getX(), body.getY(), body.getZ(), Math.min(0.6f, harm / 25f));
		// It is on the tyre that went over them, and thrown up round it; from under the floor, only on the sills
		if (!wheel) {
			car.addBlood(BLOOD_SILLS, 0.1f);
		} else {
			for (int tyre = 0; tyre < 4; tyre++) {
				if (car.spec.tracked ? car.wheelAcross(tyre) > 0 == across > 0 : tyre == over) {
					car.addTyreBlood(tyre, 0.45f);
				}
			}
			car.addBlood(BLOOD_SILLS, 0.15f);
		}
		if (body.isDead()) {
			CorpseEntity.leave(body, body.getVelocity().multiply(0.2, 0, 0.2), 1f, 0f);
		} else {
			Wounds.open(body, harm);
			// The wheel that went over them and did not kill them has what it went over
			if (wheel && harm >= 4f && car.getRandom().nextFloat() < 0.6f) {
				dev.golfgti.combat.Trauma.sever(body, dev.golfgti.combat.Trauma.underWheel(body, across > 0, car.getRandom().nextFloat()),
						new Vec3d(car.stepX() * 0.4, 0.1, car.stepZ() * 0.4));
			}
		}
		if (wheel) {
			Vec3d moving = body.getVelocity();
			body.setVelocity(moving.x * 0.2, Math.min(moving.y, 0), moving.z * 0.2);
			body.velocityModified = true;
			car.playSound(GolfGti.BODY_CRUSH, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
		}
	}

	/** Gives the car this much velocity (m/s, along the world's axes) and turn, on whichever side drives it. */
	void shove(double dvx, double dvz, float spin) {
		if (car.getControllingPassenger() instanceof ServerPlayerEntity driver) {
			ServerPlayNetworking.send(driver, new CarShovePayload(car.getId(), (float) dvx, (float) dvz, spin));
		} else {
			car.addVelocity(dvx / 20, 0, dvz / 20);
			car.spin = MathHelper.clamp(car.spin + spin, -14f, 14f);
			car.velocityModified = true;
		}
	}

	/** A crash reported by the driver's client. The claim is bounded by what the server saw the car doing. */
	public void applyDriverImpact(CarImpactPayload impact) {
		if (car.impactGuard > 0) {
			return;
		}
		car.impactGuard = 2;
		GolfEntity struck = null;
		if (car.getWorld().getEntityById(impact.struck()) instanceof GolfEntity other && other != car && !other.isRemoved()) {
			double span = Math.max(car.spec.outlineNose, -car.spec.outlineTail) + Math.max(other.spec.outlineNose, -other.spec.outlineTail) + 4.0;
			if (car.squaredDistanceTo(other) < span * span) {
				struck = other;
			}
		}
		float limit = car.recentSpeed * 1.2f + 5f + (struck != null ? struck.recentSpeed : 0f);
		float forward = Float.isFinite(impact.forward()) ? MathHelper.clamp(impact.forward(), -limit, limit) : 0;
		float lateral = Float.isFinite(impact.lateral()) ? MathHelper.clamp(impact.lateral(), -limit, limit) : 0;
		float vertical = Float.isFinite(impact.vertical()) ? MathHelper.clamp(impact.vertical(), 0f, 3.9f) : 0;
		// The roof can only be hit by a car the server knows to be off its wheels
		float roof = Float.isFinite(impact.roof()) && car.physics.inverted() > 0.1f ? MathHelper.clamp(impact.roof(), 0f, 0.5f) : 0;
		applyImpact(forward, lateral, vertical, roof, true, struck);
	}

	/**
	 * The vehicle this one ran into takes its own share: how hard it is hit and how fast it is sent off both go by
	 * the two weights, so a bulldozer sweeps a sports car away and is itself hardly moved by one.
	 */
	private void strike(GolfEntity other, float forward, float lateral, float severity, boolean crush) {
		if (severity < 0.05f || other.isRemoved() || other.machinery.isCarried()) {
			return;
		}
		double mine = car.effectiveMass();
		double theirs = other.effectiveMass();
		// No faster than the two were seen to go: a heavy vehicle's own small blow stands for a large closing speed
		// What the car reports is how hard its own body was hit, or else, stopped as by a wall, the speed it lost
		double closing = Math.min(crush ? Impact.closingOfCrush(mine, theirs, car.spec.stiffness(), severity) : severity, car.recentSpeed * 1.2 + other.recentSpeed + 5.0);
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		// The way the blow went: against what it took out of this car
		double nx = -(fx * forward + fz * lateral) / severity;
		double nz = -(fz * forward - fx * lateral) / severity;
		double theirYaw = Math.toRadians(other.getYaw());
		double ox = -Math.sin(theirYaw);
		double oz = Math.cos(theirYaw);
		// A driver coming the other way has run into this car as well, and reports that share themselves
		if (other.getControllingPassenger() instanceof PlayerEntity && other.getSpeed() * (ox * nx + oz * nz) < -1.0) {
			return;
		}
		float blow = (float) Impact.crushSpeed(theirs, mine, other.spec.stiffness(), closing);
		other.crash.struckNow = true;
		try {
			other.crash.applyImpact((float) (nx * ox + nz * oz) * blow, (float) (nx * oz - nz * ox) * blow, 0, 0, true, null);
		} finally {
			other.crash.struckNow = false;
		}
		// Struck away from its middle, it is turned as well as moved
		double along = nx * fx + nz * fz;
		double end = Math.abs(along) * (along > 0 ? car.spec.nose : -car.spec.tail) + (1 - Math.abs(along)) * car.spec.halfWidth;
		double rx = car.getX() + nx * end - other.getX();
		double rz = car.getZ() + nz * end - other.getZ();
		double gain = Impact.loss(theirs, mine, closing);
		double length = other.spec.nose - other.spec.tail;
		float spin = (float) MathHelper.clamp((rx * nz - rz * nx) * gain * 6 / (length * length), -12, 12);
		other.crash.shove(nx * gain, nz * gain, spin);
	}

	static int brokenBy(float[] zones) {
		float nose = Math.max(zones[Z_FRONT_L], zones[Z_FRONT_R]);
		float tail = Math.max(zones[Z_REAR_L], zones[Z_REAR_R]);
		float roof = zones[Z_ROOF];
		return (zones[Z_FRONT_L] > 0.3f ? P_HEAD_L : 0) | (zones[Z_FRONT_R] > 0.3f ? P_HEAD_R : 0)
				| (zones[Z_REAR_L] > 0.3f ? P_TAIL_L : 0) | (zones[Z_REAR_R] > 0.3f ? P_TAIL_R : 0)
				| (nose > 0.55f || roof > 0.25f ? P_WINDSCREEN : 0) | (tail > 0.55f || roof > 0.25f ? P_REAR_GLASS : 0)
				| (zones[Z_SIDE_L] > 0.4f || roof > 0.25f ? P_GLASS_L : 0) | (zones[Z_SIDE_R] > 0.4f || roof > 0.25f ? P_GLASS_R : 0)
				| (nose > 0.5f ? P_RADIATOR : 0) | (tail > 0.7f ? P_FUEL_LEAK : 0);
	}

	/** A motorcycle goes down: its riders carry on at the speed it had, over the front and a little to the side, and are hurt by the landing. */
	void throwRiders(float forward, float lateral, float severity) {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		// forward is the change of speed along the bike: negative when it stops dead against something ahead
		double ahead = forward < 0 ? 1 : -1;
		double side = lateral < 0 ? 1 : -1;
		for (Entity rider : List.copyOf(car.getPassengerList())) {
			rider.stopRiding();
			double carried = severity * 0.05 * (0.8 + car.getRandom().nextDouble() * 0.4);
			double vx = ahead * fx * Math.abs(forward) * 0.05 + side * fz * Math.abs(lateral) * 0.05;
			double vz = ahead * fz * Math.abs(forward) * 0.05 - side * fx * Math.abs(lateral) * 0.05;
			rider.setVelocity(vx + fx * ahead * carried * 0.2, 0.22 + severity * 0.01, vz + fz * ahead * carried * 0.2);
			rider.velocityModified = true;
			rider.fallDistance = 0f;
			rider.damage(car.getDamageSources().flyIntoWall(), Math.max(0f, (severity - BIKE_FALL) * 0.6f + 2f));
		}
		car.getDataTracker().set(BELTS, 0);
	}

	/**
	 * Applies the change of velocity (m/s, in the car's frame: forward and to the left) that a collision forced on
	 * the car, the downward speed of a landing on its wheels (blocks per tick) and the crush of a landing on its
	 * roof. Soft hits, such as a mob or a blast, are not solid: they bend metal but tear nothing off.
	 */
	void applyImpact(float forward, float lateral, float vertical, float roof, boolean solid) {
		applyImpact(forward, lateral, vertical, roof, solid, null);
	}

	/** With the vehicle that was struck, which then takes its own share by weight instead of whatever is nearest being shunted. */
	void applyImpact(float forward, float lateral, float vertical, float roof, boolean solid, GolfEntity struck) {
		if (car.getWorld().isClient || car.isRemoved()) {
			return;
		}
		float severity = MathHelper.sqrt(forward * forward + lateral * lateral);
		if (car.spec.bike && severity >= BIKE_FALL) {
			throwRiders(forward, lateral, severity);
		}
		float[] zones = car.zones();
		int parts = car.getParts();
		int loose = car.getLoose();
		float health = car.getEngineHealth();
		float hurt = 0;
		float contactF = 0;
		float contactL = 0;
		boolean ignites = false;
		int fuseTicks = 0;

		if (severity >= MIN_IMPACT) {
			// Crush grows a little faster than speed: about a quarter at 30 km/h, half at 50, total near 85
			float crush = (float) Math.pow(Math.min(1.5f, (severity - 2f) / (21f * car.spec.stiffness() * Tuning.armour(car.spec, car.getMods()))), 1.25);
			contactF = -forward / severity;
			contactL = -lateral / severity;
			float front = Math.max(0f, contactF);
			float rear = Math.max(0f, -contactF);
			float left = Math.max(0f, contactL);
			float right = Math.max(0f, -contactL);
			// Which corner takes more of an end-on hit depends on its angle, and a little on luck
			float offset = MathHelper.clamp(contactL * 1.5f + (car.getRandom().nextFloat() - 0.5f) * 0.5f, -1f, 1f);
			float[] added = new float[ZONES];
			added[Z_FRONT_L] = crush * front * (0.8f + 0.5f * offset);
			added[Z_FRONT_R] = crush * front * (0.8f - 0.5f * offset);
			added[Z_REAR_L] = crush * rear * (0.8f + 0.5f * offset);
			added[Z_REAR_R] = crush * rear * (0.8f - 0.5f * offset);
			added[Z_SIDE_L] = crush * left * left;
			added[Z_SIDE_R] = crush * right * right;
			// Past a total write-off of one end, the rest of the shell starts to fold as well
			float spill = Math.max(0f, crush - 0.9f) * 0.5f;
			for (int i = 0; i < ZONES; i++) {
				zones[i] = Math.min(1f, zones[i] + added[i] + spill);
			}
			float nose = Math.max(zones[Z_FRONT_L], zones[Z_FRONT_R]);
			float tail = Math.max(zones[Z_REAR_L], zones[Z_REAR_R]);
			for (int wheel = 0; wheel < 4; wheel++) {
				if (added[wheel] > 0.4f && car.getRandom().nextFloat() < 0.4f) {
					parts |= P_TYRE << wheel;
				}
				if (solid && added[wheel] > 0.6f && car.getRandom().nextFloat() < 0.45f) {
					parts |= P_WHEEL << wheel;
				}
			}
			if (solid) {
				// Things work loose first: catches and hinges give before the panel itself goes
				if (front > 0.5f && nose > 0.3f) {
					loose |= (car.getRandom().nextFloat() < 0.7f ? L_BONNET : 0) | (car.getRandom().nextFloat() < 0.6f ? L_BUMPER_F : 0);
				}
				if (rear > 0.5f && tail > 0.3f) {
					loose |= (car.getRandom().nextFloat() < 0.6f ? L_HATCH : 0) | (car.getRandom().nextFloat() < 0.6f ? L_BUMPER_R : 0);
					loose |= (loose & L_EXHAUST_HANGING) != 0 ? L_EXHAUST_LOST : car.getRandom().nextFloat() < 0.6f ? L_EXHAUST_HANGING : 0;
				}
				if (left > 0.4f && zones[Z_SIDE_L] > 0.2f) {
					loose |= L_MIRROR_L | (zones[Z_SIDE_L] > 0.35f ? L_DOOR_L : 0);
					loose |= zones[Z_SIDE_L] > 0.35f && car.getRandom().nextFloat() < 0.6f ? L_DOOR_RL & BodyWork.looseBitsOf(car.bodywork.rearDoors()) : 0;
					car.addScrape(SCRAPE_LEFT, (int) (crush * 160f));
				}
				if (right > 0.4f && zones[Z_SIDE_R] > 0.2f) {
					loose |= L_MIRROR_R | (zones[Z_SIDE_R] > 0.35f ? L_DOOR_R : 0);
					loose |= zones[Z_SIDE_R] > 0.35f && car.getRandom().nextFloat() < 0.6f ? L_DOOR_RR & BodyWork.looseBitsOf(car.bodywork.rearDoors()) : 0;
					car.addScrape(SCRAPE_RIGHT, (int) (crush * 160f));
				}
				// What is hit hard enough comes off
				if (front > 0.5f && nose > 0.6f && car.getRandom().nextFloat() < 0.75f) {
					parts |= P_BUMPER_F;
				}
				if (front > 0.5f && nose > 0.75f && car.getRandom().nextFloat() < 0.65f) {
					parts |= P_BONNET;
				}
				if (rear > 0.5f && tail > 0.6f && car.getRandom().nextFloat() < 0.75f) {
					parts |= P_BUMPER_R;
				}
				if (rear > 0.5f && tail > 0.8f && car.getRandom().nextFloat() < 0.5f) {
					parts |= P_HATCH;
				}
				if (zones[Z_SIDE_L] > 0.7f && (left > 0.5f || spill > 0.1f) && car.getRandom().nextFloat() < 0.5f) {
					parts |= P_DOOR_L;
				}
				if (zones[Z_SIDE_R] > 0.7f && (right > 0.5f || spill > 0.1f) && car.getRandom().nextFloat() < 0.5f) {
					parts |= P_DOOR_R;
				}
				if (zones[Z_SIDE_L] > 0.7f && (left > 0.5f || spill > 0.1f) && car.getRandom().nextFloat() < 0.4f) {
					parts |= P_DOOR_RL & car.bodywork.rearDoors();
				}
				if (zones[Z_SIDE_R] > 0.7f && (right > 0.5f || spill > 0.1f) && car.getRandom().nextFloat() < 0.4f) {
					parts |= P_DOOR_RR & car.bodywork.rearDoors();
				}
				if (severity > 30f && car.getRandom().nextFloat() < 0.4f) {
					parts |= P_FUEL_LEAK;
				}
			}
			// The engine sits right behind the front bumper
			health -= crush * (front * 0.55f + rear * 0.05f + (left + right) * 0.1f);
			if (solid) {
				hurt = Math.max(0f, severity - 9f) * 0.7f * (1f + 0.3f * (left + right));
				// Hot engine, torn wiring, spilt fuel: the harder the hit, the likelier a fire
				float chance = (severity - 18f) / 28f * (0.4f + 0.6f * front) + ((parts & P_FUEL_LEAK) != 0 ? 0.25f : 0f);
				if (severity > 18f && car.getFuel() > 0.5f && car.getRandom().nextFloat() < chance) {
					ignites = true;
					fuseTicks = severity > 36f && car.getRandom().nextFloat() < 0.4f ? 30 : 160 + car.getRandom().nextInt(300);
				}
			}
			car.playSound(GolfGti.CRASH, MathHelper.clamp(severity / 20f, 0.4f, 1.6f), 0.9f + car.getRandom().nextFloat() * 0.2f);
		}

		if (vertical >= MIN_LANDING) {
			float slam = Math.min(1f, (vertical - MIN_LANDING) / 0.8f);
			for (int wheel = 0; wheel < 4; wheel++) {
				zones[wheel] = Math.min(1f, zones[wheel] + 0.04f + 0.1f * slam);
				if (car.getRandom().nextFloat() < 0.35f * slam) {
					parts |= P_TYRE << wheel;
				}
				if (car.getRandom().nextFloat() < 0.2f * slam * slam) {
					parts |= P_WHEEL << wheel;
				}
			}
			health -= 0.1f * slam;
			if (slam > 0.3f) {
				// The exhaust is the lowest thing under the car
				loose |= (loose & L_EXHAUST_HANGING) != 0 && slam > 0.6f ? L_EXHAUST_LOST : L_EXHAUST_HANGING;
			}
			hurt = Math.max(hurt, (vertical - 1f) * 8f);
			car.playSound(GolfGti.CRASH, 0.4f + 0.5f * slam, 0.7f);
		}

		if (roof > 0f) {
			// Landing on the roof flattens the cabin and shakes everything loose
			zones[Z_ROOF] = Math.min(1f, zones[Z_ROOF] + roof);
			for (int i = 0; i < Z_ROOF; i++) {
				zones[i] = Math.min(1f, zones[i] + roof * 0.2f);
			}
			health -= roof * 0.1f;
			car.addScrape(SCRAPE_ROOF, (int) (roof * 200f));
			if (roof > 0.08f) {
				int[] catches = {L_BONNET, L_DOOR_L, L_DOOR_R, L_HATCH, L_MIRROR_L, L_MIRROR_R};
				loose |= catches[car.getRandom().nextInt(catches.length)] | catches[car.getRandom().nextInt(catches.length)];
			}
			hurt = Math.max(hurt, roof * 16f - 1f);
			if (roof > 0.12f && car.getRandom().nextFloat() < 0.4f) {
				int[] shaken = {P_BONNET, P_DOOR_L, P_DOOR_R, P_HATCH, P_BUMPER_F, P_BUMPER_R};
				parts |= shaken[car.getRandom().nextInt(shaken.length)];
			}
			if (car.getRandom().nextFloat() < roof * 0.6f) {
				parts |= P_FUEL_LEAK;
			}
			car.playSound(GolfGti.CRASH, 0.5f + roof * 1.4f, 0.6f + car.getRandom().nextFloat() * 0.2f);
		}

		parts |= brokenBy(zones);
		if (ignites) {
			parts |= P_FIRE;
		}
		// A hit that is hard enough takes a whole section of the shell with it
		int torn = 0;
		if (solid && car.spec.tears && !car.vandal && severity >= MIN_IMPACT) {
			float[] before = car.zones();
			float resist = car.bodywork.tearResist();
			boolean weakNose = Math.max(before[Z_FRONT_L], before[Z_FRONT_R]) >= 0.95f;
			boolean weakTail = Math.max(before[Z_REAR_L], before[Z_REAR_R]) >= 0.95f;
			// Head-on at about 100 km/h, or at half that into a nose that is already a write-off
			if (contactF > 0.75f && (severity > 27f * resist || weakNose && severity > 15f * resist)) {
				torn |= P_FRONT_CLIP;
			}
			if (contactF < -0.75f && (severity > 27f * resist || weakTail && severity > 15f * resist)) {
				torn |= P_REAR_CLIP;
			}
			// Broadside into something that does not give, the shell breaks its back behind the doors
			if (Math.abs(contactL) > 0.75f && severity > 19f * resist) {
				torn |= P_REAR_CLIP;
			}
			// Beyond 160 km/h nothing holds together
			if (severity > 44f * resist) {
				torn |= P_SHELL;
			}
		}
		// A roof that is already flat is peeled off by the next blow
		if (solid && car.spec.tears && roof > 0f && zones[Z_ROOF] >= 1f && (roof > 0.3f || car.getRandom().nextFloat() < 0.4f)) {
			torn |= P_ROOF;
		}
		if (car.spec.bike) {
			// A motorcycle has no doors, glass or bonnet to lose: only lamps, tyres, wheels and the like
			parts &= ~(P_DOOR_L | P_DOOR_R | P_DOOR_RL | P_DOOR_RR | P_BONNET | P_HATCH | P_WINDSCREEN | P_REAR_GLASS | P_GLASS_L | P_GLASS_R | P_BUMPER_F | P_BUMPER_R);
			loose &= ~(L_DOOR_L | L_DOOR_R | L_DOOR_RL | L_DOOR_RR | L_BONNET | L_HATCH | L_BUMPER_F | L_BUMPER_R);
		}
		int broke = parts & ~car.getParts();
		if ((broke & P_FIRE) != 0) {
			car.fireAge = 0;
			car.fuse = fuseTicks;
		}
		if ((broke & P_RADIATOR) != 0) {
			car.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7f, 1.3f);
		}
		if ((broke & (P_TYRES | P_WHEELS)) != 0) {
			car.playSound(GolfGti.BURST, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
		}
		if ((broke & P_GLASS) != 0) {
			car.playSound(SoundEvents.BLOCK_GLASS_BREAK, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
		}
		car.setZones(zones);
		car.getDataTracker().set(PARTS, parts);
		car.getDataTracker().set(ENGINE_HEALTH, MathHelper.clamp(health, 0f, 1f));
		if ((loose & L_EXHAUST_LOST) != 0) {
			loose &= ~L_EXHAUST_HANGING;
		}
		loose &= ~BodyWork.looseBitsOf(parts);
		int shedNow = loose & ~car.getLoose() & (L_MIRROR_L | L_MIRROR_R | L_EXHAUST_LOST);
		car.getDataTracker().set(LOOSE, loose);

		// The wreckage carries on in the direction the car was going; if the car was struck instead, by another
		// vehicle or a blast, it goes the way the blow went
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double way = solid ? -0.5 : 0.5;
		if (solid && struck != null && struck.effectiveMass() > car.effectiveMass()) {
			// Against something heavier there is no way on: what breaks off falls back from it
			way = 0.15;
		}
		Vec3d thrown = new Vec3d((fx * forward + fz * lateral) / 20 * way, 0, (fz * forward - fx * lateral) / 20 * way);
		float force = MathHelper.clamp(Math.max(severity / 30f, roof * 3f), 0.3f, 1.6f);
		spawnDebris(broke, thrown, force, car.getChar());
		shed(shedNow, thrown, force);
		for (int section : new int[] {P_FRONT_CLIP, P_REAR_CLIP, P_ROOF}) {
			if ((torn & section) != 0) {
				car.bodywork.tearShell(section, thrown, force);
			}
		}
		if (solid && (severity >= MIN_IMPACT || roof > 0f)) {
			Vec3d at = roof > 0f && severity < MIN_IMPACT ? car.getPos().add(0, 0.3, 0) : car.client.toWorld(contactL * 0.9 * car.spec.halfWidth, 0.8, contactF * 0.9 * (contactF > 0 ? car.spec.nose : -car.spec.tail));
			int kinds = FX_METAL | FX_SPARKS | ((broke & P_GLASS) != 0 ? FX_GLASS : 0);
			sendFx(at, thrown, Math.max(severity, roof * 40f), kinds);
		}
		if (hurt > 0.5f) {
			List<Entity> riders = List.copyOf(car.getPassengerList());
			int belts = car.getDataTracker().get(BELTS);
			for (int seat = 0; seat < riders.size(); seat++) {
				Entity passenger = riders.get(seat);
				boolean belted = (belts >> seat & 1) != 0;
				passenger.damage(car.getDamageSources().flyIntoWall(), belted ? hurt * 0.35f : hurt);
				// Without a belt, a heavy crash or a roll throws the occupant out through the glass
				if (!belted && solid && (severity > 21f || roof > 0.2f) && car.getRandom().nextFloat() < 0.7f) {
					passenger.stopRiding();
					passenger.requestTeleport(car.getX(), car.getY() + 1.3, car.getZ());
					passenger.setVelocity(thrown.x * 1.6, 0.35, thrown.z * 1.6);
					passenger.velocityModified = true;
					passenger.damage(car.getDamageSources().flyIntoWall(), 4f);
				}
			}
		}
		if (solid && !car.vandal && !this.struckNow) {
			if (struck != null) {
				strike(struck, forward, lateral, severity, true);
			} else if (severity >= MIN_IMPACT) {
				shuntOtherCars(forward, lateral, contactF, contactL);
			}
		}
	}

	void sendFx(Vec3d at, Vec3d thrown, float severity, int kinds) {
		CrashFxPayload fx = new CrashFxPayload(at.x, at.y, at.z, (float) thrown.x, (float) thrown.y, (float) thrown.z, severity, kinds, car.getColor());
		for (ServerPlayerEntity player : PlayerLookup.tracking(car)) {
			ServerPlayNetworking.send(player, fx);
		}
	}

	/**
	 * Which way a piece that leaves the car at a place is pushed clear of it: away from the middle, less so the nearer
	 * the middle it was, and never against the way it is thrown.
	 */
	Vec3d outwards(Vec3d at, Vec3d thrown) {
		Vec3d out = at.subtract(car.getPos()).multiply(1, 0, 1);
		double length = out.length();
		if (length < 1.0e-2) {
			return Vec3d.ZERO;
		}
		out = out.multiply(Math.min(1.0, length) / length);
		double speed = thrown.horizontalLength();
		if (speed > 1.0e-3) {
			double against = (out.x * thrown.x + out.z * thrown.z) / speed;
			if (against < 0) {
				out = out.subtract(thrown.x / speed * against, 0, thrown.z / speed * against);
			}
		}
		return out;
	}

	void throwDebris(int kind, double lx, double ly, double lz, Vec3d thrown, float force, float charred) {
		DebrisEntity debris = new DebrisEntity(GolfGti.DEBRIS, car.getWorld());
		debris.setup(kind, car.getColor(), charred, car.spec);
		debris.setOrigin(car.getUuid().hashCode(), car.getFittedMods());
		Vec3d at = car.client.toWorld(lx, ly + 0.2, lz);
		Vec3d out = outwards(at, thrown);
		double push = (0.2 + car.getRandom().nextFloat() * 0.5) * force;
		// No two pieces leave at the same speed or quite the same way
		Vec3d flung = thrown.rotateY((car.getRandom().nextFloat() - 0.5f) * 0.9f).multiply(0.5 + car.getRandom().nextFloat() * 0.7);
		debris.refreshPositionAndAngles(at.x, at.y, at.z, car.getYaw() + (car.getRandom().nextFloat() - 0.5f) * 40f, 0f);
		debris.setVelocity(flung.x + out.x * push, (0.25 + car.getRandom().nextFloat() * 0.35) * force, flung.z + out.z * push);
		car.getWorld().spawnEntity(debris);
	}

	/** Turns newly lost panels and wheels into wreckage that flies off on its own. */
	void spawnDebris(int lost, Vec3d thrown, float force, float charred) {
		if ((lost & (P_PANELS | P_WHEELS | P_DOOR_RL | P_DOOR_RR)) == 0) {
			return;
		}
		if ((lost & P_DOOR_RL) != 0) {
			throwDebris(DebrisEntity.DOOR_RL, car.spec.halfWidth, 0.9, car.spec.rearDoor, thrown, force, charred);
		}
		if ((lost & P_DOOR_RR) != 0) {
			throwDebris(DebrisEntity.DOOR_RR, -car.spec.halfWidth, 0.9, car.spec.rearDoor, thrown, force, charred);
		}
		int[] bits = {P_BONNET, P_BUMPER_F, P_BUMPER_R, P_DOOR_L, P_DOOR_R, P_HATCH, P_WHEEL, P_WHEEL << 1, P_WHEEL << 2, P_WHEEL << 3};
		int[] kinds = {DebrisEntity.BONNET, DebrisEntity.BUMPER_FRONT, DebrisEntity.BUMPER_REAR, DebrisEntity.DOOR_L, DebrisEntity.DOOR_R,
				DebrisEntity.HATCH, DebrisEntity.WHEEL, DebrisEntity.WHEEL, DebrisEntity.WHEEL, DebrisEntity.WHEEL};
		double door = car.spec.seats[0][2] + 0.3;
		double[][] from = {{0, 1.15, car.spec.nose - 0.75}, {0, 0.6, car.spec.nose - 0.06}, {0, 0.6, car.spec.tail + 0.07},
				{car.spec.halfWidth, 0.9, door}, {-car.spec.halfWidth, 0.9, door}, {0, 1.2, car.spec.tail + 0.27},
				{car.spec.track, car.spec.wheelRadius, car.spec.frontAxle}, {-car.spec.track, car.spec.wheelRadius, car.spec.frontAxle}, {car.spec.track, car.spec.wheelRadius, car.spec.rearAxle}, {-car.spec.track, car.spec.wheelRadius, car.spec.rearAxle}};
		for (int i = 0; i < bits.length; i++) {
			if ((lost & bits[i]) != 0) {
				throwDebris(kinds[i], from[i][0], from[i][1], from[i][2], thrown, force, charred);
			}
		}
	}

	/** The small parts that drop off: mirrors and the exhaust. */
	void shed(int lostLoose, Vec3d thrown, float force) {
		if ((lostLoose & L_MIRROR_L) != 0) {
			throwDebris(DebrisEntity.MIRROR_L, car.spec.halfWidth + 0.05, 1.15, car.spec.seats[0][2] + 0.9, thrown, force, car.getChar());
		}
		if ((lostLoose & L_MIRROR_R) != 0) {
			throwDebris(DebrisEntity.MIRROR_R, -car.spec.halfWidth - 0.05, 1.15, car.spec.seats[0][2] + 0.9, thrown, force, car.getChar());
		}
		if ((lostLoose & L_EXHAUST_LOST) != 0) {
			throwDebris(DebrisEntity.EXHAUST, car.spec.exhaust[0], car.spec.exhaust[1], car.spec.exhaust[2] + 0.5, thrown, force * 0.5f, car.getChar());
		}
	}

	/** A car that was hit takes the opposite blow, and rolls away if nobody is holding it. */
	void shuntOtherCars(float forward, float lateral, float contactF, float contactL) {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		Vec3d at = car.client.toWorld(contactL * 1.1 * car.spec.halfWidth, 0.8, contactF * 1.02 * (contactF > 0 ? car.spec.nose : -car.spec.tail));
		Box reach = new Box(at.x - 0.9, at.y - 0.8, at.z - 0.9, at.x + 0.9, at.y + 0.8, at.z + 0.9);
		// Whatever part of another vehicle was struck, however far that is from the square round its cabin
		for (Entity entity : car.getWorld().getOtherEntities(car, reach.expand(9.0), e -> e instanceof GolfEntity)) {
			GolfEntity other = (GolfEntity) entity;
			if (!other.getBoundingBox().intersects(reach) && other.outlineBoxes().stream().noneMatch(reach::intersects)) {
				continue;
			}
			// This car was stopped as by a wall; the other takes its share by the two weights
			strike(other, forward, lateral, MathHelper.sqrt(forward * forward + lateral * lateral), false);
		}
	}
}
