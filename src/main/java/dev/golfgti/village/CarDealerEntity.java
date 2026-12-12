package dev.golfgti.village;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** The salesman of the village car shop: talking to him opens the showroom list. */
public class CarDealerEntity extends PathAwareEntity {
	public CarDealerEntity(EntityType<? extends CarDealerEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	@Override
	protected void initGoals() {
		ShopNpc.goals(this, this.goalSelector);
	}

	@Override
	protected ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (!isAlive() || player.isSpectator()) {
			return ActionResult.PASS;
		}
		if (hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity server) {
			Dealership.open(server, this);
		}
		return ActionResult.success(getWorld().isClient);
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		ShopNpc.keepHome(this);
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return ShopNpc.immune(source) || super.isInvulnerableTo(source);
	}

	@Override
	public boolean cannotDespawn() {
		return true;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		ShopNpc.write(this, nbt);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		ShopNpc.read(this, nbt);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VILLAGER_DEATH;
	}
}
