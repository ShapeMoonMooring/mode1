package dev.golfgti.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WinchTest {
	@Test
	void theLineOnlyEverPullsAndNeverFasterThanTheDrumTurns() {
		assertEquals(Winch.PULL, Winch.reelIn(0), 1e-9, "at rest it pulls as hard as it can");
		assertEquals(Winch.PULL, Winch.reelIn(-0.5), 1e-9, "rolling back, no harder than that");
		assertEquals(0, Winch.reelIn(Winch.REEL), 1e-9, "at the drum's own speed the line is slack");
		assertEquals(0, Winch.reelIn(1.0), 1e-9, "driven faster than the drum, it does not hold the car back");
		assertTrue(Winch.reelIn(Winch.REEL - 0.01) < Winch.PULL);
	}

	@Test
	void itLiftsFasterThanTheGameLetsThingsFall() {
		// Gravity takes 0.08 blocks a tick off the vertical speed
		assertTrue(Winch.LIFT > 0.08);
	}

	@Test
	void theOffRoaderCarriesAWinchAsStandard() {
		assertTrue(VehicleSpec.byId("g_wagon").winch);
		assertTrue(!VehicleSpec.byId("crew_pickup").winch, "the Defender gets its winch from the workshop");
	}
}
