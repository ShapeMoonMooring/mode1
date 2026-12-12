package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * The grown villagers of a village pair off, a man with a woman of his own time of life. By day a couple now and
 * then seeks each other out to kiss or to stand hand in hand; at nightfall they go indoors together and make love
 * before they sleep. Two that the game has breeding kiss instead of the hearts it would show.
 */
public final class Couples {
	/** The id of the villager a villager is paired with. */
	public static final AttachmentType<String> SPOUSE = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("spouse"));

	private static final int EVERY = 40;
	private static final double AROUND = 40;
	private static final double COURTING = 24 * 24;
	private static final double CLOSE = 2.2 * 2.2;
	/** How long a couple that has set out to meet keeps at it. */
	private static final int MEETING = 400;
	/** The hours of a day, in ticks, between which they are at leisure, and those in which they go to bed together. */
	private static final int MORNING = 1000;
	private static final int EVENING = 11500;
	private static final int BEDTIME = 12500;
	private static final int LATE = 15000;

	private static final Map<VillagerEntity, Long> MEET_UNTIL = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> LOVED_ON = new WeakHashMap<>();

	private Couples() {
	}

	static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Couples::tick);
	}

	private static boolean free(VillagerEntity villager) {
		return villager.isAlive() && !villager.isBaby() && !Intimacy.busy(villager) && !Holdup.cowed(villager) && !villager.hasCustomer();
	}

	private static VillagerEntity spouse(ServerWorld world, VillagerEntity villager) {
		String id = villager.getAttached(SPOUSE);
		if (id == null) {
			return null;
		}
		try {
			if (world.getEntity(UUID.fromString(id)) instanceof VillagerEntity other && other.isAlive() && villager.getUuidAsString().equals(other.getAttached(SPOUSE))) {
				return other;
			}
		} catch (IllegalArgumentException e) {
			villager.removeAttached(SPOUSE);
		}
		return null;
	}

	private static void tick(ServerWorld world) {
		if (world.getTime() % EVERY != 0) {
			return;
		}
		Set<VillagerEntity> seen = new HashSet<>();
		for (ServerPlayerEntity player : world.getPlayers()) {
			List<VillagerEntity> near = world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(AROUND), villager -> !villager.isBaby() && villager.isAlive());
			for (VillagerEntity villager : near) {
				if (!seen.add(villager)) {
					continue;
				}
				breeding(villager);
				if (Courtship.taken(villager)) {
					continue;
				}
				if (villager.getAttached(SPOUSE) == null) {
					pair(villager, near);
				} else {
					// Each couple is seen to once: from his side, or of two alike from the side of one of them
					VillagerEntity other = spouse(world, villager);
					if (other != null && leads(villager, other) && free(villager) && free(other) && !Courtship.taken(other)) {
						together(world, villager, other);
					}
				}
			}
		}
	}

	private static boolean leads(VillagerEntity villager, VillagerEntity spouse) {
		boolean female = Person.female(villager);
		return female == Person.female(spouse) ? villager.getUuid().compareTo(spouse.getUuid()) < 0 : !female;
	}

	private static void pair(VillagerEntity villager, List<VillagerEntity> near) {
		for (VillagerEntity other : near) {
			if (other != villager && other.getAttached(SPOUSE) == null && !Courtship.taken(other) && Person.suited(villager, other)
					&& Person.elder(other) == Person.elder(villager) && other.squaredDistanceTo(villager) < COURTING) {
				villager.setAttached(SPOUSE, other.getUuidAsString());
				other.setAttached(SPOUSE, villager.getUuidAsString());
				return;
			}
		}
	}

	private static void walk(VillagerEntity one, VillagerEntity to) {
		if (one.isSleeping()) {
			one.wakeUp();
		}
		one.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 0.55f, 1));
	}

	private static boolean indoors(ServerWorld world, VillagerEntity villager) {
		return !world.isSkyVisible(villager.getBlockPos().up());
	}

	/**
	 * What a couple of whom the first is a man have of each other: from behind, then she astride him; or the two head to
	 * feet; or her hand on him first. The sixty-nine is not for an old man, who lies at another size than the fit is for.
	 */
	private static List<Intimacy.Stage> acts(VillagerEntity he, VillagerEntity she) {
		int which = he.getRandom().nextInt(Person.elder(he) ? 2 : 3);
		return switch (which) {
			case 1 -> List.of(Intimacy.kiss(50), Intimacy.handOnHim(130), Intimacy.behind(she, 150));
			case 2 -> List.of(Intimacy.kiss(50), Intimacy.sixtyNine(she, 240));
			default -> List.of(Intimacy.kiss(50), Intimacy.behind(she, 150), Intimacy.astride(170));
		};
	}

	private static void together(ServerWorld world, VillagerEntity he, VillagerEntity she) {
		long now = world.getTime();
		long hour = world.getTimeOfDay() % 24000;
		long day = world.getTimeOfDay() / 24000;
		double apart = he.squaredDistanceTo(she);
		if (hour >= BEDTIME && hour < LATE) {
			if (LOVED_ON.getOrDefault(he, -1L) == day || apart > COURTING) {
				return;
			}
			boolean hisRoof = indoors(world, he);
			boolean herRoof = indoors(world, she);
			if (hisRoof && herRoof && apart < CLOSE) {
				if (he.isSleeping()) {
					he.wakeUp();
				}
				if (she.isSleeping()) {
					she.wakeUp();
				}
				// Two women have their mouths for each other
				List<Intimacy.Stage> stages = Person.female(he) ? List.of(Intimacy.kiss(50), Intimacy.licking(she, 320)) : acts(he, she);
				if (Intimacy.begin(he, she, stages, true, true, null)) {
					LOVED_ON.put(he, day);
				}
			} else if (herRoof) {
				// Whoever is under a roof is gone to
				walk(he, she);
			} else if (hisRoof) {
				walk(she, he);
			}
			return;
		}
		if (hour < MORNING || hour >= EVENING || he.isSleeping() || she.isSleeping()) {
			return;
		}
		long until = MEET_UNTIL.getOrDefault(he, 0L);
		if (now < until) {
			if (apart < CLOSE) {
				MEET_UNTIL.remove(he);
				Intimacy.begin(he, she, List.of(he.getRandom().nextBoolean() ? Intimacy.kiss(70) : Intimacy.hands(160)), false, true, null);
			} else {
				walk(he, she);
				walk(she, he);
			}
		} else if (apart < COURTING && he.getRandom().nextInt(12) == 0) {
			MEET_UNTIL.put(he, now + MEETING);
		}
	}

	/** Two the game has breeding are shown kissing, where they are: the game's own business with them is not got in the way of. */
	private static void breeding(VillagerEntity villager) {
		Optional<PassiveEntity> mate = villager.getBrain().getOptionalRegisteredMemory(MemoryModuleType.BREED_TARGET);
		if (mate.isPresent() && mate.get() instanceof VillagerEntity other && !other.isBaby() && other.squaredDistanceTo(villager) < CLOSE
				&& !Intimacy.busy(villager) && !Intimacy.busy(other)) {
			Intimacy.begin(villager, other, List.of(Intimacy.kiss(60)), false, false, null);
		}
	}
}
