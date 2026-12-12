package dev.golfgti.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RevolverTest {
	private static Revolver.State loaded(int rounds) {
		Revolver.State gun = Revolver.State.EMPTY;
		for (int i = 0; i < rounds; i++) {
			gun = gun.loaded();
		}
		return gun;
	}

	@Test
	void everyPullIsAShotWhileThereAreRounds() {
		Revolver.State gun = loaded(8);
		// Six chambers take six rounds, however many are offered
		assertEquals(Revolver.CHAMBERS, gun.rounds());
		assertTrue(gun.full());
		for (int shot = 0; shot < Revolver.CHAMBERS; shot++) {
			assertSame(Revolver.Pull.FIRE, gun.pull());
			gun = gun.fired();
		}
		// Nothing is thrown out: six empties have come round again, and the hammer falls on them
		assertEquals(0, gun.rounds());
		assertEquals(Revolver.CHAMBERS, gun.empties());
		assertSame(Revolver.Pull.CLICK, gun.pull());
	}

	@Test
	void theEmptiesComeOutBeforeAnythingGoesIn() {
		Revolver.State gun = loaded(6).fired().fired();
		assertTrue(gun.full());
		assertSame(gun, gun.loaded());
		gun = gun.emptied();
		// The four that were not fired stay, and are still the next ones up
		assertEquals(4, gun.rounds());
		assertEquals(0, gun.empties());
		assertFalse(gun.full());
		assertSame(Revolver.Pull.FIRE, gun.pull());
		assertEquals(6, gun.loaded().loaded().rounds());
	}

	@Test
	void aPartLoadedCylinderGoesRoundToItsRounds() {
		Revolver.State gun = loaded(2).fired().fired();
		// Four chambers with nothing in them, then the two cases fired: six snaps before anything could fire again
		for (int pull = 0; pull < Revolver.CHAMBERS; pull++) {
			assertSame(Revolver.Pull.CLICK, gun.pull());
			gun = gun.clicked();
		}
		assertEquals(2, gun.empties());
		// A cylinder that the world has muddled is an empty one
		assertEquals(Revolver.State.EMPTY, new Revolver.State("mm"));
	}

	@Test
	void theBulletBreaksALimbButTakesNothingOff() {
		Shotgun.Shell round = Shotgun.Shell.MAGNUM;
		assertEquals(1, round.pellets);
		// Two in the body put down what a whole load of buckshot would, one does not
		assertTrue(round.harmAt(5) < 20f && 2 * round.harmAt(5) > 20f);
		// It is nothing like a slug, and has still more than half its force at fifty metres
		assertTrue(round.harm < Shotgun.Shell.SLUG.harm / 2);
		assertTrue(round.harmAt(50) > round.harm * 0.5f);
		float inAnArm = round.harmAt(5) * Melee.Zone.ARM.harm;
		assertSame(Shotgun.Limb.SHATTERED, Shotgun.limb(inAnArm));
		assertSame(Shotgun.Limb.BROKEN, round.limb(inAnArm));
		assertSame(Shotgun.Limb.SHATTERED, Shotgun.Shell.SLUG.limb(inAnArm));
	}
}
