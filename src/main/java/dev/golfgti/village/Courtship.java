package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.net.CourtChoicePayload;
import dev.golfgti.net.OpenCourtPayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BedBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

/**
 * Winning a grown villager over: talk and gifts raise how much it likes a player, and as that grows it will kiss,
 * make love somewhere private, and at last stay with the player as a partner. Whoever has wronged it gets nowhere.
 */
public final class Courtship {
	/** How much a villager likes each player, 0 to 100, under the player's id. */
	public static final AttachmentType<Map<String, Integer>> LIKING = AttachmentRegistry.<Map<String, Integer>>builder()
			.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).buildAndRegister(GolfGti.id("liking"));
	/** The id of the player a villager has thrown its lot in with. */
	public static final AttachmentType<String> PARTNER = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("partner"));
	/** 1 on a partner told to come along. */
	public static final AttachmentType<Integer> FOLLOWS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("follows"));

	public static final int TALK = 0;
	public static final int GIFT = 1;
	public static final int KISS = 2;
	public static final int LOVE = 3;
	public static final int PROPOSE = 4;
	public static final int FOLLOW = 5;
	public static final int UNDRESS = 6;
	public static final int BED = 7;
	public static final int PART = 8;
	/** The subject of play is raised: only a character with the trait agrees. */
	public static final int PLAY = 9;
	/** A partner is asked to move in or out, to ride along in the car, or to take the lead. */
	public static final int MOVE_IN = 10;
	public static final int RIDE = 11;
	public static final int LEAD = 12;

	/** How well it must like a player for each. */
	public static final int FOR_KISS = 30;
	public static final int FOR_LOVE = 60;
	public static final int FOR_PARTNER = 90;

	/** Bits of {@link OpenCourtPayload#state()}. */
	public static final int IS_PARTNER = 1;
	public static final int IS_FOLLOWING = 2;
	public static final int IS_BARE = 4;
	public static final int IS_HOMED = 8;
	public static final int IS_RIDING = 16;

	private static final int TALK_EVERY = 600;
	private static final int KISS_EVERY = 1200;
	private static final int GREET_AFTER = 2400;
	/** Below this standing with a villager, as the village's gossip has it, it will not hear of any of it. */
	private static final int SHUNNED = -5;

	private static final Map<VillagerEntity, Map<String, Long>> SAID = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> SEEN = new WeakHashMap<>();

	private Courtship() {
	}

	static void init() {
		PayloadTypeRegistry.playS2C().register(OpenCourtPayload.ID, OpenCourtPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CourtChoicePayload.ID, CourtChoicePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CourtChoicePayload.ID, (payload, context) -> choose(context.player(), payload.villager(), payload.action()));
		// A blow from a player is a wrong like a robbery
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof VillagerEntity villager && taken > 0f && source.getAttacker() instanceof PlayerEntity player
					&& (liking(villager, player) > 0 || partner(villager, player))) {
				wronged(villager, player);
			}
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!courts(player, entity)) {
				return ActionResult.PASS;
			}
			if (hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity server) {
				open(server, (VillagerEntity) entity);
			}
			return ActionResult.SUCCESS;
		});
		ServerTickEvents.END_WORLD_TICK.register(Courtship::tick);
	}

	/** Sneaking up to a grown villager with no weapon in hand is how it is spoken to; a plain use trades as ever. */
	private static boolean courts(PlayerEntity player, Entity entity) {
		Item held = player.getMainHandStack().getItem();
		return player.isSneaking() && !player.isSpectator() && entity instanceof VillagerEntity villager && !villager.isBaby() && villager.isAlive()
				&& !(held instanceof ShotgunItem) && !(held instanceof WeaponItem) && held != GolfGti.COLLAR && held != GolfGti.LEASH;
	}

	public static int liking(VillagerEntity villager, PlayerEntity player) {
		Map<String, Integer> all = villager.getAttached(LIKING);
		return all == null ? 0 : all.getOrDefault(player.getUuidAsString(), 0);
	}

	static void like(VillagerEntity villager, PlayerEntity player, int more) {
		Map<String, Integer> all = new HashMap<>(villager.getAttachedOrElse(LIKING, Map.of()));
		all.put(player.getUuidAsString(), Math.clamp(all.getOrDefault(player.getUuidAsString(), 0) + more, 0, 100));
		villager.setAttached(LIKING, all);
	}

	public static boolean partner(VillagerEntity villager, PlayerEntity player) {
		return player.getUuidAsString().equals(villager.getAttached(PARTNER));
	}

	public static boolean taken(VillagerEntity villager) {
		return villager.getAttached(PARTNER) != null;
	}

	/** A villager robbed or stripped thinks the less of whoever did it, and one who had stayed with them leaves. */
	static void wronged(VillagerEntity villager, PlayerEntity player) {
		like(villager, player, -60);
		if (partner(villager, player)) {
			leave(villager, player);
		}
	}

	static void leave(VillagerEntity villager, PlayerEntity player) {
		villager.removeAttached(PARTNER);
		villager.removeAttached(FOLLOWS);
		villager.removeAttached(Will.RIDES);
		villager.removeAttached(Will.HOME);
		player.sendMessage(Text.translatable("message.golfgti.court_left", villager.getDisplayName()), false);
	}

	private static void open(ServerPlayerEntity player, VillagerEntity villager) {
		if (unwelcome(player, villager)) {
			return;
		}
		int state = (partner(villager, player) ? IS_PARTNER : 0) | (villager.getAttachedOrElse(FOLLOWS, 0) != 0 ? IS_FOLLOWING : 0)
				| (villager.getAttachedOrElse(Holdup.BARE, 0) != 0 ? IS_BARE : 0) | (villager.hasAttached(Will.HOME) ? IS_HOMED : 0)
				| (villager.hasAttached(Will.RIDES) ? IS_RIDING : 0);
		ServerPlayNetworking.send(player, new OpenCourtPayload(villager.getId(), liking(villager, player), state));
	}

	/** Whether a villager will have nothing to do with a player just now, who is told why. */
	private static boolean unwelcome(ServerPlayerEntity player, VillagerEntity villager) {
		String why = null;
		if (Intimacy.busy(villager) || Holdup.cowed(villager) || villager.isSleeping()) {
			why = "court_busy";
		} else if (Trauma.bloody(player) >= Trauma.FRIGHTENS) {
			why = "court_blood";
		} else if (villager.getReputation(player) < SHUNNED) {
			why = "court_refuse";
		}
		if (why == null) {
			return false;
		}
		villager.setHeadRollingTimeLeft(40);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
		player.sendMessage(Text.translatable("message.golfgti." + why, villager.getDisplayName()), true);
		return true;
	}

	/** True, and the time taken note of, if a player has not done this with a villager for so many ticks. */
	private static boolean due(VillagerEntity villager, PlayerEntity player, String what, int every) {
		Map<String, Long> said = SAID.computeIfAbsent(villager, key -> new HashMap<>());
		long now = villager.getWorld().getTime();
		String key = what + player.getUuidAsString();
		if (now - said.getOrDefault(key, (long) -every) < every) {
			return false;
		}
		said.put(key, now);
		return true;
	}

	private static int worth(ItemStack gift) {
		if (gift.isIn(ItemTags.SMALL_FLOWERS) || gift.isIn(ItemTags.FLOWERS)) {
			return 6;
		}
		if (gift.isOf(Items.DIAMOND)) {
			return 15;
		}
		if (gift.isOf(Items.EMERALD)) {
			return 5;
		}
		return gift.isOf(Items.CAKE) || gift.isOf(Items.COOKIE) || gift.isOf(Items.PUMPKIN_PIE) || gift.isOf(Items.SWEET_BERRIES) || gift.isOf(Items.GOLDEN_APPLE)
				|| gift.isOf(Items.HONEY_BOTTLE) ? 8 : 0;
	}

	private static void hearts(VillagerEntity villager, int count) {
		if (villager.getWorld() instanceof ServerWorld world) {
			world.spawnParticles(ParticleTypes.HEART, villager.getX(), villager.getY() + 2.0, villager.getZ(), count, 0.3, 0.2, 0.3, 0.0);
		}
	}

	private static void say(ServerPlayerEntity player, VillagerEntity villager, String key) {
		player.sendMessage(Text.translatable("message.golfgti." + key, villager.getDisplayName()), true);
	}

	/** The two of a scene between a player and a villager: the player is a man and has his part, whoever the villager is. */
	private static boolean scene(ServerPlayerEntity player, VillagerEntity villager, java.util.function.Function<LivingEntity, List<Intimacy.Stage>> stages,
			boolean undress, java.util.function.Consumer<Boolean> after) {
		return Intimacy.begin(player, villager, stages.apply(villager), undress, true, after);
	}

	/** Making love as the villager has it: a kiss, then the acts it likes, the last of them bringing the end. */
	static boolean love(ServerPlayerEntity player, VillagerEntity villager, List<Integer> plan) {
		return scene(player, villager, hers -> {
			List<Intimacy.Stage> stages = new java.util.ArrayList<>();
			stages.add(Intimacy.kiss(50));
			int[] ticks = {150, 190, 230};
			for (int i = 0; i < plan.size() && i < ticks.length; i++) {
				Intimacy.Stage stage = Intimacy.act(plan.get(i), hers, ticks[i + ticks.length - Math.min(plan.size(), ticks.length)]);
				if (stage != null) {
					stages.add(stage);
				}
			}
			return stages;
		}, true, whole -> {
			if (whole && player.isAlive() && villager.isAlive()) {
				like(villager, player, 5);
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 400, 1));
				hearts(villager, 8);
				say(player, villager, "court_loved");
			}
		});
	}

	private static void choose(ServerPlayerEntity player, int id, int action) {
		if (!(player.getWorld().getEntityById(id) instanceof VillagerEntity villager) || villager.isBaby() || !villager.isAlive()
				|| player.squaredDistanceTo(villager) > 36 || unwelcome(player, villager)) {
			return;
		}
		int liking = liking(villager, player);
		boolean partner = partner(villager, player);
		boolean adult = player.getWorld().getGameRules().getBoolean(Village.ADULT_RULE);
		switch (action) {
			case TALK -> {
				if (due(villager, player, "talk", TALK_EVERY)) {
				like(villager, player, 2 + villager.getRandom().nextInt(3));
				Will.talked(villager, player);
					villager.playSound(SoundEvents.ENTITY_VILLAGER_YES, 1f, villager.getSoundPitch());
					say(player, villager, "court_talk");
					// One who has the trait and likes the player enough brings the subject up itself, now and then
					if (adult && liking(villager, player) >= Consent.FOR_PLAY && Play.submissive(villager) && due(villager, player, "hint", 3000)) {
						say(player, villager, "play_hint");
					}
				} else {
					say(player, villager, "court_talked");
				}
				open(player, villager);
			}
			case GIFT -> {
				ItemStack gift = player.getMainHandStack();
				int worth = worth(gift);
				if (worth == 0) {
					say(player, villager, "court_nogift");
				} else {
					if (!player.getAbilities().creativeMode) {
						gift.decrement(1);
					}
					like(villager, player, worth);
					Will.gifted(villager, player, worth);
					hearts(villager, 2);
					villager.playSound(SoundEvents.ENTITY_VILLAGER_CELEBRATE, 1f, villager.getSoundPitch());
					say(player, villager, "court_gift");
				}
				open(player, villager);
			}
			case KISS -> {
				if (liking < FOR_KISS) {
					say(player, villager, "court_low");
				} else if (scene(player, villager, hers -> List.of(Intimacy.kiss(70)), false, null) && due(villager, player, "kiss", KISS_EVERY)) {
					like(villager, player, 3);
				}
			}
			case LOVE -> {
				if (!adult) {
					say(player, villager, "court_rule");
				} else if (Will.notToday(villager, player)) {
					say(player, villager, "will_not_today");
				} else if (liking < Will.loveNeeds(villager, player)) {
					say(player, villager, "court_low");
				} else if (villager.getWorld().isSkyVisible(villager.getBlockPos().up())) {
					say(player, villager, "court_public");
				} else {
					love(player, villager, Will.plan(villager, player, -1));
				}
			}
			case PROPOSE -> {
				if (partner) {
					return;
				}
				if (liking < FOR_PARTNER) {
					say(player, villager, "court_low");
				} else if (!player.getMainHandStack().isOf(Items.DIAMOND)) {
					say(player, villager, "court_diamond");
				} else {
					if (!player.getAbilities().creativeMode) {
						player.getMainHandStack().decrement(1);
					}
					villager.setAttached(PARTNER, player.getUuidAsString());
					hearts(villager, 10);
					villager.playSound(SoundEvents.ENTITY_VILLAGER_CELEBRATE, 1f, villager.getSoundPitch());
					player.sendMessage(Text.translatable("message.golfgti.court_partner", villager.getDisplayName()), false);
				}
			}
			case FOLLOW -> {
				if (partner) {
					boolean follows = villager.getAttachedOrElse(FOLLOWS, 0) == 0;
					if (follows) {
						villager.setAttached(FOLLOWS, 1);
					} else {
						villager.removeAttached(FOLLOWS);
						villager.removeAttached(Will.RIDES);
					}
					say(player, villager, follows ? "court_follows" : "court_waits");
				}
			}
			case PLAY -> {
				if (!adult) {
					say(player, villager, "court_rule");
				} else if (liking < Consent.FOR_PLAY) {
					say(player, villager, "court_low");
				} else if (!Play.submissive(villager)) {
					like(villager, player, -2);
					Play.decline(player, villager);
				} else {
					Play.invite(player, villager, null);
				}
			}
			case UNDRESS -> {
				if (!adult) {
					say(player, villager, "court_rule");
				} else if (partner) {
					if (villager.getAttachedOrElse(Holdup.BARE, 0) == 0) {
						villager.setAttached(Holdup.BARE, 1);
					} else {
						villager.removeAttached(Holdup.BARE);
					}
				}
			}
			case BED -> {
				if (partner) {
					bed(player, villager);
				}
			}
			case MOVE_IN, RIDE, LEAD -> {
				if (partner) {
					Will.court(player, villager, action);
				}
			}
			case PART -> {
				if (partner) {
					leave(villager, player);
				}
			}
			default -> {
			}
		}
	}

	/** The two lie down together on a bed that is near, and the player gets up rested. */
	private static void bed(ServerPlayerEntity player, VillagerEntity villager) {
		ServerWorld world = player.getServerWorld();
		Optional<BlockPos> bed = BlockPos.findClosest(player.getBlockPos(), 5, 3, pos -> world.getBlockState(pos).getBlock() instanceof BedBlock);
		if (bed.isEmpty()) {
			say(player, villager, "court_nobed");
			return;
		}
		BlockPos at = bed.get();
		net.minecraft.util.math.Direction facing = world.getBlockState(at).get(BedBlock.FACING);
		float yaw = facing.asRotation();
		player.teleport(world, at.getX() + 0.5, at.getY() + 0.5625, at.getZ() + 0.5, yaw, 0f);
		// A scene is turned as the second of the two stands from the first: a hair along the bed, then
		villager.refreshPositionAndAngles(at.getX() + 0.5 + 0.01 * facing.getOffsetX(), at.getY() + 0.5625, at.getZ() + 0.5 + 0.01 * facing.getOffsetZ(), yaw, 0f);
		if (Intimacy.begin(player, villager, List.of(Intimacy.asleep(120)), false, true, whole -> {
			if (whole && player.isAlive()) {
				player.resetStat(Stats.CUSTOM.getOrCreateStat(Stats.TIME_SINCE_REST));
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 600, 0));
				say(player, villager, "court_rested");
			}
		})) {
			like(villager, player, 1);
		}
	}

	private static void tick(ServerWorld world) {
		if (world.getTime() % 20 != 0) {
			return;
		}
		long now = world.getTime();
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator()) {
				continue;
			}
			for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(40), each -> partner(each, player))) {
				if (!villager.isAlive() || Intimacy.busy(villager) || Holdup.cowed(villager)) {
					continue;
				}
				double apart = villager.squaredDistanceTo(player);
				if (apart < 36) {
					// Glad to see a player it has not seen for a while
					if (now - SEEN.getOrDefault(villager, now) > GREET_AFTER && !villager.isSleeping()) {
						villager.getLookControl().lookAt(player, 60f, 60f);
						hearts(villager, 3);
						villager.playSound(SoundEvents.ENTITY_VILLAGER_CELEBRATE, 1f, villager.getSoundPitch());
						player.sendMessage(Text.translatable("message.golfgti.court_glad", villager.getDisplayName()), true);
					}
					SEEN.put(villager, now);
				} else if (!SEEN.containsKey(villager)) {
					SEEN.put(villager, now - GREET_AFTER - 1);
				}
				if (villager.getAttachedOrElse(FOLLOWS, 0) == 0 || Direct.ordered(villager)) {
					continue;
				}
				if (villager.isSleeping()) {
					villager.wakeUp();
				}
				if (villager.hasVehicle()) {
					continue;
				}
				if (apart > 24 * 24) {
					villager.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), villager.getYaw(), 0f);
				} else if (apart > 9) {
					villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.65f, 2));
				}
			}
		}
	}
}
