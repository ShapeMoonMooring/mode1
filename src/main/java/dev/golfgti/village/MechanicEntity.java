package dev.golfgti.village;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.world.World;

/** The mechanic of the village garage: he sells spares, workshop equipment and the garage's furniture. */
public class MechanicEntity extends MerchantEntity {
	/** He is not a villager with a day's stock: what he sells does not run out. */
	static final int STOCK = 100000;
	/** How long it takes him to turn to a customer and back, in ticks. */
	public static final int ATTEND = 12;
	private static final TrackedData<Integer> ATTENTION = DataTracker.registerData(MechanicEntity.class, TrackedDataHandlerRegistry.INTEGER);

	public MechanicEntity(EntityType<? extends MechanicEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(ATTENTION, 0);
	}

	/** 0 to {@link #ATTEND}: how far he has turned to a customer, for the client to pose him by. */
	public int attention() {
		return this.dataTracker.get(ATTENTION);
	}

	@Override
	protected void initGoals() {
		ShopNpc.goals(this, this.goalSelector);
	}

	@Override
	protected void fillRecipes() {
		TradeOfferList offers = getOffers();
		for (Village.Ware ware : Village.mechanicStock()) {
			offers.add(new TradeOffer(new TradedItem(Items.EMERALD, ware.emeralds()), new ItemStack(ware.item(), ware.count()), STOCK, 0, 0f));
		}
	}

	@Override
	protected void afterUsing(TradeOffer offer) {
	}

	@Override
	public boolean isLeveledMerchant() {
		return false;
	}

	@Override
	public ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (!isAlive() || hasCustomer() || player.isSpectator()) {
			return super.interactMob(player, hand);
		}
		if (!getWorld().isClient && !getOffers().isEmpty()) {
			setCustomer(player);
			sendOffers(player, getDisplayName(), 1);
		}
		return ActionResult.success(getWorld().isClient);
	}

	@Override
	public PassiveEntity createChild(ServerWorld world, PassiveEntity mate) {
		return null;
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		ShopNpc.keepHome(this);
		int now = attention();
		int next = MathHelper.clamp(now + (hasCustomer() ? 1 : -1), 0, ATTEND);
		if (next != now) {
			this.dataTracker.set(ATTENTION, next);
		}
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
		// His list comes from the mod, not from the save: a mechanic met in an older version sells today's stock at today's prices
		this.offers = null;
		ShopNpc.read(this, nbt);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return hasCustomer() ? SoundEvents.ENTITY_VILLAGER_TRADE : SoundEvents.ENTITY_VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_VILLAGER_DEATH;
	}

	@Override
	protected SoundEvent getTradingSound(boolean sold) {
		return sold ? SoundEvents.ENTITY_VILLAGER_YES : SoundEvents.ENTITY_VILLAGER_NO;
	}

	@Override
	public SoundEvent getYesSound() {
		return SoundEvents.ENTITY_VILLAGER_YES;
	}
}
