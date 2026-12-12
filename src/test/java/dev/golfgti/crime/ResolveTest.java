package dev.golfgti.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ResolveTest {
	private static int find(java.util.function.IntPredicate wanted) {
		for (int bits = 1; bits < 100000; bits++) {
			if (wanted.test(bits)) {
				return bits;
			}
		}
		throw new AssertionError("none");
	}

	private static int coward() {
		return find(b -> Resolve.courage(b) < 15 && !Resolve.liar(b));
	}

	private static int stoic() {
		return find(b -> Resolve.courage(b) > 90 && !Resolve.liar(b));
	}

	@Test
	void theSameVillagerIsAlwaysTheSame() {
		assertEquals(Resolve.courage(4242), Resolve.courage(4242));
		assertEquals(Resolve.liar(77), Resolve.liar(77));
		assertTrue(Resolve.breakPoint(4242) >= 45 && Resolve.breakPoint(4242) <= 100);
	}

	@Test
	void stateRoundTrips() {
		Resolve.State s = new Resolve.State(99, 17, true, true);
		assertEquals(s, Resolve.State.unpack(s.pack()));
		assertEquals(Resolve.State.NONE, Resolve.State.unpack(0));
	}

	@Test
	void aThreatWithAWeaponBreaksACowardSoonerThanAStoic() {
		int a = coward(), b = stoic();
		int coward = 0, stoic = 0;
		Resolve.State s = Resolve.State.NONE;
		for (int i = 0; i < 20 && s.pressure() < Resolve.breakPoint(a); i++) {
			s = Resolve.step(s, Resolve.Method.THREAT, a, true, 1f, 0, 0).state();
			coward++;
		}
		s = Resolve.State.NONE;
		for (int i = 0; i < 20 && s.pressure() < Resolve.breakPoint(b); i++) {
			s = Resolve.step(s, Resolve.Method.THREAT, b, true, 1f, 0, 0).state();
			stoic++;
		}
		assertTrue(coward < stoic, coward + " vs " + stoic);
	}

	@Test
	void anEmptyThreatDoesAlmostNothing() {
		assertTrue(Resolve.gain(Resolve.Method.THREAT, 50, false) < Resolve.gain(Resolve.Method.THREAT, 50, true) / 3);
	}

	@Test
	void aHonestVillagerEventuallyTellsAndThenHasNothingMore() {
		int bits = coward();
		Resolve.State s = Resolve.State.NONE;
		Resolve.Outcome last = null;
		for (int i = 0; i < 12 && last != Resolve.Outcome.TELLS; i++) {
			Resolve.Step step = Resolve.step(s, Resolve.Method.THREAT, bits, true, 1f, 0, 0);
			s = step.state();
			last = step.outcome();
			assertNotEquals(Resolve.Outcome.LIES, last);
		}
		assertEquals(Resolve.Outcome.TELLS, last);
		assertEquals(Resolve.Outcome.NOTHING_MORE, Resolve.step(s, Resolve.Method.THREAT, bits, true, 1f, 0, 0).outcome());
	}

	@Test
	void aLiarLiesFirstAndTellsTheTruthWhenPushedAgain() {
		int bits = find(b -> Resolve.liar(b) && Resolve.courage(b) < 30);
		Resolve.State s = Resolve.State.NONE;
		boolean lied = false, told = false;
		for (int i = 0; i < 30 && !told; i++) {
			Resolve.Step step = Resolve.step(s, Resolve.Method.THREAT, bits, true, 1f, 0, 0);
			s = step.state();
			if (step.outcome() == Resolve.Outcome.LIES) {
				assertFalse(told);
				lied = true;
			}
			told = step.outcome() == Resolve.Outcome.TELLS;
		}
		assertTrue(lied);
		assertTrue(told);
	}

	@Test
	void beatingRisksPassingOutAndAThreatNever() {
		assertEquals(0, Resolve.passOutChance(Resolve.Method.THREAT, 10, 0.1f, 0));
		assertTrue(Resolve.passOutChance(Resolve.Method.BEAT, 6, 0.3f, 10) > Resolve.passOutChance(Resolve.Method.BEAT, 0, 1f, 10));
		assertTrue(Resolve.passOutChance(Resolve.Method.FINGER, 0, 1f, 10) > Resolve.passOutChance(Resolve.Method.BEAT, 0, 1f, 10));
	}

	@Test
	void whileOutNothingIsAnsweredButBlowsStillLand() {
		Resolve.Step step = Resolve.step(Resolve.State.NONE, Resolve.Method.BEAT, 55, false, 0.5f, 100, 500);
		assertEquals(Resolve.Outcome.NOTHING_MORE, step.outcome());
		assertTrue(step.harm() >= 2f);
		assertEquals(0, step.state().pressure());
		Resolve.Step threat = Resolve.step(Resolve.State.NONE, Resolve.Method.THREAT, 55, true, 1f, 100, 500);
		assertEquals(0f, threat.harm());
	}

	@Test
	void aBeatingEventuallyPassesSomeoneOut() {
		int bits = stoic();
		Resolve.State s = Resolve.State.NONE;
		boolean out = false;
		for (int i = 0; i < 31 && !out; i++) {
			Resolve.Step step = Resolve.step(s, Resolve.Method.BEAT, bits, false, 0.4f, 0, 0);
			s = step.state();
			out = step.outcome() == Resolve.Outcome.PASSES_OUT;
			assertEquals(out, step.newlyOut());
		}
		assertTrue(out);
	}

	@Test
	void harmIsBounded() {
		for (int bits = 0; bits < 200; bits++) {
			float h = Resolve.harm(Resolve.Method.BEAT, bits, bits % 9);
			assertTrue(h >= 2f && h <= 4f);
		}
	}

	@Test
	void stashesAreFarEnoughAndWealthScalesWithLevel() {
		for (int bits = 0; bits < 300; bits++) {
			int[] d = Resolve.offset(bits, 1);
			assertTrue(Math.max(Math.abs(d[0]), Math.abs(d[1])) >= 6);
			assertTrue(Math.max(Math.abs(d[0]), Math.abs(d[1])) <= 14);
		}
		assertTrue(Resolve.wealth(5, 9) > Resolve.wealth(1, 9));
		assertTrue(Resolve.cache(123456789L) >= 8);
	}
}
