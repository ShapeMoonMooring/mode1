package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.net.CarActionPayload;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DyeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.item.MiningToolItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import static dev.golfgti.entity.GolfEntity.*;

/** Player interaction: using the car, hitting it, and switch actions from the driver. */
final class CarInteraction {
	private final GolfEntity car;

	CarInteraction(GolfEntity car) {
		this.car = car;
	}

	/** High range, low range, low range with hill-descent control, and high again. The range is changed at a crawl. */
	private void transferCase(ServerPlayerEntity player) {
		if (car.spec.lowRange <= 0) {
			player.sendMessage(Text.translatable("golfgti.msg.transfer_none"), true);
			return;
		}
		int bits = car.machineBits();
		boolean low = (bits & Machinery.LOW_RANGE) != 0;
		boolean descent = (bits & Machinery.DESCENT) != 0;
		if (low && !descent) {
			car.setMachineBits(bits | Machinery.DESCENT);
			player.sendMessage(Text.translatable("golfgti.msg.transfer_descent"), true);
		} else if (Math.abs(car.speed) > 3f) {
			player.sendMessage(Text.translatable("golfgti.msg.transfer_fast"), true);
			return;
		} else if (low) {
			car.setMachineBits(bits & ~(Machinery.LOW_RANGE | Machinery.DESCENT));
			player.sendMessage(Text.translatable("golfgti.msg.transfer_high"), true);
		} else {
			car.setMachineBits(bits | Machinery.LOW_RANGE);
			player.sendMessage(Text.translatable("golfgti.msg.transfer_low"), true);
		}
		car.playSound(GolfGti.SHIFT, 0.9f, 0.6f);
	}

	private void tyrePressure(ServerPlayerEntity player) {
		if (!car.spec.airdown) {
			player.sendMessage(Text.translatable("golfgti.msg.tyres_none"), true);
			return;
		}
		if (Math.abs(car.speed) > 1.5f) {
			player.sendMessage(Text.translatable("golfgti.msg.tyres_stop"), true);
			return;
		}
		boolean soft = !car.isAiredDown();
		car.setMachineBits(soft ? car.machineBits() | Machinery.AIRED_DOWN : car.machineBits() & ~Machinery.AIRED_DOWN);
		car.playSound(net.minecraft.sound.SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.35f, soft ? 1.8f : 1.2f);
		player.sendMessage(Text.translatable(soft ? "golfgti.msg.tyres_soft" : "golfgti.msg.tyres_road"), true);
	}

	public void handleAction(int action, ServerPlayerEntity player) {
		switch (action) {
			case CarActionPayload.IGNITION -> {
				if (car.getEngineState() == ENGINE_OFF) {
					car.getDataTracker().set(ENGINE, ENGINE_CRANKING);
					car.crankTicks = car.getFuel() > 0 ? 18 : 30;
					car.playSound(GolfGti.STARTER, 1.0f, 1.0f);
				} else {
					car.getDataTracker().set(ENGINE, ENGINE_OFF);
					car.playSound(GolfGti.SWITCH, 0.8f, 0.7f);
				}
			}
			case CarActionPayload.LIGHTS -> {
				int next = (car.getLights() + 1) % 3;
				car.getDataTracker().set(LIGHTS, next);
				if (next != LIGHTS_LOW) {
					car.setSwitch(F_HIGH_BEAM, false);
				}
				car.playSound(GolfGti.SWITCH, 0.7f, 1.1f);
			}
			case CarActionPayload.HIGH_BEAM -> {
				if (car.getLights() == LIGHTS_LOW) {
					car.setSwitch(F_HIGH_BEAM, !car.hasSwitch(F_HIGH_BEAM));
					car.playSound(GolfGti.SWITCH, 0.7f, 1.3f);
				}
			}
			case CarActionPayload.SIGNAL_LEFT -> {
				boolean on = !car.hasSwitch(F_LEFT);
				car.setSwitch(F_RIGHT, false);
				car.setSwitch(F_LEFT, on);
			}
			case CarActionPayload.SIGNAL_RIGHT -> {
				boolean on = !car.hasSwitch(F_RIGHT);
				car.setSwitch(F_LEFT, false);
				car.setSwitch(F_RIGHT, on);
			}
			case CarActionPayload.SIGNAL_OFF -> {
				car.setSwitch(F_LEFT, false);
				car.setSwitch(F_RIGHT, false);
			}
			case CarActionPayload.HAZARD -> {
				car.setSwitch(F_HAZARD, !car.hasSwitch(F_HAZARD));
				car.playSound(GolfGti.SWITCH, 0.7f, 1.0f);
			}
			case CarActionPayload.HORN_ON -> car.setSwitch(F_HORN, true);
			case CarActionPayload.HORN_OFF -> car.setSwitch(F_HORN, false);
			case CarActionPayload.WIPERS -> {
				if (car.spec.bike) {
					return;
				}
				car.setSwitch(F_WIPERS, !car.hasSwitch(F_WIPERS));
				car.playSound(GolfGti.SWITCH, 0.7f, 1.2f);
			}
			case CarActionPayload.HANDBRAKE -> {
				if (car.isOverturned()) {
					// The handbrake key doubles as "rock the car back onto its wheels"
					car.getDataTracker().set(RIGHT_SEQ, car.getDataTracker().get(RIGHT_SEQ) + 1);
					return;
				}
				car.setSwitch(F_HANDBRAKE, !car.hasSwitch(F_HANDBRAKE));
				car.playSound(GolfGti.SWITCH, 0.9f, car.hasSwitch(F_HANDBRAKE) ? 0.55f : 0.8f);
			}
			case CarActionPayload.AUTO_SHIFT -> {
				car.setSwitch(F_AUTO_SHIFT, !car.hasSwitch(F_AUTO_SHIFT));
				player.sendMessage(Text.translatable(car.hasSwitch(F_AUTO_SHIFT) ? "golfgti.msg.auto_on" : "golfgti.msg.auto_off"), true);
			}
			case CarActionPayload.STALL, CarActionPayload.BUMP_START -> car.gearbox.handleEngineRequest(action);
			case CarActionPayload.WINDOW -> {
				if (car.spec.bike) {
					return;
				}
				// Everybody winds the window on their own side of the car
				int window = car.getPassengerList().indexOf(player) % 2 == 0 ? F_WINDOW_L : F_WINDOW_R;
				car.setSwitch(window, !car.hasSwitch(window));
				car.playSound(GolfGti.SWITCH, 0.7f, car.hasSwitch(window) ? 0.7f : 0.9f);
			}
			case CarActionPayload.TOOL -> {
				if (car.spec.siren) {
					// Off, lights, lights and siren, and off again
					boolean lights = car.hasSwitch(F_TOOL);
					boolean siren = car.hasSwitch(F_SIREN);
					car.setSwitch(F_TOOL, !(lights && siren));
					car.setSwitch(F_SIREN, lights && !siren);
					car.playSound(GolfGti.SWITCH, 0.9f, lights && siren ? 0.5f : 0.65f);
					player.sendMessage(Text.translatable("golfgti.msg.siren_" + (!lights ? "lights" : siren ? "off" : "on")), true);
				} else if (car.spec.locks) {
					// Open, the centre, the rear as well, all three, and open again: the order the switches are numbered in
					int level = (car.lockLevel() + 1) % 4;
					car.setSwitch(F_TOOL, (level & 1) != 0);
					car.setSwitch(F_SIREN, (level & 2) != 0);
					car.playSound(GolfGti.SWITCH, 0.9f, level == 0 ? 0.5f : 0.65f);
					player.sendMessage(Text.translatable("golfgti.msg.locks_" + level), true);
				} else if (car.spec.tool != VehicleSpec.TOOL_NONE) {
					car.setSwitch(F_TOOL, !car.hasSwitch(F_TOOL));
					car.playSound(GolfGti.SWITCH, 0.9f, car.hasSwitch(F_TOOL) ? 0.5f : 0.65f);
					String key = car.spec.tool == VehicleSpec.TOOL_BLADE ? "golfgti.msg.blade_" : "golfgti.msg.tipper_";
					player.sendMessage(Text.translatable(key + (car.hasSwitch(F_TOOL) ? "on" : "off")), true);
				}
			}
			case CarActionPayload.LOCK -> car.ownership.toggleLockFromInside(player);
			case CarActionPayload.WINCH -> car.winch.toggle(player);
			case CarActionPayload.TRANSFER -> transferCase(player);
			case CarActionPayload.TYRE_PRESSURE -> tyrePressure(player);
			case CarActionPayload.MANUAL_CLUTCH -> {
				car.setSwitch(F_MANUAL_CLUTCH, !car.hasSwitch(F_MANUAL_CLUTCH));
				player.sendMessage(Text.translatable(car.hasSwitch(F_MANUAL_CLUTCH) ? "golfgti.msg.clutch_on" : "golfgti.msg.clutch_off"), true);
			}
			default -> car.machinery.action(action, player);
		}
	}

	public ActionResult interact(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		World world = car.getWorld();
		if (car.sceneHeld()) {
			// Somebody is on it: no doors, no workshop, no way in
			if (!world.isClient) {
				player.sendMessage(net.minecraft.text.Text.translatable("message.golfgti.car_in_use"), true);
			}
			return ActionResult.success(world.isClient);
		}
		if (stack.isOf(GolfGti.CAR_KEY)) {
			if (!world.isClient) {
				car.ownership.useKey(player, stack);
			}
			return ActionResult.success(world.isClient);
		}
		if (car.ownership.canAccess(player)) {
			ActionResult boot = Drag.useCar(car, player, hand);
			if (boot != null) {
				return boot;
			}
		}
		if (!car.ownership.canAccess(player) && !car.isOverturned() && !(stack.isOf(Items.WATER_BUCKET) && car.isBroken(P_FIRE))) {
			// Locked: no doors, no tailgate, no fuel cap, no workshop, without the key
			car.ownership.refuse(player);
			return ActionResult.success(world.isClient);
		}
		ActionResult serviced = car.bodywork.service(player, stack);
		if (serviced != null && serviced != ActionResult.PASS) {
			return serviced;
		}
		if (stack.isOf(GolfGti.FUEL_CANISTER)) {
			if (car.getFuel() > car.spec.tank - 0.5f) {
				return ActionResult.PASS;
			}
			if (!world.isClient) {
				car.getDataTracker().set(FUEL, Math.min(car.spec.tank, car.getFuel() + 10f));
				if (!player.getAbilities().creativeMode) {
					stack.decrement(1);
				}
				car.playSound(SoundEvents.ITEM_BUCKET_EMPTY, 0.8f, 1.2f);
				player.sendMessage(Text.translatable("golfgti.msg.fuel", Math.round(car.getFuel()), Math.round(car.spec.tank)), true);
			}
			return ActionResult.success(world.isClient);
		}
		if (stack.isOf(Items.WATER_BUCKET) && car.isBroken(P_FIRE)) {
			if (!world.isClient) {
				car.bodywork.putOutFire();
			}
			return ActionResult.success(world.isClient);
		}
		if (stack.isOf(Items.IRON_BLOCK) && car.isBroken(P_SHELL) && !car.isBroken(P_FIRE)) {
			if (!world.isClient) {
				car.bodywork.refit();
				if (!player.getAbilities().creativeMode) {
					stack.decrement(1);
				}
				car.playSound(SoundEvents.BLOCK_ANVIL_USE, 0.8f, 0.8f);
				player.sendMessage(Text.translatable("golfgti.msg.refit"), true);
			}
			return ActionResult.success(world.isClient);
		}
		if (stack.isOf(Items.IRON_INGOT) && car.isDamaged() && !car.isBroken(P_FIRE)) {
			if (!world.isClient) {
				car.bodywork.repair();
				if (!player.getAbilities().creativeMode) {
					stack.decrement(1);
				}
				car.playSound(SoundEvents.BLOCK_ANVIL_USE, 0.6f, 1.3f);
				player.sendMessage(Text.translatable("golfgti.msg.repair", Math.round((1f - car.getBodyDamage()) * 100f), Math.round(car.getEngineHealth() * 100f)), true);
			}
			return ActionResult.success(world.isClient);
		}
		if (stack.getItem() instanceof DyeItem dye) {
			int color = dye.getColor().getEntityColor() & 0xFFFFFF;
			if (color == car.getFittedColor()) {
				return ActionResult.PASS;
			}
			if (!world.isClient) {
				car.respray(color);
				if (!player.getAbilities().creativeMode) {
					stack.decrement(1);
				}
				car.playSound(SoundEvents.ITEM_DYE_USE, 1.0f, 1.0f);
			}
			return ActionResult.success(world.isClient);
		}
		ActionResult worked = car.machinery.interact(player, stack, hand);
		if (worked != null) {
			return worked;
		}
		if (car.isOverturned()) {
			// Heave it back onto its wheels
			if (!world.isClient) {
				car.getDataTracker().set(RIGHT_SEQ, car.getDataTracker().get(RIGHT_SEQ) + 1);
				car.playSound(GolfGti.DOOR, 0.9f, 0.6f);
			}
			return ActionResult.success(world.isClient);
		}
		if (car.isLocked()) {
			// Neither the doors nor the tailgate open without the key
			if (!world.isClient) {
				car.playSound(GolfGti.SWITCH, 0.8f, 0.6f);
				player.sendMessage(Text.translatable("golfgti.msg.is_locked"), true);
			}
			return ActionResult.success(world.isClient);
		}
		if (player.shouldCancelInteraction() && !car.isBroken(P_REAR_CLIP)) {
			if (!world.isClient) {
				player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
						(syncId, inventory, p) -> new GenericContainerScreenHandler(TRUNK_SCREENS.get(car.spec.trunkRows - 1), syncId, inventory, car.trunk, car.spec.trunkRows),
						Text.translatable("container.golfgti.trunk")));
				car.playSound(GolfGti.DOOR, 0.7f, 0.8f);
			}
			return ActionResult.success(world.isClient);
		}
		if (world.isClient) {
			return ActionResult.SUCCESS;
		}
		return player.startRiding(car) ? ActionResult.CONSUME : ActionResult.PASS;
	}

	public boolean damage(DamageSource source, float amount) {
		if (car.getWorld().isClient || car.isRemoved()) {
			return true;
		}
		if (car.isInvulnerableTo(source) || car.exploding) {
			return false;
		}
		if (source.getAttacker() instanceof PlayerEntity vandal && !car.ownership.canAccess(vandal)) {
			// A locked vehicle cannot be smashed up, set alight or broken into pieces by somebody without its key
			car.ownership.refuse(vandal);
			return false;
		}
		if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
			// A blast nearby batters the side facing it and may set the car alight
			Vec3d from = source.getPosition();
			Vec3d away = from == null ? new Vec3d(0, 0, 1) : car.getPos().subtract(from).multiply(1, 0, 1);
			away = away.lengthSquared() < 1.0e-4 ? new Vec3d(0, 0, 1) : away.normalize();
			double yaw = Math.toRadians(car.getYaw());
			double fx = -Math.sin(yaw);
			double fz = Math.cos(yaw);
			float force = Math.min(30f, amount * 1.2f);
			car.crash.applyImpact((float) (away.x * fx + away.z * fz) * force, (float) (away.x * fz - away.z * fx) * force, 0, 0, false);
			if (car.spec.tears && amount > 16f * car.bodywork.tearResist()) {
				// Close by, the blast takes off whatever faces it, or lifts the roof
				double along = away.x * fx + away.z * fz;
				car.bodywork.tearShell(along > 0.6 ? P_REAR_CLIP : along < -0.6 ? P_FRONT_CLIP : P_ROOF, away.multiply(MathHelper.clamp(amount / 45f, 0.4f, 0.9f)), 1.4f);
			}
			if (amount > 8f && car.getFuel() > 0.5f && car.getRandom().nextFloat() < 0.5f) {
				car.bodywork.ignite(100 + car.getRandom().nextInt(200));
			}
			return true;
		}
		if (source.isIn(DamageTypeTags.IS_FIRE)) {
			if (source.isOf(net.minecraft.entity.damage.DamageTypes.LAVA) || car.getRandom().nextFloat() < 0.05f) {
				car.bodywork.ignite(60 + car.getRandom().nextInt(200));
			}
			return false;
		}
		if (source.getSource() instanceof ProjectileEntity projectile) {
			// An arrow or a trident goes through the glass on the side it comes from
			float[] dir = car.bodywork.bearing(projectile.getPos());
			int pane = Math.abs(dir[0]) > 0.75f ? dir[0] > 0 ? P_WINDSCREEN : P_REAR_GLASS : dir[1] > 0 ? P_GLASS_L : P_GLASS_R;
			if (!car.isBroken(pane)) {
				car.bodywork.breakGlass(pane, projectile.getPos());
			}
			return true;
		}
		if (source.getAttacker() instanceof LivingEntity mob && !(mob instanceof PlayerEntity)) {
			// A golem or a ravager leaves dents; it does not pack the car up
			car.bodywork.batter(mob.getPos(), Math.min(14f, 3f + amount));
			return true;
		}
		if (source.getAttacker() instanceof PlayerEntity vandalising && !vandalising.getAbilities().creativeMode) {
			ItemStack held = vandalising.getMainHandStack();
			if (held.getItem() instanceof MiningToolItem || held.getItem() instanceof MaceItem) {
				car.bodywork.smash(vandalising, held);
				return true;
			}
			if (held.getItem() instanceof SwordItem || held.isOf(Items.SHEARS)) {
				car.bodywork.slash(vandalising, held);
				return true;
			}
		}
		car.damageTaken += amount * 10f;
		car.emitGameEvent(GameEvent.ENTITY_DAMAGE, source.getAttacker());
		boolean creative = source.getAttacker() instanceof PlayerEntity player && player.getAbilities().creativeMode;
		if (creative || car.damageTaken > 60f) {
			if (!creative && car.getWorld().getGameRules().getBoolean(GameRules.DO_ENTITY_DROPS)) {
				// A burnt-out wreck is only worth its scrap
				if (car.getChar() > 0.9f) {
					car.dropStack(new ItemStack(Items.IRON_INGOT, 3));
				} else {
					car.dropItem(car.spec.item());
				}
			}
			ItemScatterer.spawn(car.getWorld(), car, car.trunk);
			car.discard();
		} else {
			car.playSound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 0.6f, 1.4f);
		}
		return true;
	}
}
