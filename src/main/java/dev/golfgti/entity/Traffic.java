package dev.golfgti.entity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.FuzzyTargeting;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.golfgti.entity.GolfEntity.*;

/**
 * Creatures notice traffic. An animal in the way of a vehicle that is coming, or within earshot of its horn or
 * siren, bolts; a villager steps off the road, and jumps aside with a shout if it is nearly on him. Monsters do
 * not care, and neither does anything tied up, sat down, ridden or without its wits.
 */
public final class Traffic {
	/** Slower than this, in m/s, a vehicle frightens nobody. */
	static final double MIN_SPEED = 4.0;
	/** How many seconds ahead of itself a vehicle is noticed. */
	static final double WARNING = 2.0;
	/** How far a horn carries, in blocks. */
	static final double EARSHOT = 14.0;
	/** The age of each creature until which it is already getting out of the way. */
	private static final Map<LivingEntity, Integer> STARTLED = new WeakHashMap<>();

	private Traffic() {
	}

	/** How far ahead of a vehicle at this speed (m/s) creatures get out of its way, in blocks. */
	static double reach(double speed) {
		return speed < MIN_SPEED ? 0 : MathHelper.clamp(speed * WARNING, 6.0, 36.0);
	}

	/** Whether what is this far ahead of the nose and this far to the side is in the way of a vehicle of this half-width. */
	static boolean inPath(double ahead, double across, double halfWidth, double reach) {
		return ahead > 0 && ahead < reach && Math.abs(across) < halfWidth + 1.6;
	}

	static void tick(GolfEntity car) {
		if (!(car.getWorld() instanceof ServerWorld world) || (car.age + car.getId()) % 5 != 0) {
			return;
		}
		boolean horn = car.hasSwitch(F_HORN) || car.spec.siren && car.hasSwitch(F_SIREN);
		double vx = car.stepX() * 20;
		double vz = car.stepZ() * 20;
		double speed = Math.hypot(vx, vz);
		double reach = reach(speed);
		if (!horn && reach <= 0) {
			return;
		}
		double ux = reach > 0 ? vx / speed : 0;
		double uz = reach > 0 ? vz / speed : 0;
		double far = Math.max(reach + car.spec.outlineNose, horn ? EARSHOT : 0);
		Box box = car.getBoundingBox().expand(far, 3, far);
		for (LivingEntity body : world.getEntitiesByClass(LivingEntity.class, box, e -> e.isAlive() && !e.hasVehicle() && !e.hasPassengers() && !car.isConnectedThroughVehicle(e))) {
			double dx = body.getX() - car.getX();
			double dz = body.getZ() - car.getZ();
			double ahead = dx * ux + dz * uz - car.spec.outlineNose;
			double across = dx * uz - dz * ux;
			boolean inPath = reach > 0 && inPath(ahead, across, car.sliceAt(0)[2], reach);
			if (!inPath && !(horn && dx * dx + dz * dz < EARSHOT * EARSHOT)) {
				continue;
			}
			if (inPath) {
				// Off to the side it is already on, at right angles to the way the vehicle goes
				double side = Math.abs(across) < 0.1 ? (car.getRandom().nextBoolean() ? 1 : -1) : Math.signum(across);
				scare(body, null, uz * side, -ux * side, ahead / speed);
			} else {
				double away = Math.max(0.01, Math.hypot(dx, dz));
				scare(body, car.getPos(), dx / away, dz / away, 10);
			}
		}
	}

	/**
	 * Sends a creature off in the direction given, if it is of a kind that minds: straight that way, or with a
	 * place to flee from, wherever it finds that takes it away from there. {@code seconds} is how long it has
	 * before the danger is on it.
	 */
	static void scare(LivingEntity body, Vec3d danger, double awayX, double awayZ, double seconds) {
		Integer until = STARTLED.get(body);
		if (until != null && body.age < until || !(body instanceof PathAwareEntity mob) || mob.isAiDisabled() || mob.isLeashed()) {
			return;
		}
		if (mob instanceof MerchantEntity) {
			STARTLED.put(body, body.age + 30);
			if (seconds < 0.9 && mob.isOnGround()) {
				// No time to walk: a jump for it, and a word to the driver
				mob.addVelocity(awayX * 0.5, 0.38, awayZ * 0.5);
				mob.velocityModified = true;
				mob.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f, mob.getSoundPitch());
			} else {
				Vec3d to = body.getPos().add(awayX * 4, 0, awayZ * 4);
				mob.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 0.9f, 0));
				mob.getNavigation().startMovingTo(to.x, to.y, to.z, 0.9);
			}
			return;
		}
		if (!(mob instanceof AnimalEntity) || mob instanceof TameableEntity pet && pet.isSitting()) {
			return;
		}
		STARTLED.put(body, body.age + 40);
		Vec3d to = danger != null ? FuzzyTargeting.findFrom(mob, 10, 4, danger) : null;
		if (to == null) {
			to = body.getPos().add(awayX * 7, 0, awayZ * 7);
		}
		mob.getNavigation().startMovingTo(to.x, to.y, to.z, 2.2);
		mob.playAmbientSound();
	}
}
