package dev.golfgti.entity;

import dev.golfgti.tuning.Tuning;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.util.math.MathHelper;
import static dev.golfgti.entity.GolfEntity.*;

/** Save data: the car's NBT. */
final class CarSave {
	private final GolfEntity car;

	CarSave(GolfEntity car) {
		this.car = car;
	}

	void write(NbtCompound nbt) {
		nbt.putBoolean("EngineRunning", car.getEngineState() == ENGINE_RUNNING);
		nbt.putInt("Lights", car.getLights());
		nbt.putInt("Switches", car.getFlags() & ~F_HORN);
		nbt.putInt("Gear", car.gear);
		nbt.putInt("Color", car.getColor());
		nbt.putFloat("Fuel", car.getFuel());
		nbt.putFloat("Odometer", car.getOdometer());
		nbt.putLong("Damage", car.getDataTracker().get(DAMAGE));
		nbt.putInt("BrokenParts", car.getParts());
		nbt.putFloat("EngineHealth", car.getEngineHealth());
		nbt.putInt("FireAge", car.fireAge);
		nbt.putInt("Fuse", car.fuse);
		nbt.putFloat("Char", car.getChar());
		nbt.putFloat("Roll", car.roll);
		nbt.putFloat("Bog", car.bog);
		nbt.putInt("OffRoad", car.machineBits() & Machinery.OFFROAD_BITS);
		nbt.putInt("Loose", car.getLoose());
		nbt.putInt("Belts", car.getDataTracker().get(BELTS));
		nbt.putLong("Mods", car.getDataTracker().get(MODS));
		nbt.putFloat("Temp", car.tempExact);
		nbt.putFloat("TyreWear", car.tyreWearExact);
		nbt.putFloat("PadWear", car.padWearExact);
		nbt.putFloat("Coolant", car.coolantExact);
		if (car.owner != null) {
			nbt.putUuid("Owner", car.owner);
			if (car.ownerName != null) {
				nbt.putString("OwnerName", car.ownerName);
			}
		}
		if (car.keyId != null) {
			nbt.putUuid("KeyId", car.keyId);
		}
		nbt.putFloat("Dirt", car.dirtExact);
		nbt.putInt("Scrapes", car.getDataTracker().get(SCRAPES));
		nbt.putInt("Blood", car.getDataTracker().get(BLOOD));
		nbt.putInt("TyreBlood", car.getDataTracker().get(TYRE_BLOOD));
		nbt.putInt("ScreenBlood", car.getDataTracker().get(SCREEN_BLOOD));
		nbt.putString("RadioTrack", car.getRadioTrack());
		nbt.putInt("RadioVolume", car.getRadioVolume());
		nbt.putInt("RadioPosition", car.getRadioPosition());
		nbt.put("Trunk", car.trunk.toNbtList(car.getRegistryManager()));
		car.machinery.write(nbt);
	}

	void read(NbtCompound nbt) {
		car.getDataTracker().set(ENGINE, nbt.getBoolean("EngineRunning") ? ENGINE_RUNNING : ENGINE_OFF);
		car.getDataTracker().set(LIGHTS, MathHelper.clamp(nbt.getInt("Lights"), 0, 2));
		if (nbt.contains("Switches", NbtElement.INT_TYPE)) {
			car.getDataTracker().set(car.FLAGS, nbt.getInt("Switches"));
		}
		car.gear = MathHelper.clamp(nbt.getInt("Gear"), -1, car.spec.topGear);
		car.getDataTracker().set(GEAR, car.gear);
		if (nbt.contains("Color", NbtElement.INT_TYPE)) {
			car.getDataTracker().set(COLOR, nbt.getInt("Color"));
		}
		if (nbt.contains("Fuel", NbtElement.FLOAT_TYPE)) {
			car.getDataTracker().set(FUEL, MathHelper.clamp(nbt.getFloat("Fuel"), 0f, car.spec.tank));
		}
		car.getDataTracker().set(ODOMETER, nbt.getFloat("Odometer"));
		car.getDataTracker().set(DAMAGE, nbt.getLong("Damage") & 0xFFFFFFFFFFFFFFL);
		car.getDataTracker().set(PARTS, nbt.getInt("BrokenParts"));
		if (nbt.contains("EngineHealth", NbtElement.FLOAT_TYPE)) {
			car.getDataTracker().set(ENGINE_HEALTH, MathHelper.clamp(nbt.getFloat("EngineHealth"), 0f, 1f));
		}
		car.fireAge = nbt.getInt("FireAge");
		car.fuse = nbt.contains("Fuse", NbtElement.INT_TYPE) ? nbt.getInt("Fuse") : -1;
		car.getDataTracker().set(CHAR, MathHelper.clamp(nbt.getFloat("Char"), 0f, 1f));
		// A car saved in mid-roll is put down on whichever side was nearer
		car.roll = Math.abs(MathHelper.wrapDegrees(nbt.getFloat("Roll"))) > 90f ? 180f : 0f;
		car.bog = MathHelper.clamp(nbt.getFloat("Bog"), 0f, 1f);
		car.setMachineBits(car.machineBits() & ~Machinery.OFFROAD_BITS | nbt.getInt("OffRoad") & Machinery.OFFROAD_BITS);
		car.getDataTracker().set(ROLL, car.roll);
		car.getDataTracker().set(LOOSE, nbt.getInt("Loose"));
		car.getDataTracker().set(BELTS, nbt.getInt("Belts") & 15);
		car.getDataTracker().set(MODS, Tuning.fits(car.spec) ? Tuning.sanitize(car.spec, nbt.getLong("Mods")) : 0L);
		car.tempExact = MathHelper.clamp(nbt.getFloat("Temp"), 0f, 1.3f);
		car.tyreWearExact = MathHelper.clamp(nbt.getFloat("TyreWear"), 0f, 1f);
		car.padWearExact = MathHelper.clamp(nbt.getFloat("PadWear"), 0f, 1f);
		car.getDataTracker().set(PAD_WEAR, car.padWearExact);
		// Cars saved before coolant was used up have a full radiator
		car.coolantExact = nbt.contains("Coolant") ? MathHelper.clamp(nbt.getFloat("Coolant"), 0f, 1f) : 1f;
		car.getDataTracker().set(COOLANT, car.coolantExact);
		car.owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
		car.ownerName = car.owner != null && nbt.contains("OwnerName") ? nbt.getString("OwnerName") : null;
		car.keyId = nbt.containsUuid("KeyId") ? nbt.getUuid("KeyId") : null;
		car.dirtExact = MathHelper.clamp(nbt.getFloat("Dirt"), 0f, 1f);
		car.getDataTracker().set(TEMP, Math.min(1f, car.tempExact));
		car.getDataTracker().set(TYRE_WEAR, car.tyreWearExact);
		car.getDataTracker().set(DIRT, car.dirtExact);
		car.getDataTracker().set(SCRAPES, nbt.getInt("Scrapes") & 0xFFFFFF);
		boolean perTyre = nbt.contains("TyreBlood", NbtElement.INT_TYPE);
		car.getDataTracker().set(BLOOD, perTyre ? nbt.getInt("Blood") : nbt.getInt("Blood") & 0xFFFFFF);
		// Before each tyre had its own, the four shared the top byte of the bodywork's, which the sills have now
		car.getDataTracker().set(TYRE_BLOOD, perTyre ? nbt.getInt("TyreBlood") : (nbt.getInt("Blood") >>> 24) * 0x01010101);
		car.getDataTracker().set(SCREEN_BLOOD, nbt.getInt("ScreenBlood") & 0xFFFF);
		if (nbt.contains("RadioVolume", NbtElement.INT_TYPE)) {
			car.setRadio(nbt.getString("RadioTrack"), nbt.getInt("RadioVolume"), false, Math.max(0, nbt.getInt("RadioPosition")), null);
		}
		car.trunk.readNbtList(nbt.getList("Trunk", NbtElement.COMPOUND_TYPE), car.getRegistryManager());
		car.machinery.read(nbt);
	}
}
