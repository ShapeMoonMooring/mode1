package dev.golfgti.village;

import java.util.List;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * The glory stall of the club's restroom: a cubicle with no toilet, only a panel in its back wall with an opening in it,
 * and behind the wall a closed dark space. A grown dancer of the club stands bent over at the opening for good, her
 * buttocks and legs to the stall and the rest of her through the wall; used from its front, the acts of {@link HoleActs}
 * are offered, standing behind her. If she is gone (she was killed, say) another takes her place in time.
 */
public final class Stall {
	/** In emeralds, and how far from the opening she is looked for. */
	public static final int PRICE = 12;
	private static final double NEAR = 2.5;
	/** How often, in a hundred, he is told who it was. */
	private static final int TOLD = 40;
	private static final int TICKS = 260;

	private Stall() {
	}

	/** Where her feet are for a panel at this place: before its face by as far as {@link HoleActs#station()}, in the middle of the cell. */
	public static Vec3d station(BlockPos pos, Direction front) {
		double before = -HoleActs.station();
		return new Vec3d(pos.getX() + 0.5 + (0.5 + before) * front.getOffsetX(), pos.getY(), pos.getZ() + 0.5 + (0.5 + before) * front.getOffsetZ());
	}

	private static List<DancerEntity> stationed(ServerWorld world, BlockPos pos, Direction front) {
		return world.getEntitiesByClass(DancerEntity.class, Box.of(station(pos, front).add(0, 0.9, 0), 2 * NEAR, 3.0, 2 * NEAR), each -> each.isGlory() && each.isAlive() && !each.isBaby());
	}

	/** Puts a dancer there if none is. Only where the world allows it. */
	public static void refill(ServerWorld world, BlockPos pos, Direction front) {
		// Entities of a chunk load after its blocks: until they have, she may be there unseen, and a second must not be made
		if (!world.getGameRules().getBoolean(Village.ADULT_RULE) || !world.isChunkLoaded(net.minecraft.util.math.ChunkPos.toLong(pos)) || !stationed(world, pos, front).isEmpty()) {
			return;
		}
		DancerEntity.atGloryHole(world, station(pos, front), front.getOpposite().asRotation());
	}

	/** The stall used through the one who is stationed at it: the panel is the one she is bent into. */
	public static void useAt(ServerPlayerEntity player, DancerEntity dancer) {
		if (!(dancer.getWorld() instanceof ServerWorld world)) {
			return;
		}
		for (BlockPos pos : BlockPos.iterateOutwards(dancer.getBlockPos(), 2, 1, 2)) {
			net.minecraft.block.BlockState state = world.getBlockState(pos);
			if (state.isOf(Club.STALL_HOLE)) {
				Direction front = state.get(dev.golfgti.block.StallWindowBlock.FACING);
				if (stationed(world, pos, front).contains(dancer)) {
					use(player, pos.toImmutable(), front);
					return;
				}
			}
		}
		player.sendMessage(Text.translatable("message.golfgti.stall_none"), true);
	}

	public static void use(ServerPlayerEntity player, BlockPos pos, Direction front) {
		if (!(player.getWorld() instanceof ServerWorld world) || player.isBaby() || player.isSpectator() || Math.abs(player.getY() - pos.getY()) > 1.5
				|| Intimacy.busy(player) || !world.getGameRules().getBoolean(Village.ADULT_RULE) || !Arousal.ready(player)) {
			return;
		}
		if (Indecency.banned(player)) {
			player.sendMessage(Text.translatable("message.golfgti.service_refused", Text.translatable("entity.golfgti.dancer")), true);
			return;
		}
		List<DancerEntity> there = stationed(world, pos, front);
		if (there.isEmpty() || Intimacy.busy(there.get(0))) {
			player.sendMessage(Text.translatable("message.golfgti.stall_none"), true);
			return;
		}
		boolean pay = !player.getAbilities().creativeMode;
		if (pay && player.getInventory().count(Items.EMERALD) < PRICE) {
			player.sendMessage(Text.translatable("message.golfgti.stall_short", PRICE), true);
			return;
		}
		DancerEntity dancer = there.get(0);
		if (!Intimacy.beginHole(player, dancer, pos, front, TICKS, whole -> {
			dancer.returnToStation();
			if (whole && player.isAlive()) {
				afterwards(player, dancer);
			}
		})) {
			player.sendMessage(Text.translatable("message.golfgti.stall_refund"), true);
			return;
		}
		if (pay) {
			player.getInventory().remove(stack -> stack.isOf(Items.EMERALD), PRICE, player.playerScreenHandler.getCraftingInput());
		}
	}

	/** She is a dancer of the club, who might be any of them: he learns which only now and then. */
	private static void afterwards(ServerPlayerEntity player, DancerEntity dancer) {
		if (player.getRandom().nextInt(100) < TOLD) {
			player.sendMessage(Text.translatable("message.golfgti.gloryhole_who", dancer.getDisplayName()), false);
		} else {
			player.sendMessage(Text.translatable("message.golfgti.gloryhole_unknown"), false);
		}
	}
}
