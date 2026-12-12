package dev.golfgti.village;

import dev.golfgti.crime.Bank;
import dev.golfgti.crime.Captive;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.ai.brain.Activity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.Schedule;
import net.minecraft.entity.ai.brain.ScheduleBuilder;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/** Personal timetables; vanilla still owns activity selection, navigation and job sites. */
public final class CityRoutine {
	private static final Set<VillagerEntity> RESIDENTS = Collections.newSetFromMap(new WeakHashMap<>());
	private static final Shift[] SHIFTS = {
		new Shift(1000, 4500, 8000, 11500),
		new Shift(1500, 5000, 8500, 12000),
		new Shift(2000, 5500, 9000, 12000),
		new Shift(2500, 6000, 9500, 12500)
	};

	private CityRoutine() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager) {
				RESIDENTS.add(villager);
				assign(villager);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
			if (entity instanceof VillagerEntity villager) {
				RESIDENTS.remove(villager);
			}
		});
		// Growing up or changing jobs rebuilds the brain and restores the default schedule.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTicks() % 100 == 0) {
				RESIDENTS.forEach(CityRoutine::assign);
			}
		});
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (hand != Hand.MAIN_HAND || !player.getMainHandStack().isOf(Items.CLOCK) || player.isSneaking() || player.isSpectator()
					|| !(entity instanceof VillagerEntity villager) || villager.isBaby() || !villager.isAlive()) {
				return ActionResult.PASS;
			}
			if (!world.isClient) {
				assign(villager);
				Shift shift = shift(villager.getUuid());
				if (villager.getBrain().getSchedule() != shift.schedule() || villager.hasAttached(Bank.STAFF)) {
					return ActionResult.PASS;
				}
				player.sendMessage(shift.describe(villager), false);
			}
			return ActionResult.SUCCESS;
		});
	}

	private static void assign(VillagerEntity villager) {
		if (villager.getBrain().getSchedule() != Schedule.VILLAGER_DEFAULT || villager.isBaby() || !villager.isAlive()
				|| villager.isAiDisabled() || villager.hasAttached(Bank.STAFF) || villager.isSleeping() || villager.hasCustomer()
				|| villager.hasVehicle() || villager.getAttacker() != null || villager.getBrain().hasActivity(Activity.PANIC)
				|| Captive.held(villager) || Holdup.cowed(villager) || Direct.ordered(villager) || FightBack.fighting(villager)
				|| Intimacy.busy(villager)) {
			return;
		}
		villager.getBrain().setSchedule(shift(villager.getUuid()).schedule());
	}

	static Shift shift(UUID id) {
		return SHIFTS[Math.floorMod(id.hashCode(), SHIFTS.length)];
	}

	record Shift(int start, int pause, int meet, int rest, Schedule schedule) {
		Shift(int start, int pause, int meet, int rest) {
			this(start, pause, meet, rest, new ScheduleBuilder(new Schedule())
					.withActivity(10, Activity.IDLE)
					.withActivity(start, Activity.WORK)
					.withActivity(pause, Activity.IDLE)
					.withActivity(pause + 1000, Activity.WORK)
					.withActivity(meet, Activity.MEET)
					.withActivity(11000, Activity.IDLE)
					.withActivity(rest, Activity.REST).build());
		}

		Text describe(VillagerEntity villager) {
			if (!villager.getBrain().hasMemoryModule(MemoryModuleType.JOB_SITE)) {
				return Text.translatable("message.golfgti.city_free", villager.getDisplayName(), time(meet), time(rest));
			}
			return Text.translatable("message.golfgti.city_shift", villager.getDisplayName(), time(start), time(pause),
					time(pause + 1000), time(meet), time(rest));
		}

		private static String time(int ticks) {
			return String.format(Locale.ROOT, "%02d:%02d", 6 + ticks / 1000, ticks % 1000 * 60 / 1000);
		}
	}
}
