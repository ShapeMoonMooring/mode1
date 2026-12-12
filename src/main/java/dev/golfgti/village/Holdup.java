package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.net.HoldupChoicePayload;
import dev.golfgti.net.OpenHoldupPayload;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityInteraction;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * A villager at the point of a weapon: it stands still with its hands up, and whoever holds the weapon is asked
 * what to do with it: rob it, kill it, have it strip, or let it go.
 */
public final class Holdup {
	/** The id of the player a villager has its hands up for, 0 for nobody. */
	public static final AttachmentType<Integer> FEAR = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("held_up"));
	/** 1 on a villager made to strip: it goes naked from then on. */
	public static final AttachmentType<Integer> BARE = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("stripped"));
	/** When a villager was last robbed, by the world's clock. */
	public static final AttachmentType<Long> ROBBED = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("robbed_at"));

	public static final int ROB = 0;
	public static final int KILL = 1;
	public static final int STRIP = 2;
	public static final int LET_GO = 3;

	/** What the menu may offer: bits of {@link OpenHoldupPayload#may()}. */
	public static final int MAY_ROB = 1;
	public static final int MAY_STRIP = 2;

	private static final double GUN_REACH = 12;
	private static final double BLADE_REACH = 4;
	private static final double TOO_FAR = 24 * 24;
	/** Ticks under the weapon before the menu comes up, off it before the villager bolts, and that the menu may stay open. */
	private static final int NERVE = 12;
	private static final int PATIENCE = 30;
	private static final int MENU = 400;
	/** Ticks a villager let go is left alone, so that it can run. */
	private static final int CALM = 200;
	/** A villager has something to give again a day after it was robbed. */
	private static final long PURSE_REFILLS = 24000;
	/** Ticks a gun is given to fire before the villager dies anyway. */
	private static final int SHOT = 12;

	private static final class Hold {
		UUID player;
		long since;
		long seenAt;
		long menuUntil;
		boolean menu;
		long dieAt;
	}

	private static final Map<VillagerEntity, Hold> HELD = new WeakHashMap<>();
	private static final Map<VillagerEntity, Long> LEFT_ALONE = new WeakHashMap<>();

	private Holdup() {
	}

	static void init() {
		PayloadTypeRegistry.playS2C().register(OpenHoldupPayload.ID, OpenHoldupPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HoldupChoicePayload.ID, HoldupChoicePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HoldupChoicePayload.ID, (payload, context) -> choose(context.player(), payload.villager(), payload.action()));
		ServerTickEvents.END_WORLD_TICK.register(Holdup::tick);
	}

	/** Frightened into doing as told, or tied up: neither is a free partner for anything. */
	public static boolean cowed(Entity entity) {
		return afraid(entity) || dev.golfgti.crime.Captive.held(entity) || Direct.coerced(entity);
	}

	public static boolean afraid(Entity entity) {
		return entity.getAttachedOrElse(FEAR, 0) != 0;
	}

	public static boolean bare(Entity entity) {
		return entity.getAttachedOrElse(BARE, 0) != 0 || Intimacy.undressed(entity);
	}

	/** How far the weapon in a player's hand threatens, 0 if it holds none. */
	static double reach(PlayerEntity player) {
		Item item = player.getMainHandStack().getItem();
		return item instanceof ShotgunItem ? GUN_REACH : item instanceof WeaponItem ? BLADE_REACH : 0;
	}

	private static VillagerEntity aimedAt(ServerPlayerEntity player, double reach) {
		Vec3d eye = player.getEyePos();
		Vec3d ray = player.getRotationVec(1f).multiply(reach);
		EntityHitResult hit = ProjectileUtil.raycast(player, eye, eye.add(ray), player.getBoundingBox().stretch(ray).expand(1),
				entity -> entity instanceof VillagerEntity villager && villager.isAlive() && !dev.golfgti.crime.Captive.held(villager), reach * reach);
		return hit != null && hit.getEntity() instanceof VillagerEntity villager && player.canSee(villager) ? villager : null;
	}

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		for (ServerPlayerEntity player : world.getPlayers()) {
			double reach = reach(player);
			if (reach <= 0 || player.isSpectator() || !player.isAlive()) {
				continue;
			}
			VillagerEntity villager = aimedAt(player, reach);
			if (villager == null) {
				continue;
			}
			Hold hold = HELD.get(villager);
			if (hold == null) {
				if (now < LEFT_ALONE.getOrDefault(villager, 0L)) {
					continue;
				}
				hold = new Hold();
				hold.player = player.getUuid();
				hold.since = now;
				HELD.put(villager, hold);
				dev.golfgti.combat.Voice.cry(villager, dev.golfgti.combat.Voice.Cry.GASP, 1f, 100);
				if (villager.isSleeping()) {
					villager.wakeUp();
				}
				villager.setAttached(FEAR, player.getId());
				villager.playSound(SoundEvents.ENTITY_VILLAGER_HURT, 0.8f, villager.getSoundPitch() * 1.15f);
			} else if (!hold.player.equals(player.getUuid())) {
				continue;
			}
			hold.seenAt = now;
			if (!hold.menu && now - hold.since >= NERVE) {
				hold.menu = true;
				hold.menuUntil = now + MENU;
				ServerPlayNetworking.send(player, new OpenHoldupPayload(villager.getId(), may(villager, now)));
			}
		}
		if (HELD.isEmpty()) {
			return;
		}
		for (VillagerEntity villager : new ArrayList<>(HELD.keySet())) {
			if (villager.getWorld() == world) {
				keep(world, villager, HELD.get(villager), now);
			}
		}
	}

	private static void keep(ServerWorld world, VillagerEntity villager, Hold hold, long now) {
		if (!villager.isAlive() || villager.isRemoved()) {
			HELD.remove(villager);
			return;
		}
		PlayerEntity player = world.getPlayerByUuid(hold.player);
		if (hold.dieAt != 0) {
			if (now >= hold.dieAt) {
				HELD.remove(villager);
				villager.removeAttached(FEAR);
				villager.damage(player == null ? world.getDamageSources().generic() : world.getDamageSources().playerAttack(player), 1000f);
				if (villager.isDead()) {
					// A body is left, as by any other killing with these weapons
					dev.golfgti.entity.CorpseEntity.leave(villager, Vec3d.ZERO, 0.7f, 0f);
				}
				return;
			}
		} else if (player == null || !player.isAlive() || player.squaredDistanceTo(villager) > TOO_FAR
				|| now - hold.seenAt > PATIENCE && now > hold.menuUntil) {
			release(villager, now);
			return;
		}
		dev.golfgti.combat.Voice.cry(villager, dev.golfgti.combat.Voice.Cry.WHIMPER, 0.7f, 140);
		// Rooted to the spot, eyes on the weapon
		villager.getNavigation().stop();
		villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		villager.setVelocity(0, Math.min(villager.getVelocity().y, 0), 0);
		if (player != null) {
			float yaw = (float) (MathHelper.atan2(player.getZ() - villager.getZ(), player.getX() - villager.getX()) * (180 / Math.PI)) - 90f;
			villager.setYaw(yaw);
			villager.setBodyYaw(yaw);
			villager.setHeadYaw(yaw);
			villager.getLookControl().lookAt(player, 60f, 60f);
		}
	}

	private static int may(VillagerEntity villager, long now) {
		if (villager.isBaby()) {
			return 0;
		}
		return (now - villager.getAttachedOrElse(ROBBED, -PURSE_REFILLS) >= PURSE_REFILLS ? MAY_ROB : 0) | (villager.getAttachedOrElse(BARE, 0) != 0 ? 0 : MAY_STRIP);
	}

	/** The weapon is off it: the villager runs, and is not held up again until it has had the chance to. */
	/** Takes a villager out of the holdup: it has been tied up instead. */
	public static void dropHold(VillagerEntity villager) {
		HELD.remove(villager);
		villager.removeAttached(FEAR);
	}

	/** Takes a villager out of a holdup without a fright: it has been given an order instead. */
	static void yield(VillagerEntity villager, long now) {
		if (HELD.remove(villager) != null) {
			LEFT_ALONE.put(villager, now + 100);
		}
		villager.removeAttached(FEAR);
	}

	private static void release(VillagerEntity villager, long now) {
		HELD.remove(villager);
		villager.removeAttached(FEAR);
		LEFT_ALONE.put(villager, now + CALM);
		Trauma.frighten(villager);
	}

	private static void choose(ServerPlayerEntity player, int id, int action) {
		if (!(player.getWorld().getEntityById(id) instanceof VillagerEntity villager)) {
			return;
		}
		Hold hold = HELD.get(villager);
		if (hold == null || hold.dieAt != 0 || !player.getUuid().equals(hold.player) || !villager.isAlive() || player.squaredDistanceTo(villager) > TOO_FAR) {
			return;
		}
		ServerWorld world = player.getServerWorld();
		long now = world.getTime();
		int may = may(villager, now);
		switch (action) {
			case ROB -> {
				if ((may & MAY_ROB) == 0) {
					player.sendMessage(Text.translatable("message.golfgti.holdup_nothing", villager.getDisplayName()), true);
				} else {
					int emeralds = 1 + villager.getRandom().nextInt(3) + 2 * villager.getVillagerData().getLevel() + dev.golfgti.crime.Interrogate.holderTake(villager);
					villager.dropStack(new ItemStack(Items.EMERALD, emeralds));
					villager.setAttached(ROBBED, now);
					resent(world, player, villager);
					player.sendMessage(Text.translatable("message.golfgti.holdup_robbed", villager.getDisplayName(), emeralds), true);
				}
			}
			case STRIP -> {
				// Never a child, whatever a client asks
				if ((may & MAY_STRIP) != 0) {
					villager.setAttached(BARE, 1);
					villager.dropStack(new ItemStack(Items.LEATHER_CHESTPLATE));
					villager.dropStack(new ItemStack(Items.LEATHER_LEGGINGS));
					resent(world, player, villager);
					player.sendMessage(Text.translatable("message.golfgti.holdup_stripped", villager.getDisplayName()), true);
				}
			}
			case KILL -> {
				// A gun does it itself if it has a round in it; a moment later the villager is dead either way
				if (player.getMainHandStack().getItem() instanceof ShotgunItem) {
					ShotgunItem.trigger(player);
				}
				hold.dieAt = now + (player.getMainHandStack().getItem() instanceof ShotgunItem ? SHOT : 1);
				return;
			}
			default -> {
			}
		}
		release(villager, now);
	}

	/** The village hears of it, as it does of a villager struck. */
	private static void resent(ServerWorld world, ServerPlayerEntity player, VillagerEntity villager) {
		world.handleInteraction(EntityInteraction.VILLAGER_HURT, player, villager);
		Courtship.wronged(villager, player);
		villager.playSound(SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
	}
}
