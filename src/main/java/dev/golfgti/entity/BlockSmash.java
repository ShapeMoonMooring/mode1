package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.village.Village;
import java.util.List;
import net.minecraft.block.AbstractTorchBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ChainBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.WorldEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.TransparentBlock;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import static dev.golfgti.entity.GolfEntity.*;

/** Impact detection and the blocks the car smashes, crushes or ploughs through. */
final class BlockSmash {
	private final GolfEntity car;

	BlockSmash(GolfEntity car) {
		this.car = car;
	}

	/**
	 * A crash is whatever velocity the collision took out of the car in one tick. Its direction in the car's
	 * frame says where the body was hit.
	 */
	void detectImpact(Vec3d wanted, Vec3d limited, double fx, double fz, boolean wasOnGround) {
		boolean cooling = car.impactCooldown > 0;
		if (cooling) {
			car.impactCooldown--;
		}
		GolfEntity struck = car.collision.struck;
		car.collision.struck = null;
		if (struck != null && meetVehicle(struck, wanted, fx, fz, cooling)) {
			return;
		}
		if (cooling) {
			return;
		}
		Vec3d after = car.getVelocity();
		// Only a collision counts: soul sand and honey also slow the car within a tick. An axis that was
		// blocked loses all its speed, even if the car could still close a gap to the obstacle this tick.
		boolean hitX = limited.x != wanted.x || car.horizontalCollision && after.x == 0 && limited.x != 0;
		boolean hitZ = limited.z != wanted.z || car.horizontalCollision && after.z == 0 && limited.z != 0;
		double dx = hitX ? -wanted.x * 20 : 0;
		double dz = hitZ ? -wanted.z * 20 : 0;
		float forward = (float) (dx * fx + dz * fz);
		float lateral = (float) (dx * fz - dz * fx);
		float vertical = !wasOnGround && car.isOnGround() && wanted.y < 0 ? (float) -wanted.y : 0;
		float roof = 0;
		float inverted = car.physics.inverted();
		if (inverted > 0.15f) {
			// Coming down on the roof or a side instead of the wheels
			roof = vertical > 0.15f ? Math.min(0.5f, inverted * (0.06f + vertical * 0.4f)) : 0f;
			vertical = 0;
		}
		float severity = MathHelper.sqrt(forward * forward + lateral * lateral);
		if (severity < MIN_IMPACT && vertical < MIN_LANDING && roof <= 0f) {
			return;
		}
		car.impactCooldown = severity < MIN_IMPACT ? 2 : 5;
		if (severity >= MIN_IMPACT) {
			// Steel is not elastic: a little rebound, and a hit away from the centre of mass turns the car
			car.setVelocity(hitX ? -wanted.x * 0.1 : after.x, after.y, hitZ ? -wanted.z * 0.1 : after.z);
			tumble(forward, lateral, severity);
		}
		car.physics.report(forward, lateral, vertical, roof);
	}

	/** What a blow that took this much speed out of the car (m/s, in its own frame) does to its attitude. */
	private void tumble(float forward, float lateral, float severity) {
		float end = -forward / severity;
		car.spin = MathHelper.clamp(car.spin - lateral * end * 0.9f, -14f, 14f);

		// Tripped sideways the car rolls over; stopped dead from high speed the tail comes up and over
		float rollKick = 0;
		float pitchKick = 0;
		if (Math.abs(lateral) > 6f) {
			rollKick = Math.signum(lateral) * Math.min(38f, 6f + Math.abs(lateral) * 2.4f);
		}
		if (Math.abs(forward) > 20f) {
			pitchKick = Math.signum(forward) * Math.min(20f, (Math.abs(forward) - 16f) * 0.5f);
			rollKick += (car.getRandom().nextFloat() - 0.5f) * Math.abs(forward) * 0.5f;
		}
		if (car.spec.bike && severity >= BIKE_FALL) {
			// A motorcycle does not roll over: it goes down on one side
			float side = Math.abs(lateral) > 1f ? Math.signum(lateral) : car.getRandom().nextBoolean() ? 1f : -1f;
			rollKick = side * Math.max(Math.abs(rollKick), 28f);
		}
		if (rollKick != 0 || pitchKick != 0) {
			car.physics.upset(rollKick, pitchKick, 0.2 + severity * 0.006);
		}
	}

	/**
	 * Another vehicle is not a wall: the two share the blow by their weights. The outline has stopped this one dead
	 * for the tick; here it is given back what the other's weight does not take from it, so that a lorry ploughs on
	 * with a car before it while the car that runs into the lorry is thrown back. The server gives the other vehicle
	 * its share when it hears of the blow. Returns false if this was no meeting of two free vehicles.
	 */
	private boolean meetVehicle(GolfEntity other, Vec3d wanted, double fx, double fz, boolean cooling) {
		double bx = car.collision.blockedX;
		double bz = car.collision.blockedZ;
		double blocked = Math.sqrt(bx * bx + bz * bz);
		// A car lashed to a trailer's deck does not give
		if (blocked < 1.0e-6 || other.isRemoved() || other.machinery.isCarried()) {
			return false;
		}
		double nx = bx / blocked;
		double nz = bz / blocked;
		double theirYaw = Math.toRadians(other.getYaw());
		double closing = (wanted.x * 20 + Math.sin(theirYaw) * other.getSpeed()) * nx + (wanted.z * 20 - Math.cos(theirYaw) * other.getSpeed()) * nz;
		double mine = car.effectiveMass();
		double theirs = other.effectiveMass();
		boolean blow = !cooling && closing > 0.6;
		// Between blows the heavier one keeps pushing, and the lighter one stays stopped
		double loss = blow ? Impact.loss(mine, theirs, closing) : mine > theirs ? 0 : blocked * 20;
		Vec3d after = car.getVelocity();
		car.setVelocity(after.x + nx * (blocked - loss / 20), after.y, after.z + nz * (blocked - loss / 20));
		if (!blow) {
			return true;
		}
		float forward = (float) (-loss * (nx * fx + nz * fz));
		float lateral = (float) (-loss * (nx * fz - nz * fx));
		double felt = Impact.crushSpeed(mine, theirs, car.spec.stiffness(), closing);
		car.impactCooldown = Math.max(felt, Impact.crushSpeed(theirs, mine, other.spec.stiffness(), closing)) < MIN_IMPACT ? 3 : 5;
		if (loss >= MIN_IMPACT) {
			tumble(forward, lateral, (float) loss);
		}
		float scale = (float) (felt / loss);
		car.physics.report(forward * scale, lateral * scale, 0, 0, other);
		return true;
	}

	public boolean isBladeDown() {
		return car.spec.tool == VehicleSpec.TOOL_BLADE && car.hasSwitch(F_TOOL);
	}

	/** What a car can drive straight through, the speed (m/s) that takes and what it costs. */
	@Nullable
	Smash smashable(BlockState state) {
		if (state.isAir()) {
			return null;
		}
		if (isBladeDown() && (car.isBladeFloat() ? state.isOf(Blocks.SNOW) : state.isIn(BlockTags.SHOVEL_MINEABLE))) {
			return SMASH_EARTH;
		}
		Block block = state.getBlock();
		if (state.isIn(BlockTags.LEAVES)) {
			return SMASH_LEAVES;
		}
		if (block instanceof PlantBlock || state.isIn(BlockTags.CROPS) || state.isIn(BlockTags.FLOWERS) || state.isIn(BlockTags.SAPLINGS)
				|| state.isOf(Blocks.SUGAR_CANE) || state.isOf(Blocks.BAMBOO) || state.isOf(Blocks.COBWEB)) {
			return SMASH_PLANT;
		}
		if (state.isIn(BlockTags.WOODEN_FENCES) || state.isIn(BlockTags.FENCE_GATES)) {
			return SMASH_FENCE;
		}
		if (state.isIn(BlockTags.ALL_SIGNS) || state.isIn(BlockTags.BANNERS) || state.isIn(BlockTags.FLOWER_POTS) || state.isIn(BlockTags.CANDLES)
				|| state.isIn(BlockTags.WOOL_CARPETS) || block instanceof LanternBlock || block instanceof ChainBlock || block instanceof AbstractTorchBlock
				|| block instanceof LadderBlock || block == Village.TRAFFIC_CONE || block == Village.PRICE_BOARD) {
			return SMASH_SIGN;
		}
		if (state.isOf(Blocks.BARREL) || state.isOf(Blocks.COMPOSTER) || state.isOf(Blocks.MELON) || state.isOf(Blocks.PUMPKIN) || state.isOf(Blocks.CARVED_PUMPKIN)
				|| state.isOf(Blocks.JACK_O_LANTERN) || state.isOf(Blocks.SCAFFOLDING) || state.isOf(Blocks.HAY_BLOCK) || state.isIn(BlockTags.WOOL)
				|| state.isIn(BlockTags.WOODEN_DOORS) || state.isIn(BlockTags.WOODEN_TRAPDOORS) || block == Village.TYRE_STACK || block == Village.OIL_DRUM) {
			return SMASH_CRATE;
		}
		if (state.isOf(Blocks.IRON_BARS)) {
			return SMASH_RAILING;
		}
		if (state.getSoundGroup() == BlockSoundGroup.GLASS) {
			if (block instanceof PaneBlock) {
				return SMASH_PANE;
			}
			if (block instanceof TransparentBlock) {
				return SMASH_GLASS;
			}
		}
		if (crushes() && !state.isIn(BlockTags.SHOVEL_MINEABLE) && !(block instanceof FluidBlock) && !state.isOf(GolfGti.HEADLIGHT_GLOW)) {
			// Whatever can be broken at all goes under the tracks; the harder it is, the more it holds the machine up
			float hardness = block.getHardness();
			return hardness < 0 ? null : new Smash(0.25f, Math.min(0.5, 0.05 + 0.02 * hardness), 0f, true);
		}
		return null;
	}

	/**
	 * A crawler under power grinds down everything in its way: walls, trees, whatever stands there. Only the earth
	 * itself it climbs like any ground, until the blade is lowered to cut it.
	 */
	public boolean crushes() {
		return car.spec.tracked && car.isEngineRunning();
	}

	/**
	 * Breaks the light blocks in the car's path instead of stopping dead at them, and returns the motion that is
	 * left. The driver's client clears them at once so that it does not collide, and the server does the breaking.
	 */
	Vec3d smashThrough(Vec3d motion) {
		double travel = Math.sqrt(motion.x * motion.x + motion.z * motion.z) * 20;
		boolean crushes = crushes();
		if (travel < (isBladeDown() || crushes ? 0.25 : 1)) {
			return motion;
		}
		car.smashed.values().removeIf(since -> car.age - since > 40);
		World world = car.getWorld();
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double cx = car.getX() + motion.x;
		double cz = car.getZ() + motion.z;
		int bottom = MathHelper.floor(car.getY() + 0.1);
		int top = MathHelper.floor(car.getY() + (crushes ? car.spec.outlineTop : 1.4));
		double keep = 1;
		float bump = 0;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		int reach = MathHelper.ceil(Math.max(car.spec.outlineNose, -car.spec.outlineTail) + 1.6);
		for (int bx = MathHelper.floor(cx - reach); bx <= MathHelper.floor(cx + reach); bx++) {
			for (int bz = MathHelper.floor(cz - reach); bz <= MathHelper.floor(cz + reach); bz++) {
				double dx = bx + 0.5 - cx;
				double dz = bz + 0.5 - cz;
				// Only what lies within the car's own outline, with room to spare for a crawler that must not snag
				double along = dx * fx + dz * fz;
				double[] slice = car.spec.sliceAt(along);
				if (along > Math.max(car.spec.outlineNose + 0.69, isBladeDown() ? car.spec.nose + 1.6 : 0) || along < car.spec.outlineTail - 0.69
						|| Math.abs(dx * fz - dz * fx) > slice[2] + (crushes ? 0.7 : 0.45)) {
					continue;
				}
				for (int by = bottom; by <= top; by++) {
					pos.set(bx, by, bz);
					BlockState state = world.getBlockState(pos);
					Smash smash = smashable(state);
					if (smash == null || travel < smash.minSpeed() || car.smashed.containsKey(pos)) {
						continue;
					}
					if (smash.crush() && by >= car.getY() + slice[3]) {
						// Over the blade and the bonnet, the machine passes under it
						continue;
					}
					if (smash == SMASH_EARTH && (along < car.spec.nose - 1.3 || car.speed < 0)) {
						// The blade only cuts what is in front of it, going forwards
						continue;
					}
					if (world.isClient && !car.getDataTracker().get(MAY_SMASH)) {
						// The server would only put it back up: it is as solid as a wall
						continue;
					}
					BlockPos hit = pos.toImmutable();
					car.smashed.put(hit, car.age);
					// A whole row goes down for little more than the price of one
					keep = Math.min(keep, 1 - smash.cost()) * 0.99;
					bump = Math.max(bump, smash.bump());
					if (world.isClient) {
						world.addBlockBreakParticles(hit, state);
						world.setBlockState(hit, state.getFluidState().getBlockState(), Block.NOTIFY_ALL);
						clientSmashSender.accept(hit);
					} else if (world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
						if (!(smash == SMASH_EARTH && car.machinery.cutEarth(hit, state))) {
							scatter((ServerWorld) world, hit, state, smash, motion.x, motion.z);
						}
					}
				}
			}
		}
		if (bump > 0 && car.impactCooldown == 0) {
			car.physics.report((float) -Math.signum(car.speed) * Math.min(bump, 8f), 0, 0, 0);
		}
		return keep < 1 ? new Vec3d(motion.x * keep, motion.y, motion.z * keep) : motion;
	}

	/** Whether this is something that stands on what is under it, and comes down with it. */
	private static boolean topples(Smash smash) {
		return smash == SMASH_FENCE || smash == SMASH_SIGN || smash == SMASH_RAILING || smash == SMASH_PANE;
	}

	/**
	 * Breaks a block the car has gone through. What is left of it does not drop where it stood: it is thrown on
	 * the way the car was going, with splinters of it, and a post takes down the lamp or the sign it carried.
	 */
	private void scatter(ServerWorld world, BlockPos hit, BlockState state, Smash smash, double vx, double vz) {
		if (smash == SMASH_EARTH || smash == SMASH_PLANT || smash == SMASH_LEAVES || smash.crush()) {
			world.breakBlock(hit, true, car);
			return;
		}
		double speed = Math.hypot(vx, vz);
		if (speed > 0.9) {
			vx *= 0.9 / speed;
			vz *= 0.9 / speed;
		}
		BlockPos.Mutable at = hit.mutableCopy();
		for (int height = 0; height < 7; height++) {
			if (height > 0) {
				at.move(0, 1, 0);
				state = world.getBlockState(at);
				Smash above = smashable(state);
				if (above == null || !topples(above) || !topples(smash)) {
					break;
				}
			}
			world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, at, Block.getRawIdFromState(state));
			List<ItemStack> drops = world.getGameRules().getBoolean(GameRules.DO_TILE_DROPS)
					? Block.getDroppedStacks(state, world, at, state.hasBlockEntity() ? world.getBlockEntity(at) : null, car, ItemStack.EMPTY) : List.of();
			world.setBlockState(at, state.getFluidState().getBlockState(), Block.NOTIFY_ALL);
			Random random = car.getRandom();
			double x = at.getX() + 0.5;
			double y = at.getY() + 0.5;
			double z = at.getZ() + 0.5;
			for (ItemStack stack : drops) {
				ItemEntity item = new ItemEntity(world, x, y, z, stack, vx * (0.55 + random.nextDouble() * 0.6) + (random.nextDouble() - 0.5) * 0.3,
						0.2 + random.nextDouble() * 0.25 + height * 0.03, vz * (0.55 + random.nextDouble() * 0.6) + (random.nextDouble() - 0.5) * 0.3);
				item.setToDefaultPickupDelay();
				world.spawnEntity(item);
			}
			BlockStateParticleEffect splinter = new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
			for (int i = 0; i < 5; i++) {
				world.spawnParticles(splinter, x + (random.nextDouble() - 0.5) * 0.6, y + (random.nextDouble() - 0.5) * 0.6, z + (random.nextDouble() - 0.5) * 0.6, 0,
						vx * 14 + (random.nextDouble() - 0.5) * 6, 4 + random.nextDouble() * 5, vz * 14 + (random.nextDouble() - 0.5) * 6, 1.0);
			}
		}
	}

	/** A block the driver's client has ploughed through. Refused ones are sent back so the client puts them up again. */
	public void smashFromDriver(BlockPos pos, ServerPlayerEntity player) {
		World world = car.getWorld();
		BlockState state = world.getBlockState(pos);
		Smash smash = smashable(state);
		boolean allowed = smash != null && pos.getSquaredDistance(car.getPos()) < 64 && car.recentSpeed >= smash.minSpeed() * 0.6f
				&& world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING) && player.canModifyBlocks() && world.canPlayerModifyAt(player, pos);
		if (allowed) {
			if (!(smash == SMASH_EARTH && car.machinery.cutEarth(pos, state))) {
				scatter((ServerWorld) world, pos, state, smash, car.stepX(), car.stepZ());
			}
		} else {
			player.networkHandler.sendPacket(new BlockUpdateS2CPacket(world, pos));
		}
	}
}
