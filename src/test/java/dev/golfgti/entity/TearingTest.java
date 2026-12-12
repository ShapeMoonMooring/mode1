package dev.golfgti.entity;

import static dev.golfgti.entity.GolfEntity.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TearingTest {
	private static final VehicleSpec GOLF = VehicleSpec.GOLF;

	private static float[] zones(int zone, float value) {
		float[] zones = new float[ZONES];
		zones[zone] = value;
		return zones;
	}

	// Which parts a zone's damage breaks

	@Test
	void anUndamagedBodyBreaksNothing() {
		assertEquals(0, CrashDamage.brokenBy(new float[ZONES]));
	}

	@Test
	void headlightsBreakAboveThirtyPercentAtTheirOwnCorner() {
		assertEquals(0, CrashDamage.brokenBy(zones(Z_FRONT_L, 0.3f)));
		assertEquals(P_HEAD_L, CrashDamage.brokenBy(zones(Z_FRONT_L, 0.31f)));
		assertEquals(P_HEAD_R, CrashDamage.brokenBy(zones(Z_FRONT_R, 0.31f)));
	}

	@Test
	void taillightsBreakAboveThirtyPercentAtTheirOwnCorner() {
		assertEquals(0, CrashDamage.brokenBy(zones(Z_REAR_R, 0.3f)));
		assertEquals(P_TAIL_L, CrashDamage.brokenBy(zones(Z_REAR_L, 0.31f)));
		assertEquals(P_TAIL_R, CrashDamage.brokenBy(zones(Z_REAR_R, 0.31f)));
	}

	@Test
	void leftAndRightBehaveTheSame() {
		for (float damage : new float[] {0.2f, 0.35f, 0.45f, 0.6f, 0.8f, 1f}) {
			float[] left = new float[ZONES];
			float[] right = new float[ZONES];
			left[Z_FRONT_L] = right[Z_FRONT_R] = damage;
			left[Z_REAR_L] = right[Z_REAR_R] = damage / 2;
			left[Z_SIDE_L] = right[Z_SIDE_R] = damage;
			int mirrored = swapSides(CrashDamage.brokenBy(left));
			assertEquals(mirrored, CrashDamage.brokenBy(right), "damage " + damage);
		}
	}

	private static int swapSides(int parts) {
		int out = parts & ~(P_HEAD_L | P_HEAD_R | P_TAIL_L | P_TAIL_R | P_GLASS_L | P_GLASS_R);
		out |= (parts & P_HEAD_L) != 0 ? P_HEAD_R : 0;
		out |= (parts & P_HEAD_R) != 0 ? P_HEAD_L : 0;
		out |= (parts & P_TAIL_L) != 0 ? P_TAIL_R : 0;
		out |= (parts & P_TAIL_R) != 0 ? P_TAIL_L : 0;
		out |= (parts & P_GLASS_L) != 0 ? P_GLASS_R : 0;
		out |= (parts & P_GLASS_R) != 0 ? P_GLASS_L : 0;
		return out;
	}

	@Test
	void windscreenBreaksFromTheNoseOrFromTheRoof() {
		assertEquals(0, CrashDamage.brokenBy(zones(Z_ROOF, 0.25f)) & P_WINDSCREEN);
		assertEquals(P_WINDSCREEN, CrashDamage.brokenBy(zones(Z_FRONT_L, 0.56f)) & P_WINDSCREEN);
		assertEquals(P_WINDSCREEN, CrashDamage.brokenBy(zones(Z_FRONT_R, 0.56f)) & P_WINDSCREEN);
		assertEquals(0, CrashDamage.brokenBy(zones(Z_FRONT_L, 0.55f)) & P_WINDSCREEN);
		assertEquals(P_WINDSCREEN, CrashDamage.brokenBy(zones(Z_ROOF, 0.26f)) & P_WINDSCREEN);
	}

	@Test
	void aCrushedRoofBreaksEveryWindow() {
		int glass = P_WINDSCREEN | P_REAR_GLASS | P_GLASS_L | P_GLASS_R;
		assertEquals(0, CrashDamage.brokenBy(zones(Z_ROOF, 0.25f)) & glass);
		assertEquals(glass, CrashDamage.brokenBy(zones(Z_ROOF, 0.26f)) & glass);
	}

	@Test
	void sideGlassBreaksOnTheSameSideOnly() {
		assertEquals(0, CrashDamage.brokenBy(zones(Z_SIDE_L, 0.4f)) & (P_GLASS_L | P_GLASS_R));
		assertEquals(P_GLASS_L, CrashDamage.brokenBy(zones(Z_SIDE_L, 0.41f)) & (P_GLASS_L | P_GLASS_R));
		assertEquals(P_GLASS_R, CrashDamage.brokenBy(zones(Z_SIDE_R, 0.41f)) & (P_GLASS_L | P_GLASS_R));
	}

	@Test
	void radiatorGoesWithAHardFrontHitAndTheFuelTankWithAHardRearHit() {
		assertEquals(0, CrashDamage.brokenBy(zones(Z_FRONT_R, 0.5f)) & P_RADIATOR);
		assertEquals(P_RADIATOR, CrashDamage.brokenBy(zones(Z_FRONT_R, 0.51f)) & P_RADIATOR);
		assertEquals(0, CrashDamage.brokenBy(zones(Z_REAR_L, 0.7f)) & P_FUEL_LEAK);
		assertEquals(P_FUEL_LEAK, CrashDamage.brokenBy(zones(Z_REAR_L, 0.71f)) & P_FUEL_LEAK);
		assertEquals(0, CrashDamage.brokenBy(zones(Z_FRONT_L, 1f)) & P_FUEL_LEAK);
	}

	@Test
	void looseBitsFollowTheirParts() {
		assertEquals(L_BONNET | L_DOOR_L | L_HATCH, BodyWork.looseBitsOf(P_BONNET | P_DOOR_L | P_HATCH | P_HEAD_L));
		assertEquals(L_DOOR_RL | L_DOOR_RR | L_BUMPER_F | L_BUMPER_R | L_DOOR_R, BodyWork.looseBitsOf(P_DOOR_RL | P_DOOR_RR | P_BUMPER_F | P_BUMPER_R | P_DOOR_R));
		assertEquals(0, BodyWork.looseBitsOf(P_WINDSCREEN | P_TYRE | P_ROOF));
	}

	// What is left of the body

	@Test
	void onlyShellSectionsCountAsTornOff() {
		assertEquals(P_FRONT_CLIP | P_ROOF, TornBody.sections(P_FRONT_CLIP | P_ROOF | P_HEAD_L | P_BONNET));
		assertEquals(0, TornBody.sections(P_HEAD_L | P_WINDSCREEN));
	}

	@Test
	void anIntactBodyKeepsItsOutline() {
		assertTrue(GOLF.tears);
		assertEquals(List.of(GOLF.outline), TornBody.outline(GOLF, 0));
	}

	@Test
	void tearingTheFrontClipCutsOffTheNose() {
		List<double[]> outline = TornBody.outline(GOLF, P_FRONT_CLIP);
		assertTrue(outline.stream().mapToDouble(s -> s[1]).max().getAsDouble() <= GOLF.cutFront + 1e-9);
		assertEquals(GOLF.outlineTail, outline.get(0)[0], 1e-9);
	}

	@Test
	void tearingTheRearClipCutsOffTheTail() {
		List<double[]> outline = TornBody.outline(GOLF, P_REAR_CLIP);
		assertTrue(outline.stream().mapToDouble(s -> s[0]).min().getAsDouble() >= GOLF.cutRear - 1e-9);
		assertEquals(GOLF.outlineNose, outline.get(outline.size() - 1)[1], 1e-9);
	}

	@Test
	void tearingTheRoofLowersTheCabinOnly() {
		List<double[]> outline = TornBody.outline(GOLF, P_ROOF);
		for (double[] slice : outline) {
			if (slice[1] > GOLF.cutRear && slice[0] < GOLF.cutFront) {
				assertTrue(slice[3] <= GOLF.cutRoof + 1e-9);
			}
		}
		assertEquals(GOLF.outline.length, outline.size());
	}

	@Test
	void theOriginalOutlineIsNotChanged() {
		double[][] before = new double[GOLF.outline.length][];
		for (int i = 0; i < before.length; i++) {
			before[i] = GOLF.outline[i].clone();
		}
		TornBody.outline(GOLF, P_FRONT_CLIP | P_REAR_CLIP | P_ROOF);
		for (int i = 0; i < before.length; i++) {
			assertEquals(List.of(before[i][0], before[i][1], before[i][3]), List.of(GOLF.outline[i][0], GOLF.outline[i][1], GOLF.outline[i][3]));
		}
		assertNotSame(GOLF.outline, TornBody.outline(GOLF, P_ROOF));
	}

	@Test
	void shareOfMassIsFixedForARoofAndGrowsWithTheOverhang() {
		assertEquals(0.04, TornBody.share(GOLF, P_ROOF), 0);
		assertTrue(TornBody.share(GOLF, P_FRONT_CLIP) >= 0.12);
		assertTrue(TornBody.share(GOLF, P_REAR_CLIP) >= 0.08);
	}

	@Test
	void massDropsByTheShareOfEachSectionTornOff() {
		assertEquals(GOLF.mass, TornBody.mass(GOLF, 0), 1e-9);
		assertEquals(GOLF.mass * 0.96, TornBody.mass(GOLF, P_ROOF), 1e-9);
		double front = TornBody.mass(GOLF, P_FRONT_CLIP);
		double both = TornBody.mass(GOLF, P_FRONT_CLIP | P_REAR_CLIP);
		assertTrue(front < GOLF.mass && both < front);
		assertEquals(GOLF.mass * (1 - TornBody.share(GOLF, P_FRONT_CLIP) - TornBody.share(GOLF, P_REAR_CLIP)), both, 1e-9);
	}

	@Test
	void aVehicleThatDoesNotTearKeepsEverything() {
		VehicleSpec rigid = VehicleSpec.all().stream().filter(s -> !s.tears).findFirst().orElseThrow();
		assertEquals(0, TornBody.share(rigid, P_FRONT_CLIP), 0);
		assertEquals(rigid.mass, TornBody.mass(rigid, P_SHELL), 1e-9);
	}

	@Test
	void aSectionLyingInTheRoadIsNeverSmallerThanAMetre() {
		for (int kind : new int[] {DebrisEntity.FRONT_CLIP, DebrisEntity.REAR_CLIP, DebrisEntity.ROOF}) {
			float[] size = TornBody.lying(GOLF, kind);
			assertTrue(size[0] >= 0.9f && size[1] >= 0.3f, "kind " + kind);
		}
	}
}
