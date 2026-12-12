package dev.golfgti.crime;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.Voice;
import dev.golfgti.village.Person;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.network.codec.PacketCodecs;

/**
 * What survivors of violence keep, on the villager itself: scars (drawn over the skin as the wounds are), a limp (a slower
 * walk), and missing fingers (recorded, and told in words: the hand model is not drawn without them). Each remembers who did
 * it, and acts on it when that player comes near: the timid run, the rest refuse to deal and join a crowd that comes for them.
 */
public final class Scars {
	/** The parts that carry scars, as {@link Injuries#PARTS}. Shown to everyone. */
	public static final AttachmentType<Integer> SCARS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("scars"));
	public static final AttachmentType<Integer> LIMP = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("limp"));
	public static final AttachmentType<Integer> FINGERS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("fingers_lost"));
	/** The id of the player this villager holds it against. */
	public static final AttachmentType<String> GRUDGE = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("grudge"));

	private static final Identifier LIMP_ID = GolfGti.id("limp");
	private static final Map<VillagerEntity, Long> TOLD = new WeakHashMap<>();

	private Scars() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Scars::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager && entity.getAttachedOrElse(LIMP, 0) != 0) {
				applyLimp(villager);
			}
		});
	}

	public static void remember(VillagerEntity villager, ServerPlayerEntity player) {
		remember(villager, player.getUuid());
	}

	public static void remember(VillagerEntity villager, UUID player) {
		villager.setAttached(GRUDGE, player.toString());
	}

	public static boolean hasGrudge(Entity entity) {
		return entity.hasAttached(GRUDGE);
	}

	public static UUID grudge(Entity entity) {
		String id = entity.getAttached(GRUDGE);
		try {
			return id == null ? null : UUID.fromString(id);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static int scars(Entity entity) {
		return entity.getAttachedOrElse(SCARS, 0);
	}

	public static boolean limps(Entity entity) {
		return entity.getAttachedOrElse(LIMP, 0) != 0;
	}

	public static int fingers(Entity entity) {
		return entity.getAttachedOrElse(FINGERS, 0);
	}

	/** After any harm that was really done to a living creature. */
	static void afterDamage(LivingEntity entity, DamageSource source, float taken) {
		if (!(entity instanceof VillagerEntity villager) || villager.isBaby() || !(source.getAttacker() instanceof ServerPlayerEntity player) || taken <= 0f) {
			return;
		}
		float share = taken / villager.getMaxHealth();
		int bits = Person.bits(villager);
		if (villager.isAlive()) {
			int torn = Trauma.torn(villager);
			int scars = Injuries.scars((torn | torn >> Trauma.TORN_BITS) & Injuries.PARTS, share, bits, villager.getRandom().nextInt(100));
			if (scars != 0) {
				villager.setAttached(SCARS, scars(villager) | scars);
			}
			if ((Trauma.lost(villager) & Trauma.LEGS) != 0) {
				limp(villager);
			}
			if (scars != 0 || share >= 0.15f) {
				remember(villager, player);
			}
		}
	}

	/** A leg broken: it may not set right. */
	public static void legBroken(LivingEntity body) {
		if (body instanceof VillagerEntity villager && !villager.isBaby() && Injuries.limps(true, false, villager.getRandom().nextInt(100))) {
			limp(villager);
		}
	}

	static void limp(VillagerEntity villager) {
		villager.setAttached(LIMP, 1);
		applyLimp(villager);
	}

	private static void applyLimp(VillagerEntity villager) {
		EntityAttributeInstance speed = villager.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
		if (speed != null && !speed.hasModifier(LIMP_ID)) {
			speed.addPersistentModifier(new EntityAttributeModifier(LIMP_ID, Injuries.LIMP_SPEED - 1.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** One finger taken: false if this is not a villager that may lose one. */
	static boolean loseFinger(VillagerEntity villager) {
		if (!Injuries.mayLoseFinger(villager.isBaby(), villager.isAlive(), fingers(villager))) {
			return false;
		}
		villager.setAttached(FINGERS, Injuries.fingers(fingers(villager), 1));
		return true;
	}

	public static boolean marked(Entity entity) {
		return Injuries.marked(scars(entity), limps(entity), fingers(entity));
	}

	// ---------------------------------------------------------------- remembering

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator() || (now + player.getId()) % 40 != 0) {
				continue;
			}
			for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(14), each -> each.isAlive() && !each.isBaby() && !Captive.held(each)
					&& player.getUuid().equals(grudge(each)))) {
				Injuries.Grudge grudge = Injuries.grudge(Resolve.courage(Person.bits(villager)), true);
				if (grudge == Injuries.Grudge.FLEES && villager.squaredDistanceTo(player) < 12 * 12 && villager.canSee(player)) {
					Trauma.frighten(villager);
					Voice.cry(villager, Voice.Cry.FRIGHT, 0.8f, 100);
					if (now - TOLD.getOrDefault(villager, -100000L) > 2400) {
						TOLD.put(villager, now);
						Dread.gossip(world, player, villager);
					}
				} else if (grudge == Injuries.Grudge.HATES && villager.squaredDistanceTo(player) < 8 * 8 && villager.canSee(player)) {
					villager.getLookControl().lookAt(player, 30f, 30f);
					Voice.cry(villager, Voice.Cry.GRUNT, 0.6f, 200);
					if (now - TOLD.getOrDefault(villager, -100000L) > 2400) {
						TOLD.put(villager, now);
						Dread.gossip(world, player, villager);
					}
				}
			}
		}
	}
}
