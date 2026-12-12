package dev.golfgti.village;

import com.mojang.serialization.Codec;
import dev.golfgti.GolfGti;
import dev.golfgti.net.ReliefPayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Relieving himself: the player takes out his sex and makes water for as long as he holds the key and there is something in
 * his bladder ({@link Bladder}). The stream is aimed by his view and falls as the game's droplets do; where it lands on
 * the ground a puddle forms and grows. Done where someone sees it, it is indecent: see {@link Indecency}. Done at a toilet it is not.
 * The sex is shown out (to others and in third person) only where the world allows what it allows of the grown; where it does not,
 * this is not to be done at all. Never with a child in sight.
 */
public final class Relief {
	/** In thousandths, how full the bladder is; seen by its owner only. */
	public static final AttachmentType<Integer> BLADDER = AttachmentRegistry.<Integer>builder().persistent(Codec.INT)
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(GolfGti.id("bladder"));
	/** 1 while he is going: his sex is out, for everyone to see. */
	public static final AttachmentType<Integer> GOING = AttachmentRegistry.<Integer>builder()
			.syncWith(PacketCodecs.VAR_INT, AttachmentSyncPredicate.all()).buildAndRegister(GolfGti.id("relieving"));

	/** How far a child is looked for before it starts, and while it goes on. */
	public static final double CHILD_RANGE = 16.0;
	/** The speed a droplet leaves at, in blocks a tick, and how many ticks of its flight are worked out for where it lands. */
	private static final double SPEED = 0.32;
	private static final int FLIGHT = 24;
	/** Where it is looked at, in ticks. */
	private static final int REACT_EVERY = 10, PUDDLE_EVERY = 14;
	private static final int MAX_CELLS = 9;
	/** How near a toilet makes it the proper way. */
	private static final double TOILET = 2.5;

	/** What one is doing now: the ticks it has gone on, the puddle's cells so far, and where the stream last fell. */
	private static final class Going {
		int ticks;
		BlockPos first;
		int cells;
		Vec3d landing;
		boolean proper;
	}

	private static final Map<UUID, Going> GOING_NOW = new HashMap<>();
	private static final Map<UUID, Long> URGED = new HashMap<>();

	private Relief() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(ReliefPayload.ID, ReliefPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ReliefPayload.ID, (payload, context) -> request(context.player(), payload.on()));
		ServerTickEvents.END_SERVER_TICK.register(Relief::tick);
	}

	public static int bladder(Entity body) {
		return body.getAttachedOrElse(BLADDER, 350);
	}

	public static boolean going(Entity body) {
		return body.getAttachedOrElse(GOING, 0) != 0;
	}

	// ---------------------------------------------------------------- starting and stopping

	/** Why he may not, as a message; null if he may. */
	private static String refuse(ServerPlayerEntity player, boolean starting) {
		if (!player.isAlive() || player.isSpectator() || player.isSleeping() || player.hasVehicle() || Intimacy.busy(player) || player.isSneaking()
				|| !player.isOnGround() || player.isTouchingWater() || player.isSwimming() || player.isFallFlying() || player.isUsingItem()) {
			return "";
		}
		if (!player.getServerWorld().getGameRules().getBoolean(Village.ADULT_RULE)) {
			return "message.golfgti.relief_off";
		}
		if (starting && !Bladder.has(bladder(player))) {
			return "message.golfgti.relief_empty";
		}
		if (childNear(player)) {
			return "message.golfgti.relief_child";
		}
		return null;
	}

	/** A child villager within sight range, in the open or not: nothing of this is done where one might see. */
	static boolean childNear(ServerPlayerEntity player) {
		Box box = player.getBoundingBox().expand(CHILD_RANGE);
		return !player.getServerWorld().getEntitiesByClass(LivingEntity.class, box, each -> each.isBaby() && (each instanceof VillagerEntity || each instanceof MerchantEntity)).isEmpty();
	}

	private static void request(ServerPlayerEntity player, boolean on) {
		if (!on) {
			stop(player);
			return;
		}
		if (going(player)) {
			return;
		}
		String why = refuse(player, true);
		if (why != null) {
			if (!why.isEmpty()) {
				player.sendMessage(Text.translatable(why), true);
			}
			return;
		}
		GOING_NOW.put(player.getUuid(), new Going());
		player.setAttached(GOING, 1);
	}

	static void stop(ServerPlayerEntity player) {
		GOING_NOW.remove(player.getUuid());
		if (going(player)) {
			player.removeAttached(GOING);
		}
	}

	// ---------------------------------------------------------------- each tick

	private static void tick(MinecraftServer server) {
		boolean second = server.getTicks() % 20 == 0;
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if (!player.isAlive()) {
				stop(player);
				continue;
			}
			if (player.isUsingItem() && player.getItemUseTimeLeft() == 1 && drink(player.getActiveItem())) {
				player.setAttached(BLADDER, Bladder.drunk(bladder(player)));
			}
			Going now = GOING_NOW.get(player.getUuid());
			if (now != null) {
				go(player, now);
			} else if (going(player)) {
				// Left over from before: the game was restarted, or he was moved
				player.removeAttached(GOING);
			}
			if (second) {
				int level = bladder(player);
				if (now == null && level < Bladder.MAX) {
					player.setAttached(BLADDER, Bladder.filled(level, 1));
				}
				if (now == null && Bladder.urgent(level) && !Intimacy.busy(player)) {
					long when = server.getTicks();
					if (when - URGED.getOrDefault(player.getUuid(), -3000L) >= 2400) {
						URGED.put(player.getUuid(), when);
						player.sendMessage(Text.translatable("message.golfgti.relief_urgent"), true);
					}
				}
			}
		}
	}

	private static boolean drink(ItemStack stack) {
		return stack.isOf(Items.POTION) || stack.isOf(Items.MILK_BUCKET) || stack.isOf(Items.HONEY_BOTTLE);
	}

	/** Where the tip of his sex is when he stands and holds it out, as the model has it: from his feet, turned with his body. */
	static Vec3d tip(ServerPlayerEntity player) {
		double[] p = FolkPose.sex(FolkRig.stand(), FolkPose.MAN, 2, FolkActs.HELD, Size.of(player));
		double yaw = Math.toRadians(player.bodyYaw);
		return new Vec3d(player.getX() - Math.sin(yaw) * p[1] + Math.cos(yaw) * p[2], player.getY() + p[0], player.getZ() + Math.cos(yaw) * p[1] + Math.sin(yaw) * p[2]);
	}

	private static void go(ServerPlayerEntity player, Going now) {
		ServerWorld world = player.getServerWorld();
		String why = refuse(player, false);
		if (why != null) {
			if (!why.isEmpty()) {
				player.sendMessage(Text.translatable(why), true);
			}
			stop(player);
			return;
		}
		int level = bladder(player);
		if (!Bladder.has(level)) {
			stop(player);
			return;
		}
		player.setAttached(BLADDER, Bladder.emptied(level));
		now.ticks++;
		Vec3d from = tip(player);
		Hit hit = land(world, player, from, player.getRotationVec(1f));
		now.landing = hit.at;
		now.proper = nearToilet(world, player.getBlockPos());
		float strength = Bladder.strength(level);
		net.minecraft.util.math.random.Random random = player.getRandom();
		int drops = strength >= 1f || now.ticks % 2 == 0 ? 2 : 1;
		for (int i = 0; i < drops; i++) {
			Vec3d aim = hit.at.add((random.nextDouble() - 0.5) * 0.06, 0, (random.nextDouble() - 0.5) * 0.06);
			double[] v = Stream.launch(array(from), array(aim), Stream.FLIGHT);
			world.spawnParticles(GolfGti.STREAM, from.x, from.y, from.z, 0, v[0], v[1], v[2], 1.0);
		}
		if (now.ticks == 1) {
			world.playSound(null, from.x, from.y, from.z, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.PLAYERS, 0.3f, 1.4f);
		}
		if (now.ticks % 4 == 0) {
			world.playSound(null, hit.at.x, hit.at.y, hit.at.z, SoundEvents.BLOCK_POINTED_DRIPSTONE_DRIP_WATER, SoundCategory.PLAYERS, 0.6f, 0.9f + 0.2f * random.nextFloat());
		}
		if (now.ticks % 3 == 0) {
			world.spawnParticles(ParticleTypes.SPLASH, hit.at.x, hit.at.y + 0.02, hit.at.z, 2, 0.06, 0.0, 0.06, 0.0);
		}
		if (!now.proper && hit.ground != null && now.ticks % PUDDLE_EVERY == 5) {
			grow(world, now, hit.ground);
		}
		if (!now.proper && hit.entity instanceof LivingEntity target && !target.isBaby() && now.ticks % REACT_EVERY == 0) {
			Indecency.peedOn(world, player, target);
		}
		if (!now.proper && now.ticks % REACT_EVERY == 3) {
			Indecency.seen(world, player, from);
		}
	}

	private static double[] array(Vec3d v) {
		return new double[] {v.x, v.y, v.z};
	}

	// ---------------------------------------------------------------- where it lands

	/** Where a stream lands: the point, the cell of ground it wets if it falls on the top of something firm, and whoever it falls on. */
	record Hit(Vec3d at, BlockPos ground, LivingEntity entity) {
	}

	/** The way a droplet goes by the game's rule, step by step, to the first thing it meets: a block, water, or a grown body (never a child's). */
	static Hit land(ServerWorld world, ServerPlayerEntity player, Vec3d from, Vec3d look) {
		Vec3d at = from;
		Vec3d v = look.normalize().multiply(SPEED);
		for (int i = 0; i < FLIGHT; i++) {
			v = new Vec3d(v.x, v.y - Stream.GRAVITY, v.z);
			Vec3d next = at.add(v);
			BlockHitResult block = world.raycast(new RaycastContext(at, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.SOURCE_ONLY, player));
			Vec3d end = block.getType() == HitResult.Type.MISS ? next : block.getPos();
			LivingEntity struck = null;
			double best = Double.MAX_VALUE;
			for (LivingEntity other : world.getEntitiesByClass(LivingEntity.class, new Box(at, end).expand(0.3), each -> each != player && each.isAlive() && !each.isBaby() && !each.isSpectator() && !dev.golfgti.crime.Captive.held(each))) {
				java.util.Optional<Vec3d> in = other.getBoundingBox().expand(0.1).raycast(at, end);
				if (in.isPresent() && in.get().squaredDistanceTo(at) < best) {
					best = in.get().squaredDistanceTo(at);
					struck = other;
				}
			}
			if (struck != null) {
				return new Hit(at.add(end.subtract(at).normalize().multiply(Math.sqrt(best))), null, struck);
			}
			if (block.getType() != HitResult.Type.MISS) {
				BlockPos cell = block.getBlockPos().offset(block.getSide());
				boolean top = block.getSide() == Direction.UP && world.getFluidState(block.getBlockPos()).isEmpty();
				return new Hit(block.getPos(), top ? cell : null, null);
			}
			at = next;
			v = v.multiply(Stream.DRAG);
		}
		return new Hit(at, null, null);
	}

	/** A toilet of the club's restroom within reach: the proper way, which leaves nothing and shocks nobody. */
	static boolean nearToilet(ServerWorld world, BlockPos pos) {
		for (BlockPos near : BlockPos.iterate(pos.add(-2, -1, -2), pos.add(2, 1, 2))) {
			if (near.getSquaredDistance(pos) <= TOILET * TOILET && world.getBlockState(near).isOf(Club.TOILET)) {
				return true;
			}
		}
		return false;
	}

	/** The puddle: the first cell where the stream fell, then more about it as he goes on, to nine at most. */
	private static void grow(ServerWorld world, Going now, BlockPos cell) {
		Block puddle = GolfGti.URINE_PUDDLE;
		if (!(puddle instanceof dev.golfgti.block.UrinePuddleBlock urine) || now.cells >= MAX_CELLS) {
			return;
		}
		if (now.first == null) {
			now.first = cell;
		}
		BlockPos at = now.cells == 0 ? cell : now.first.add(world.random.nextInt(3) - 1, 0, world.random.nextInt(3) - 1);
		// A step up or down of the ground is followed
		for (int dy : new int[] {0, -1, 1}) {
			BlockPos candidate = at.up(dy);
			if (urine.pours(world, candidate)) {
				BlockState state = puddle.getDefaultState();
				world.setBlockState(candidate, state, Block.NOTIFY_ALL);
				now.cells++;
				return;
			}
		}
	}
}
