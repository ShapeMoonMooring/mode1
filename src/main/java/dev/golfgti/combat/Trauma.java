package dev.golfgti.combat;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.entity.Wounds;
import dev.golfgti.mixin.LivingEntityAccessor;
import dev.golfgti.village.CarDealerEntity;
import dev.golfgti.village.DancerEntity;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Merchant;
import net.minecraft.village.VillageGossipType;

/**
 * What a blow leaves on whoever lives through it. A limb cut off a living creature stays off: without a leg it
 * crawls, without an arm it lets go of what that hand held, and it bleeds until it is dead or someone ties the
 * stump off. A bone broken by a blunt weapon takes minutes, not seconds, to carry weight or strike again. Whoever is
 * hurt badly staggers, goes down on a knee, and, if it is something that feels pain, runs.
 *
 * <p>The one who did it carries the blood about: on the hands first, then up the arms and over body and face.
 * Villagers who see it panic and think the worse of that player, and nobody trades with someone covered in it.
 */
public final class Trauma {
	/** The limbs a living creature has lost, as {@link CorpseEntity#ARM_R} and the rest. Kept with the creature and shown to everyone. */
	public static final AttachmentType<Integer> LOST = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("lost_limbs"));
	/** How a creature holds itself just now: {@link #KNEEL}, {@link #BROKEN_ARM}, {@link #BROKEN_LEG}. Not kept. */
	public static final AttachmentType<Integer> STATE = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("trauma"));
	/** How much blood is on a player, 0 to 100. */
	public static final AttachmentType<Integer> BLOODY = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("bloody"));

	/**
	 * Where a creature has been shot: the parts of {@link CorpseEntity} and {@link #TORSO} for wounds that show, and
	 * the same six bits again above them for those that have laid it open. Kept with the creature and shown to everyone.
	 */
	public static final AttachmentType<Integer> TORN = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("torn"));
	public static final int TORSO = 32;
	public static final int TORN_BITS = 6;

	public static final int KNEEL = 1;
	public static final int BROKEN_ARM = 2;
	public static final int BROKEN_LEG = 4;
	public static final int BLEEDING = 8;
	public static final int BLEEDING_DEEP = 16;

	public static final int ARMS = CorpseEntity.ARM_R | CorpseEntity.ARM_L;
	public static final int LEGS = CorpseEntity.LEG_R | CorpseEntity.LEG_L;

	/** From this much blood on a player villagers take fright, and from this much nobody trades. */
	public static final int FRIGHTENS = 30;
	public static final int NO_TRADE = 50;

	private static final class Pain {
		long kneelUntil;
		long stunUntil;
		long armUntil;
		long legUntil;
		long fleeUntil;
		Vec3d threat;
	}

	private static final Map<LivingEntity, Pain> PAIN = new WeakHashMap<>();
	/** Those without a limb, whose state is seen to once a second. */
	private static final Map<LivingEntity, Boolean> MAIMED = new WeakHashMap<>();

	/** A blow from a mob that takes this much off a player opens a wound. */
	public static final float MAULED = 4f;

	private Trauma() {
	}

	public static void register() {
		// Touching the class has registered the attachments
	}

	public static int lost(Entity entity) {
		return entity.getAttachedOrElse(LOST, 0);
	}

	public static int state(Entity entity) {
		return entity.getAttachedOrElse(STATE, 0);
	}

	public static int bloody(Entity entity) {
		return entity.getAttachedOrElse(BLOODY, 0);
	}

	/** Whether a creature of this build can lose this part and live: only limbs, and not of the young or of a player. */
	public static boolean canLose(LivingEntity body, int part) {
		return (part & (ARMS | LEGS)) != 0 && !(body instanceof PlayerEntity) && !body.isBaby() && body.isAlive() && (lost(body) & part) == 0
				&& body.getWidth() <= 4f && !(body instanceof CarDealerEntity) && !(body instanceof DancerEntity) && !(body instanceof MerchantEntity merchant && merchant.isInvulnerable());
	}

	public static int torn(Entity entity) {
		return entity.getAttachedOrElse(TORN, 0);
	}

	/** Marks a creature as shot in these parts, and laid open in those. A player's wounds are their own affair. */
	public static void tear(LivingEntity body, int shot, int open) {
		int all = (1 << TORN_BITS) - 1;
		int now = torn(body) | (shot | open) & all | (open & all) << TORN_BITS;
		if (!(body instanceof PlayerEntity) && now != torn(body)) {
			body.setAttached(TORN, now);
		}
	}

	/** Takes a limb off a living creature. It flies off the way the blow went. */
	public static boolean sever(LivingEntity body, int part, Vec3d velocity) {
		return take(body, part, velocity, true);
	}

	/** Blows a limb off a living creature: it is gone, and only scraps of it are thrown the way the blow went. */
	public static boolean shatter(LivingEntity body, int part, Vec3d velocity) {
		return take(body, part, velocity, false);
	}

	private static boolean take(LivingEntity body, int part, Vec3d velocity, boolean whole) {
		if (!(body.getWorld() instanceof ServerWorld world) || !canLose(body, part)) {
			return false;
		}
		body.setAttached(LOST, lost(body) | part);
		MAIMED.put(body, Boolean.TRUE);
		if (whole) {
			CorpseEntity.shedFrom(body, part, velocity);
		} else {
			CorpseEntity.shredFrom(body, part, velocity);
		}
		Vec3d at = body.getPos().add(0, body.getHeight() * ((part & LEGS) != 0 ? 0.3 : 0.65), 0);
		CorpseEntity.bleed(world, at, 12);
		CorpseEntity.splash(world, body.getX(), body.getY(), body.getZ(), 0.35f);
		world.playSound(null, at.x, at.y, at.z, GolfGti.GORE_SPLAT, body.getSoundCategory(), 1f, 1f);
		Voice.maimed(body);
		if ((part & ARMS) != 0 && body instanceof MobEntity mob) {
			// With the arm goes what its hand held
			EquipmentSlot slot = part == CorpseEntity.ARM_R ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
			ItemStack held = mob.getEquippedStack(slot);
			if (!held.isEmpty()) {
				mob.dropStack(held.copy());
				mob.equipStack(slot, ItemStack.EMPTY);
			}
		}
		Wounds.maim(body);
		afflict(body);
		return true;
	}

	/** Which leg, or failing that which arm, a wheel takes off whoever it goes over: a limb they still have. */
	public static int underWheel(LivingEntity body, boolean rightSide, float chance) {
		int has = ~lost(body);
		int leg = rightSide ? CorpseEntity.LEG_R : CorpseEntity.LEG_L;
		int arm = rightSide ? CorpseEntity.ARM_R : CorpseEntity.ARM_L;
		if (chance < 0.6f) {
			return (has & leg) != 0 ? leg : has & arm;
		}
		return (has & arm) != 0 ? arm : has & leg;
	}

	/** What having no leg or no arm does, renewed for as long as the creature lives. */
	private static void afflict(LivingEntity body) {
		int lost = lost(body);
		if ((lost & LEGS) != 0) {
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, (lost & LEGS) == LEGS ? 5 : 3, false, false));
			body.setSprinting(false);
		}
		if ((lost & ARMS) != 0) {
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 60, 1, false, false));
		}
	}

	public static void breakBone(LivingEntity body, boolean leg, float harm) {
		if (!(body.getWorld() instanceof ServerWorld world) || !body.isAlive()) {
			return;
		}
		int ticks = Melee.boneTicks(harm);
		Pain pain = PAIN.computeIfAbsent(body, key -> new Pain());
		long until = world.getTime() + ticks;
		if (leg) {
			pain.legUntil = Math.max(pain.legUntil, until);
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks, 2, false, false));
		} else {
			pain.armUntil = Math.max(pain.armUntil, until);
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, ticks, 1, false, false));
			if (body instanceof PlayerEntity) {
				body.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, ticks, 1, false, false));
			} else if (body instanceof MobEntity mob && !mob.getMainHandStack().isEmpty()) {
				mob.dropStack(mob.getMainHandStack().copy());
				mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			}
		}
		flag(body, leg ? BROKEN_LEG : BROKEN_ARM, true);
		if (leg) {
			dev.golfgti.crime.Scars.legBroken(body);
		}
		world.playSound(null, body.getX(), body.getY() + body.getHeight() * 0.5, body.getZ(), GolfGti.BONE_SNAP, SoundCategory.PLAYERS, 1f, 0.92f + world.random.nextFloat() * 0.16f);
		if (body instanceof ServerPlayerEntity player) {
			player.sendMessage(Text.translatable(leg ? "golfgti.msg.broken_leg" : "golfgti.msg.broken_arm"), true);
		}
	}

	public static void mark(LivingEntity body, int flag, boolean on) {
		flag(body, flag, on);
	}

	private static void flag(LivingEntity body, int flag, boolean on) {
		int was = state(body);
		int now = on ? was | flag : was & ~flag;
		if (now != was) {
			body.setAttached(STATE, now);
		}
	}

	/** Whether this creature is in no state to strike: on its knee, reeling, running, or without a sound arm. */
	public static boolean cannotStrike(LivingEntity body) {
		if ((lost(body) & ARMS) == ARMS) {
			return true;
		}
		Pain pain = PAIN.get(body);
		if (pain == null) {
			return false;
		}
		long now = body.getWorld().getTime();
		return now < pain.stunUntil || now < pain.kneelUntil || now < pain.armUntil || now < pain.fleeUntil;
	}

	/** Whether this is a creature that pain gets the better of. The dead that walk feel none, and the great ones do not run. */
	static boolean feelsPain(LivingEntity body) {
		return !body.getType().isIn(EntityTypeTags.UNDEAD) && !(body instanceof WitherEntity) && !(body instanceof EnderDragonEntity) && !(body instanceof WardenEntity)
				&& body.getMaxHealth() <= 100f && !(body instanceof TameableEntity tame && tame.isTamed());
	}

	/** After any harm that was really done. */
	public static void hurt(LivingEntity body, DamageSource source, float taken) {
		Voice.hurt(body, source, taken);
		if (body instanceof ServerPlayerEntity && body.isAlive() && taken >= MAULED && source.getAttacker() instanceof MobEntity) {
			// A mob's blow or shot that goes in this far leaves a wound to be dressed
			Wounds.open(body, taken);
		}
		if (!(body.getWorld() instanceof ServerWorld world) || !(body instanceof MobEntity mob) || !body.isAlive() || source.isOf(GolfGti.BLEEDING)
				|| body instanceof WitherEntity || body instanceof EnderDragonEntity || body instanceof WardenEntity) {
			return;
		}
		int reaction = Melee.reaction(taken, body.getHealth(), body.getMaxHealth());
		if (reaction == 0) {
			return;
		}
		long now = world.getTime();
		Pain pain = PAIN.computeIfAbsent(body, key -> new Pain());
		if (reaction == 2) {
			pain.kneelUntil = now + 35;
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 35, 6, false, false));
			mob.getNavigation().stop();
			flag(body, KNEEL, true);
		} else {
			pain.stunUntil = Math.max(pain.stunUntil, now + 12);
			body.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 15, 2, false, false));
		}
		if (body.getHealth() < body.getMaxHealth() * Melee.FLEE_SHARE && feelsPain(body) && body instanceof PathAwareEntity) {
			pain.fleeUntil = now + 400;
			Vec3d from = source.getPosition();
			pain.threat = from != null ? from : body.getPos();
		}
	}

	public static void tick(ServerWorld world) {
		long now = world.getTime();
		if (!PAIN.isEmpty()) {
			for (Iterator<Map.Entry<LivingEntity, Pain>> it = PAIN.entrySet().iterator(); it.hasNext();) {
				Map.Entry<LivingEntity, Pain> entry = it.next();
				LivingEntity body = entry.getKey();
				if (body == null || body.getWorld() != world) {
					continue;
				}
				Pain pain = entry.getValue();
				if (!body.isAlive()) {
					it.remove();
					continue;
				}
				int state = state(body);
				if ((state & KNEEL) != 0 && now >= pain.kneelUntil) {
					flag(body, KNEEL, false);
				}
				if ((state & BROKEN_ARM) != 0 && now >= pain.armUntil) {
					flag(body, BROKEN_ARM, false);
				}
				if ((state & BROKEN_LEG) != 0 && now >= pain.legUntil) {
					flag(body, BROKEN_LEG, false);
				}
				if (now < pain.fleeUntil && now >= pain.kneelUntil && now % 10 == 0 && body instanceof PathAwareEntity mob) {
					if (body.getHealth() >= body.getMaxHealth() * 0.5f) {
						pain.fleeUntil = 0;
					} else {
						mob.setTarget(null);
						if (mob.getNavigation().isIdle() || now % 40 == 0) {
							Vec3d to = NoPenaltyTargeting.findFrom(mob, 16, 7, pain.threat);
							if (to != null) {
								mob.getNavigation().startMovingTo(to.x, to.y, to.z, 1.35);
							}
						}
					}
				}
				if (now >= pain.kneelUntil && now >= pain.stunUntil && now >= pain.armUntil && now >= pain.legUntil && now >= pain.fleeUntil) {
					it.remove();
				}
			}
		}
		if (now % 20 != 0) {
			return;
		}
		for (LivingEntity body : MAIMED.keySet()) {
			if (body != null && body.isAlive() && body.getWorld() == world) {
				afflict(body);
			}
		}
		for (ServerPlayerEntity player : world.getPlayers()) {
			int blood = bloody(player);
			if (blood <= 0) {
				continue;
			}
			if (blood >= FRIGHTENS && !player.isSpectator()) {
				for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(8, 4, 8), v -> v.isAlive() && v.canSee(player))) {
					frighten(villager);
					if (now % 100 == 0) {
						// Less than two at a time is forgotten at once
						villager.getGossip().startGossip(player.getUuid(), VillageGossipType.MINOR_NEGATIVE, 2);
					}
				}
			}
			// It wears off in ten minutes, comes off in the rain, and washes off at once in water
			int less = player.isTouchingWater() ? 10 : player.isTouchingWaterOrRain() ? 2 : now % 120 == 0 ? 1 : 0;
			if (less > 0) {
				player.setAttached(BLOODY, Math.max(0, blood - less));
			}
		}
	}

	/** A creature that has come into the world again without a limb is looked after like the rest. */
	public static void loaded(Entity entity) {
		if (entity instanceof LivingEntity body && lost(body) != 0) {
			MAIMED.put(body, Boolean.TRUE);
			Wounds.maim(body);
		}
	}

	/** Blood on whoever drew it. */
	public static void stain(PlayerEntity player, float amount) {
		if (amount > 0 && !player.isSpectator()) {
			player.setAttached(BLOODY, Math.min(100, bloody(player) + Math.max(1, Math.round(amount))));
		}
	}

	/** Makes a villager run as it would from something that had hurt it, without anyone being blamed for it. */
	public static void frighten(VillagerEntity villager) {
		LivingEntityAccessor memory = (LivingEntityAccessor) villager;
		memory.golfgti$setLastDamageSource(villager.getDamageSources().generic());
		memory.golfgti$setLastDamageTime(villager.getWorld().getTime());
	}

	/** Nobody does business with someone covered in blood. Null to let the meeting go on. */
	public static ActionResult refuseTrade(PlayerEntity player, Entity entity, Hand hand) {
		if (!(entity instanceof Merchant) && !(entity instanceof CarDealerEntity) || player.isSpectator() || bloody(player) < NO_TRADE) {
			return null;
		}
		if (!player.getWorld().isClient && hand == Hand.MAIN_HAND) {
			if (entity instanceof VillagerEntity villager) {
				villager.setHeadRollingTimeLeft(40);
				villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
			}
			player.sendMessage(Text.translatable("golfgti.msg.trade_refused"), true);
		}
		return ActionResult.FAIL;
	}
}
