package dev.golfgti.village;

import dev.golfgti.net.ChooseServicePayload;
import dev.golfgti.net.InterludePayload;
import dev.golfgti.net.OpenServicesPayload;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;

/**
 * The village streets by night: where the game rule allows, a couple of women come out near the bell of any
 * village a player is in, and are gone with the day.
 */
public final class Streets {
	/** How often a village is looked at, in ticks; how far from a player its bell may be, and from the bell she. */
	private static final int EVERY = 200;
	private static final int VILLAGE = 48;
	private static final int FROM_BELL = 14;
	private static final int TO_A_VILLAGE = 2;

	private Streets() {
	}

	static void init() {
		PayloadTypeRegistry.playS2C().register(OpenServicesPayload.ID, OpenServicesPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(InterludePayload.ID, InterludePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChooseServicePayload.ID, ChooseServicePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChooseServicePayload.ID, (payload, context) -> {
			if (context.player().getWorld().getEntityById(payload.walker()) instanceof StreetwalkerEntity walker) {
				walker.buy(context.player(), payload.service());
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(Streets::tick);
	}

	private static void tick(ServerWorld world) {
		if (world.getTime() % EVERY != 0 || world.getRegistryKey() != World.OVERWORLD || world.isDay()
				|| !world.getGameRules().getBoolean(Village.ADULT_RULE)) {
			return;
		}
		for (ServerPlayerEntity player : world.getPlayers()) {
			Optional<BlockPos> bell = world.getPointOfInterestStorage().getNearestPosition(type -> type.matchesKey(PointOfInterestTypes.MEETING),
					player.getBlockPos(), VILLAGE, PointOfInterestStorage.OccupationStatus.ANY);
			if (bell.isPresent() && world.getEntitiesByClass(StreetwalkerEntity.class, new Box(bell.get()).expand(VILLAGE), walker -> true).size() < TO_A_VILLAGE) {
				bringOut(world, bell.get());
			}
		}
	}

	private static void bringOut(ServerWorld world, BlockPos bell) {
		Random random = world.getRandom();
		for (int attempt = 0; attempt < 8; attempt++) {
			int x = bell.getX() + random.nextBetween(-FROM_BELL, FROM_BELL);
			int z = bell.getZ() + random.nextBetween(-FROM_BELL, FROM_BELL);
			int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos pos = new BlockPos(x, y, z);
			// On the ground of the square, not a roof, and not on top of the bell
			if (Math.abs(y - bell.getY()) > 3 || pos.getSquaredDistance(bell) < 25 || !world.getBlockState(pos.down()).isSolidBlock(world, pos.down())
					|| !world.isSpaceEmpty(Village.STREETWALKER.getSpawnBox(x + 0.5, y, z + 0.5))) {
				continue;
			}
			StreetwalkerEntity walker = Village.STREETWALKER.create(world);
			if (walker != null) {
				walker.refreshPositionAndAngles(x + 0.5, y, z + 0.5, random.nextFloat() * 360f, 0f);
				walker.passing();
				world.spawnEntity(walker);
			}
			return;
		}
	}
}
