package dev.golfgti.village;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * A dancer who gives the orders, paid for: a few of them one after another, each with a time to do it in and each
 * checked on the server against what the player is doing. A failure is punished a little and never badly; doing
 * them all pleases her and ends in an act of her choosing. The safeword ends it at once.
 */
public final class Dominance {
	public static final int PRICE = 10;
	private static final int ORDERS = 4, MAX_FAILS = 3, PAUSE = 20;

	private enum Order {
		KNEEL("kneel", 160, 20), STILL("still", 75, 55), FLOOR("floor", 160, 20), LOOK("look", 160, 20), CRAWL("crawl", 220, 1);

		final String key;
		final int limit;
		final int hold;

		Order(String key, int limit, int hold) {
			this.key = key;
			this.limit = limit;
			this.hold = hold;
		}
	}

	private static final class Session {
		ServerPlayerEntity player;
		DancerEntity dancer;
		Consumer<Boolean> after;
		List<Order> orders = new ArrayList<>();
		int index;
		int left;
		int age;
		int held;
		int fails;
		Vec3d last;
	}

	private static final Map<ServerPlayerEntity, Session> SESSIONS = new IdentityHashMap<>();

	private Dominance() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Dominance::tick);
	}

	public static boolean active(ServerPlayerEntity player) {
		return SESSIONS.containsKey(player);
	}

	/** She starts to give orders; {@code after} is told whether it ran through. False if it cannot be. */
	static boolean begin(ServerPlayerEntity player, DancerEntity dancer, Consumer<Boolean> after) {
		if (active(player) || Intimacy.busy(player) || dancer.isBaby() || !player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			return false;
		}
		Session session = new Session();
		session.player = player;
		session.dancer = dancer;
		session.after = after;
		Order before = null;
		for (int i = 0; i < ORDERS; i++) {
			Order next;
			do {
				next = Order.values()[player.getRandom().nextInt(Order.values().length)];
			} while (next == before);
			session.orders.add(next);
			before = next;
		}
		session.left = -PAUSE;
		session.index = 0;
		session.last = player.getPos();
		SESSIONS.put(player, session);
		player.sendMessage(Text.translatable("message.golfgti.dominatrix_begins", dancer.getDisplayName()), false);
		return true;
	}

	/** Ends a player's session where it stands, with no penalty. */
	static void stop(ServerPlayerEntity player) {
		Session session = SESSIONS.remove(player);
		if (session != null) {
			session.after.accept(false);
		}
	}

	private static void tick(MinecraftServer server) {
		for (Session session : new ArrayList<>(SESSIONS.values())) {
			run(session);
		}
	}

	private static void run(Session s) {
		ServerPlayerEntity player = s.player;
		if (!player.isAlive() || player.isRemoved() || !s.dancer.isAlive() || player.squaredDistanceTo(s.dancer) > 64 || Intimacy.busy(player)) {
			SESSIONS.remove(player);
			s.after.accept(false);
			return;
		}
		s.age++;
		Vec3d now = player.getPos();
		double moved = Math.hypot(now.x - s.last.x, now.z - s.last.z);
		s.last = now;
		if (s.left < 0) {
			// A breath between orders
			if (++s.left == 0) {
				s.left = s.orders.get(s.index).limit;
				s.held = 0;
				s.age = 0;
			}
			return;
		}
		Order order = s.orders.get(s.index);
		boolean doing = switch (order) {
			case KNEEL -> player.isSneaking();
			case STILL -> s.age <= 10 || moved < 0.04;
			case FLOOR -> player.getPitch() > 70f;
			case LOOK -> {
				Vec3d to = s.dancer.getEyePos().subtract(player.getEyePos()).normalize();
				yield player.getRotationVec(1f).dotProduct(to) > 0.97;
			}
			case CRAWL -> player.isSneaking() && player.squaredDistanceTo(s.dancer) < 1.6 * 1.6;
		};
		if (order == Order.STILL && !doing) {
			fail(s);
			return;
		}
		s.held = doing ? s.held + 1 : 0;
		if (s.held >= order.hold && !(order == Order.STILL && s.age <= 10)) {
			pass(s);
			return;
		}
		if (--s.left <= 0) {
			fail(s);
			return;
		}
		if (s.left % 10 == 0 || s.left == order.limit - 1) {
			player.sendMessage(Text.translatable("message.golfgti.order", Text.translatable("golfgti.order." + order.key), (s.left + 19) / 20), true);
		}
	}

	private static void pass(Session s) {
		ServerPlayerEntity player = s.player;
		Arousal.add(player, 6);
		player.getServerWorld().playSound(null, s.dancer.getX(), s.dancer.getY(), s.dancer.getZ(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.NEUTRAL, 0.6f, 1.2f);
		if (++s.index < s.orders.size()) {
			s.left = -PAUSE;
			return;
		}
		SESSIONS.remove(player);
		Arousal.add(player, 25);
		player.sendMessage(Text.translatable("message.golfgti.dominatrix_pleased", s.dancer.getDisplayName()), false);
		ServerWorld world = player.getServerWorld();
		world.spawnParticles(ParticleTypes.HEART, s.dancer.getX(), s.dancer.getY() + 1.8, s.dancer.getZ(), 6, 0.3, 0.2, 0.3, 0.0);
		DancerEntity she = s.dancer;
		List<Intimacy.Stage> stages = switch (player.getRandom().nextInt(3)) {
			case 0 -> List.of(Intimacy.kiss(60), Intimacy.oral(she, 150));
			case 1 -> List.of(Intimacy.kiss(60), Intimacy.behind(she, 190));
			default -> List.of(Intimacy.kiss(60), Intimacy.astride(230));
		};
		if (!Intimacy.begin(player, she, stages, true, true, whole -> s.after.accept(whole))) {
			s.after.accept(true);
		}
	}

	/** A crack of the whip, a moment slowed and half a heart at the most, never the last of them. */
	private static void fail(Session s) {
		ServerPlayerEntity player = s.player;
		ServerWorld world = player.getServerWorld();
		world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.0f, 0.8f);
		world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 0.7f, 1.0f);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
		if (player.getHealth() > 4f) {
			player.damage(world.getDamageSources().generic(), 1.0f);
		}
		if (++s.fails >= MAX_FAILS) {
			SESSIONS.remove(player);
			player.sendMessage(Text.translatable("message.golfgti.dominatrix_bored", s.dancer.getDisplayName()), false);
			s.after.accept(false);
			return;
		}
		player.sendMessage(Text.translatable("message.golfgti.order_failed", MAX_FAILS - s.fails), true);
		s.left = -PAUSE;
	}
}
