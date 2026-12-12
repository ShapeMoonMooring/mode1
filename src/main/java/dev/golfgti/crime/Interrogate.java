package dev.golfgti.crime;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.Voice;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.entity.CorpseEntity;
import dev.golfgti.net.InterrogationChoicePayload;
import dev.golfgti.net.OpenInterrogationPayload;
import dev.golfgti.village.Person;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Getting something out of a villager tied to a chair. Each is asked by threat (a weapon in hand), beating, or, with a blade,
 * the loss of a finger, and answers as {@link Resolve} has it: it holds out, lies, tells, or passes out; beaten on past that
 * it dies and what it knew with it. What it gives up is a debt paid in emeralds, a cache it buried (put in the world when it is
 * told truly), or the name of someone else who holds the take.
 */
public final class Interrogate {
	public static final int THREATEN = 0, BEAT = 1, FINGER = 2, FREE = 3;
	public static final int MAY_THREATEN = 1, MAY_FINGER = 2;

	/** Packed {@link Resolve.State}, and the tick until which a villager is senseless. */
	public static final AttachmentType<Integer> QUIZ = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("quiz"));
	public static final AttachmentType<Long> OUT_UNTIL = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("quiz_out"));
	/** 1 on a villager that holds someone's take: robbing it yields more. */
	public static final AttachmentType<Integer> HOLDER = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).buildAndRegister(GolfGti.id("holder"));

	/** Emeralds more that a holder gives up when robbed. */
	private static final int HOLDER_TAKE = 8;
	private static final double REACH = 6;

	private Interrogate() {
	}

	public static void init() {
		PayloadTypeRegistry.playS2C().register(OpenInterrogationPayload.ID, OpenInterrogationPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(InterrogationChoicePayload.ID, InterrogationChoicePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(InterrogationChoicePayload.ID, (payload, context) -> choose(context.player(), payload.villager(), payload.action()));
	}

	/** What the held item allows. */
	private static boolean armed(ServerPlayerEntity player) {
		Item item = player.getMainHandStack().getItem();
		return item instanceof WeaponItem || item instanceof ShotgunItem;
	}

	private static boolean blade(ServerPlayerEntity player) {
		return player.getMainHandStack().getItem() instanceof WeaponItem;
	}

	/** Empty hand on a villager tied to a chair. */
	static void open(ServerPlayerEntity player, VillagerEntity villager) {
		ServerPlayNetworking.send(player, new OpenInterrogationPayload(villager.getId(), (armed(player) ? MAY_THREATEN : 0) | (blade(player) ? MAY_FINGER : 0)));
	}

	/** The extra a holder of someone's take gives when robbed; and it is spent. */
	public static int holderTake(VillagerEntity villager) {
		if (villager.getAttachedOrElse(HOLDER, 0) == 0) {
			return 0;
		}
		villager.removeAttached(HOLDER);
		return HOLDER_TAKE;
	}

	private static String variant(String base, ServerWorld world) {
		return base + (1 + world.random.nextInt(3));
	}

	private static void choose(ServerPlayerEntity player, int id, int action) {
		if (!(player.getWorld().getEntityById(id) instanceof VillagerEntity villager) || !villager.isAlive() || villager.isBaby() || player.squaredDistanceTo(villager) > REACH * REACH
				|| Captive.state(villager) != Restraint.CHAIR) {
			return;
		}
		ServerWorld world = player.getServerWorld();
		if (action == FREE) {
			Captive.release(villager, player);
			player.sendMessage(Text.translatable("golfgti.msg.untied"), true);
			return;
		}
		Resolve.Method method;
		switch (action) {
			case THREATEN -> method = Resolve.Method.THREAT;
			case BEAT -> method = Resolve.Method.BEAT;
			case FINGER -> {
				if (!blade(player)) {
					player.sendMessage(Text.translatable("golfgti.msg.quiz.need_blade"), true);
					return;
				}
				method = Resolve.Method.FINGER;
			}
			default -> {
				return;
			}
		}
		long now = world.getTime();
		boolean threatArmed = method == Resolve.Method.THREAT && armed(player);
		if (method == Resolve.Method.THREAT && !threatArmed) {
			player.sendMessage(Text.translatable("golfgti.msg.quiz.unarmed"), true);
		}
		Trauma.mark(villager, Trauma.KNEEL, false);
		Resolve.State before = Resolve.State.unpack(villager.getAttachedOrElse(QUIZ, 0));
		long outUntil = villager.getAttachedOrElse(OUT_UNTIL, 0L);
		int bits = Person.bits(villager);
		Resolve.Step step = Resolve.step(before, method, bits, threatArmed, villager.getHealth() / villager.getMaxHealth(), now, outUntil);
		villager.setAttached(QUIZ, step.state().pack());
		Dread.witnessed(world, player, villager.getPos(), Fear.Act.TORTURE, villager);
		if (step.harm() > 0f) {
			world.playSound(null, villager.getX(), villager.getY() + 1, villager.getZ(), GolfGti.MELEE_BLUNT, SoundCategory.PLAYERS, 0.8f, 0.9f + world.random.nextFloat() * 0.2f);
			villager.damage(world.getDamageSources().playerAttack(player), step.harm());
			if (!villager.isAlive()) {
				if (villager.isDead()) {
					CorpseEntity.leave(villager, Vec3d.ZERO, 0.7f, 0f);
				}
				player.sendMessage(Text.translatable("golfgti.msg.quiz.died"), false);
				return;
			}
		}
		if (method == Resolve.Method.FINGER && Scars.loseFinger(villager)) {
			Voice.cry(villager, Voice.Cry.AGONY, 1f, 0);
		}
		switch (step.outcome()) {
			case HOLDS -> player.sendMessage(Text.translatable(variant("golfgti.msg.quiz.holds.", world)), true);
			case PASSES_OUT -> {
				villager.setAttached(OUT_UNTIL, now + Resolve.passOutTicks(bits));
				Trauma.mark(villager, Trauma.KNEEL, true);
				Voice.cry(villager, Voice.Cry.GASP, 1f, 0);
				player.sendMessage(Text.translatable("golfgti.msg.quiz.out"), true);
			}
			case NOTHING_MORE -> player.sendMessage(Text.translatable(now < outUntil ? "golfgti.msg.quiz.senseless" : "golfgti.msg.quiz.nothing"), true);
			case LIES -> reveal(world, player, villager, false);
			case TELLS -> reveal(world, player, villager, true);
		}
	}

	private static String profession(VillagerEntity villager) {
		return "entity.minecraft.villager." + Registries.VILLAGER_PROFESSION.getId(villager.getVillagerData().getProfession()).getPath();
	}

	/** What is given up: true when the answer is true. */
	private static void reveal(ServerWorld world, ServerPlayerEntity player, VillagerEntity villager, boolean truth) {
		int bits = Person.bits(villager);
		Resolve.Kind kind = Resolve.kind(bits);
		if (kind == Resolve.Kind.NAME) {
			VillagerEntity other = other(world, villager, truth);
			if (other != null) {
				if (truth) {
					other.setAttached(HOLDER, 1);
				}
				player.sendMessage(Text.translatable("golfgti.msg.quiz.name", Text.translatable(profession(other)), other.getBlockX(), other.getBlockZ()), false);
				return;
			}
			kind = Resolve.Kind.DEBT;
		}
		if (kind == Resolve.Kind.DEBT && truth) {
			int owed = Resolve.debt(villager.getVillagerData().getLevel(), bits);
			world.spawnEntity(new ItemEntity(world, villager.getX(), villager.getY() + 0.5, villager.getZ(), new ItemStack(Items.EMERALD, owed)));
			player.sendMessage(Text.translatable("golfgti.msg.quiz.debt", owed), false);
			return;
		}
		int[] off = Resolve.offset(bits, truth ? 1 : 2);
		BlockPos at = villager.getBlockPos().add(off[0], 0, off[1]);
		int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
		BlockPos spot = new BlockPos(at.getX(), y, at.getZ());
		if (truth) {
			BlockPos below = spot.down();
			boolean soft = world.getBlockState(below).isIn(BlockTags.DIRT) || world.getBlockState(below).isIn(BlockTags.SAND);
			spot = soft ? below : spot;
			world.setBlockState(spot, Crime.STASH.getDefaultState());
		}
		player.sendMessage(Text.translatable("golfgti.msg.quiz.stash", spot.getX(), spot.getY(), spot.getZ()), false);
	}

	/** Another grown villager nearby: the nearest for a true name, the farthest of those near for a false one. */
	private static VillagerEntity other(ServerWorld world, VillagerEntity villager, boolean nearest) {
		VillagerEntity best = null;
		for (VillagerEntity each : world.getEntitiesByClass(VillagerEntity.class, new Box(villager.getBlockPos()).expand(48), e -> e != villager && e.isAlive() && !e.isBaby() && !Captive.held(e))) {
			if (best == null || (each.squaredDistanceTo(villager) < best.squaredDistanceTo(villager)) == nearest) {
				best = each;
			}
		}
		return best;
	}
}
