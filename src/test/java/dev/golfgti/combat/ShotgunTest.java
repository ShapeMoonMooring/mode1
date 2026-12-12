package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShotgunTest {
	@Test
	void theActionHasToBeWorkedBetweenShots() {
		Shotgun.State gun = Shotgun.State.EMPTY.loaded(Shotgun.Shell.BUCKSHOT).loaded(Shotgun.Shell.BUCKSHOT);
		// Shells in the tube are not in the chamber: the first pull works the slide
		assertSame(Shotgun.Pull.RACK, gun.pull());
		gun = gun.racked();
		assertTrue(gun.live());
		assertEquals(1, gun.tube().length());
		assertSame(Shotgun.Pull.FIRE, gun.pull());
		gun = gun.fired();
		assertFalse(gun.live());
		// The empty is still in the chamber, and pulling again works the slide, not the trigger
		assertSame(Shotgun.Pull.RACK, gun.pull());
		gun = gun.racked().fired();
		assertSame(Shotgun.Pull.RACK, gun.pull());
		gun = gun.racked();
		// Nothing came up: the hammer falls on an empty chamber, once
		assertEquals(0, gun.chamber());
		assertSame(Shotgun.Pull.CLICK, gun.pull());
		assertSame(Shotgun.Pull.RACK, gun.clicked().pull());
	}

	@Test
	void theLastShellInIsTheFirstUp() {
		Shotgun.State gun = Shotgun.State.EMPTY.loaded(Shotgun.Shell.BUCKSHOT).loaded(Shotgun.Shell.SLUG);
		assertEquals(Shotgun.Shell.SLUG.code, gun.racked().chamber());
		assertEquals(Shotgun.Shell.BUCKSHOT.code, gun.racked().fired().racked().chamber());
	}

	@Test
	void theTubeTakesFourAndTheChamberAFifth() {
		Shotgun.State gun = Shotgun.State.EMPTY;
		for (int i = 0; i < 6; i++) {
			gun = gun.loaded(Shotgun.Shell.BUCKSHOT);
		}
		assertEquals(Shotgun.TUBE, gun.tube().length());
		gun = gun.racked();
		assertFalse(gun.full());
		gun = gun.loaded(Shotgun.Shell.BUCKSHOT);
		assertEquals(Shotgun.TUBE + 1, gun.rounds());
	}

	@Test
	void buckshotIsSpentWhereASlugStillKills() {
		Shotgun.Shell buck = Shotgun.Shell.BUCKSHOT;
		Shotgun.Shell slug = Shotgun.Shell.SLUG;
		// A whole load at arm's length is more than anything unarmoured has
		assertTrue(buck.pellets * buck.harmAt(2) > 28f);
		// At forty metres each ball has a little over half of what it left with, at the end of its range next to nothing
		assertEquals(0.565, buck.harmAt(40) / buck.harm, 0.01);
		assertTrue(buck.harmAt(buck.range) < buck.harm * 0.4f);
		assertTrue(slug.harmAt(50) > 20f);
		for (double d = 0; d < 60; d += 5) {
			assertTrue(buck.harmAt(d + 5) < buck.harmAt(d));
			assertTrue(buck.speedAt(d) / buck.speed < slug.speedAt(d) / slug.speed + 1e-9);
		}
	}

	@Test
	void shotFallsLittleAtTheRangesItIsUsedAt() {
		// A hand's breadth at fifty metres, and the slug is the flatter
		assertEquals(0.10, Shotgun.Shell.BUCKSHOT.dropAt(50), 0.03);
		assertTrue(Shotgun.Shell.SLUG.dropAt(50) < Shotgun.Shell.BUCKSHOT.dropAt(50));
		assertTrue(Shotgun.Shell.SLUG.dropAt(100) < 0.35);
		assertEquals(0.0, Shotgun.Shell.SLUG.dropAt(0), 1e-12);
	}

	@Test
	void aLimbIsNotMuchToPutInTheWayOfALoadOfShot() {
		Shotgun.Shell buck = Shotgun.Shell.BUCKSHOT;
		float arm = 0.7f;
		assertSame(Shotgun.Limb.WHOLE, Shotgun.limb(0f));
		// One ball goes in and leaves the limb where it is, at any distance
		assertSame(Shotgun.Limb.HIT, Shotgun.limb(buck.harmAt(1) * arm));
		// Two at arm's length take it off, three leave nothing of it
		assertSame(Shotgun.Limb.OFF, Shotgun.limb(2 * buck.harmAt(1) * arm));
		assertSame(Shotgun.Limb.SHATTERED, Shotgun.limb(3 * buck.harmAt(2) * arm));
		// The same two from across a field only break it
		assertSame(Shotgun.Limb.BROKEN, Shotgun.limb(2 * buck.harmAt(22) * arm));
		// A slug does not leave a limb to pick up, even far out
		assertSame(Shotgun.Limb.SHATTERED, Shotgun.limb(Shotgun.Shell.SLUG.harmAt(60) * arm));
	}

	@Test
	void aHeadDoesNotSurviveTheShotThatKillsAtCloseQuarters() {
		Shotgun.Shell buck = Shotgun.Shell.BUCKSHOT;
		assertTrue(Shotgun.bursts(2 * buck.harmAt(3) * 1.6f));
		assertFalse(Shotgun.bursts(buck.harmAt(3) * 1.6f));
		assertFalse(Shotgun.bursts(2 * buck.harmAt(40) * 1.6f));
	}

	@Test
	void theSlideGoesBackAndComesForwardAgain() {
		assertEquals(0f, Shotgun.slide(0f), 1e-6);
		assertEquals(1f, Shotgun.slide(0.5f), 1e-6);
		assertEquals(0f, Shotgun.slide(1f), 1e-6);
		assertEquals(0f, Shotgun.slide(Float.MAX_VALUE), 1e-6);
		assertTrue(Shotgun.slide(0.2f) > 0f && Shotgun.slide(0.2f) < 1f);
		assertTrue(Shotgun.slide(0.8f) > 0f && Shotgun.slide(0.8f) < 1f);
	}

	@Test
	void theKickIsOverInWellUnderASecond() {
		assertEquals(0f, Shotgun.kick(0f), 1e-6);
		assertTrue(Shotgun.kick(1f) > 0.5f);
		assertTrue(Shotgun.kick(10f) < 0.05f);
		assertEquals(0f, Shotgun.kick(Float.MAX_VALUE), 1e-6);
	}
}
