package dev.golfgti.village;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.serialization.Codec;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.WeaponItem;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Performing on the club's stage for tips. {@code /stage start} on the stage begins a set; grown patrons who are not shocked
 * gather before it and tip for what the player does: a spin, a hop, a sway, a strut, a garment taken off with {@code /stage strip}
 * (the armour, a piece at a time, and last the skin), and a show of arousal. Patrons call out requests; answered in time they
 * pay a bonus and ignored they cost nothing. The pay is emeralds. The set ends with {@code /stage stop}, by leaving the stage,
 * by anything that engages the player otherwise, and by logging out. Only the stage of the club, not a window.
 */
public final class Performing {
	/** How well known the player is among the patrons, 0 to 100: it raises tips. */
	public static final AttachmentType<Integer> REPUTATION = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath()
			.buildAndRegister(GolfGti.id("stage_reputation"));

	private static final double RANGE = 20;
	private static final int GATHER = 100, SAMPLE = 5, LEAVE = 120;
	private static final EquipmentSlot[] ORDER = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.FEET};

	private static final class Show {
		final ServerPlayerEntity player;
		final Vec3d home;
		final Vec3d facing;
		final long[] lastAt = new long[Showtime.KINDS];
		final List<VillagerEntity> audience = new ArrayList<>();
		long start;
		long lastPayout;
		int points;
		int earned;
		int answered;
		int watching;
		int asked = -1;
		long askedAt;
		long nextAsk;
		float yaw;
		float turned;
		boolean ground = true;
		boolean sneaked;
		int sways;
		long swayAt;
		int armour;
		boolean bare;
		int away;
		boolean stripped;

		Show(ServerPlayerEntity player, Vec3d home, Vec3d facing) {
			this.player = player;
			this.home = home;
			this.facing = facing;
		}
	}

	private static final Map<ServerPlayerEntity, Show> SHOWS = new IdentityHashMap<>();

	private Performing() {
	}

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(Performing::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Show show = SHOWS.get(handler.player);
			if (show != null) {
				end(show, false);
			}
		});
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		LiteralArgumentBuilder<ServerCommandSource> stage = CommandManager.literal("stage");
		stage.then(CommandManager.literal("start").executes(context -> {
			begin(context.getSource().getPlayerOrThrow());
			return 1;
		}));
		stage.then(CommandManager.literal("stop").executes(context -> {
			Show show = SHOWS.get(context.getSource().getPlayerOrThrow());
			if (show != null) {
				end(show, true);
			}
			return 1;
		}));
		stage.then(CommandManager.literal("strip").executes(context -> {
			strip(context.getSource().getPlayerOrThrow());
			return 1;
		}));
		stage.then(CommandManager.literal("status").executes(context -> {
			status(context.getSource().getPlayerOrThrow());
			return 1;
		}));
		dispatcher.register(stage);
	}

	public static int reputation(ServerPlayerEntity player) {
		return player.getAttachedOrElse(REPUTATION, 0);
	}

	/** The nearest stage curtain to a player standing on the stage's own floor, or null. */
	private static BlockPos curtain(ServerWorld world, ServerPlayerEntity player) {
		if (!world.getBlockState(player.getBlockPos().down()).isOf(Blocks.PURPUR_BLOCK)) {
			return null;
		}
		return BlockPos.findClosest(player.getBlockPos(), 6, 3, pos -> world.getBlockState(pos).isOf(Club.STAGE_CURTAIN)).orElse(null);
	}

	private static void begin(ServerPlayerEntity player) {
		ServerWorld world = player.getServerWorld();
		if (SHOWS.containsKey(player)) {
			player.sendMessage(Text.translatable("message.golfgti.stage_already"), true);
			return;
		}
		Item held = player.getMainHandStack().getItem();
		BlockPos curtain = curtain(world, player);
		if (!Showtime.mayBegin(world.getGameRules().getBoolean(Village.ADULT_RULE), curtain != null, held instanceof ShotgunItem || held instanceof WeaponItem,
				Intimacy.busy(player) || Play.playing(player), player.isSpectator())) {
			player.sendMessage(Text.translatable(curtain == null ? "message.golfgti.stage_not_here" : "message.golfgti.stage_busy"), true);
			return;
		}
		Vec3d pos = player.getPos();
		Vec3d out = new Vec3d(pos.x - (curtain.getX() + 0.5), 0, pos.z - (curtain.getZ() + 0.5));
		Show show = new Show(player, pos, out.lengthSquared() < 0.01 ? new Vec3d(-1, 0, 0) : out.normalize());
		show.start = world.getTime();
		show.lastPayout = show.start;
		show.nextAsk = show.start + 300;
		show.yaw = player.getYaw();
		show.armour = armour(player);
		show.bare = Intimacy.undressed(player);
		SHOWS.put(player, show);
		player.sendMessage(Text.translatable("message.golfgti.stage_start", reputation(player)), false);
		gather(world, show);
	}

	private static int armour(ServerPlayerEntity player) {
		int worn = 0;
		for (EquipmentSlot slot : ORDER) {
			worn += player.getEquippedStack(slot).isEmpty() ? 0 : 1;
		}
		return worn;
	}

	/** Takes off the next garment: a piece of armour, and when there is none the skin is bared. Only in a set. */
	private static void strip(ServerPlayerEntity player) {
		Show show = SHOWS.get(player);
		if (show == null) {
			player.sendMessage(Text.translatable("message.golfgti.stage_no_set"), true);
			return;
		}
		for (EquipmentSlot slot : ORDER) {
			ItemStack worn = player.getEquippedStack(slot);
			if (!worn.isEmpty()) {
				player.getInventory().offerOrDrop(worn.copy());
				player.equipStack(slot, ItemStack.EMPTY);
				player.sendMessage(Text.translatable("message.golfgti.stage_off_armour"), true);
				return;
			}
		}
		if (!Intimacy.undressed(player)) {
			Intimacy.undressPlayer(player);
			show.stripped = true;
			player.sendMessage(Text.translatable("message.golfgti.stage_off_bare"), true);
		} else {
			player.sendMessage(Text.translatable("message.golfgti.stage_nothing_left"), true);
		}
	}

	private static void status(ServerPlayerEntity player) {
		Show show = SHOWS.get(player);
		player.sendMessage(Text.translatable("message.golfgti.stage_status", reputation(player), show == null ? 0 : show.watching, show == null ? 0 : show.earned), false);
	}

	// ---------------------------------------------------------------- the audience

	/** Grown patrons who are not shocked come to the front of the stage, and those who can see the player are counted. */
	private static void gather(ServerWorld world, Show show) {
		show.audience.clear();
		show.watching = 0;
		Vec3d eye = show.player.getEyePos();
		Vec3d spot = show.home.add(show.facing.multiply(3.5));
		List<VillagerEntity> near = world.getEntitiesByClass(VillagerEntity.class, new Box(show.home, show.home).expand(RANGE), each -> Showtime.watches(
				Onlookers.eligible(each.isBaby(), each.isAlive(), Intimacy.busy(each), Holdup.cowed(each), each.isSleeping(), each.hasCustomer()), Onlookers.temperament(Person.bits(each))));
		near.sort((a, b) -> Double.compare(a.squaredDistanceTo(show.home), b.squaredDistanceTo(show.home)));
		for (VillagerEntity villager : near) {
			if (show.audience.size() >= Showtime.MAX_AUDIENCE) {
				break;
			}
			show.audience.add(villager);
			double off = (show.audience.size() - 1) % 4 * 0.9 - 1.3;
			Vec3d stand = spot.add(-show.facing.z * off, 0, show.facing.x * off);
			if (villager.squaredDistanceTo(stand) > 4.0) {
				villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(stand, 0.6f, 1));
			}
			if (villager.squaredDistanceTo(show.home) < 11 * 11 && Onlookers.sees(world, villager.getEyePos(), eye)) {
				show.watching++;
				villager.getLookControl().lookAt(show.player, 30f, 30f);
			}
		}
	}

	// ---------------------------------------------------------------- the set

	private static void tick(ServerWorld world) {
		if (SHOWS.isEmpty()) {
			return;
		}
		long now = world.getTime();
		for (Show show : new ArrayList<>(SHOWS.values())) {
			if (show.player.getWorld() != world) {
				continue;
			}
			ServerPlayerEntity player = show.player;
			if (!player.isAlive() || player.isRemoved() || player.isSpectator() || Intimacy.busy(player) || Play.playing(player)
					|| !world.getGameRules().getBoolean(Village.ADULT_RULE)) {
				end(show, false);
				continue;
			}
			if (now % SAMPLE == 0) {
				sample(show, now);
			}
			if (now % GATHER == 0) {
				gather(world, show);
			}
			if (now % 20 == 0) {
				show.away = player.getPos().squaredDistanceTo(show.home) > 36 ? show.away + 20 : 0;
				if (show.away >= LEAVE) {
					end(show, true);
					continue;
				}
			}
			if (now - show.lastPayout >= Showtime.EVERY) {
				pay(show, now);
			}
			requests(world, show, now);
		}
	}

	/** What the player did these last ticks, as moves: a turn, a hop, a sway of the knees, a stride, a garment, bare skin, arousal. */
	private static void sample(Show show, long now) {
		ServerPlayerEntity player = show.player;
		float yaw = player.getYaw();
		show.turned += Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(yaw - show.yaw));
		show.yaw = yaw;
		if (now % 40 == 0) {
			if (show.turned >= 300f) {
				done(show, Showtime.SPIN, now);
			}
			show.turned = 0f;
		}
		boolean ground = player.isOnGround();
		if (show.ground && !ground && player.getVelocity().y > 0.2) {
			done(show, Showtime.POP, now);
		}
		show.ground = ground;
		boolean sneaking = player.isSneaking();
		if (sneaking && !show.sneaked) {
			show.sways = now - show.swayAt > 40 ? 1 : show.sways + 1;
			show.swayAt = now;
			if (show.sways >= 2) {
				show.sways = 0;
				done(show, Showtime.SWAY, now);
			}
		}
		show.sneaked = sneaking;
		if (player.isSprinting() && now % 60 == 0) {
			done(show, Showtime.STRUT, now);
		}
		int armour = armour(player);
		if (armour < show.armour) {
			done(show, Showtime.GARMENT, now);
		}
		show.armour = armour;
		boolean bare = Intimacy.undressed(player);
		if (bare && !show.bare) {
			done(show, Showtime.BARE, now);
		}
		show.bare = bare;
		if (bare && show.watching > 0 && now % 40 == 0) {
			Arousal.add(player, 1);
		}
		if (bare && Arousal.arousal(player) >= Showtime.SHOW_AROUSAL && now % 100 == 0) {
			done(show, Showtime.SHOW, now);
		}
	}

	/** One thing done: it earns its points, and answers a request that is open and in time. */
	private static void done(Show show, int kind, long now) {
		show.points += Showtime.points(kind, now - show.lastAt[kind]);
		show.lastAt[kind] = now;
		if (show.asked >= 0 && Showtime.answers(show.asked, kind) && Showtime.inTime(show.askedAt, now)) {
			int bonus = Showtime.bonus(reputation(show.player));
			show.asked = -1;
			show.answered++;
			show.earned += bonus;
			show.player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, bonus));
			show.player.sendMessage(Text.translatable("message.golfgti.stage_bonus", bonus), false);
			show.player.getWorld().playSound(null, show.player.getX(), show.player.getY(), show.player.getZ(), Club.TIP, SoundCategory.PLAYERS, 0.8f, 1.0f);
		}
	}

	private static void pay(Show show, long now) {
		show.lastPayout = now;
		int tip = Showtime.payout(show.points, show.watching, reputation(show.player));
		show.points = 0;
		if (tip <= 0) {
			return;
		}
		show.earned += tip;
		show.player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, tip));
		show.player.sendMessage(Text.translatable("message.golfgti.stage_tip", tip), true);
		show.player.getWorld().playSound(null, show.player.getX(), show.player.getY(), show.player.getZ(), Club.TIP, SoundCategory.PLAYERS, 0.6f, 1.0f);
	}

	/** A patron calls out a request now and then; one left unanswered lapses with nothing lost. */
	private static void requests(ServerWorld world, Show show, long now) {
		if (show.asked >= 0 && !Showtime.inTime(show.askedAt, now)) {
			show.asked = -1;
			show.player.sendMessage(Text.translatable("message.golfgti.stage_missed"), true);
		}
		if (show.asked >= 0 || now < show.nextAsk || show.watching == 0 || show.audience.isEmpty()) {
			return;
		}
		List<VillagerEntity> tippers = new ArrayList<>();
		for (VillagerEntity each : show.audience) {
			if (each.isAlive() && Showtime.tips(Onlookers.temperament(Person.bits(each)), Person.bits(each))) {
				tippers.add(each);
			}
		}
		show.nextAsk = now + 400 + show.player.getRandom().nextInt(400);
		if (tippers.isEmpty()) {
			return;
		}
		VillagerEntity who = tippers.get(show.player.getRandom().nextInt(tippers.size()));
		boolean garments = show.armour > 0 || !Intimacy.undressed(show.player);
		show.asked = Showtime.request(show.player.getRandom().nextInt(), garments);
		show.askedAt = now;
		show.player.sendMessage(Text.translatable("message.golfgti.stage_request_" + show.asked, who.getDisplayName()), false);
	}

	private static void end(Show show, boolean announce) {
		SHOWS.remove(show.player, show);
		ServerPlayerEntity player = show.player;
		if (show.stripped) {
			Intimacy.dressPlayer(player);
		}
		if (!player.isRemoved()) {
			pay(show, Long.MAX_VALUE / 2);
		}
		int before = reputation(player);
		int after = Showtime.reputationAfter(before, show.earned, show.answered);
		if (after != before) {
			player.setAttached(REPUTATION, after);
		}
		if (announce && !player.isRemoved()) {
			player.sendMessage(Text.translatable("message.golfgti.stage_end", show.earned, show.answered, after), false);
		}
	}
}
