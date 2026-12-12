package dev.golfgti.entity;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;

/**
 * Water thrown out sideways by a vehicle that takes a ford or a wet road at speed. Whoever stands beside it is
 * soaked: pushed back a little, put out if on fire, hurt if water hurts them, startled, and left dripping.
 */
public final class Spray {
	/** The age of each of the soaked until which they drip. */
	private static final Map<LivingEntity, Integer> SOAKED = new WeakHashMap<>();

	private Spray() {
	}

	/** How far to each side the water is thrown, in blocks, at this speed in m/s; 0 if none is. */
	static double reach(double speed, boolean ford) {
		if (ford) {
			return speed < 5 ? 0 : 2.0 + Math.min(3.0, speed * 0.15);
		}
		return speed < 11 ? 0 : 1.2 + Math.min(1.6, speed * 0.06);
	}

	static void tick(GolfEntity car, boolean rain, boolean ground) {
		if (!(car.getWorld() instanceof ServerWorld world) || (car.age & 3) != 0) {
			return;
		}
		boolean ford = car.isTouchingWater() && car.getFluidHeight(FluidTags.WATER) < 1.2;
		if (!ford && !(rain && ground)) {
			return;
		}
		double reach = reach(Math.hypot(car.stepX(), car.stepZ()) * 20, ford);
		if (reach <= 0) {
			return;
		}
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double half = car.sliceAt(0)[2];
		if (ford) {
			// The sheet of water itself, for whoever is watching
			for (int side = -1; side <= 1; side += 2) {
				world.spawnParticles(ParticleTypes.SPLASH, car.getX() + fz * side * (half + reach * 0.4), car.getY() + 0.5, car.getZ() - fx * side * (half + reach * 0.4),
						10, reach * 0.3, 0.3, reach * 0.3, 0.2);
			}
		}
		for (LivingEntity body : world.getEntitiesByClass(LivingEntity.class, car.getBoundingBox().expand(reach + 1, 1, reach + 1), e -> e.isAlive() && !car.isConnectedThroughVehicle(e))) {
			double dx = body.getX() - car.getX();
			double dz = body.getZ() - car.getZ();
			double along = dx * fx + dz * fz;
			double across = dx * fz - dz * fx;
			double beside = Math.abs(across) - half;
			if (along > car.outlineNose() + 0.5 || along < car.outlineTail() - 1.5 || beside <= 0 || beside > reach) {
				continue;
			}
			Integer until = SOAKED.get(body);
			boolean again = until != null && until - body.age > 40;
			SOAKED.put(body, body.age + (ford ? 160 : 90));
			body.extinguish();
			if (again) {
				continue;
			}
			double side = Math.signum(across);
			body.addVelocity(fz * side * 0.14, 0.05, -fx * side * 0.14);
			body.velocityModified = true;
			if (body.hurtByWater()) {
				body.damage(world.getDamageSources().drown(), 1f);
			}
			world.spawnParticles(ParticleTypes.SPLASH, body.getX(), body.getY() + body.getHeight() * 0.6, body.getZ(), 16, body.getWidth() * 0.4, body.getHeight() * 0.3, body.getWidth() * 0.4, 0.1);
			body.playSound(SoundEvents.ENTITY_GENERIC_SPLASH, 0.5f, 1.2f + car.getRandom().nextFloat() * 0.3f);
			Traffic.scare(body, null, fz * side, -fx * side, 10);
		}
	}

	public static void tick(ServerWorld world) {
		if (SOAKED.isEmpty() || world.getTime() % 4 != 0) {
			return;
		}
		for (Iterator<Map.Entry<LivingEntity, Integer>> it = SOAKED.entrySet().iterator(); it.hasNext();) {
			Map.Entry<LivingEntity, Integer> entry = it.next();
			LivingEntity body = entry.getKey();
			if (body == null || !body.isAlive() || body.age >= entry.getValue()) {
				it.remove();
				continue;
			}
			if (body.getWorld() == world) {
				world.spawnParticles(ParticleTypes.FALLING_WATER, body.getX(), body.getY() + body.getHeight() * 0.7, body.getZ(), 1, body.getWidth() * 0.3, body.getHeight() * 0.15, body.getWidth() * 0.3, 0);
			}
		}
	}
}
