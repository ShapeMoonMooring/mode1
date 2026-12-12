package dev.golfgti.village;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.passive.VillagerEntity;

/**
 * The club's night after closing: the grown dancers and patrons on the floor pair off, up to six pairs at a time,
 * and go on pairing off as scenes end. Two are always left free for the player, who walks up to one and starts his
 * own, and to another when it is done. Nobody who sees is shocked. It ends after a time or when no player is near.
 */
public final class Orgy {
	/** The time of day the club closes at, how long the night lasts, how far the floor reaches, and how often the pairs are looked to. */
	private static final long CLOSING = 16500;
	private static final int DURATION = 2800, REACH = 24, EVERY = 100, MAX_PAIRS = 6, FREE_FOR_PLAYER = 2;

	private static final class Event {
		Vec3d centre;
		long end;
		final List<LivingEntity> crowd = new ArrayList<>();
	}

	private static final Map<ServerWorld, Event> EVENTS = new IdentityHashMap<>();

	private Orgy() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Orgy::tick);
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> join(player, world, hand, entity));
	}

	/** Whether the club's night is on in a world. */
	public static boolean active(ServerWorld world) {
		return EVENTS.containsKey(world);
	}

	private static boolean free(LivingEntity body) {
		return body.isAlive() && !body.isRemoved() && !body.isBaby() && !Intimacy.busy(body) && !Holdup.cowed(body)
				&& (body instanceof DancerEntity dancer ? dancer.mode() == DancerEntity.ON_POLE : body instanceof VillagerEntity villager && !villager.isSleeping());
	}

	private static void tick(ServerWorld world) {
		Event event = EVENTS.get(world);
		if (event == null) {
			if (world.getTimeOfDay() % 24000 == CLOSING && world.getGameRules().getBoolean(Village.ADULT_RULE)) {
				open(world);
			}
			return;
		}
		if (world.getTime() % EVERY != 0) {
			return;
		}
		boolean watched = world.getPlayers().stream().anyMatch(player -> player.isAlive() && player.squaredDistanceTo(event.centre) < 48 * 48);
		if (!watched || world.getTime() >= event.end) {
			EVENTS.remove(world);
			for (LivingEntity each : event.crowd) {
				Intimacy.interrupt(each);
			}
			for (ServerPlayerEntity player : world.getPlayers()) {
				if (player.squaredDistanceTo(event.centre) < 48 * 48) {
					player.sendMessage(Text.translatable("message.golfgti.orgy_ends"), true);
				}
			}
			return;
		}
		pairUp(world, event);
	}

	private static void open(ServerWorld world) {
		for (ServerPlayerEntity player : world.getPlayers()) {
			DancerEntity anchor = null;
			for (DancerEntity dancer : world.getEntitiesByClass(DancerEntity.class, player.getBoundingBox().expand(REACH), each -> free(each))) {
				anchor = dancer;
				break;
			}
			if (anchor == null) {
				continue;
			}
			Event event = new Event();
			event.centre = anchor.getPos();
			event.end = world.getTime() + DURATION;
			var box = anchor.getBoundingBox().expand(REACH);
			event.crowd.addAll(world.getEntitiesByClass(DancerEntity.class, box, Orgy::free));
			event.crowd.addAll(world.getEntitiesByClass(VillagerEntity.class, box, Orgy::free));
			if (event.crowd.size() < 2) {
				continue;
			}
			EVENTS.put(world, event);
			for (ServerPlayerEntity near : world.getPlayers()) {
				if (near.squaredDistanceTo(event.centre) < 48 * 48) {
					near.sendMessage(Text.translatable("message.golfgti.orgy_begins"), false);
				}
			}
			return;
		}
	}

	private static void pairUp(ServerWorld world, Event event) {
		List<LivingEntity> dancers = new ArrayList<>();
		List<LivingEntity> patrons = new ArrayList<>();
		int busy = 0;
		for (LivingEntity each : event.crowd) {
			if (each.isAlive() && Intimacy.busy(each)) {
				busy++;
			} else if (free(each)) {
				(each instanceof DancerEntity ? dancers : patrons).add(each);
			}
		}
		Collections.shuffle(dancers, new java.util.Random(world.random.nextLong()));
		Collections.shuffle(patrons, new java.util.Random(world.random.nextLong()));
		int pairs = busy / 2;
		boolean player = world.getPlayers().stream().anyMatch(each -> each.isAlive() && !each.isSpectator() && each.squaredDistanceTo(event.centre) < REACH * REACH);
		int keep = player ? FREE_FOR_PLAYER : 0;
		while (pairs < MAX_PAIRS && dancers.size() + patrons.size() - keep >= 2) {
			LivingEntity his;
			LivingEntity hers;
			if (!dancers.isEmpty() && !patrons.isEmpty()) {
				his = patrons.remove(0);
				hers = dancers.remove(0);
			} else {
				List<LivingEntity> from = dancers.isEmpty() ? patrons : dancers;
				his = from.remove(0);
				hers = from.remove(0);
			}
			if (his.squaredDistanceTo(hers) > 6) {
				hers.refreshPositionAndAngles(his.getX() + 0.9, his.getY(), his.getZ(), hers.getYaw(), 0f);
			}
			if (Intimacy.begin(his, hers, pair(his, hers), true, true, null)) {
				pairs++;
			}
		}
	}

	/** What two of the floor do: two women have their mouths for each other, a man and a woman one of a few. */
	private static List<Intimacy.Stage> pair(LivingEntity his, LivingEntity hers) {
		if (his instanceof DancerEntity || Person.female(his)) {
			return List.of(Intimacy.kiss(50), Intimacy.licking(hers, 320));
		}
		return switch (his.getRandom().nextInt(3)) {
			case 1 -> List.of(Intimacy.kiss(50), Intimacy.handOnHim(130), Intimacy.behind(hers, 150));
			case 2 -> List.of(Intimacy.kiss(50), Intimacy.sixtyNine(hers, 240));
			default -> List.of(Intimacy.kiss(50), Intimacy.behind(hers, 150), Intimacy.astride(170));
		};
	}

	/** The player walks up to one of the floor with an empty hand: the two begin. */
	private static ActionResult join(PlayerEntity player, net.minecraft.world.World world, Hand hand, net.minecraft.entity.Entity entity) {
		if (world.isClient || hand != Hand.MAIN_HAND || !(world instanceof ServerWorld server) || !(player instanceof ServerPlayerEntity self)
				|| !(entity instanceof LivingEntity other) || !player.getMainHandStack().isEmpty()) {
			return ActionResult.PASS;
		}
		Event event = EVENTS.get(server);
		if (event == null || !event.crowd.contains(other) || !free(other) || Intimacy.busy(self) || self.isSpectator()) {
			return ActionResult.PASS;
		}
		float rad = self.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		other.refreshPositionAndAngles(self.getX() - MathHelper.sin(rad) * 0.9, self.getY(), self.getZ() + MathHelper.cos(rad) * 0.9, other.getYaw(), 0f);
		List<Intimacy.Stage> stages = List.of(Intimacy.kiss(60), Intimacy.oral(other, 150), Intimacy.behind(other, 190), Intimacy.astride(230));
		Intimacy.begin(self, other, stages, true, true, null);
		return ActionResult.SUCCESS;
	}
}
