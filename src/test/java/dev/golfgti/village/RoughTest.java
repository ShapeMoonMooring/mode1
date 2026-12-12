package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RoughTest {
	@Test
	void tastesAreStableAndAllThreeOccurForEachAct() {
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			int[] counts = new int[3];
			for (int bits = 0; bits < 1 << 14; bits++) {
				int taste = Taste.rough(bits * 0x9E3 & 0xFFFFFF, kind);
				assertEquals(taste, Taste.rough(bits * 0x9E3 & 0xFFFFFF, kind));
				counts[taste]++;
			}
			for (int count : counts) {
				assertTrue(count > 0, "kind " + kind);
			}
			// Most villagers refuse it, and the throat is the rarest to be liked
			assertTrue(counts[Taste.REFUSES] > counts[Taste.LIKES], "kind " + kind);
		}
		assertEquals(Taste.REFUSES, Taste.rough(1, 3));
		assertEquals(Taste.REFUSES, Taste.rough(1, -1));
	}

	@Test
	void theThroatIsLikedLessOftenThanTheHair() {
		int hair = 0, throat = 0;
		for (int bits = 0; bits < 1 << 15; bits++) {
			hair += Taste.rough(bits, Taste.HAIR) == Taste.LIKES ? 1 : 0;
			throat += Taste.rough(bits, Taste.CHOKE) == Taste.LIKES ? 1 : 0;
		}
		assertTrue(throat < hair);
	}

	@Test
	void aRefusedActIsDeclinedOnceAndEndsTheSceneTheSecondTimeWhateverElseHolds() {
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			assertEquals(Rough.Verdict.DECLINES, Rough.decide(kind, Taste.REFUSES, Bond.PARTNER, 100, 0, 0, false));
			assertEquals(Rough.Verdict.STOPS, Rough.decide(kind, Taste.REFUSES, Bond.PARTNER, 100, 1, 0, false));
			assertEquals(Rough.Verdict.DECLINES, Rough.decide(kind, Taste.REFUSES, Bond.STRANGER, 0, 0, 0, false));
		}
	}

	@Test
	void anActNeedsTheBondAndTheTrustAndNeverHappensToAChild() {
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			assertEquals(Rough.Verdict.LOCKED, Rough.decide(kind, Taste.LIKES, Bond.ACQUAINTANCE, 100, 0, 0, false));
			assertEquals(Rough.Verdict.NOT_YET, Rough.decide(kind, Taste.LIKES, Bond.LOVER, Rough.needs(kind) - 1, 0, 0, false));
			assertEquals(Rough.Verdict.OK, Rough.decide(kind, Taste.LIKES, Bond.LOVER, Rough.needs(kind), 0, 0, false));
			assertEquals(Rough.Verdict.OK, Rough.decide(kind, Taste.NEUTRAL, Bond.PARTNER, 100, 0, 0, false));
			assertEquals(Rough.Verdict.LOCKED, Rough.decide(kind, Taste.LIKES, Bond.PARTNER, 100, 0, 0, true));
			assertEquals(Rough.Verdict.ENOUGH, Rough.decide(kind, Taste.LIKES, Bond.PARTNER, 100, 0, Rough.MAX_PER_SCENE, false));
		}
		assertTrue(Rough.needs(Taste.CHOKE) > Rough.needs(Taste.SLAP));
		assertTrue(Rough.needs(Taste.CHOKE) >= 75);
	}

	@Test
	void theHandAtTheThroatIsShortAndLetsGoByItself() {
		assertTrue(Rough.CHOKE_TICKS <= Rough.CHOKE_CAP);
		assertTrue(Rough.CHOKE_TICKS <= 40);
		assertFalse(Rough.chokeReleased(0, false, false, false));
		assertTrue(Rough.chokeReleased(Rough.CHOKE_TICKS, false, false, false));
		assertTrue(Rough.chokeReleased(1, true, false, false));
		assertTrue(Rough.chokeReleased(1, false, true, false));
		assertTrue(Rough.chokeReleased(1, false, false, true));
	}

	@Test
	void positionsAreRecognisedAndOutsideTheOthers() {
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			int position = Rough.FIRST_POSITION + kind;
			assertTrue(Rough.isPosition(position));
			assertEquals(kind, Rough.kind(position));
			assertFalse(position < Taste.ACTS || HoleActs.position(position));
		}
		assertFalse(Rough.isPosition(Rough.FIRST_POSITION - 1));
		assertFalse(Rough.isPosition(Rough.FIRST_POSITION + Taste.ROUGH_ACTS));
	}

	@Test
	void likedActsPleaseAndToleratedOnesBarelyDo() {
		for (int kind = 0; kind < Taste.ROUGH_ACTS; kind++) {
			assertTrue(Rough.arousal(kind, Taste.LIKES) > Rough.arousal(kind, Taste.NEUTRAL));
		}
		assertTrue(Rough.liking(Taste.LIKES) > Rough.liking(Taste.NEUTRAL));
		assertTrue(Rough.trust(Taste.LIKES) >= Rough.trust(Taste.NEUTRAL));
	}
}
