package dev.golfgti.tuning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.entity.VehicleSpec;
import org.junit.jupiter.api.Test;

class TuningTest {
	private static final VehicleSpec RALLY = VehicleSpec.byId("rally_car");
	private static final VehicleSpec BUS = VehicleSpec.byId("bus");
	private static final VehicleSpec BIKE = VehicleSpec.byId("motorbike");
	private static final VehicleSpec TRAILER = VehicleSpec.TRAILER;

	@Test
	void theWorkshopTakesInEveryVehicleThatHasPartsAndTheTrailer() {
		for (VehicleSpec spec : new VehicleSpec[] {RALLY, BUS, BIKE, TRAILER}) {
			assertTrue(Tuning.fits(spec), spec.id);
		}
		for (VehicleSpec spec : VehicleSpec.all()) {
			assertTrue(Tuning.fits(spec), spec.id + " is not taken in");
		}
	}

	@Test
	void theOffRoaderClimbsWhatTheRestCannotAndIsFittedAsOne() {
		VehicleSpec g = VehicleSpec.byId("g_wagon");
		VehicleSpec defender = VehicleSpec.byId("crew_pickup");
		assertEquals("g_wagon", g.id);
		assertTrue(g.step > defender.step && g.vaultSpeed > 2 * defender.vaultSpeed && g.travel > defender.travel && g.ford > defender.ford);
		assertTrue(g.approach > 1.0 && defender.approach == 0.0, "only the climber's nose rises with its wheels");
		assertTrue(g.locks && !defender.locks);
		assertTrue(Tuning.offroader(g));
		assertEquals(3, Tuning.options(g, Tuning.Slot.SPOILER));
		assertEquals(3, Tuning.options(g, Tuning.Slot.EXHAUST));
	}

	@Test
	void theRoadCarsTakeRallyFittingsAsAFourthOption() {
		for (String id : new String[] {"saloon", "estate", "coupe", "police_car"}) {
			VehicleSpec spec = VehicleSpec.byId(id);
			assertEquals(4, Tuning.options(spec, Tuning.Slot.SKIRTS), id);
			assertEquals(4, Tuning.options(spec, Tuning.Slot.BONNET), id);
		}
		assertEquals(4, Tuning.options(VehicleSpec.GOLF, Tuning.Slot.SKIRTS));
		assertEquals(3, Tuning.options(VehicleSpec.byId("pickup"), Tuning.Slot.SKIRTS), "the off-roaders keep their own set");
	}

	@Test
	void theTrailerIsNotAFleetVehicle() {
		assertFalse(VehicleSpec.all().contains(TRAILER));
		assertEquals(VehicleSpec.GOLF, VehicleSpec.byId("car_trailer"));
	}

	@Test
	void everyOfferedSlotHasOptionsThatFitThreeBitsAndPrices() {
		for (VehicleSpec spec : new VehicleSpec[] {RALLY, BUS, BIKE, TRAILER}) {
			for (Tuning.Slot slot : Tuning.slots(spec)) {
				int options = Tuning.options(spec, slot);
				assertTrue(options >= 1 && options <= 8, spec.id + " " + slot);
				assertEquals(0, Tuning.price(spec, slot, 0), spec.id + " " + slot + " standard is free");
				for (int option = 1; option < options; option++) {
					assertTrue(Tuning.price(spec, slot, option) > 0, spec.id + " " + slot + " " + option);
				}
			}
		}
	}

	@Test
	void theBikeHasNoSillsOrWindowsButHasCrashBarsAndShocks() {
		assertFalse(Tuning.applies(BIKE, Tuning.Slot.TINT));
		assertTrue(Tuning.applies(BIKE, Tuning.Slot.SKIRTS));
		assertEquals("golfgti.customs.slot.skirts_bike", Tuning.nameKey(BIKE, Tuning.Slot.SKIRTS));
		assertEquals("golfgti.customs.slot.suspension_bike", Tuning.nameKey(BIKE, Tuning.Slot.SUSPENSION));
		assertEquals("golfgti.customs.exhaust_bike.4", Tuning.optionKey(BIKE, Tuning.Slot.EXHAUST, 4));
		assertEquals(5, Tuning.options(BIKE, Tuning.Slot.EXHAUST));
		assertEquals(6, Tuning.options(BIKE, Tuning.Slot.SPOILER));
		assertEquals(6, Tuning.options(BIKE, Tuning.Slot.WHEELS));
		assertEquals(4, Tuning.options(BIKE, Tuning.Slot.REAR_BUMPER));
	}

	@Test
	void theTrailerOffersOnlyWhatItCanCarry() {
		for (Tuning.Slot slot : new Tuning.Slot[] {Tuning.Slot.ENGINE, Tuning.Slot.TURBO, Tuning.Slot.EXHAUST, Tuning.Slot.TRANSMISSION, Tuning.Slot.BRAKES,
				Tuning.Slot.SUSPENSION, Tuning.Slot.ARMOUR, Tuning.Slot.HORN, Tuning.Slot.TINT, Tuning.Slot.HEADLIGHTS}) {
			assertFalse(Tuning.applies(TRAILER, slot), slot.toString());
			assertEquals(1, Tuning.options(TRAILER, slot));
		}
		assertEquals(11, Tuning.slots(TRAILER).length);
		assertEquals(4, Tuning.options(TRAILER, Tuning.Slot.SPOILER));
		assertEquals(5, Tuning.options(TRAILER, Tuning.Slot.FRONT_BUMPER));
		assertEquals(3, Tuning.options(TRAILER, Tuning.Slot.SKIRTS));
		assertEquals(3, Tuning.options(TRAILER, Tuning.Slot.TYRES));
		assertEquals(0, Tuning.stats(TRAILER, 0L).length);
	}

	@Test
	void theRallyCarAndTheBusKeepTheirOwnCounts() {
		assertEquals(8, Tuning.options(RALLY, Tuning.Slot.WHEELS));
		assertEquals(7, Tuning.options(RALLY, Tuning.Slot.LIVERY));
		assertEquals(6, Tuning.options(RALLY, Tuning.Slot.SPOILER));
		assertEquals(5, Tuning.options(RALLY, Tuning.Slot.SKIRTS));
		assertEquals(5, Tuning.options(RALLY, Tuning.Slot.FRONT_BUMPER));
		assertFalse(Tuning.applies(BUS, Tuning.Slot.RIM_COLOR));
		assertEquals(6, Tuning.options(BUS, Tuning.Slot.BONNET));
		assertEquals(5, Tuning.options(BUS, Tuning.Slot.SPOILER));
		assertEquals(4, Tuning.options(BUS, Tuning.Slot.WHEELS));
		assertEquals(3, Tuning.options(BUS, Tuning.Slot.TYRES));
		assertEquals("golfgti.customs.slot.bonnet_bus", Tuning.nameKey(BUS, Tuning.Slot.BONNET));
	}

	@Test
	void anOptionPastWhatTheSlotHoldsReadsAsStandardAndLongOnesSurvive() {
		long mods = Tuning.Slot.WHEELS.with(0L, 7);
		assertEquals(7, Tuning.Slot.WHEELS.of(mods));
		assertEquals(7, Tuning.sanitize(RALLY, mods) >>> Tuning.Slot.WHEELS.ordinal() * 3 & 7);
		assertEquals(0L, Tuning.sanitize(BUS, mods));
		assertEquals(0L, Tuning.sanitize(TRAILER, Tuning.Slot.ENGINE.with(0L, 3)));
		// Nothing in a slot ever reads as more than the most options any vehicle has there
		assertEquals(0, Tuning.Slot.ARMOUR.of(Tuning.Slot.ARMOUR.with(0L, 7)));
	}

	@Test
	void suspensionIsEachVehiclesOwnKit() {
		long lowered = Tuning.Slot.SUSPENSION.with(0L, 1);
		long raised = Tuning.Slot.SUSPENSION.with(0L, 3);
		assertTrue(Tuning.rideDrop(RALLY, lowered) > 0);
		assertTrue(Tuning.rideDrop(RALLY, raised) < 0, "the gravel kit lifts the car");
		assertTrue(Tuning.offroad(RALLY, raised) > 0);
		assertTrue(Tuning.rideDrop(BUS, raised) < 0);
		assertTrue(Tuning.rideDrop(BUS, lowered) > 0);
		assertTrue(Tuning.bodyRoll(BIKE, Tuning.Slot.SUSPENSION.with(0L, 3)) < 1f);
	}

	@Test
	void wingsAndLuggageChangeTheAir() {
		long wing = Tuning.Slot.SPOILER.with(0L, 2);
		assertTrue(Tuning.grip(RALLY, wing, 40) > Tuning.grip(RALLY, 0L, 40));
		assertTrue(Tuning.drag(RALLY, wing) > 1);
		assertTrue(Tuning.drag(BUS, Tuning.Slot.SPOILER.with(0L, 4)) > Tuning.drag(BUS, 0L));
		assertEquals(Tuning.grip(BUS, 0L, 30), Tuning.grip(BUS, Tuning.Slot.SPOILER.with(0L, 4), 30), 1e-9);
		long touring = Tuning.Slot.SPOILER.with(0L, 5);
		long fairing = Tuning.Slot.FRONT_BUMPER.with(0L, 2);
		assertTrue(Tuning.drag(BIKE, touring) > 1 && Tuning.drag(BIKE, fairing) < 1);
	}

	@Test
	void everyPresetOfferedIsMadeOfOptionsThatExist() {
		for (VehicleSpec spec : new VehicleSpec[] {RALLY, BUS, BIKE, TRAILER}) {
			int offered = 0;
			for (Tuning.Preset preset : Tuning.PRESETS) {
				if (!preset.offered(spec)) {
					continue;
				}
				offered++;
				for (var part : preset.parts(spec).entrySet()) {
					assertTrue(part.getValue() > 0 && part.getValue() < Tuning.options(spec, part.getKey()), spec.id + " " + preset.key() + " " + part.getKey());
					assertTrue(Tuning.applies(spec, part.getKey()));
				}
				assertNotEquals(0L, preset.apply(spec, 0L));
			}
			assertTrue(offered >= 3, spec.id);
		}
	}

	@Test
	void statsForTheNewVehiclesAreBars() {
		assertEquals(5, Tuning.stats(RALLY, 0L).length);
		assertEquals(4, Tuning.stats(BUS, 0L).length);
		assertEquals(4, Tuning.stats(BIKE, 0L).length);
		float[] bike = Tuning.stats(BIKE, 0L);
		float[] bus = Tuning.stats(BUS, 0L);
		assertTrue(bike[1] > bus[1], "a bike pulls away faster than a coach");
		for (float bar : Tuning.stats(RALLY, Tuning.PRESETS.get(1).apply(RALLY, 0L))) {
			assertTrue(bar >= 0.04f && bar <= 1f);
		}
	}

	@Test
	void everySlotAndOptionShownInTheWorkshopHasAName() throws java.io.IOException {
		String lang = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/golfgti/lang/en_us.json"));
		java.util.List<VehicleSpec> specs = new java.util.ArrayList<>(VehicleSpec.all());
		specs.add(VehicleSpec.GOLF);
		specs.add(TRAILER);
		java.util.List<String> missing = new java.util.ArrayList<>();
		for (VehicleSpec spec : specs) {
			for (Tuning.Slot slot : Tuning.slots(spec)) {
				if (!lang.contains('"' + Tuning.nameKey(spec, slot) + '"')) {
					missing.add(spec.id + ": " + Tuning.nameKey(spec, slot));
				}
				for (int option = 0; option < Tuning.options(spec, slot); option++) {
					if (!lang.contains('"' + Tuning.optionKey(spec, slot, option) + '"')) {
						missing.add(spec.id + ": " + Tuning.optionKey(spec, slot, option));
					}
				}
			}
		}
		assertTrue(missing.isEmpty(), "no translation for " + missing);
	}
}
