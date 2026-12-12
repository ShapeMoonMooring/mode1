package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Whoever a vehicle or a weapon has hurt but not killed goes on bleeding: drops fall from them as they go, leaving a
 * trail that can be followed, a creature is slowed by its wound until it has closed, and the blood that is lost is
 * health that is lost. A shallow wound closes by itself. A deep one in a player does not, and has to be dressed; the
 * stump of a limb never closes, and whatever has lost one bleeds to death unless it is tied off.
 */
public final class Wounds {
	/** Harm from which a wound is deep. */
	public static final float DEEP = 8f;

	private static final class Wound {
		/** The age of the wounded at which a wound that closes by itself has closed. */
		int until;
		float depth;
		/** A limb is off: this does not close. */
		boolean stump;
		int nextDrain;
	}

	private static final Map<LivingEntity, Wound> OPEN = new WeakHashMap<>();

	private Wounds() {
	}

	/** How long a wound from this much harm bleeds, in ticks: from ten seconds to a minute. */
	static int duration(float harm) {
		return MathHelper.clamp((int) (120 + harm * 40), 200, 1200);
	}

	/** Ticks between one point of health lost and the next: a stump runs fastest, a scratch slowest, and a player's blood lasts longer than a beast's. */
	public static int drainInterval(float depth, boolean stump, boolean player) {
		int base = stump ? 30 : depth >= DEEP ? 50 : 100;
		return player ? base : base * 4 / 5;
	}

	/** Blocks along the ground for each point of health that being dragged behind a vehicle takes. */
	static final double SKIN = 5.0;

	/** Health lost to this much ground, in blocks, at this many blocks a tick: nothing at a walk. */
	public static float abrasion(double hauled, double speed) {
		return speed < 0.15 ? 0f : (float) Math.floor(hauled / SKIN);
	}

	/** 0 for nobody who bleeds, 1 for a wound that closes by itself, 2 for one that has to be seen to. */
	public static int bleeding(LivingEntity body) {
		Wound wound = OPEN.get(body);
		return wound == null ? 0 : wound.stump || wound.depth >= DEEP ? 2 : 1;
	}

	/** Shows everyone how this one bleeds. */
	private static void show(LivingEntity body) {
		int bleeding = body.isAlive() ? bleeding(body) : 0;
		Trauma.mark(body, Trauma.BLEEDING, bleeding > 0);
		Trauma.mark(body, Trauma.BLEEDING_DEEP, bleeding > 1);
	}

	public static void open(LivingEntity body, float harm) {
		if (harm < 1.5f || !body.isAlive() || !(body.getWorld() instanceof ServerWorld)) {
			return;
		}
		int ticks = duration(harm);
		Wound wound = OPEN.get(body);
		boolean fresh = wound == null;
		if (fresh) {
			wound = new Wound();
			OPEN.put(body, wound);
		}
		boolean wasDeep = wound.depth >= DEEP;
		wound.until = Math.max(wound.until, body.age + ticks);
		wound.depth = Math.max(wound.depth, harm);
		if (fresh || wound.depth >= DEEP && !wasDeep) {
			wound.nextDrain = body.age + drainInterval(wound.depth, wound.stump, body instanceof PlayerEntity);
		}
		if (!(body instanceof PlayerEntity)) {
			// It limps: slower than it was for as long as it bleeds
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 0, false, false));
		} else if (body instanceof ServerPlayerEntity player && (fresh || wound.depth >= DEEP && !wasDeep)) {
			player.sendMessage(Text.translatable(wound.depth >= DEEP ? "golfgti.msg.bleeding_deep" : "golfgti.msg.bleeding"), true);
		}
		show(body);
	}

	/** The stump of a limb: it bleeds until its owner is dead or it is tied off. */
	public static void maim(LivingEntity body) {
		if (!body.isAlive() || !(body.getWorld() instanceof ServerWorld)) {
			return;
		}
		Wound wound = OPEN.computeIfAbsent(body, key -> new Wound());
		wound.stump = true;
		wound.depth = Math.max(wound.depth, 20f);
		wound.nextDrain = body.age + drainInterval(wound.depth, true, body instanceof PlayerEntity);
		show(body);
	}

	/**
	 * Dresses a wound. A bandage closes a shallow one and takes a deep one down to a shallow one; a tourniquet stops
	 * anything, a stump included. False if there was nothing to do.
	 */
	public static boolean dress(LivingEntity body, boolean tourniquet) {
		Wound wound = OPEN.get(body);
		if (wound == null) {
			return false;
		}
		if (tourniquet || !wound.stump && wound.depth < DEEP) {
			OPEN.remove(body);
			if (!(body instanceof PlayerEntity)) {
				body.removeStatusEffect(StatusEffects.SLOWNESS);
			}
			show(body);
			return true;
		}
		if (wound.stump) {
			// A bandage on a stump only slows it
			wound.nextDrain = Math.max(wound.nextDrain, body.age + 200);
			return true;
		}
		wound.depth = DEEP / 2f;
		wound.until = body.age + duration(wound.depth);
		wound.nextDrain = body.age + drainInterval(wound.depth, false, body instanceof PlayerEntity);
		show(body);
		return true;
	}

	public static void tick(ServerWorld world) {
		if (OPEN.isEmpty() || world.getTime() % 4 != 0) {
			return;
		}
		List<LivingEntity> drained = null;
		for (Iterator<Map.Entry<LivingEntity, Wound>> it = OPEN.entrySet().iterator(); it.hasNext();) {
			Map.Entry<LivingEntity, Wound> entry = it.next();
			LivingEntity body = entry.getKey();
			Wound wound = entry.getValue();
			if (body == null || !body.isAlive()) {
				it.remove();
				continue;
			}
			// Only a player's deep wound and a stump stay open
			boolean stays = wound.stump || wound.depth >= DEEP && body instanceof PlayerEntity;
			if (!stays && body.age >= wound.until) {
				it.remove();
				show(body);
				continue;
			}
			if (body.getWorld() != world) {
				continue;
			}
			// A drop every fifth of a second from a wound that is fresh or deep, fewer as it closes
			int left = wound.until - body.age;
			if ((stays || left > 300 || world.getTime() % 12 == 0) && !body.isTouchingWater()) {
				world.spawnParticles(GolfGti.BLOOD, body.getX(), body.getY() + body.getHeight() * 0.45, body.getZ(), wound.stump ? 2 : 1, body.getWidth() * 0.2, 0.05, body.getWidth() * 0.2, 0.01);
			}
			if (body.age >= wound.nextDrain) {
				wound.nextDrain = body.age + drainInterval(wound.depth, wound.stump, body instanceof PlayerEntity);
				if (drained == null) {
					drained = new ArrayList<>();
				}
				drained.add(body);
			}
		}
		if (drained == null) {
			return;
		}
		// Outside the loop: whoever dies of it is taken off the list by the next pass, and may leave a body
		for (LivingEntity body : drained) {
			if (body instanceof PlayerEntity player && (player.isCreative() || player.isSpectator())) {
				continue;
			}
			if (body.damage(world.getDamageSources().create(GolfGti.BLEEDING), 1f) && body.isDead()) {
				CorpseEntity.leave(body, Vec3d.ZERO, 0.7f, 0f);
			} else if (body instanceof ServerPlayerEntity player && bleeding(body) == 2) {
				player.sendMessage(Text.translatable("golfgti.msg.bleeding_deep"), true);
			}
			if (body.isAlive()) {
				dev.golfgti.combat.Voice.suffer(body);
			}
		}
	}
}
