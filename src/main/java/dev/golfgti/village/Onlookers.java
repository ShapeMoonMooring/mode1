package dev.golfgti.village;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.BlockPosLookTarget;
import net.minecraft.entity.ai.brain.EntityLookTarget;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillageGossipType;

/**
 * Who sees a scene, and what they make of it. Grown villagers who can see two undressed together stop and look, each
 * as its own temperament has it: shocked, they step back and may walk off; amused, they stay and approve; or they
 * hardly care. A player who watches a couple of villagers at it from outside is, after a while, noticed.
 *
 * <p>Children never take part in any of it: a child is not an onlooker, is not looked for and is not touched here.
 */
public final class Onlookers {
	/** How often the scenes are looked at, in ticks; how far a villager sees them; how many of them stop to look at one scene. */
	private static final int EVERY = 10;
	private static final double RANGE = 16;
	private static final int CAP = 4;
	/** How far a player may be to watch a couple, and how long they are watched before they notice. */
	private static final double WATCH = 14;
	private static final int NOTICED = 100;

	public static final int SHOCKED = 0, AMUSED = 1, INDIFFERENT = 2;

	/** What one onlooker is doing about the scene it is looking at. */
	private static final class Gaze {
		long first;
		long last;
		boolean reacted;
		boolean left;
	}

	/** What a player has watched of a couple. */
	private static final class Watch {
		UUID couple;
		int ticks;
		boolean noticed;
	}

	private static final Map<VillagerEntity, Gaze> GAZES = new WeakHashMap<>();
	private static final Map<UUID, Watch> WATCHES = new HashMap<>();

	private Onlookers() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Onlookers::tick);
	}

	/** Shocked in one of four, amused in half, and the rest hardly care: the same villager always the same. */
	public static int temperament(int bits) {
		int mix = (bits ^ bits >>> 7 ^ bits >>> 13) * 0x9E3779B1 >>> 29;
		return mix < 2 ? SHOCKED : mix < 6 ? AMUSED : INDIFFERENT;
	}

	/** Whether a body may look on at all: a grown villager, awake and at its own business. A child is never one. */
	public static boolean eligible(boolean baby, boolean alive, boolean busy, boolean afraid, boolean asleep, boolean trading) {
		return !baby && alive && !busy && !afraid && !asleep && !trading;
	}

	private static boolean eligible(VillagerEntity villager) {
		return eligible(villager.isBaby(), villager.isAlive(), Intimacy.busy(villager), Holdup.cowed(villager), villager.isSleeping(), villager.hasCustomer());
	}

	private static void tick(ServerWorld world) {
		if (world.getTime() % EVERY != 0) {
			return;
		}
		// On the club's night nobody is shocked
		if (Orgy.active(world)) {
			return;
		}
		List<Intimacy.Sighting> seen = Intimacy.sightings(world);
		if (seen.isEmpty()) {
			if (world.getTime() % 200 == 0) {
				WATCHES.clear();
			}
			return;
		}
		for (Intimacy.Sighting sighting : seen) {
			exhibit(world, sighting);
		}
		for (ServerPlayerEntity player : world.getPlayers()) {
			watch(world, player, seen);
		}
	}

	// ---------------------------------------------------------------- exhibition

	/** Whether there is nothing opaque between two points: glass and an open door are seen through. */
	static boolean sees(ServerWorld world, Vec3d from, Vec3d to) {
		double length = from.distanceTo(to);
		int steps = (int) Math.ceil(length / 0.4);
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int i = 1; i < steps; i++) {
			Vec3d at = from.lerp(to, (double) i / steps);
			pos.set(at.x, at.y, at.z);
			BlockState state = world.getBlockState(pos);
			if (state.isOpaque() || state.getBlock() instanceof DoorBlock && !state.get(DoorBlock.OPEN)
					|| state.getBlock() instanceof TrapdoorBlock && !state.get(TrapdoorBlock.OPEN)) {
				return false;
			}
		}
		return true;
	}

	private static void exhibit(ServerWorld world, Intimacy.Sighting sighting) {
		ServerPlayerEntity player = sighting.his() instanceof ServerPlayerEntity p ? p : sighting.hers() instanceof ServerPlayerEntity q ? q : null;
		boolean club = sighting.his() instanceof DancerEntity || sighting.hers() instanceof DancerEntity;
		boolean outdoors = world.isSkyVisible(BlockPos.ofFloored(sighting.at()));
		// A player's scene is public outdoors or in the club; a couple's own is seen only by those who look in
		if (player != null && !outdoors && !club) {
			return;
		}
		Vec3d spot = sighting.at().add(0, 1.0, 0);
		List<VillagerEntity> near = world.getEntitiesByClass(VillagerEntity.class, new Box(spot, spot).expand(RANGE),
				v -> v != sighting.his() && v != sighting.hers() && eligible(v));
		near.sort((a, b) -> Double.compare(a.squaredDistanceTo(spot), b.squaredDistanceTo(spot)));
		int looking = 0;
		for (VillagerEntity villager : near) {
			if (looking >= CAP) {
				break;
			}
			int temperament = temperament(Person.bits(villager));
			// Villagers watch another couple only if they are the sort to, and then only now and then
			if (player == null && (temperament != AMUSED || (Person.bits(villager) & 3) != 0)) {
				continue;
			}
			if (!sees(world, villager.getEyePos(), spot)) {
				continue;
			}
			looking++;
			react(world, villager, spot, temperament, player);
		}
	}

	/** Someone collared, led on a leash or written on, seen outdoors: grown villagers look on and react as at a scene. A child never does. */
	static void display(ServerWorld world, LivingEntity shown, ServerPlayerEntity player) {
		Vec3d spot = shown.getPos().add(0, 1.0, 0);
		List<VillagerEntity> near = world.getEntitiesByClass(VillagerEntity.class, new Box(spot, spot).expand(RANGE), v -> v != shown && eligible(v));
		near.sort((a, b) -> Double.compare(a.squaredDistanceTo(spot), b.squaredDistanceTo(spot)));
		int looking = 0;
		for (VillagerEntity villager : near) {
			if (looking >= CAP) {
				break;
			}
			if (sees(world, villager.getEyePos(), spot)) {
				looking++;
				react(world, villager, spot, temperament(Person.bits(villager)), player);
			}
		}
	}

	private static void react(ServerWorld world, VillagerEntity villager, Vec3d spot, int temperament, ServerPlayerEntity player) {
		long now = world.getTime();
		Gaze gaze = GAZES.computeIfAbsent(villager, v -> new Gaze());
		if (now - gaze.last > 200) {
			gaze.first = now;
			gaze.reacted = false;
			gaze.left = false;
		}
		gaze.last = now;
		long watched = now - gaze.first;
		if (temperament != INDIFFERENT || watched < 60) {
			villager.getBrain().remember(MemoryModuleType.LOOK_TARGET, new BlockPosLookTarget(spot), 40);
		}
		switch (temperament) {
			case SHOCKED -> {
				if (!gaze.reacted) {
					gaze.reacted = true;
					world.playSound(null, villager.getX(), villager.getY(), villager.getZ(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 0.8f, 1.25f);
					away(villager, spot, 3.0);
					gossip(villager, player, VillageGossipType.MINOR_NEGATIVE);
				} else if (watched > 120 && !gaze.left && (Person.bits(villager) & 4) != 0) {
					// Some go, for good measure
					gaze.left = true;
					away(villager, spot, 12.0);
				}
			}
			case AMUSED -> {
				if (!gaze.reacted && watched >= 40) {
					gaze.reacted = true;
					gossip(villager, player, VillageGossipType.MINOR_POSITIVE);
				}
				if (watched >= 40 && villager.getRandom().nextInt(7) == 0) {
					world.playSound(null, villager.getX(), villager.getY(), villager.getZ(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.NEUTRAL, 0.5f, 1.1f);
				}
				if (villager.getRandom().nextInt(5) == 0) {
					world.spawnParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 2.1, villager.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
				}
			}
			default -> {
			}
		}
	}

	private static void away(VillagerEntity villager, Vec3d from, double distance) {
		Vec3d way = villager.getPos().subtract(from.x, villager.getY(), from.z);
		way = way.lengthSquared() < 0.01 ? new Vec3d(1, 0, 0) : way.normalize();
		villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(villager.getPos().add(way.multiply(distance)), 0.6f, 1));
	}

	/** What the village thinks of a player seen at it, a little either way, once for each villager who saw. */
	private static void gossip(VillagerEntity villager, ServerPlayerEntity player, VillageGossipType kind) {
		if (player != null) {
			villager.getGossip().startGossip(player.getUuid(), kind, 1);
		}
	}

	// ---------------------------------------------------------------- watching a couple

	private static void watch(ServerWorld world, ServerPlayerEntity player, List<Intimacy.Sighting> seen) {
		if (Intimacy.busy(player) || !player.isAlive() || player.isSpectator()) {
			WATCHES.remove(player.getUuid());
			return;
		}
		Vec3d eyes = player.getEyePos();
		for (Intimacy.Sighting sighting : seen) {
			if (!(sighting.his() instanceof VillagerEntity he) || !(sighting.hers() instanceof VillagerEntity she) || he.isBaby() || she.isBaby()) {
				continue;
			}
			Vec3d spot = sighting.at().add(0, 1.0, 0);
			if (eyes.squaredDistanceTo(spot) > WATCH * WATCH || !sees(world, eyes, spot)) {
				continue;
			}
			Watch watch = WATCHES.computeIfAbsent(player.getUuid(), id -> new Watch());
			if (!he.getUuid().equals(watch.couple)) {
				watch.couple = he.getUuid();
				watch.ticks = 0;
				watch.noticed = false;
			}
			watch.ticks += EVERY;
			Arousal.add(player, 1);
			if (watch.ticks >= NOTICED && !watch.noticed) {
				watch.noticed = true;
				noticed(world, player, he, she);
			}
			return;
		}
		WATCHES.remove(player.getUuid());
	}

	/** The couple see who is at the window: the man's temperament says what they make of it. */
	private static void noticed(ServerWorld world, ServerPlayerEntity player, VillagerEntity he, VillagerEntity she) {
		int temperament = temperament(Person.bits(he));
		Vec3d eyes = player.getEyePos();
		switch (temperament) {
			case SHOCKED -> {
				// They pull apart and dress, and look at whoever it was
				Intimacy.interrupt(he);
				for (VillagerEntity each : List.of(he, she)) {
					each.getBrain().remember(MemoryModuleType.LOOK_TARGET, new EntityLookTarget(player, true), 80);
					each.getGossip().startGossip(player.getUuid(), VillageGossipType.MINOR_NEGATIVE, 1);
				}
				world.playSound(null, he.getX(), he.getY(), he.getZ(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 1.0f, 1.2f);
				player.sendMessage(Text.translatable("message.golfgti.watched_caught"), true);
			}
			case AMUSED -> {
				// He looks round, and they go on for the one who looks
				Intimacy.glance(he, eyes, 60);
				for (VillagerEntity each : List.of(he, she)) {
					each.getGossip().startGossip(player.getUuid(), VillageGossipType.MINOR_POSITIVE, 1);
					world.spawnParticles(ParticleTypes.HEART, each.getX(), each.getY() + 2.0, each.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
				}
				world.playSound(null, he.getX(), he.getY(), he.getZ(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.NEUTRAL, 0.9f, 1.0f);
				player.sendMessage(Text.translatable("message.golfgti.watched_invite"), true);
			}
			default -> player.sendMessage(Text.translatable("message.golfgti.watched_unaware"), true);
		}
	}
}
