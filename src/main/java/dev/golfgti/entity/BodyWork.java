package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import static dev.golfgti.entity.GolfEntity.*;

/** Body wear and repair: torn panels and shell, glass, fire, fuse, explosion, refit and repair cost. */
final class BodyWork {
	private final GolfEntity car;

	BodyWork(GolfEntity car) {
		this.car = car;
	}

	/**
	 * What the workshop charges to put the vehicle right, in emeralds: dents, torn-off panels and sections, glass,
	 * tyres, the engine and burnt paint; 0 if there is nothing to do. Reckoned from what clients know too.
	 */
	public int repairCost() {
		int parts = car.getParts() & ~P_FIRE;
		if (car.getDataTracker().get(DAMAGE) == 0L && parts == 0 && car.getLoose() == 0 && car.getEngineHealth() >= 1f && car.getChar() <= 0f) {
			// Sound, but perhaps due a service: scraped paint, worn tyres or pads
			return car.getDataTracker().get(SCRAPES) != 0 || car.getTyreWear() > 0.3f || car.getPadWear() > 0.3f ? 1 : 0;
		}
		float cost = 2f + 10f * car.getBodyDamage() + 8f * (1f - car.getEngineHealth()) + 0.5f * Integer.bitCount(parts) + 0.25f * Integer.bitCount(car.getLoose())
				+ 4f * Integer.bitCount(parts & P_SHELL) + 12f * car.getChar();
		return MathHelper.clamp(MathHelper.ceil(cost), 2, 48);
	}

	/** The workshop's repair: everything bent, broken, torn off, worn or burnt is made good, and the car is washed. */
	public void workshopRepair() {
		car.setZones(new float[ZONES]);
		car.getDataTracker().set(PARTS, 0);
		car.getDataTracker().set(LOOSE, 0);
		car.getDataTracker().set(ENGINE_HEALTH, 1f);
		car.getDataTracker().set(CHAR, 0f);
		car.getDataTracker().set(SCRAPES, 0);
		car.fuse = -1;
		car.fireAge = 0;
		car.tyreWearExact = 0f;
		car.padWearExact = 0f;
		car.coolantExact = 1f;
		car.getDataTracker().set(COOLANT, 1f);
		car.dirtExact = 0f;
		car.tempExact = Math.min(car.tempExact, 0.4f);
		car.getDataTracker().set(TYRE_WEAR, 0f);
		car.getDataTracker().set(PAD_WEAR, 0f);
		car.getDataTracker().set(DIRT, 0f);
		car.getDataTracker().set(BLOOD, 0);
		car.getDataTracker().set(TYRE_BLOOD, 0);
		car.getDataTracker().set(SCREEN_BLOOD, 0);
		car.getDataTracker().set(TEMP, Math.min(1f, car.tempExact));
	}

	/** Wheel and tyre work is done with the car standing still and empty. */
	boolean canWorkOnWheels(PlayerEntity player) {
		if (Math.abs(car.speed) > 0.5f || car.hasPassengers()) {
			player.sendMessage(Text.translatable("golfgti.msg.wheels_moving"), true);
			return false;
		}
		return true;
	}

	/** Workshop items: a spare wheel, a set of tyres, brake pads, coolant. Returns null if the stack is none of them. */
	ActionResult service(PlayerEntity player, ItemStack stack) {
		boolean done;
		if (stack.isOf(GolfGti.SPARE_WHEEL)) {
			// A missing wheel first, then a flat one
			int wheel = -1;
			for (int i = 3; i >= 0; i--) {
				if (car.isWheelLost(i) || wheel < 0 && car.isTyreFlat(i) || wheel >= 0 && !car.isWheelLost(wheel) && car.isWheelLost(i)) {
					wheel = i;
				}
			}
			if (wheel < 0) {
				return ActionResult.PASS;
			}
			done = car.getWorld().isClient || canWorkOnWheels(player);
			if (done && !car.getWorld().isClient) {
				car.getDataTracker().set(PARTS, car.getParts() & ~(P_WHEEL << wheel) & ~(P_TYRE << wheel));
				car.playSound(SoundEvents.BLOCK_ANVIL_PLACE, 0.5f, 1.5f);
				player.sendMessage(Text.translatable("golfgti.msg.wheel_fitted"), true);
			}
		} else if (stack.isOf(GolfGti.TYRE_SET)) {
			int flats = P_TYRE | P_TYRE << 1 | P_TYRE << 2 | P_TYRE << 3;
			if (car.getTyreWear() < 0.05f && (car.getParts() & flats) == 0) {
				return ActionResult.PASS;
			}
			done = car.getWorld().isClient || canWorkOnWheels(player);
			if (done && !car.getWorld().isClient) {
				car.tyreWearExact = 0f;
				car.getDataTracker().set(TYRE_WEAR, 0f);
				car.getDataTracker().set(PARTS, car.getParts() & ~flats);
				car.playSound(SoundEvents.BLOCK_ANVIL_PLACE, 0.5f, 1.5f);
				player.sendMessage(Text.translatable("golfgti.msg.tyres_fitted"), true);
			}
		} else if (stack.isOf(GolfGti.BRAKE_PADS)) {
			if (car.getPadWear() < 0.05f) {
				return ActionResult.PASS;
			}
			done = true;
			if (!car.getWorld().isClient) {
				car.padWearExact = 0f;
				car.getDataTracker().set(PAD_WEAR, 0f);
				car.brakeHeat = 0f;
				car.playSound(SoundEvents.BLOCK_ANVIL_PLACE, 0.4f, 1.8f);
				player.sendMessage(Text.translatable("golfgti.msg.pads_fitted"), true);
			}
		} else if (stack.isOf(GolfGti.COOLANT)) {
			if (!car.isBroken(P_RADIATOR) && car.getTemp() < 0.75f && car.getCoolant() >= Wear.COOLANT_TOP_UP) {
				return ActionResult.PASS;
			}
			done = true;
			if (!car.getWorld().isClient) {
				// Sealant in the bottle stops the leak; the fresh coolant brings the needle down
				car.getDataTracker().set(PARTS, car.getParts() & ~P_RADIATOR);
				car.tempExact = Math.min(car.tempExact, 0.4f);
				car.getDataTracker().set(TEMP, car.tempExact);
				car.coolantExact = 1f;
				car.getDataTracker().set(COOLANT, 1f);
				car.playSound(SoundEvents.ITEM_BOTTLE_EMPTY, 0.8f, 1.0f);
				player.sendMessage(Text.translatable("golfgti.msg.coolant_filled"), true);
			}
		} else {
			return null;
		}
		if (done && !car.getWorld().isClient && !player.getAbilities().creativeMode) {
			stack.decrement(1);
		}
		return ActionResult.success(car.getWorld().isClient);
	}

	/** Sets the car alight. With fuel on board the tank goes up once the fire has burnt for {@code fuseTicks}. */
	void ignite(int fuseTicks) {
		if (car.getWorld().isClient || car.isBroken(P_FIRE) || car.isTouchingWater()) {
			return;
		}
		car.getDataTracker().set(PARTS, car.getParts() | P_FIRE);
		car.fireAge = 0;
		car.fuse = fuseTicks;
	}

	void putOutFire() {
		car.getDataTracker().set(PARTS, car.getParts() & ~P_FIRE);
		car.fuse = -1;
		car.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.9f, 1.0f);
	}

	void syncCoarse(TrackedData<Float> key, float value) {
		float shown = car.getDataTracker().get(key);
		if (Math.abs(shown - value) >= 0.01f || shown != value && (value <= 0f || value >= 1f)) {
			car.getDataTracker().set(key, value);
		}
	}

	/** Slow things: coolant temperature, tyre wear, dirt, scraped paint, and loose parts working their way off. */
	void tickWear(float absSpeed) {
		World world = car.getWorld();
		if (car.isEngineRunning()) {
			float load = car.throttle * car.rpm / 7000f;
			// Without coolant the temperature runs away; with it the thermostat holds it near the middle
			// and with too little of it, or under a desert sun, it holds it higher than that
			float hot = world.getBiome(car.getBlockPos()).value().getTemperature() >= 1.5f ? 0.05f : 0f;
			car.tempExact += car.isBroken(P_RADIATOR) ? 0.0007f + load * 0.0016f : (0.5f + load * 0.14f + hot + Wear.shortageHeat(car.getCoolant()) - car.tempExact) * 0.004f;
			if (!world.isClient) {
				// It boils off with work, and runs out of a holed radiator in under a minute
				car.coolantExact = Math.max(0f, car.coolantExact - (car.isBroken(P_RADIATOR) ? 0.001f : Wear.boilOff(load, car.tempExact)));
				syncCoarse(COOLANT, car.coolantExact);
			}
		} else {
			car.tempExact -= car.tempExact * 0.0015f;
		}
		if (car.isTouchingWater()) {
			car.tempExact -= 0.01f;
		}
		car.tempExact = MathHelper.clamp(car.tempExact, 0f, 1.3f);
		syncCoarse(TEMP, Math.min(1f, car.tempExact));

		boolean ground = car.isOnGround();
		boolean sliding = ground && (car.hasDriveFlag(D_SKID) || car.hasDriveFlag(D_WHEELSPIN)) && !car.isOverturned();
		car.tyreWearExact = Math.min(1f, car.tyreWearExact + absSpeed * 2.0e-7f + (sliding ? 0.0005f : 0f));
		syncCoarse(TYRE_WEAR, car.tyreWearExact);
		if (car.hasDriveFlag(D_BRAKE)) {
			car.padWearExact = Math.min(1f, car.padWearExact + absSpeed * Wear.PAD_RATE);
			syncCoarse(PAD_WEAR, car.padWearExact);
			if (!world.isClient && car.padWearExact >= Wear.PADS_GONE && absSpeed > 3f && car.age % 12 == 0) {
				// Steel on the disc
				car.playSound(GolfGti.GRIND, 0.5f, 0.6f + car.getRandom().nextFloat() * 0.1f);
			}
		}
		if (sliding && car.tyreWearExact >= 1f && car.getRandom().nextFloat() < 0.01f) {
			// Down to the canvas: one of them lets go
			int tyre = P_TYRE << car.getRandom().nextInt(4);
			if (!car.isBroken(tyre)) {
				car.getDataTracker().set(PARTS, car.getParts() | tyre);
				car.playSound(GolfGti.BURST, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
			}
		}

		boolean rain = world.hasRain(car.getBlockPos().up(2));
		Surface under = ground ? car.physics.surfaceUnder() : Surface.ROAD;
		if (ground) {
			Ground.roll(car, under, rain);
		}
		Spray.tick(car, rain, ground);
		if (under.loose && under != Surface.SNOW && absSpeed > 2f) {
			car.dirtExact += absSpeed * (rain ? 2.4e-5f : 8.0e-6f);
		}
		if (rain) {
			car.dirtExact -= 0.0008f;
		}
		if (car.isTouchingWater()) {
			car.dirtExact -= 0.02f;
		}
		car.dirtExact = MathHelper.clamp(car.dirtExact, 0f, 1f);
		syncCoarse(DIRT, car.dirtExact);
		// Rain washes the blood off slowly and water at once; on the tyres it also wears off on the road
		if (car.getDataTracker().get(BLOOD) != 0 || car.getDataTracker().get(TYRE_BLOOD) != 0) {
			float wash = car.isTouchingWater() ? -0.02f : rain && car.age % 20 == 0 ? -0.004f : 0f;
			for (int where = BLOOD_NOSE; wash < 0f && where <= BLOOD_SILLS; where++) {
				car.addBlood(where, wash);
			}
			if (ground && car.getDataTracker().get(TYRE_BLOOD) != 0) {
				// Every block rolled prints a little of it onto the road: a soaked tyre is clean again after some 100
				car.bloodRolled += (float) Math.hypot(car.stepX(), car.stepZ());
				int steps = (int) (car.bloodRolled * TYRE_BLOOD_WEAR);
				if (steps > 0) {
					if (car.getBlood(BLOOD_WHEELS) > 0.3f && absSpeed > 4f) {
						// At speed some of what leaves the tyres is thrown up into the arches and along the sills
						car.addBlood(BLOOD_SILLS, steps * 0.6f / 255f);
					}
					car.bloodRolled -= steps / TYRE_BLOOD_WEAR;
					car.addBlood(BLOOD_WHEELS, -steps / 255f);
				}
				BloodTracks.roll(car);
			}
		}
		// On the windscreen the wipers take it off in a few sweeps, quicker in rain, but only where they reach;
		// what is left round the edges goes as it does from the paint
		if (car.getDataTracker().get(SCREEN_BLOOD) != 0) {
			float wash = car.isTouchingWater() ? -0.02f : rain && car.age % 20 == 0 ? -0.004f : 0f;
			if (wash < 0f) {
				car.addScreenBlood(true, wash);
				car.addScreenBlood(false, wash);
			}
			if (car.hasSwitch(F_WIPERS) && car.age % 4 == 0) {
				car.addScreenBlood(true, rain ? -0.1f : -0.06f);
			}
		}

		double slide = Math.hypot(car.getX() - car.prevX, car.getZ() - car.prevZ) * 20;
		if (ground && slide > 1 && Math.abs(car.roll) > 50f) {
			// Sliding along on its roof or a side takes the paint off, and the mirror with it
			boolean onRoof = Math.abs(car.roll) > 135f;
			boolean leftDown = car.roll < 0f;
			car.addScrape(onRoof ? SCRAPE_ROOF : leftDown ? SCRAPE_LEFT : SCRAPE_RIGHT, 4);
			int mirror = onRoof ? 0 : leftDown ? L_MIRROR_L : L_MIRROR_R;
			if (mirror != 0 && !car.isLoose(mirror)) {
				car.getDataTracker().set(LOOSE, car.getLoose() | mirror);
				car.crash.shed(mirror, Vec3d.ZERO, 0.4f);
			}
		}

		int loose = car.getLoose();
		if (loose != 0 && absSpeed > 8f && ground) {
			Vec3d behind = new Vec3d(car.getX() - car.prevX, 0, car.getZ() - car.prevZ).multiply(0.5);
			if ((loose & L_BONNET) != 0 && absSpeed > 24f && car.getRandom().nextFloat() < 0.02f) {
				// The wind gets under a bonnet that has lost its catch
				tearOff(P_BONNET, behind, 1.0f);
			} else if ((loose & L_BUMPER_F) != 0 && car.getRandom().nextFloat() < 0.004f) {
				tearOff(P_BUMPER_F, behind, 0.4f);
			} else if ((loose & L_BUMPER_R) != 0 && car.getRandom().nextFloat() < 0.004f) {
				tearOff(P_BUMPER_R, behind, 0.4f);
			} else if ((loose & L_EXHAUST_HANGING) != 0 && car.getRandom().nextFloat() < 0.004f) {
				car.getDataTracker().set(LOOSE, loose & ~L_EXHAUST_HANGING | L_EXHAUST_LOST);
				car.crash.shed(L_EXHAUST_LOST, behind, 0.4f);
			}
		}
	}

	/** A panel that was hanging loose finally comes away. */
	void tearOff(int panel, Vec3d thrown, float force) {
		if (car.isBroken(panel)) {
			return;
		}
		car.getDataTracker().set(PARTS, car.getParts() | panel);
		car.getDataTracker().set(LOOSE, car.getLoose() & ~looseBitsOf(panel));
		car.crash.spawnDebris(panel, thrown, force, car.getChar());
		car.playSound(GolfGti.CRASH, 0.5f, 1.3f);
	}

	/**
	 * Tears a whole section off the shell: the front clip, everything behind the doors, or the roof. It takes with it
	 * what is bolted to it, and what the car cannot do without: the engine at one end, the fuel tank at the other.
	 */
	/** How much harder than a car's the shell is to tear: heavy steel (see {@link VehicleSpec#tough}) parts only under far harder blows. */
	/** Whether the front wheels are carried off with the front clip: not if the axle lies behind where the shell parts. */
	public boolean frontWheelsGo() {
		return car.spec.frontAxle > car.spec.cutFront;
	}

	public boolean rearWheelsGo() {
		return car.spec.rearAxle < car.spec.cutRear;
	}

	int withFront() {
		return frontWheelsGo() ? P_WITH_FRONT : P_WITH_FRONT & ~(P_WHEEL | P_WHEEL << 1);
	}

	int withRear() {
		return rearWheelsGo() ? P_WITH_REAR : P_WITH_REAR & ~(P_WHEEL << 2 | P_WHEEL << 3);
	}

	float tearResist() {
		return Math.max(1f, car.spec.stiffness());
	}

	void tearShell(int section, Vec3d thrown, float force) {
		if (!car.spec.tears || !(car.getWorld() instanceof ServerWorld world) || (car.getDataTracker().get(PARTS) & section) != 0) {
			return;
		}
		int parts = car.getDataTracker().get(PARTS);
		int loose = car.getLoose();
		int record = parts | (car.isLoose(L_EXHAUST_LOST) ? DebrisEntity.NO_EXHAUST : 0);
		long crush = car.getDataTracker().get(DAMAGE);
		int kind;
		double along;
		double height;
		if (section == P_FRONT_CLIP) {
			kind = DebrisEntity.FRONT_CLIP;
			along = (car.spec.cutFront + car.spec.nose) / 2;
			height = 0.25;
			parts |= P_FRONT_CLIP | withFront();
			loose &= ~(L_BONNET | L_BUMPER_F);
			car.getDataTracker().set(ENGINE_HEALTH, 0f);
			car.getDataTracker().set(ENGINE, ENGINE_OFF);
			if (car.getFuel() > 0.5f) {
				// The fuel line is pulled apart
				parts |= P_FUEL_LEAK;
			}
		} else if (section == P_REAR_CLIP) {
			kind = DebrisEntity.REAR_CLIP;
			along = (car.spec.cutRear + car.spec.tail) / 2;
			height = 0.25;
			parts = (parts | P_REAR_CLIP | withRear()) & ~P_FUEL_LEAK;
			loose = loose & ~(L_HATCH | L_BUMPER_R | L_EXHAUST_HANGING) | L_EXHAUST_LOST;
			// The tank goes with it
			car.getDataTracker().set(FUEL, 0f);
		} else {
			kind = DebrisEntity.ROOF;
			along = (car.spec.cutFront + car.spec.cutRear) / 2;
			height = car.spec.cutRoof;
			parts |= P_ROOF | P_WINDSCREEN | P_GLASS_L | P_GLASS_R;
			float[] zones = car.zones();
			zones[Z_ROOF] = 0f;
			car.setZones(zones);
		}
		car.getDataTracker().set(PARTS, parts);
		car.getDataTracker().set(LOOSE, loose);

		Vec3d at = car.client.toWorld(0, height, along);
		Vec3d out = car.crash.outwards(at, thrown);
		DebrisEntity debris = new DebrisEntity(GolfGti.DEBRIS, world);
		debris.setup(kind, car.getColor(), car.getChar(), car.spec);
		debris.setOrigin(car.getUuid().hashCode(), car.getFittedMods());
		debris.setShell(record, crush);
		debris.refreshPositionAndAngles(at.x, at.y, at.z, car.getYaw(), 0f);
		Vec3d flung = thrown.rotateY((car.getRandom().nextFloat() - 0.5f) * 0.5f).multiply(0.6 + car.getRandom().nextFloat() * 0.4);
		debris.setVelocity(flung.x + out.x * 0.3 * force, (section == P_ROOF ? 0.42 : 0.2) * force, flung.z + out.z * 0.3 * force);
		world.spawnEntity(debris);

		if (section == P_REAR_CLIP) {
			// Whoever sat in the back goes with it, and so does the luggage
			List<Entity> riders = List.copyOf(car.getPassengerList());
			for (int seat = riders.size() - 1; seat >= 0; seat--) {
				if (car.spec.seats[Math.min(seat, car.spec.seats.length - 1)][2] < car.spec.cutRear) {
					Entity passenger = riders.get(seat);
					passenger.stopRiding();
					passenger.requestTeleport(at.x, at.y + 0.8, at.z);
					passenger.damage(car.getDamageSources().flyIntoWall(), 4f);
				}
			}
			ItemScatterer.spawn(world, BlockPos.ofFloored(at), car.trunk);
			car.trunk.clear();
		}
		car.playSound(GolfGti.CRASH, 1.3f, 0.5f + car.getRandom().nextFloat() * 0.15f);
		car.crash.sendFx(at.add(0, 0.6, 0), thrown, 40f, FX_METAL | FX_SPARKS | (section == P_ROOF ? FX_GLASS : 0));
	}

	/** Seats that are still there to be sat in. */
	int seatCount() {
		if (!car.isBroken(P_REAR_CLIP)) {
			return car.spec.seats.length;
		}
		int count = 0;
		for (double[] seat : car.spec.seats) {
			if (seat[2] >= car.spec.cutRear) {
				count++;
			}
		}
		return count;
	}

	/** An iron block replaces one missing section of the shell with everything that belongs on it. */
	void refit() {
		int parts = car.getDataTracker().get(PARTS);
		float[] zones = car.zones();
		if ((parts & P_FRONT_CLIP) != 0) {
			parts &= ~(P_FRONT_CLIP | withFront() | P_TYRE | P_TYRE << 1 | P_FUEL_LEAK);
			zones[Z_FRONT_L] = zones[Z_FRONT_R] = 0f;
			car.getDataTracker().set(ENGINE_HEALTH, Math.max(car.getEngineHealth(), 0.6f));
		} else if ((parts & P_REAR_CLIP) != 0) {
			parts &= ~(P_REAR_CLIP | withRear() | P_TYRE << 2 | P_TYRE << 3);
			zones[Z_REAR_L] = zones[Z_REAR_R] = 0f;
			car.getDataTracker().set(LOOSE, car.getLoose() & ~(L_EXHAUST_LOST | L_EXHAUST_HANGING));
		} else {
			parts &= ~(P_ROOF | P_WINDSCREEN | P_GLASS_L | P_GLASS_R);
			zones[Z_ROOF] = 0f;
		}
		car.setZones(zones);
		car.getDataTracker().set(PARTS, parts);
	}

	/** Where something stands relative to the car: forward and to the left, as a direction. */
	float[] bearing(Vec3d from) {
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double dx = from.x - car.getX();
		double dz = from.z - car.getZ();
		double forward = dx * fx + dz * fz;
		double left = dx * fz - dz * fx;
		double length = Math.max(1.0e-3, Math.sqrt(forward * forward + left * left));
		return new float[] {(float) (forward / length), (float) (left / length), (float) forward, (float) left};
	}

	/** A blow from outside, such as a mob's or a hammer's: it dents the side it lands on. */
	void batter(Vec3d from, float severity) {
		float[] dir = bearing(from);
		car.vandal = true;
		car.crash.applyImpact(-dir[0] * severity, -dir[1] * severity, 0, 0, true);
		car.vandal = false;
	}

	void breakGlass(int pane, Vec3d from) {
		car.getDataTracker().set(PARTS, car.getDataTracker().get(PARTS) | pane);
		car.playSound(SoundEvents.BLOCK_GLASS_BREAK, 0.9f, 0.9f + car.getRandom().nextFloat() * 0.2f);
		Vec3d at = car.getPos().add(from.subtract(car.getPos()).multiply(0.4)).add(0, 1.0, 0);
		car.crash.sendFx(at, Vec3d.ZERO, 8f, FX_GLASS);
	}

	/**
	 * A pickaxe, axe, shovel, hoe or mace taken to the car. Lamps and glass on the side the blows land go first; after
	 * that each blow dents the metal, and a panel that has been beaten far enough comes away.
	 */
	void smash(PlayerEntity player, ItemStack tool) {
		float[] dir = bearing(player.getPos());
		boolean front = dir[2] > car.spec.nose * 0.55;
		boolean rear = dir[2] < car.spec.tail * 0.55;
		boolean left = dir[1] > 0;
		boolean above = player.getY() > car.getY() + 1.2;
		tool.damage(1, player, EquipmentSlot.MAINHAND);
		int[] fragile = above ? new int[] {P_WINDSCREEN, P_REAR_GLASS}
				: front ? new int[] {left ? P_HEAD_L : P_HEAD_R, left ? P_HEAD_R : P_HEAD_L, P_WINDSCREEN}
				: rear ? new int[] {left ? P_TAIL_L : P_TAIL_R, left ? P_TAIL_R : P_TAIL_L, P_REAR_GLASS}
				: new int[] {left ? P_GLASS_L : P_GLASS_R};
		for (int pane : fragile) {
			if (!car.isBroken(pane)) {
				breakGlass(pane, player.getPos());
				return;
			}
		}
		if (above) {
			car.vandal = true;
			car.crash.applyImpact(0, 0, 0, 0.12f, true);
			car.vandal = false;
			return;
		}
		batter(player.getPos(), 7.5f);
		Vec3d away = car.getPos().subtract(player.getPos()).multiply(1, 0, 1);
		Vec3d thrown = away.lengthSquared() < 1.0e-4 ? Vec3d.ZERO : away.normalize().multiply(-0.12);
		if (front && Math.max(car.getZoneDamage(Z_FRONT_L), car.getZoneDamage(Z_FRONT_R)) > 0.8f) {
			tearOff(car.isBroken(P_BUMPER_F) ? P_BONNET : P_BUMPER_F, thrown, 0.5f);
		} else if (rear && Math.max(car.getZoneDamage(Z_REAR_L), car.getZoneDamage(Z_REAR_R)) > 0.8f) {
			tearOff(car.isBroken(P_BUMPER_R) ? P_HATCH : P_BUMPER_R, thrown, 0.5f);
		} else if (!front && !rear) {
			int mirror = left ? L_MIRROR_L : L_MIRROR_R;
			if (!car.isLoose(mirror) && !car.isBroken(left ? P_DOOR_L : P_DOOR_R)) {
				car.getDataTracker().set(LOOSE, car.getLoose() | mirror);
				car.crash.shed(mirror, thrown, 0.5f);
			}
			if (car.getZoneDamage(left ? Z_SIDE_L : Z_SIDE_R) > 0.8f) {
				// The front door first, then the one behind it
				int door = left ? P_DOOR_L : P_DOOR_R;
				tearOff(car.isBroken(door) && rearDoors() != 0 ? (left ? P_DOOR_RL : P_DOOR_RR) : door, thrown, 0.5f);
			}
		}
	}

	/** A sword or shears let the air out of the nearest tyre. */
	void slash(PlayerEntity player, ItemStack blade) {
		float[] dir = bearing(player.getPos());
		int wheel = (dir[2] > 0 ? 0 : 2) + (dir[1] > 0 ? 0 : 1);
		if (car.spec.tracked || car.isTyreFlat(wheel) || car.isWheelLost(wheel)) {
			car.playSound(SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, 0.5f, 1.6f);
			return;
		}
		blade.damage(1, player, EquipmentSlot.MAINHAND);
		car.getDataTracker().set(PARTS, car.getDataTracker().get(PARTS) | P_TYRE << wheel);
		car.playSound(GolfGti.BURST, 0.8f, 1.1f + car.getRandom().nextFloat() * 0.2f);
	}

	/** Lightning burns out the electrics, scorches the paint and sets light to whatever fuel there is. */
	public void onStruckByLightning(ServerWorld world, LightningEntity lightning) {
		car.getDataTracker().set(LIGHTS, LIGHTS_OFF);
		car.getDataTracker().set(RADIO_TRACK, "");
		car.getDataTracker().set(ENGINE, ENGINE_OFF);
		car.getDataTracker().set(ENGINE_HEALTH, Math.min(car.getEngineHealth(), 0.5f));
		car.getDataTracker().set(CHAR, Math.min(1f, car.getChar() + 0.2f));
		car.getDataTracker().set(PARTS, car.getDataTracker().get(PARTS) | P_HEAD_L | P_HEAD_R | P_TAIL_L | P_TAIL_R);
		if (car.getFuel() > 0.5f) {
			ignite(40 + car.getRandom().nextInt(120));
		}
	}

	/** The bits of its back doors, on a vehicle that has them. */
	int rearDoors() {
		return Double.isNaN(car.spec.rearDoor) ? 0 : P_DOOR_RL | P_DOOR_RR;
	}

	/** The loose flags that stop meaning anything once the given panels are gone. */
	static int looseBitsOf(int parts) {
		return ((parts & P_DOOR_RL) != 0 ? L_DOOR_RL : 0) | ((parts & P_DOOR_RR) != 0 ? L_DOOR_RR : 0) | ((parts & P_BONNET) != 0 ? L_BONNET : 0) | ((parts & P_BUMPER_F) != 0 ? L_BUMPER_F : 0) | ((parts & P_BUMPER_R) != 0 ? L_BUMPER_R : 0)
				| ((parts & P_DOOR_L) != 0 ? L_DOOR_L : 0) | ((parts & P_DOOR_R) != 0 ? L_DOOR_R : 0) | ((parts & P_HATCH) != 0 ? L_HATCH : 0);
	}

	void tickDamage() {
		if (car.isOverturned() && car.isEngineRunning()) {
			// Upside down the engine starves of oil and fuel
			car.getDataTracker().set(ENGINE, ENGINE_OFF);
		}
		int parts = car.getParts();
		if (parts == 0 && car.getEngineHealth() >= 1f) {
			return;
		}
		float health = car.getEngineHealth();
		boolean running = car.isEngineRunning();
		if (running && car.tempExact > 0.92f && health > 0f) {
			// Boiling: the longer it is driven like this, the sooner the engine seizes
			health = Math.max(0f, health - 0.0005f - (car.tempExact - 0.92f) * 0.004f);
			car.getDataTracker().set(ENGINE_HEALTH, health);
			if (health <= 0f && car.getRandom().nextFloat() < 0.3f) {
				ignite(200 + car.getRandom().nextInt(300));
			}
		}
		if (running && health <= 0.05f) {
			car.getDataTracker().set(ENGINE, ENGINE_OFF);
			car.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.8f, 0.6f);
		}
		if ((parts & P_FUEL_LEAK) != 0 && car.getFuel() > 0f) {
			car.getDataTracker().set(FUEL, Math.max(0f, car.getFuel() - 0.012f));
		}
		if (!car.isBroken(P_FIRE)) {
			return;
		}
		if (car.isTouchingWater()) {
			putOutFire();
			return;
		}
		car.fireAge++;
		car.getDataTracker().set(ENGINE_HEALTH, 0f);
		if (car.isEngineRunning()) {
			car.getDataTracker().set(ENGINE, ENGINE_OFF);
		}
		// Paint blisters, then the whole shell blackens
		car.getDataTracker().set(CHAR, Math.min(1f, car.getChar() + 1f / 500f));
		if (car.age % 20 == 0) {
			car.playSound(SoundEvents.BLOCK_FIRE_AMBIENT, 1.2f, 0.8f + car.getRandom().nextFloat() * 0.3f);
			for (Entity passenger : car.getPassengerList()) {
				passenger.setOnFireFor(4);
			}
			for (Entity near : car.getWorld().getOtherEntities(car, car.getBoundingBox().expand(0.6, 0.2, 0.6), e -> e instanceof LivingEntity && !car.isConnectedThroughVehicle(e))) {
				near.setOnFireFor(3);
			}
			Ground.burn(car);
		}
		if (car.fuse >= 0 && car.fireAge >= car.fuse) {
			if (car.getFuel() > 1f) {
				explode();
				return;
			}
			car.fuse = -1;
		}
		if (car.fireAge > 700) {
			// Burnt out
			car.getDataTracker().set(PARTS, car.getParts() & ~P_FIRE);
			car.getDataTracker().set(CHAR, 1f);
		}
	}

	/** The fuel tank goes up: a blast, the panels and wheels thrown clear, and a burnt-out shell left behind. */
	void explode() {
		if (!(car.getWorld() instanceof ServerWorld world)) {
			return;
		}
		// Occupants are thrown out first so that the blast reaches them
		car.removeAllPassengers();
		ItemScatterer.spawn(world, car, car.trunk);
		car.trunk.clear();
		float power = 1.5f + Math.min(1.0f, car.getFuel() / 40f);
		car.exploding = true;
		world.createExplosion(car, car.getX(), car.getY() + 0.8, car.getZ(), power, false, World.ExplosionSourceType.MOB);
		car.exploding = false;
		Ground.blast(car);

		int before = car.getParts();
		int parts = before | P_PANELS | rearDoors() | P_GLASS | P_RADIATOR | P_TYRES | P_FIRE;
		for (int wheel = 0; wheel < 4; wheel++) {
			if (car.getRandom().nextFloat() < 0.6f) {
				parts |= P_WHEEL << wheel;
			}
		}
		float[] zones = car.zones();
		for (int i = 0; i < ZONES; i++) {
			zones[i] = Math.max(zones[i], i == Z_ROOF ? 0.35f : 0.7f + car.getRandom().nextFloat() * 0.3f);
		}
		car.setZones(zones);
		car.getDataTracker().set(PARTS, parts & ~P_FUEL_LEAK);
		car.getDataTracker().set(FUEL, 0f);
		car.getDataTracker().set(ENGINE_HEALTH, 0f);
		car.getDataTracker().set(ENGINE, ENGINE_OFF);
		car.getDataTracker().set(LIGHTS, LIGHTS_OFF);
		car.getDataTracker().set(RADIO_TRACK, "");
		int gone = L_MIRROR_L | L_MIRROR_R | L_EXHAUST_LOST;
		car.crash.shed(gone & ~car.getLoose(), Vec3d.ZERO, 1.6f);
		car.getDataTracker().set(LOOSE, gone);
		car.getDataTracker().set(CHAR, 1f);
		car.fuse = -1;
		// The shell keeps burning for a while
		car.fireAge = 300;
		car.crash.spawnDebris(parts & ~before, new Vec3d((car.getRandom().nextFloat() - 0.5f) * 0.3, 0, (car.getRandom().nextFloat() - 0.5f) * 0.3), 1.8f, 1f);
		// The blast opens the shell up: more often than not the roof goes, and as often as not an end with it
		for (int section : new int[] {P_ROOF, P_FRONT_CLIP, P_REAR_CLIP}) {
			if (car.getRandom().nextFloat() < (section == P_ROOF ? 0.8f : 0.5f) / tearResist()) {
				tearShell(section, new Vec3d((car.getRandom().nextFloat() - 0.5f) * 0.4, 0, (car.getRandom().nextFloat() - 0.5f) * 0.4), 1.7f);
			}
		}
		car.crash.sendFx(car.getPos().add(0, 0.8, 0), Vec3d.ZERO, 60f, FX_METAL | FX_GLASS | FX_SPARKS | FX_BLAST);
		// With nobody left inside, the server simulates the shell being thrown into the air
		car.physics.upset((car.getRandom().nextFloat() - 0.5f) * 50f, (car.getRandom().nextFloat() - 0.5f) * 20f, 0.55 + car.getRandom().nextFloat() * 0.25);
	}

	/**
	 * One ingot beats out a quarter of the crush and refits what that brings back within reach: lamps, glass,
	 * tyres, and the panels and wheels of any corner that is no longer badly bent.
	 */
	void repair() {
		float[] zones = car.zones();
		for (int i = 0; i < ZONES; i++) {
			zones[i] = Math.max(0f, zones[i] - 0.25f);
		}
		int parts = car.getParts();
		int keep = CrashDamage.brokenBy(zones);
		float nose = Math.max(zones[Z_FRONT_L], zones[Z_FRONT_R]);
		float tail = Math.max(zones[Z_REAR_L], zones[Z_REAR_R]);
		keep |= (nose > 0.4f ? parts & (P_BONNET | P_BUMPER_F) : 0) | (tail > 0.4f ? parts & (P_HATCH | P_BUMPER_R) : 0)
				| (zones[Z_SIDE_L] > 0.4f ? parts & (P_DOOR_L | P_DOOR_RL) : 0) | (zones[Z_SIDE_R] > 0.4f ? parts & (P_DOOR_R | P_DOOR_RR) : 0);
		for (int wheel = 0; wheel < 4; wheel++) {
			if (zones[wheel] > 0.4f) {
				keep |= parts & (P_WHEEL << wheel);
			}
		}
		// Ingots beat out dents; a section that was torn off has to be replaced whole
		keep |= parts & P_SHELL;
		if ((parts & P_FRONT_CLIP) != 0) {
			keep |= parts & withFront();
		}
		if ((parts & P_REAR_CLIP) != 0) {
			keep |= parts & withRear();
		}
		if ((parts & P_ROOF) != 0) {
			keep |= parts & P_WINDSCREEN;
		}
		car.setZones(zones);
		// Catches, mirrors and the exhaust are refitted along with the corner they belong to
		int loose = car.getLoose();
		car.getDataTracker().set(LOOSE, (nose > 0.4f ? loose & (L_BONNET | L_BUMPER_F) : 0)
				| (tail > 0.4f ? loose & (L_HATCH | L_BUMPER_R | L_EXHAUST_HANGING | L_EXHAUST_LOST) : 0)
				| (zones[Z_SIDE_L] > 0.4f ? loose & (L_DOOR_L | L_DOOR_RL | L_MIRROR_L) : 0) | (zones[Z_SIDE_R] > 0.4f ? loose & (L_DOOR_R | L_DOOR_RR | L_MIRROR_R) : 0));
		int scrapes = car.getDataTracker().get(SCRAPES);
		car.getDataTracker().set(SCRAPES, Math.max(0, (scrapes & 0xFF) - 64) | Math.max(0, (scrapes >> 8 & 0xFF) - 64) << 8 | Math.max(0, (scrapes >> 16 & 0xFF) - 64) << 16);
		car.tyreWearExact = Math.max(0f, car.tyreWearExact - 0.5f);
		car.getDataTracker().set(PARTS, parts & keep);
		if ((parts & P_REAR_CLIP) != 0) {
			car.getDataTracker().set(LOOSE, car.getLoose() | L_EXHAUST_LOST);
		}
		if ((parts & P_FRONT_CLIP) == 0) {
			car.getDataTracker().set(ENGINE_HEALTH, Math.min(1f, car.getEngineHealth() + 0.25f));
		}
		car.getDataTracker().set(CHAR, Math.max(0f, car.getChar() - 0.25f));
		car.fuse = -1;
	}
}
