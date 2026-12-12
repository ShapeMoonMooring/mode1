package dev.golfgti.village;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillageGossipType;

/**
 * What those who see a man relieving himself in the open make of it, by who they are and where it is. Shocked ones gasp and
 * back off and the village thinks the worse of him; amused ones laugh; the keeper of the place (the bartender, a shopkeeper) is angry,
 * says so, will not serve him for a while and, a second time, puts him out of the door and keeps him out. To be made water on is
 * worse than any of it. Dancers at work and the women of the street are amused or do not care. At a toilet, or out of sight, it is
 * nothing.
 *
 * <p>Children are never of the witnesses, never reacted with and never made water on; where one is near it is not done at all (see {@link Relief}).
 */
public final class Indecency {
	public enum Mood { SHOCKED, AMUSED, INDIFFERENT, ANGRY }

	/** How far it is seen from. */
	public static final double RANGE = 12.0;
	/** Ticks one witness waits between one reaction and the next, and an angry one between scolds; how long service is refused, and a player is kept out. */
	private static final int REACT_WAIT = 160, SCOLD_WAIT = 400;
	private static final int REFUSED_FOR = 2400, BANNED_FOR = 6000, AGAIN_WITHIN = 3600;
	/** How near the keeper of a place must be, for it to be his. */
	private static final double PREMISES = 14.0;

	private static final class Witness {
		long reacted = Long.MIN_VALUE / 2;
		long scolded = Long.MIN_VALUE / 2;
		long refusedUntil;
		UUID refused;
		int angry;
		long lastAngry = Long.MIN_VALUE / 2;
	}

	private static final Map<LivingEntity, Witness> WITNESSES = new WeakHashMap<>();
	private static final Map<UUID, Long> BANNED = new HashMap<>();

	private Indecency() {
	}

	// ---------------------------------------------------------------- the choice, which is a rule

	/**
	 * How one sees it. Made water on, anyone is angry. The keeper of the place is angry on his own premises; the other shopkeepers and the
	 * bartender are shocked elsewhere. Dancers and streetwalkers are amused, a third of them not caring. A villager is as its temperament has it,
	 * and a shocked one whose own roof it is under is angry.
	 */
	public static Mood mood(FightBack.Role role, int bits, boolean premises, boolean onHim) {
		if (onHim) {
			return Mood.ANGRY;
		}
		return switch (role) {
			case BARTENDER, SHOPKEEPER -> premises ? Mood.ANGRY : Mood.SHOCKED;
			case DANCER, STREETWALKER -> (bits >>> 3 & 3) == 0 ? Mood.INDIFFERENT : Mood.AMUSED;
			case VILLAGER -> {
				int temperament = Onlookers.temperament(bits);
				yield temperament == Onlookers.SHOCKED ? premises ? Mood.ANGRY : Mood.SHOCKED : temperament == Onlookers.AMUSED ? Mood.AMUSED : Mood.INDIFFERENT;
			}
		};
	}

	/** Whether this angry one, who has been angry this many times at the same man within the time, puts him out. */
	public static boolean putsOut(FightBack.Role role, int angryTimes) {
		return angryTimes >= 2 && (role == FightBack.Role.BARTENDER || role == FightBack.Role.SHOPKEEPER);
	}

	/** What the village makes of it, as gossip a villager passes on: a little for being seen, much for being made water on. */
	public static int gossip(Mood mood, boolean onHim) {
		return onHim ? 3 : mood == Mood.SHOCKED ? 1 : mood == Mood.ANGRY ? 2 : 0;
	}

	// ---------------------------------------------------------------- those who see

	/** From the stream's start, those within sight that are grown and awake: each reacts as it would. */
	static void seen(ServerWorld world, ServerPlayerEntity player, Vec3d tip) {
		long now = world.getTime();
		Box box = player.getBoundingBox().expand(RANGE);
		List<LivingEntity> near = world.getEntitiesByClass(LivingEntity.class, box, each -> each != player && FightBack.role(each) != null && !Intimacy.busy(each) && !Holdup.cowed(each)
				&& !(each instanceof VillagerEntity v && (v.isSleeping() || v.hasCustomer())));
		boolean indoors = !world.isSkyVisible(player.getBlockPos());
		for (LivingEntity body : near) {
			if (body.isBaby() || body.squaredDistanceTo(player) > RANGE * RANGE || !Onlookers.sees(world, body.getEyePos(), tip)) {
				continue;
			}
			Witness witness = WITNESSES.computeIfAbsent(body, key -> new Witness());
			if (now - witness.reacted < REACT_WAIT) {
				continue;
			}
			FightBack.Role role = FightBack.role(body);
			boolean premises = indoors && body.squaredDistanceTo(player) < PREMISES * PREMISES;
			Mood mood = mood(role, Person.bits(body), premises, false);
			if (mood == Mood.INDIFFERENT) {
				continue;
			}
			witness.reacted = now;
			react(world, player, body, role, mood, witness, now, false);
		}
	}

	/** The stream has landed on a grown body: it is furious, and the village hears of it. */
	static void peedOn(ServerWorld world, ServerPlayerEntity player, LivingEntity body) {
		FightBack.Role role = FightBack.role(body);
		if (role == null || body.isBaby() || Intimacy.busy(body)) {
			return;
		}
		Witness witness = WITNESSES.computeIfAbsent(body, key -> new Witness());
		long now = world.getTime();
		if (now - witness.reacted < REACT_WAIT) {
			return;
		}
		witness.reacted = now;
		react(world, player, body, role, Mood.ANGRY, witness, now, true);
		FightBack.enraged(body, player);
	}

	private static void react(ServerWorld world, ServerPlayerEntity player, LivingEntity body, FightBack.Role role, Mood mood, Witness witness, long now, boolean onHim) {
		switch (mood) {
			case SHOCKED -> {
				world.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 0.8f, 1.25f);
				away(body, player.getPos(), 5.0);
			}
			case AMUSED -> {
				world.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.NEUTRAL, 0.6f, 1.1f);
				if (body.getRandom().nextInt(6) == 0) {
					world.spawnParticles(ParticleTypes.HEART, body.getX(), body.getY() + 2.1, body.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
				}
			}
			case ANGRY -> {
				world.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 1f, 0.8f);
				world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, body.getX(), body.getY() + 2.0, body.getZ(), 2, 0.2, 0.1, 0.2, 0.0);
				if (now - witness.scolded >= SCOLD_WAIT) {
					witness.scolded = now;
					player.sendMessage(Text.translatable(onHim ? "message.golfgti.indecent_on_me" : "message.golfgti.indecent_scold", body.getDisplayName()), false);
				}
				witness.refused = player.getUuid();
				witness.refusedUntil = now + REFUSED_FOR;
				witness.angry = now - witness.lastAngry > AGAIN_WITHIN ? 1 : witness.angry + 1;
				witness.lastAngry = now;
				if (!onHim && putsOut(role, witness.angry)) {
					putOut(world, player, body, now);
				}
			}
			default -> {
			}
		}
		int amount = gossip(mood, onHim);
		if (amount > 0 && body instanceof VillagerEntity villager) {
			villager.getGossip().startGossip(player.getUuid(), onHim ? VillageGossipType.MAJOR_NEGATIVE : VillageGossipType.MINOR_NEGATIVE, amount);
		} else if (mood == Mood.AMUSED && body instanceof VillagerEntity villager && body.getRandom().nextInt(4) == 0) {
			villager.getGossip().startGossip(player.getUuid(), VillageGossipType.MINOR_POSITIVE, 1);
		}
	}

	private static void away(LivingEntity body, Vec3d from, double distance) {
		Vec3d way = body.getPos().subtract(from.x, body.getY(), from.z);
		way = way.lengthSquared() < 0.01 ? new Vec3d(1, 0, 0) : way.normalize();
		Vec3d to = body.getPos().add(way.multiply(distance));
		if (body instanceof VillagerEntity villager) {
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 0.6f, 1));
		} else if (body instanceof MobEntity mob) {
			mob.getNavigation().startMovingTo(to.x, to.y, to.z, 0.7);
		}
	}

	// ---------------------------------------------------------------- put out, and kept out

	public static boolean banned(ServerPlayerEntity player) {
		Long until = BANNED.get(player.getUuid());
		return until != null && player.getServerWorld().getTime() < until;
	}

	/** To the door: the nearest one, and outside it, as far as can be told; or else a shove away from the one who is angry. Then kept out. */
	private static void putOut(ServerWorld world, ServerPlayerEntity player, LivingEntity keeper, long now) {
		BANNED.put(player.getUuid(), now + BANNED_FOR);
		player.sendMessage(Text.translatable("message.golfgti.thrown_out", keeper.getDisplayName()), false);
		BlockPos door = nearestDoor(world, player.getBlockPos(), keeper.getPos());
		if (door != null) {
			Vec3d outside = outside(world, door, keeper.getPos());
			if (outside != null) {
				player.teleport(world, outside.x, outside.y, outside.z, player.getYaw(), player.getPitch());
				return;
			}
		}
		Vec3d way = player.getPos().subtract(keeper.getPos()).multiply(1, 0, 1);
		way = way.lengthSquared() < 0.01 ? new Vec3d(1, 0, 0) : way.normalize();
		player.setVelocity(way.x * 1.3, 0.45, way.z * 1.3);
		player.velocityModified = true;
	}

	private static BlockPos nearestDoor(ServerWorld world, BlockPos around, Vec3d keeper) {
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.iterate(around.add(-16, -3, -16), around.add(16, 3, 16))) {
			BlockState state = world.getBlockState(pos);
			if (state.getBlock() instanceof DoorBlock && state.get(DoorBlock.HALF) == net.minecraft.block.enums.DoubleBlockHalf.LOWER) {
				double distance = pos.getSquaredDistance(around);
				if (distance < bestDistance) {
					bestDistance = distance;
					best = pos.toImmutable();
				}
			}
		}
		return best;
	}

	/** The free place beside a door that is further from where the keeper stands: the other side from the room. */
	private static Vec3d outside(ServerWorld world, BlockPos door, Vec3d keeper) {
		Vec3d best = null;
		double bestDistance = -1;
		for (Direction side : Direction.Type.HORIZONTAL) {
			BlockPos beside = door.offset(side, 1);
			BlockPos two = door.offset(side, 2);
			if (world.getBlockState(two).getCollisionShape(world, two).isEmpty() && world.getBlockState(two.up()).getCollisionShape(world, two.up()).isEmpty()
					&& !world.getBlockState(two.down()).getCollisionShape(world, two.down()).isEmpty()) {
				double distance = two.getSquaredDistance(keeper);
				if (distance > bestDistance && !world.getBlockState(beside).isOpaque()) {
					bestDistance = distance;
					best = new Vec3d(two.getX() + 0.5, two.getY(), two.getZ() + 0.5);
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- refusing service

	/**
	 * Whoever is angry at a player will not deal with him for a while, and the staff of the club not at all while he is kept out of it. Null
	 * to let the meeting go on.
	 */
	public static ActionResult refuseService(net.minecraft.entity.player.PlayerEntity player, net.minecraft.entity.Entity entity, Hand hand) {
		if (!(player instanceof ServerPlayerEntity self) || hand != Hand.MAIN_HAND || !(entity instanceof LivingEntity body) || FightBack.role(body) == null) {
			return null;
		}
		long now = self.getServerWorld().getTime();
		Witness witness = WITNESSES.get(body);
		boolean refuses = witness != null && self.getUuid().equals(witness.refused) && now < witness.refusedUntil;
		boolean club = (body instanceof BartenderEntity || body instanceof DancerEntity) && banned(self);
		if (!refuses && !club) {
			return null;
		}
		if (body instanceof VillagerEntity villager) {
			villager.setHeadRollingTimeLeft(40);
		}
		self.sendMessage(Text.translatable("message.golfgti.service_refused", body.getDisplayName()), true);
		self.getServerWorld().playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 0.9f, 0.9f);
		return ActionResult.FAIL;
	}
}
