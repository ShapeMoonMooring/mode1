package dev.golfgti.village;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.Voice;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Grown people hit by a player's bare hands or brass knuckles may hit back. Who does depends on who they are: a bartender
 * mostly, a shopkeeper often, a villager by sex and age, an old one rarely, a dancer hardly; the rest run, and some of those
 * call out, and whoever of the brave hears comes. A fighter squares up, winds an arm up (seen), and strikes when the wind-up is done if
 * the player is still there and has not got away: a blow with a fist's harm, blunt, that never takes the player below
 * {@link #FLOOR}. They stop when the player has gone, has stopped, is low, or they are themselves beaten. Against blades and guns they
 * do as they did: run, or cower. Children never fight and are never drawn in.
 */
public final class FightBack {
	public enum Role { VILLAGER, SHOPKEEPER, BARTENDER, DANCER, STREETWALKER }

	public enum Answer { FIGHT, FLEE, CALL }

	/** The health below which a punch is not thrown: three hearts. */
	public static final float FLOOR = 6f;
	/** How far a fist reaches, the ticks of a wind-up, and the ticks between blows, at least and at most. */
	private static final double REACH = 1.9;
	private static final int REPATH = 10;
	private static final int WIND_UP = 8, COOL_MIN = 26, COOL_MAX = 44;
	/** Ticks without a blow struck or taken, or the player further than this far for as long, after which it is over. */
	private static final int PEACE = 400, GONE_TICKS = 100;
	private static final double GONE = 10.0;
	private static final int MOST_BLOWS = 14;
	/** How far a call for help is heard. */
	private static final double HEARD = 18.0;
	private static final int MOST_HELPERS = 3;

	private static final class Fight {
		UUID target;
		long active;
		long nextBlow;
		long windUp;
		long goneSince;
		long nextPath;
		int blows;
	}

	private static final Map<LivingEntity, Fight> FIGHTS = new WeakHashMap<>();

	private FightBack() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(FightBack::tick);
	}

	// ---------------------------------------------------------------- who fights

	/** The chance, from nought to one, that one of this sort fights back instead of running. */
	public static float braveness(Role role, boolean female, boolean elder) {
		return switch (role) {
			case BARTENDER -> 0.9f;
			case SHOPKEEPER -> 0.7f;
			case STREETWALKER -> 0.2f;
			case DANCER -> 0.12f;
			case VILLAGER -> elder ? 0.12f : female ? 0.3f : 0.5f;
		};
	}

	/** What one does when hit: told from who it is and its id, so that the same one always does the same. */
	public static Answer choose(Role role, boolean female, boolean elder, int bits) {
		float roll = (bits >>> 5 & 0xFF) / 255f;
		if (roll < braveness(role, female, elder)) {
			return Answer.FIGHT;
		}
		return (bits >>> 13 & 1) == 0 ? Answer.CALL : Answer.FLEE;
	}

	/** What a blow of theirs does: a fist's harm, a little more for the one used to it. */
	public static float punch(Role role, float roll) {
		return (role == Role.BARTENDER ? 2.5f : 2.0f) + 1.5f * MathHelper.clamp(roll, 0f, 1f);
	}

	/** How much harm a punch may do to one with this health: it never takes them below the floor; nought if it would not be a blow. */
	public static float allowed(float harm, float health) {
		float room = health - FLOOR;
		return room < 1f ? 0f : Math.min(harm, room);
	}

	/** The role of a body that may fight; null for what may not, and for every child. */
	static Role role(LivingEntity body) {
		if (body.isBaby() || !body.isAlive()) {
			return null;
		}
		if (body instanceof BartenderEntity) {
			return Role.BARTENDER;
		}
		if (body instanceof MechanicEntity || body instanceof CarDealerEntity) {
			return Role.SHOPKEEPER;
		}
		if (body instanceof StreetwalkerEntity) {
			return Role.STREETWALKER;
		}
		if (body instanceof DancerEntity dancer) {
			return dancer.isGlory() ? null : Role.DANCER;
		}
		return body instanceof VillagerEntity ? Role.VILLAGER : null;
	}

	private static Answer answer(LivingEntity body, Role role) {
		return choose(role, Person.female(body), Person.elder(body), Person.bits(body));
	}

	// ---------------------------------------------------------------- hit, or a call

	/** A grown person was hit by the bare hands or brass knuckles of this player. */
	public static void struck(LivingEntity victim, ServerPlayerEntity attacker) {
		Role role = role(victim);
		if (role == null || attacker.isSpectator() || attacker.isCreative() || !(victim.getWorld() instanceof ServerWorld world) || Intimacy.busy(victim) || Holdup.cowed(victim)) {
			return;
		}
		Fight fight = FIGHTS.get(victim);
		if (fight != null) {
			fight.active = world.getTime();
			return;
		}
		switch (answer(victim, role)) {
			case FIGHT -> begin(world, victim, attacker);
			case CALL -> {
				Voice.cry(victim, Voice.Cry.FRIGHT, 1f, 60);
				help(world, victim, attacker);
			}
			default -> {
			}
		}
	}

	/** Something so bad was done to one (it was made water on) that it would hit back if it is the sort to; the rest run. */
	public static void enraged(LivingEntity body, ServerPlayerEntity player) {
		Role role = role(body);
		if (role == null || player.isCreative() || player.isSpectator() || !(body.getWorld() instanceof ServerWorld world) || Intimacy.busy(body) || FIGHTS.containsKey(body)) {
			return;
		}
		if (answer(body, role) == Answer.FIGHT) {
			begin(world, body, player);
		} else if (body instanceof VillagerEntity villager) {
			Trauma.frighten(villager);
		}
	}

	private static void begin(ServerWorld world, LivingEntity body, ServerPlayerEntity target) {
		Fight fight = new Fight();
		fight.target = target.getUuid();
		fight.active = world.getTime();
		fight.nextBlow = world.getTime() + 10;
		FIGHTS.put(body, fight);
		Voice.cry(body, Voice.Cry.GRUNT, 1f, 40);
	}

	/** The brave of those who hear it come: a bartender, shopkeepers and villagers within earshot, a few at most. */
	/** A villager under an order who would call for help rather than obey: whoever of the brave hears comes. */
	static void summon(ServerWorld world, LivingEntity caller, ServerPlayerEntity attacker) {
		help(world, caller, attacker);
	}

	private static void help(ServerWorld world, LivingEntity caller, ServerPlayerEntity attacker) {
		Box box = caller.getBoundingBox().expand(HEARD);
		List<LivingEntity> near = world.getEntitiesByClass(LivingEntity.class, box, each -> each != caller && role(each) != null && !FIGHTS.containsKey(each)
				&& !Intimacy.busy(each) && !Holdup.cowed(each));
		near.sort((a, b) -> Double.compare(a.squaredDistanceTo(caller), b.squaredDistanceTo(caller)));
		int came = 0;
		for (LivingEntity other : near) {
			Role role = role(other);
			if (came < MOST_HELPERS && answer(other, role) == Answer.FIGHT) {
				begin(world, other, attacker);
				came++;
			}
		}
	}

	/** A crowd come for a player: this one joins in if it is a grown villager free to. */
	public static boolean mob(ServerWorld world, LivingEntity body, ServerPlayerEntity target) {
		if (role(body) == null || target.isCreative() || target.isSpectator() || Intimacy.busy(body) || Holdup.cowed(body) || FIGHTS.containsKey(body)) {
			return false;
		}
		begin(world, body, target);
		return true;
	}

	public static boolean fighting(LivingEntity body) {
		return FIGHTS.containsKey(body);
	}

	// ---------------------------------------------------------------- the fight

	private static void tick(ServerWorld world) {
		if (FIGHTS.isEmpty()) {
			return;
		}
		long now = world.getTime();
		for (Iterator<Map.Entry<LivingEntity, Fight>> it = FIGHTS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<LivingEntity, Fight> entry = it.next();
			LivingEntity body = entry.getKey();
			if (body == null || body.getWorld() != world) {
				continue;
			}
			Fight fight = entry.getValue();
			ServerPlayerEntity target = world.getServer().getPlayerManager().getPlayer(fight.target);
			if (!body.isAlive() || body.isRemoved() || body.isBaby() || target == null || target.getWorld() != world || !target.isAlive() || target.isSpectator() || target.isCreative()
					|| Intimacy.busy(body) || Intimacy.busy(target) || now - fight.active > PEACE || fight.blows >= MOST_BLOWS || target.getHealth() <= FLOOR
					|| body.getHealth() < body.getMaxHealth() * 0.3f) {
				stand(body, target, now, it);
				continue;
			}
			double distance = body.distanceTo(target);
			if (distance > GONE) {
				if (fight.goneSince == 0) {
					fight.goneSince = now;
				} else if (now - fight.goneSince > GONE_TICKS) {
					stand(body, target, now, it);
					continue;
				}
			} else {
				fight.goneSince = 0;
			}
			if (body instanceof MobEntity mob) {
				square(mob, target, distance, fight, now);
			}
		}
	}

	/** It is over: they go back to what they were doing, and a villager who was beaten runs. */
	private static void stand(LivingEntity body, ServerPlayerEntity target, long now, Iterator<?> it) {
		it.remove();
		if (body instanceof MobEntity mob) {
			mob.getNavigation().stop();
		}
		if (body instanceof VillagerEntity villager && body.isAlive() && body.getHealth() < body.getMaxHealth() * 0.3f) {
			Trauma.frighten(villager);
		}
	}

	private static void square(MobEntity mob, ServerPlayerEntity target, double distance, Fight fight, long now) {
		// The brain's own errands are dropped; the way to the player is the fighter's, found again every few ticks
		mob.setTarget(null);
		if (mob instanceof VillagerEntity villager) {
			villager.getBrain().forget(net.minecraft.entity.ai.brain.MemoryModuleType.WALK_TARGET);
		}
		float yaw = (float) (MathHelper.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX()) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		mob.setYaw(yaw);
		mob.setBodyYaw(yaw);
		mob.setHeadYaw(yaw);
		boolean cannot = Trauma.cannotStrike(mob);
		if (!cannot && distance > REACH - 0.4) {
			boolean elder = mob instanceof VillagerEntity && Person.elder(mob);
			double speed = elder ? 0.9 : 1.15;
			if (now >= fight.nextPath) {
				fight.nextPath = now + REPATH;
				mob.getNavigation().startMovingTo(target, speed);
			}
			// With no way found it still steps towards the player, as it always did
			if (mob.getNavigation().isIdle()) {
				mob.getMoveControl().moveTo(target.getX(), target.getY(), target.getZ(), speed);
			}
		} else {
			mob.getNavigation().stop();
		}
		if (cannot) {
			return;
		}
		if (fight.windUp == 0 && distance <= REACH && now(mob) >= fight.nextBlow) {
			fight.windUp = now(mob) + WIND_UP;
			mob.swingHand(Hand.MAIN_HAND);
		} else if (fight.windUp != 0 && now(mob) >= fight.windUp) {
			fight.windUp = 0;
			fight.nextBlow = now(mob) + COOL_MIN + mob.getRandom().nextInt(COOL_MAX - COOL_MIN + 1);
			// It lands only if the player did not get away while the arm was going back
			if (mob.distanceTo(target) <= REACH + 0.35 && mob.canSee(target)) {
				hit(mob, target, fight);
			}
		}
	}

	private static long now(MobEntity mob) {
		return mob.getWorld().getTime();
	}

	private static void hit(MobEntity mob, ServerPlayerEntity target, Fight fight) {
		Role role = role(mob);
		if (role == null) {
			return;
		}
		float harm = allowed(punch(role, mob.getRandom().nextFloat()), target.getHealth());
		if (harm <= 0f) {
			return;
		}
		fight.blows++;
		fight.active = now(mob);
		ServerWorld world = (ServerWorld) mob.getWorld();
		if (target.damage(world.getDamageSources().mobAttack(mob), harm)) {
			Vec3d away = target.getPos().subtract(mob.getPos()).multiply(1, 0, 1);
			if (away.lengthSquared() > 1.0e-4) {
				away = away.normalize();
				target.takeKnockback(0.35, -away.x, -away.z);
				target.velocityModified = true;
			}
			world.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(), GolfGti.MELEE_BLUNT, SoundCategory.NEUTRAL, 0.7f, 1.1f + world.random.nextFloat() * 0.1f);
			world.playSound(null, target.getX(), target.getY() + 1.0, target.getZ(), GolfGti.BODY_HIT, SoundCategory.NEUTRAL, 0.35f, 0.8f);
		} else {
			world.playSound(null, mob.getX(), mob.getY() + 1.0, mob.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_WEAK, SoundCategory.NEUTRAL, 0.6f, 1f);
		}
	}
}
