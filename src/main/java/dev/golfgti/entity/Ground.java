package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.block.FuelSpillBlock;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import static dev.golfgti.entity.GolfEntity.*;

/**
 * What a vehicle leaves on the ground it crosses: ruts in mud, snow and sand, snow pressed down under its wheels,
 * fuel from a holed tank, and fire round it when it burns.
 */
final class Ground {
	/** How far a leaking car goes between one puddle of fuel and the next, in blocks. */
	static final double DRIP = 1.0;
	/** How far each leaking car has gone since it last left a puddle. */
	private static final Map<GolfEntity, double[]> DRIPPED = new WeakHashMap<>();
	/** The block of snow each front wheel of a car last pressed down, which it does not press twice. */
	private static final Map<GolfEntity, BlockPos[]> PRESSED = new WeakHashMap<>();

	private Ground() {
	}

	/** What a wheel leaves its tread in on this ground, or 0: earth only takes it when it is wet or the car has sunk into it. */
	static int rutKind(Surface under, boolean rain, float bog) {
		return switch (under) {
			case MUD -> BloodTracks.MUD;
			case SNOW -> BloodTracks.SNOW;
			case SAND -> BloodTracks.SAND;
			case DIRT -> rain || bog > 0.05f ? BloodTracks.MUD : 0;
			default -> 0;
		};
	}

	/** How deep the rut is, 0 to 1: a car that has sunk in leaves a deeper one, and wet earth takes less than mud. */
	static float rutWeight(Surface under, float bog) {
		return MathHelper.clamp((under == Surface.DIRT ? 0.45f : 0.6f) + bog * 0.5f, 0f, 1f);
	}

	/** Once a tick for a car on the ground. */
	static void roll(GolfEntity car, Surface under, boolean rain) {
		if (!(car.getWorld() instanceof ServerWorld world)) {
			return;
		}
		double moved = Math.hypot(car.stepX(), car.stepZ());
		if (moved > 0.005) {
			int kind = rutKind(under, rain, car.getBog());
			if (kind != 0) {
				// Mud gives under a wheel like soul sand does: an eighth of a block
				BloodTracks.rut(car, kind, rutWeight(under, car.getBog()), under == Surface.MUD ? Math.ceil(car.getY() - 0.01) - car.getY() : 0);
			}
			if (under == Surface.SNOW && world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
				press(car, world);
			}
		}
		if (car.isBroken(P_FUEL_LEAK) && car.getFuel() > 0f) {
			double[] gone = DRIPPED.computeIfAbsent(car, key -> new double[] {DRIP});
			gone[0] += moved + 0.002;
			if (gone[0] >= DRIP) {
				gone[0] = 0;
				// Under the tank, between the rear wheels
				double yaw = Math.toRadians(car.getYaw());
				BlockPos at = BlockPos.ofFloored(car.getX() - Math.sin(yaw) * car.spec.rearAxle, car.getY() + 0.05, car.getZ() + Math.cos(yaw) * car.spec.rearAxle);
				FuelSpillBlock spill = (FuelSpillBlock) GolfGti.FUEL_SPILL;
				if (spill.pours(world, at)) {
					world.setBlockState(at, spill.getDefaultState());
					if (car.isBroken(P_FIRE)) {
						FuelSpillBlock.ignite(world, at);
					}
				}
			}
		}
	}

	/**
	 * Deep snow is pressed down a layer where the front wheels go over it, and the rear ones follow in the ruts
	 * they leave.
	 */
	private static void press(GolfEntity car, ServerWorld world) {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		BlockPos[] last = PRESSED.computeIfAbsent(car, key -> new BlockPos[2]);
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int wheel = 0; wheel < 2; wheel++) {
			if (car.isWheelLost(wheel)) {
				continue;
			}
			double lx = car.wheelAcross(wheel);
			double lz = car.wheelAlong(wheel);
			double x = car.getX() + fz * lx + fx * lz;
			double z = car.getZ() - fx * lx + fz * lz;
			for (double dy = 0.05; dy >= -0.3; dy -= 0.35) {
				pos.set(x, car.getY() + dy, z);
				BlockState state = world.getBlockState(pos);
				if (state.isOf(Blocks.SNOW) && state.get(SnowBlock.LAYERS) > 1) {
					if (!pos.equals(last[wheel])) {
						last[wheel] = pos.toImmutable();
						world.setBlockState(pos, state.with(SnowBlock.LAYERS, state.get(SnowBlock.LAYERS) - 1), Block.NOTIFY_LISTENERS);
					}
					break;
				}
			}
		}
	}

	/** A burning car sets light to the fuel under it, and now and then to the ground beside it. */
	static void burn(GolfEntity car) {
		if (!(car.getWorld() instanceof ServerWorld world)) {
			return;
		}
		double reach = Math.max(car.spec.outlineNose, -car.spec.outlineTail) + 0.5;
		BlockPos centre = car.getBlockPos();
		int r = MathHelper.ceil(reach);
		for (BlockPos near : BlockPos.iterate(centre.add(-r, -1, -r), centre.add(r, 1, r))) {
			if (near.getSquaredDistance(car.getPos()) <= (reach + 0.7) * (reach + 0.7)) {
				FuelSpillBlock.ignite(world, near);
			}
		}
		Random random = car.getRandom();
		if (car.fireAge > 40 && random.nextInt(3) == 0) {
			flame(world, centre.add(random.nextInt(2 * r + 1) - r, 0, random.nextInt(2 * r + 1) - r));
		}
	}

	/** The tank has gone up: burning fuel is thrown about, and whatever fuel lay near catches. */
	static void blast(GolfEntity car) {
		if (!(car.getWorld() instanceof ServerWorld world)) {
			return;
		}
		BlockPos centre = car.getBlockPos();
		for (BlockPos near : BlockPos.iterate(centre.add(-5, -2, -5), centre.add(5, 2, 5))) {
			FuelSpillBlock.ignite(world, near);
		}
		Random random = car.getRandom();
		for (int i = 0; i < 8; i++) {
			flame(world, centre.add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4));
		}
	}

	/** Fire on the ground at this column, a block up or down if need be, where the rules of the world let fire be. */
	private static void flame(ServerWorld world, BlockPos column) {
		if (!world.getGameRules().getBoolean(GameRules.DO_FIRE_TICK)) {
			return;
		}
		for (int rise : new int[] {0, 1, -1}) {
			BlockPos at = column.up(rise);
			if (world.getBlockState(at).isAir() && AbstractFireBlock.canPlaceAt(world, at, Direction.UP)) {
				world.setBlockState(at, AbstractFireBlock.getState(world, at), Block.NOTIFY_ALL);
				return;
			}
		}
	}
}
