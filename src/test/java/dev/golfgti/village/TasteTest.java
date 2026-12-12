package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class TasteTest {
	@Test
	void tasteIsStableForTheSameCharacter() {
		for (int bits = 0; bits < 500; bits++) {
			assertEquals(Taste.of(bits, 3), Taste.of(bits, 3));
			assertEquals(java.util.Arrays.toString(Taste.profile(bits)), java.util.Arrays.toString(Taste.profile(bits)));
		}
	}

	@Test
	void everyoneLikesAtLeastTwoOfTheOpeningActs() {
		for (int bits = 0; bits < 5000; bits++) {
			int likes = 0;
			for (int act = 0; act < Taste.BASIC; act++) {
				likes += Taste.of(bits, act) == Taste.LIKES ? 1 : 0;
			}
			assertTrue(likes >= 2, "bits " + bits);
		}
	}

	@Test
	void peopleDiffer() {
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (int bits = 0; bits < 200; bits++) {
			seen.add(java.util.Arrays.toString(Taste.profile(bits)));
		}
		assertTrue(seen.size() > 50);
	}

	@Test
	void waterActsAreRarelyLikedAndNeverSuggestedOrPlanned() {
		int liked = 0;
		for (int bits = 0; bits < 2000; bits++) {
			liked += Taste.of(bits, 8) == Taste.LIKES ? 1 : 0;
			assertTrue(Taste.suggest(bits, Bond.PARTNER, bits) < Taste.WATER);
			assertTrue(Taste.plan(bits, Bond.PARTNER, bits, 3).stream().allMatch(act -> act < Taste.WATER));
		}
		assertTrue(liked < 400);
	}

	@Test
	void aRefusedActIsDeclinedThenEndsTheScene() {
		assertEquals(Taste.Reaction.DECLINES, Taste.react(Taste.REFUSES, true, 0));
		assertEquals(Taste.Reaction.STOPS, Taste.react(Taste.REFUSES, true, 1));
		assertEquals(Taste.Reaction.OK, Taste.react(Taste.LIKES, true, 0));
		assertEquals(Taste.Reaction.LOCKED, Taste.react(Taste.NEUTRAL, false, 0));
	}

	@Test
	void aRefusedActIsNeverSuggestedOrPlanned() {
		for (int bits = 0; bits < 2000; bits++) {
			int act = Taste.suggest(bits, Bond.PARTNER, 7);
			assertEquals(Taste.LIKES, Taste.of(bits, act));
			for (int planned : Taste.plan(bits, Bond.PARTNER, 3, 3)) {
				assertFalse(Taste.of(bits, planned) == Taste.REFUSES);
			}
		}
	}

	@Test
	void moreActsOpenWithTheBond() {
		assertFalse(Taste.available(Bond.STRANGER, 5));
		assertTrue(Taste.available(Bond.ACQUAINTANCE, 4));
		assertTrue(Taste.available(Bond.LOVER, 7));
		assertFalse(Taste.available(Bond.LOVER, 8));
		assertTrue(Taste.available(Bond.PARTNER, 9));
		assertFalse(Taste.available(Bond.PARTNER, 10));
	}

	@Test
	void aPlanHoldsNoDuplicatesAndOnlyOpenActs() {
		for (int bits = 0; bits < 500; bits++) {
			List<Integer> plan = Taste.plan(bits, Bond.STRANGER, bits, 3);
			assertEquals(plan.size(), plan.stream().distinct().count());
			assertTrue(plan.size() >= 2);
			assertTrue(plan.stream().allMatch(act -> Taste.available(Bond.STRANGER, act)));
		}
	}
}
