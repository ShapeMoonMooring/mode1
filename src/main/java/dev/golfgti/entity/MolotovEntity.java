package dev.golfgti.entity;

import java.util.HashMap;
import java.util.Map;

import dev.golfgti.GolfGti;
import dev.golfgti.block.FuelSpillBlock;
import dev.golfgti.combat.Molotov;
import dev.golfgti.combat.Trauma;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

/**
 * A bottle of fuel thrown, a rag burning in its neck if it was lit. It breaks on the first thing it meets: on water it
 * only breaks; elsewhere the fuel runs out over the ground and, lit, takes the bodies it lands on and any car near.
 */
public class MolotovEntity extends ProjectileEntity {
	private static final TrackedData<Boolean> LIT = DataTracker.registerData(MolotovEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	public float spin;
	public float prevSpin;

	public MolotovEntity(EntityType<? extends MolotovEntity> type, World world) {
		super(type, world);
	}

	public MolotovEntity(World world, LivingEntity thrower, boolean lit) {
		this(GolfGti.MOLOTOV, world);
		setOwner(thrower);
		this.dataTracker.set(LIT, lit);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(LIT, false);
	}

	public boolean lit() {
		return this.dataTracker.get(LIT);
	}

	@Override
	protected double getGravity() {
		return 0.04;
	}

	@Override
	public void tick() {
		super.tick();
		World world = getWorld();
		if (world.isClient) {
			this.prevSpin = this.spin;
			this.spin += 28f;
			if (lit()) {
				world.addParticle(ParticleTypes.FLAME, getX(), getY() + 0.25, getZ(), 0, 0.02, 0);
				if (this.random.nextInt(2) == 0) {
					world.addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 0, 0.03, 0);
				}
			}
		}
		applyGravity();
		Vec3d velocity = getVelocity();
		HitResult hit = ProjectileUtil.getCollision(this, this::canHit);
		if (hit.getType() != HitResult.Type.MISS && !world.isClient) {
			shatter((ServerWorld) world, hit instanceof EntityHitResult e ? e.getEntity() : null, hit.getPos());
			return;
		}
		setPosition(getPos().add(velocity));
		setVelocity(velocity.multiply(isTouchingWater() ? 0.8 : 0.99));
		if (!world.isClient && (isTouchingWater() || getY() < world.getBottomY() - 8)) {
			shatter((ServerWorld) world, null, getPos());
		}
	}

	private void shatter(ServerWorld world, Entity struck, Vec3d at) {
		boolean wet = isTouchingWater() || world.getFluidState(BlockPos.ofFloored(at)).isIn(FluidTags.WATER);
		boolean lit = lit() && !wet;
		world.playSound(null, at.x, at.y, at.z, GolfGti.MOLOTOV_BREAK, SoundCategory.NEUTRAL, 1f, 0.9f + this.random.nextFloat() * 0.2f);
		discard();
		if (wet) {
			world.spawnParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 12, 0.3, 0.1, 0.3, 0.1);
			return;
		}
		Vec3d back = getVelocity().lengthSquared() > 1e-6 ? getVelocity().normalize().multiply(0.15) : Vec3d.ZERO;
		BlockPos centre = BlockPos.ofFloored(struck != null ? struck.getPos() : at.subtract(back));
		BlockPos first = spread(world, centre);
		boolean fire = lit && world.getGameRules().getBoolean(GameRules.DO_FIRE_TICK);
		if (fire) {
			if (getOwner() instanceof net.minecraft.server.network.ServerPlayerEntity thrower) {
				dev.golfgti.crime.Protection.fire(world, thrower, BlockPos.ofFloored(at));
			}
			if (first != null) {
				FuelSpillBlock.ignite(world, first);
			}
			world.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.NEUTRAL, 1f, 0.7f);
			world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.NEUTRAL, 1f, 0.8f);
			world.spawnParticles(ParticleTypes.FLAME, at.x, at.y + 0.2, at.z, 40, 1.1, 0.3, 1.1, 0.06);
			world.spawnParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 8, 0.6, 0.1, 0.6, 0);
		}
		Vec3d mid = struck != null ? struck.getPos() : at;
		if (lit) {
			double r = Molotov.RADIUS;
			for (Entity e : world.getOtherEntities(this, new Box(mid.x - r, mid.y - 1.5, mid.z - r, mid.x + r, mid.y + 2, mid.z + r))) {
				if (e instanceof LivingEntity living && living.isAlive() && !living.isFireImmune()) {
					living.setOnFireFor(e == struck ? Molotov.DIRECT_BURN : Molotov.SPLASH_BURN);
				} else if (e instanceof GolfEntity car) {
					car.bodywork.ignite(120 + this.random.nextInt(200));
				}
			}
		}
		if (struck instanceof LivingEntity living) {
			living.damage(world.getDamageSources().thrown(this, getOwner()), 2f);
		}
		for (VillagerEntity villager : world.getEntitiesByClass(VillagerEntity.class, Box.of(at, 48, 24, 48), LivingEntity::isAlive)) {
			Trauma.frighten(villager);
		}
	}

	/** Pours the pool over the ground round the centre, each cell reached from one already wet, a step down or up. */
	/** Returns where the pool begins, or null if nothing could be poured. */
	private static BlockPos spread(ServerWorld world, BlockPos centre) {
		FuelSpillBlock spill = (FuelSpillBlock) GolfGti.FUEL_SPILL;
		BlockPos first = null;
		Map<Long, BlockPos> poured = new HashMap<>();
		for (int[] c : Molotov.pool()) {
			boolean joined = c[0] == 0 && c[1] == 0 || poured.containsKey(key(c[0] + 1, c[1])) || poured.containsKey(key(c[0] - 1, c[1])) || poured.containsKey(key(c[0], c[1] + 1)) || poured.containsKey(key(c[0], c[1] - 1));
			if (!joined) {
				continue;
			}
			for (int dy : new int[] {0, -1, 1, -2}) {
				BlockPos at = centre.add(c[0], dy, c[1]);
				if (spill.pours(world, at)) {
					world.setBlockState(at, spill.getDefaultState());
					poured.put(key(c[0], c[1]), at);
					first = first == null ? at : first;
					break;
				}
			}
		}
		return first;
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
	}

	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putBoolean("Lit", lit());
	}

	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		this.dataTracker.set(LIT, nbt.getBoolean("Lit"));
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 96 * 96;
	}

	public float spin(float tickDelta) {
		return MathHelper.lerp(tickDelta, this.prevSpin, this.spin);
	}

	@Override
	protected boolean canHit(Entity entity) {
		return super.canHit(entity) && (entity instanceof LivingEntity || entity instanceof HitPartEntity || entity instanceof GolfEntity);
	}
}
