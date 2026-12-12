package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KinkConsentTest {
	private static final int[] NEW = {Consent.BOND, Consent.BLIND, Consent.GAG, Consent.WAX, Consent.CLAMP, Consent.EDGE};

	@Test
	void theNewPlaysAreLimitsLikeTheOldAndAllThreeAttitudesOccurForEach() {
		assertEquals(12, Consent.PLAYS);
		for (int play : NEW) {
			int[] counts = new int[3];
			for (int bits = 0; bits < 1 << 13; bits++) {
				int a = Consent.attitude(bits, play);
				assertEquals(a, Consent.attitude(bits, play));
				counts[a]++;
			}
			for (int count : counts) {
				assertTrue(count > 0, "play " + play);
			}
		}
	}

	@Test
	void eachNewPlayNeedsTrustBeyondTheStartAndTheHardestNeedMost() {
		for (int play : NEW) {
			assertTrue(Consent.needs(play) > Consent.START_TRUST, "play " + play);
			assertEquals(Consent.Verdict.NOT_YET, Consent.decide(Consent.ENJOYS, Consent.needs(play) - 1, play, 0, 0));
			assertEquals(Consent.Verdict.DECLINES, Consent.decide(Consent.REFUSES, 100, play, 0, 0));
			assertEquals(Consent.Verdict.STOPS_PUSHED, Consent.decide(Consent.REFUSES, 100, play, 1, 0));
		}
		assertTrue(Consent.needs(Consent.GAG) >= Consent.needs(Consent.BLIND));
	}

	@Test
	void attitudesFitTheTwoBitsEachTakesInTheMenuState() {
		assertTrue(2 * Consent.PLAYS <= 31);
		int all = 0;
		for (int play = 0; play < Consent.PLAYS; play++) {
			all |= 2 << 2 * play;
		}
		assertTrue(all > 0);
	}

	@Test
	void fullTrustOnlySoftensASoftLimitOfAnOpenNatureAndNeverTheOthers() {
		int softened = 0, kept = 0;
		for (int bits = 0; bits < 1 << 13; bits++) {
			for (int play : NEW) {
				int base = Consent.attitude(bits, play);
				int now = Consent.attitudeAt(bits, play, 100);
				assertEquals(base, Consent.attitudeAt(bits, play, Consent.OPENS_AT - 1));
				if (now != base) {
					assertEquals(Consent.REFUSES, base);
					assertEquals(Consent.TOLERATES, now);
					assertTrue(play == Consent.BLIND || play == Consent.GAG || play == Consent.WAX || play == Consent.CLAMP);
					softened++;
				} else if (base == Consent.REFUSES) {
					kept++;
				}
			}
		}
		assertTrue(softened > 0 && kept > softened);
		for (int bits = 0; bits < 1 << 12; bits++) {
			assertEquals(Consent.attitude(bits, Consent.BOND), Consent.attitudeAt(bits, Consent.BOND, 100));
			assertEquals(Consent.attitude(bits, Consent.EDGE), Consent.attitudeAt(bits, Consent.EDGE, 100));
			assertEquals(Consent.attitude(bits, Consent.SPANK), Consent.attitudeAt(bits, Consent.SPANK, 100));
		}
	}
}
