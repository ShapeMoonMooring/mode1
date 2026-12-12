package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OnlookersTest {
	@Test
	void aChildIsNeverAnOnlookerWhateverElseIsSo() {
		for (int mask = 0; mask < 32; mask++) {
			boolean alive = (mask & 1) == 0, busy = (mask & 2) != 0, afraid = (mask & 4) != 0, asleep = (mask & 8) != 0, trading = (mask & 16) != 0;
			assertFalse(Onlookers.eligible(true, alive, busy, afraid, asleep, trading), "a child looks on at mask " + mask);
		}
		assertTrue(Onlookers.eligible(false, true, false, false, false, false));
		assertFalse(Onlookers.eligible(false, true, true, false, false, false));
		assertFalse(Onlookers.eligible(false, true, false, true, false, false));
		assertFalse(Onlookers.eligible(false, true, false, false, true, false));
	}

	@Test
	void temperamentsAreStableAndSplitAsTheyShouldBe() {
		int[] counts = new int[3];
		int n = 1 << 14;
		for (int bits = 0; bits < n; bits++) {
			int t = Onlookers.temperament(bits << 10 | bits & 0x3FF);
			assertEquals(t, Onlookers.temperament(bits << 10 | bits & 0x3FF));
			counts[t]++;
		}
		assertTrue(counts[Onlookers.SHOCKED] > n / 5 && counts[Onlookers.SHOCKED] < n * 3 / 10, "shocked " + counts[0]);
		assertTrue(counts[Onlookers.AMUSED] > n * 4 / 10 && counts[Onlookers.AMUSED] < n * 6 / 10, "amused " + counts[1]);
		assertTrue(counts[Onlookers.INDIFFERENT] > n / 5 && counts[Onlookers.INDIFFERENT] < n * 3 / 10, "indifferent " + counts[2]);
	}
}
