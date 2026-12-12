package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import dev.golfgti.combat.Voice;
import dev.golfgti.crime.Captive;
import dev.golfgti.crime.Dread;
import dev.golfgti.crime.Fear;
import dev.golfgti.crime.Resolve;
import dev.golfgti.net.DirectPayload;
import dev.golfgti.net.DirectStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.brain.Activity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Items;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.RaycastContext;

/**
 * Pointing a villager where to go. The directing key (see {@code DirectClient}) selects the villager under the crosshair or,
 * with villagers selected, sends them to the block aimed at to stand, sit, lie, kneel, follow or be released. Who obeys and why,
 * and every ending, is {@link Directing}; this is the world side: the raycasts, the places, the walking by the villager's own
 * brain and navigation, and what is kept. A directed villager is in {@link #LIVE}, a small map, so nothing scans all villagers.
 * One obeying out of fear counts as {@link #coerced coerced}, which {@link Holdup#cowed} reports to every scene, courtship and play.
 */
public final class Direct {
	/** The order as {@link Directing.Order#encode} writes it. */
	public static final AttachmentType<String> ORDER = AttachmentRegistry.<String>builder().persistent(Codec.STRING).buildAndRegister(GolfGti.id("directed"));
	/** The world time until which a villager that obeyed out of fear still counts as coerced. */
	public static final AttachmentType<Long> COOL = AttachmentRegistry.<Long>builder().persistent(Codec.LONG).buildAndRegister(GolfGti.id("direct_cool"));
	/** The {@link Directing} mode a villager holds its place in: sit, lie or kneel; absent for standing. */
	public static final AttachmentType<Integer> POSTURE = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("posture"));

	private static final int LINES = 3;
	private static final int SELECT_EVERY = 4;
	private static final double MENACE = 20;
	private static final int ROOM = 5;

	private static final class Run {
		Directing.Order order;
		boolean arrived;
		long ownerSeen;
		long farSince;
		long threatGoneSince;
		boolean threat = true;
		long best;
		double bestDist;
		long nextPath;
		float health;
	}

	private static final class Selection {
		final Set<UUID> ids = new LinkedHashSet<>();
		int mode = Directing.STAND;
		long last;
	}

	private record Place(Vec3d at, float yaw) {
	}

	private static final Map<VillagerEntity, Run> LIVE = new WeakHashMap<>();
	private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();

	private Direct() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(DirectPayload.ID, DirectPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DirectStatePayload.ID, DirectStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DirectPayload.ID, (payload, context) -> handle(context.player(), payload.action()));
		ServerTickEvents.END_WORLD_TICK.register(Direct::tick);
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager && villager.hasAttached(ORDER)) {
				adopt(villager, world);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager) {
				LIVE.remove(villager);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SELECTIONS.remove(handler.getPlayer().getUuid()));
	}

	// ---------------------------------------------------------------- what the rest of the mod asks

	public static boolean ordered(Entity entity) {
		return entity instanceof VillagerEntity villager && LIVE.containsKey(villager);
	}

	/** Obeying out of fear now, or not long ago: free for nothing that is intimate, and never a partner. */
	public static boolean coerced(Entity entity) {
		long until = entity.getAttachedOrElse(COOL, 0L);
		Run run = entity instanceof VillagerEntity villager ? LIVE.get(villager) : null;
		return Directing.coerced(run == null ? Directing.Route.NONE : run.order.route(), entity.getWorld().getTime(), until);
	}

	/** Lets an order go, as when the villager is tied up. */
	public static void free(VillagerEntity villager) {
		Run run = LIVE.get(villager);
		if (run != null && villager.getWorld() instanceof ServerWorld world) {
			end(world, villager, run, Directing.Release.NONE, null);
		}
	}

	// ---------------------------------------------------------------- keys

	private static void handle(ServerPlayerEntity player, int action) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		long now = player.getServerWorld().getTime();
		Selection sel = SELECTIONS.computeIfAbsent(player.getUuid(), id -> new Selection());
		if (now - sel.last < SELECT_EVERY) {
			return;
		}
		sel.last = now;
		switch (action) {
			case DirectPayload.CYCLE -> {
				sel.mode = Directing.next(sel.mode);
				sync(player, sel);
			}
			case DirectPayload.CLEAR -> {
				sel.ids.clear();
				player.sendMessage(Text.translatable("golfgti.direct.cleared"), true);
				sync(player, sel);
			}
			case DirectPayload.PRESS -> press(player, sel);
			default -> {
			}
		}
	}

	private static void press(ServerPlayerEntity player, Selection sel) {
		ServerWorld world = player.getServerWorld();
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVec(1f);
		BlockHitResult block = world.raycast(new RaycastContext(eye, eye.add(look.multiply(Directing.TARGET_RANGE)), RaycastContext.ShapeType.OUTLINE,
				RaycastContext.FluidHandling.NONE, player));
		double blockDistance = block.getType() == HitResult.Type.MISS ? Directing.TARGET_RANGE : eye.distanceTo(block.getPos());
		double reach = Math.min(Directing.SELECT_RANGE, blockDistance);
		Vec3d ray = look.multiply(reach);
		EntityHitResult hit = ProjectileUtil.raycast(player, eye, eye.add(ray), player.getBoundingBox().stretch(ray).expand(1),
				entity -> entity instanceof VillagerEntity villager && villager.isAlive(), reach * reach);
		if (hit != null && hit.getEntity() instanceof VillagerEntity villager) {
			select(player, sel, villager);
			return;
		}
		prune(world, sel);
		if (sel.ids.isEmpty()) {
			player.sendMessage(Text.translatable("golfgti.direct.none"), true);
			return;
		}
		if (!Directing.placeless(sel.mode) && block.getType() != HitResult.Type.BLOCK) {
			player.sendMessage(Text.translatable("golfgti.direct.no_target"), true);
			return;
		}
		send(player, sel, block);
	}

	private static void select(ServerPlayerEntity player, Selection sel, VillagerEntity villager) {
		if (villager.isBaby()) {
			player.sendMessage(Text.translatable("golfgti.direct.child"), true);
			return;
		}
		if (!player.canSee(villager)) {
			return;
		}
		UUID id = villager.getUuid();
		if (sel.ids.contains(id)) {
			if (player.isSneaking()) {
				sel.ids.remove(id);
				player.sendMessage(Text.translatable("golfgti.direct.deselected", villager.getDisplayName()), true);
				sync(player, sel);
			} else {
				player.sendMessage(Text.translatable("golfgti.direct.already", villager.getDisplayName()), true);
			}
			return;
		}
		if (player.isSneaking()) {
			return;
		}
		if (sel.ids.size() >= Directing.MOST_SELECTED) {
			player.sendMessage(Text.translatable("golfgti.direct.full", Directing.MOST_SELECTED), true);
			return;
		}
		sel.ids.add(id);
		player.sendMessage(Text.translatable("golfgti.direct.selected", villager.getDisplayName(), sel.ids.size()), true);
		sync(player, sel);
	}

	/** Drops what is gone, dead, or a child from the selection. */
	private static void prune(ServerWorld world, Selection sel) {
		sel.ids.removeIf(id -> !(world.getEntity(id) instanceof VillagerEntity villager) || !villager.isAlive() || villager.isBaby());
	}

	private static void sync(ServerPlayerEntity player, Selection sel) {
		List<Integer> ids = new ArrayList<>();
		for (UUID id : sel.ids) {
			Entity entity = player.getServerWorld().getEntity(id);
			if (entity != null) {
				ids.add(entity.getId());
			}
		}
		ServerPlayNetworking.send(player, new DirectStatePayload(sel.mode, ids));
	}

	// ---------------------------------------------------------------- sending them

	private static void send(ServerPlayerEntity player, Selection sel, BlockHitResult block) {
		ServerWorld world = player.getServerWorld();
		long now = world.getTime();
		int mode = sel.mode;
		List<VillagerEntity> group = new ArrayList<>();
		for (UUID id : sel.ids) {
			if (world.getEntity(id) instanceof VillagerEntity villager && villager.squaredDistanceTo(player) < 64.0 * 64.0) {
				group.add(villager);
			}
		}
		if (mode == Directing.RELEASE) {
			int freed = 0;
			for (VillagerEntity villager : group) {
				if (LIVE.containsKey(villager)) {
					free(villager);
					freed++;
				}
			}
			sel.ids.clear();
			player.sendMessage(Text.translatable(freed > 0 ? "golfgti.direct.released" : "golfgti.direct.nobody_ordered", freed), true);
			sync(player, sel);
			return;
		}
		int emeralds = player.isCreative() ? Integer.MAX_VALUE : count(player);
		int day = (int) (world.getTimeOfDay() / 24000L);
		List<VillagerEntity> accepted = new ArrayList<>();
		List<Directing.Route> routes = new ArrayList<>();
		boolean frightened = false;
		for (VillagerEntity villager : group) {
			Directing.Facts facts = facts(player, villager, day, emeralds);
			Directing.Verdict verdict = Directing.judge(facts, mode, villager.getRandom().nextInt(100));
			if (!verdict.ok()) {
				reply(player, villager, verdict.reply());
				continue;
			}
			if (verdict.cost() > 0) {
				emeralds -= verdict.cost();
				pay(player, verdict.cost());
			}
			accepted.add(villager);
			routes.add(verdict.route());
			frightened |= verdict.route() == Directing.Route.FEAR;
		}
		if (accepted.isEmpty()) {
			return;
		}
		List<Place> places = Directing.placeless(mode) ? List.of() : placesFor(world, block, mode, accepted.size(), player);
		if (!Directing.placeless(mode) && places.isEmpty()) {
			player.sendMessage(Text.translatable("golfgti.direct.no_room"), true);
			return;
		}
		boolean[] taken = new boolean[places.size()];
		for (int i = 0; i < accepted.size(); i++) {
			VillagerEntity villager = accepted.get(i);
			Place place = null;
			if (!places.isEmpty()) {
				int pick = nearestFree(places, taken, villager);
				taken[pick] = true;
				place = places.get(pick);
			}
			order(player, villager, mode, routes.get(i), place, now);
		}
		VillagerEntity first = accepted.get(0);
		player.sendMessage(Text.translatable("golfgti.direct.ok_" + mode + (accepted.size() > 1 ? "_many" : ""), first.getDisplayName(), accepted.size()), true);
		Set<Directing.Route> said = new java.util.HashSet<>();
		for (int i = 0; i < accepted.size(); i++) {
			if (said.add(routes.get(i))) {
				VillagerEntity villager = accepted.get(i);
				player.sendMessage(Text.translatable("golfgti.direct.comply_" + routes.get(i).name().toLowerCase(java.util.Locale.ROOT) + "_" + villager.getRandom().nextInt(LINES),
						villager.getDisplayName()), false);
			}
		}
		if (frightened) {
			// Ordering people about at the point of a weapon is something the village sees
			Dread.witnessed(world, player, player.getPos(), Fear.Act.COMMAND, null);
		}
		sync(player, sel);
	}

	private static Directing.Facts facts(ServerPlayerEntity player, VillagerEntity villager, int day, int emeralds) {
		int bits = Person.bits(villager);
		Memory memory = Will.memory(villager, player);
		boolean armed = Holdup.reach(player) > 0 && villager.squaredDistanceTo(player) <= MENACE * MENACE && player.canSee(villager);
		boolean working = villager.hasCustomer() || Village.isDealer(villager) || (villager.getVillagerData().getProfession() != VillagerProfession.NONE
				&& villager.getVillagerData().getProfession() != VillagerProfession.NITWIT && villager.getBrain().hasActivity(Activity.WORK));
		boolean busy = Intimacy.busy(villager) || FightBack.fighting(villager) || villager.hasVehicle() || !villager.getAttachedOrElse(Play.LEASH, "").isEmpty();
		return new Directing.Facts(villager.isBaby(), villager.isAlive(), villager.isSleeping(), working, busy, Captive.held(villager), Will.level(villager, player),
				Play.trust(villager, player), Courtship.liking(villager, player), memory.hurtAt(day), Resolve.courage(bits), bits, Consent.trait(bits), armed,
				Dread.effective(player.getServer(), player.getUuid(), villager.getBlockPos()), emeralds);
	}

	private static int count(ServerPlayerEntity player) {
		int total = 0;
		for (int i = 0; i < player.getInventory().size(); i++) {
			if (player.getInventory().getStack(i).isOf(Items.EMERALD)) {
				total += player.getInventory().getStack(i).getCount();
			}
		}
		return total;
	}

	private static void pay(ServerPlayerEntity player, int price) {
		if (player.isCreative()) {
			return;
		}
		int left = price;
		for (int i = 0; i < player.getInventory().size() && left > 0; i++) {
			if (player.getInventory().getStack(i).isOf(Items.EMERALD)) {
				left -= player.getInventory().removeStack(i, left).getCount();
			}
		}
	}

	private static int nearestFree(List<Place> places, boolean[] taken, VillagerEntity villager) {
		int pick = -1;
		double best = Double.MAX_VALUE;
		for (int i = 0; i < places.size(); i++) {
			double d = taken[i] ? Double.MAX_VALUE : places.get(i).at().squaredDistanceTo(villager.getPos());
			if (pick < 0 || d < best) {
				pick = i;
				best = d;
			}
		}
		return pick;
	}

	/** What a villager says to the player's instruction that it will not, or cannot, follow. */
	private static void reply(ServerPlayerEntity player, VillagerEntity villager, Directing.Reply reply) {
		Text name = villager.getDisplayName();
		String key = switch (reply) {
			case BABY -> "golfgti.direct.child";
			case CAPTIVE -> "golfgti.direct.captive";
			case ASLEEP -> "golfgti.direct.asleep";
			case SHOP -> "golfgti.direct.at_work";
			case BUSY -> "golfgti.direct.busy";
			default -> "golfgti.direct.say_" + reply.name().toLowerCase(java.util.Locale.ROOT) + "_" + villager.getRandom().nextInt(LINES);
		};
		player.sendMessage(Text.translatable(key, name), false);
		switch (reply) {
			case DEFY_RUN -> {
				Trauma.frighten(villager);
				Voice.cry(villager, Voice.Cry.FRIGHT, 1f, 60);
			}
			case DEFY_HELP -> {
				Voice.cry(villager, Voice.Cry.FRIGHT, 1f, 60);
				FightBack.summon(player.getServerWorld(), villager, player);
			}
			case DEFY_REFUSE, REFUSE_STRANGER, REFUSE_BIG, REFUSE_HURT, NEEDS_PAYMENT -> {
				villager.setHeadRollingTimeLeft(40);
				villager.playSound(net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_NO, 1f, villager.getSoundPitch());
			}
			default -> {
			}
		}
	}

	// ---------------------------------------------------------------- where they go

	private static List<Place> placesFor(ServerWorld world, BlockHitResult hit, int mode, int count, ServerPlayerEntity player) {
		BlockPos around = hit.getSide() == Direction.UP || hit.getSide() == Direction.DOWN ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
		List<Place> places = new ArrayList<>();
		if (mode == Directing.LIE) {
			places.addAll(beds(world, hit.getBlockPos(), count, player));
		}
		int left = count - places.size();
		if (left > 0) {
			float yaw = player.getYaw() + 180f;
			List<int[]> cells = Directing.spread(left, ROOM, (dx, dz) -> floor(world, around.getX() + dx, around.getY(), around.getZ() + dz) != null
					&& !bedAt(places, around.getX() + dx, around.getZ() + dz));
			for (int[] cell : cells) {
				Vec3d at = floor(world, around.getX() + cell[0], around.getY(), around.getZ() + cell[1]);
				places.add(new Place(at, yaw));
			}
		}
		return places;
	}

	private static boolean bedAt(List<Place> places, int x, int z) {
		for (Place place : places) {
			if (MathHelper.floor(place.at().x) == x && MathHelper.floor(place.at().z) == z) {
				return true;
			}
		}
		return false;
	}

	/** Beds near the target, nearest first: a body lies in the middle of one, along it. */
	private static List<Place> beds(ServerWorld world, BlockPos target, int count, ServerPlayerEntity player) {
		List<Place> found = new ArrayList<>();
		for (BlockPos pos : BlockPos.iterateOutwards(target, 4, 2, 4)) {
			BlockState state = world.getBlockState(pos);
			if (state.getBlock() instanceof BedBlock && state.get(BedBlock.PART) == BedPart.HEAD) {
				Direction facing = state.get(BedBlock.FACING);
				Vec3d head = Vec3d.ofCenter(pos);
				Vec3d foot = head.add(-facing.getOffsetX(), 0, -facing.getOffsetZ());
				Vec3d mid = head.add(foot).multiply(0.5);
				found.add(new Place(new Vec3d(mid.x, pos.getY() + 0.5625, mid.z), facing.asRotation()));
				if (found.size() >= count) {
					break;
				}
			}
		}
		return found;
	}

	/** Where feet stand on the first floor from one block above down to three below this cell, with room for a body; null if none. */
	private static Vec3d floor(ServerWorld world, int x, int y, int z) {
		for (int dy = 1; dy >= -3; dy--) {
			BlockPos pos = new BlockPos(x, y + dy, z);
			BlockState state = world.getBlockState(pos);
			if (state.getCollisionShape(world, pos).isEmpty()) {
				continue;
			}
			double top = state.getCollisionShape(world, pos).getMax(Direction.Axis.Y);
			if (top > 1.0 || !world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()
					|| !world.getBlockState(pos.up(2)).getCollisionShape(world, pos.up(2)).isEmpty() || !world.getFluidState(pos.up()).isEmpty()) {
				return null;
			}
			return new Vec3d(x + 0.5, pos.getY() + top, z + 0.5);
		}
		return null;
	}

	// ---------------------------------------------------------------- an order

	private static void order(ServerPlayerEntity player, VillagerEntity villager, int mode, Directing.Route route, Place place, long now) {
		Vec3d goal = place == null ? villager.getPos() : place.at();
		float yaw = place == null ? villager.getYaw() : (float) (MathHelper.atan2(player.getZ() - goal.z, player.getX() - goal.x) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		if (place != null && mode == Directing.LIE && villager.getWorld().getBlockState(BlockPos.ofFloored(goal)).getBlock() instanceof BedBlock) {
			yaw = place.yaw();
		}
		Run run = new Run();
		run.order = new Directing.Order(player.getUuid(), mode, route, now, now, goal.x, goal.y, goal.z, yaw, false);
		run.ownerSeen = now;
		run.best = now;
		run.bestDist = villager.getPos().distanceTo(goal);
		run.health = villager.getHealth();
		villager.removeAttached(POSTURE);
		villager.setAttached(ORDER, run.order.encode());
		if (route == Directing.Route.FEAR) {
			villager.setAttached(COOL, now + Directing.holdLimit(route, mode) + Directing.COOL_OFF);
			Voice.cry(villager, Voice.Cry.WHIMPER, 0.8f, 60);
		} else if (route == Directing.Route.PAID || route == Directing.Route.FAVOUR) {
			Courtship.like(villager, player, 1);
		}
		LIVE.put(villager, run);
		Holdup.yield(villager, now);
		if (villager.isSleeping()) {
			villager.wakeUp();
		}
		if (route != Directing.Route.FEAR) {
			villager.playSound(net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_YES, 0.8f, villager.getSoundPitch());
		}
		if (mode == Directing.STAND && place == null) {
			run.arrived = true;
		}
	}

	private static void adopt(VillagerEntity villager, ServerWorld world) {
		Directing.Order order = Directing.Order.decode(villager.getAttached(ORDER));
		if (order == null) {
			villager.removeAttached(ORDER);
			return;
		}
		Run run = new Run();
		run.order = order;
		run.arrived = order.arrived();
		run.ownerSeen = order.ownerSeen();
		run.best = world.getTime();
		run.bestDist = villager.getPos().distanceTo(new Vec3d(order.x(), order.y(), order.z()));
		run.health = villager.getHealth();
		LIVE.put(villager, run);
		if (run.arrived) {
			posture(villager, order.mode());
		}
	}

	private static void posture(VillagerEntity villager, int mode) {
		int want = mode == Directing.SIT || mode == Directing.LIE || mode == Directing.KNEEL ? mode : 0;
		if (want == 0) {
			villager.removeAttached(POSTURE);
		} else if (villager.getAttachedOrElse(POSTURE, 0) != want) {
			villager.setAttached(POSTURE, want);
		}
	}

	private static void persist(VillagerEntity villager, Run run) {
		Directing.Order o = run.order;
		run.order = new Directing.Order(o.owner(), o.mode(), o.route(), o.since(), run.ownerSeen, o.x(), o.y(), o.z(), o.yaw(), run.arrived);
		villager.setAttached(ORDER, run.order.encode());
	}

	// ---------------------------------------------------------------- keeping it

	private static void tick(ServerWorld world) {
		long now = world.getTime();
		if (!LIVE.isEmpty()) {
			for (VillagerEntity villager : new ArrayList<>(LIVE.keySet())) {
				Run run = LIVE.get(villager);
				if (run != null && villager.getWorld() == world) {
					step(world, villager, run, now);
				}
			}
		}
		if (now % 40 == 0 && !SELECTIONS.isEmpty()) {
			for (ServerPlayerEntity player : world.getPlayers()) {
				Selection sel = SELECTIONS.get(player.getUuid());
				if (sel != null && !sel.ids.isEmpty()) {
					int before = sel.ids.size();
					prune(world, sel);
					if (sel.ids.size() != before) {
						sync(player, sel);
					}
				}
			}
		}
	}

	private static boolean threatens(ServerPlayerEntity player, VillagerEntity villager) {
		return Holdup.reach(player) > 0 && villager.squaredDistanceTo(player) <= MENACE * MENACE && player.canSee(villager)
				|| Dread.effective(player.getServer(), player.getUuid(), villager.getBlockPos()) >= Directing.FEAR_STANDING;
	}

	private static void step(ServerWorld world, VillagerEntity villager, Run run, long now) {
		if (!villager.isAlive() || villager.isRemoved()) {
			LIVE.remove(villager);
			return;
		}
		Directing.Order order = run.order;
		if (Captive.held(villager) || Intimacy.busy(villager) || FightBack.fighting(villager) || villager.hasVehicle()) {
			end(world, villager, run, Directing.Release.NONE, null);
			return;
		}
		ServerPlayerEntity owner = world.getServer().getPlayerManager().getPlayer(order.owner());
		boolean here = owner != null && owner.isAlive() && owner.getWorld() == world && !owner.isSpectator();
		if (here) {
			run.ownerSeen = now;
			if (villager.squaredDistanceTo(owner) > Directing.FAR_AWAY * Directing.FAR_AWAY) {
				run.farSince = run.farSince == 0 ? now : run.farSince;
			} else {
				run.farSince = 0;
			}
			if (order.route() == Directing.Route.FEAR && (now + villager.getId()) % 10 == 0) {
				run.threat = threatens(owner, villager);
			}
		} else if (order.route() == Directing.Route.FEAR) {
			run.threat = false;
		}
		run.threatGoneSince = run.threat ? 0 : run.threatGoneSince == 0 ? now : run.threatGoneSince;
		boolean hurt = villager.getHealth() < run.health - 0.01f;
		run.health = villager.getHealth();
		boolean stuck = !run.arrived && order.mode() != Directing.FOLLOW && now - run.best > Directing.STUCK_TICKS;
		Directing.Status status = new Directing.Status(now - order.since(), now - run.ownerSeen, run.farSince == 0 ? 0 : now - run.farSince,
				run.threatGoneSince == 0 ? 0 : now - run.threatGoneSince, hurt, stuck);
		Directing.Release release = Directing.release(order.route(), order.mode(), status);
		if (release != Directing.Release.NONE) {
			end(world, villager, run, release, owner);
			return;
		}
		if (villager.isSleeping() && order.mode() != Directing.LIE) {
			villager.wakeUp();
		}
		if (order.mode() == Directing.FOLLOW) {
			follow(villager, run, owner, now);
		} else if (!run.arrived) {
			walk(villager, run, now);
		} else {
			hold(villager, run, now);
		}
		if (now % 100 == (villager.getId() & 63) && here) {
			persist(villager, run);
		}
	}

	private static float speed(Directing.Route route) {
		return route == Directing.Route.FEAR ? 0.75f : 0.6f;
	}

	private static void walk(VillagerEntity villager, Run run, long now) {
		Directing.Order order = run.order;
		Vec3d goal = new Vec3d(order.x(), order.y(), order.z());
		if (Directing.arrived(villager.getX() - goal.x, villager.getZ() - goal.z, villager.getY() - goal.y)) {
			run.arrived = true;
			villager.getNavigation().stop();
			villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
			posture(villager, order.mode());
			persist(villager, run);
			return;
		}
		double distance = villager.getPos().distanceTo(goal);
		if (Directing.progressed(run.bestDist, distance)) {
			run.bestDist = distance;
			run.best = now;
		}
		// The villager's own brain walks it: doors are opened as they always are; the order is re-asserted so no errand wins out
		if ((now + villager.getId()) % 2 == 0) {
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(goal, speed(order.route()), 1));
		}
		if (now >= run.nextPath) {
			run.nextPath = now + 20;
			if (villager.getNavigation().isIdle()) {
				villager.getNavigation().startMovingTo(goal.x, goal.y, goal.z, speed(order.route()));
			}
		}
	}

	private static void hold(VillagerEntity villager, Run run, long now) {
		Directing.Order order = run.order;
		villager.getNavigation().stop();
		villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		villager.setVelocity(0, Math.min(villager.getVelocity().y, 0), 0);
		Vec3d goal = new Vec3d(order.x(), order.y(), order.z());
		if (order.mode() == Directing.STAND) {
			// Shoved or lured far off its place, it walks back
			if (villager.getPos().squaredDistanceTo(goal) > 2.5 * 2.5) {
				run.arrived = false;
				run.bestDist = villager.getPos().distanceTo(goal);
				run.best = now;
				villager.removeAttached(POSTURE);
			}
			return;
		}
		if (villager.squaredDistanceTo(goal) > 0.09) {
			villager.refreshPositionAndAngles(goal.x, goal.y, goal.z, order.yaw(), 0f);
		}
		villager.setYaw(order.yaw());
		villager.setBodyYaw(order.yaw());
		villager.setHeadYaw(order.yaw());
		posture(villager, order.mode());
	}

	private static void follow(VillagerEntity villager, Run run, ServerPlayerEntity owner, long now) {
		if (owner == null || owner.getWorld() != villager.getWorld() || (now + villager.getId()) % 10 != 0) {
			return;
		}
		if (villager.squaredDistanceTo(owner) > 9) {
			villager.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(owner, speed(run.order.route()), 2));
		} else {
			villager.getNavigation().stop();
			villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		}
	}

	private static void end(ServerWorld world, VillagerEntity villager, Run run, Directing.Release why, ServerPlayerEntity owner) {
		LIVE.remove(villager);
		villager.removeAttached(ORDER);
		villager.removeAttached(POSTURE);
		if (run.order.route() == Directing.Route.FEAR) {
			villager.setAttached(COOL, Directing.coolUntil(world.getTime()));
		}
		villager.getNavigation().stop();
		villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
		if (owner != null && (why == Directing.Release.HURT || why == Directing.Release.STUCK)) {
			owner.sendMessage(Text.translatable("golfgti.direct.freed_" + why.name().toLowerCase(java.util.Locale.ROOT), villager.getDisplayName()), true);
		}
	}
}
