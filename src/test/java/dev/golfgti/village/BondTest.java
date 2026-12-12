package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BondTest {
	@Test
	void theLevelsComeFromWhatHasPassed() {
		assertEquals(Bond.STRANGER, Bond.level(Memory.NONE, false));
		assertEquals(Bond.ACQUAINTANCE, Bond.level(new Memory(1, 1, 1, 0, 1, 0, 0), false));
		assertEquals(Bond.ACQUAINTANCE, Bond.level(new Memory(5, 1, 2, 3, 1, 0, 0), false));
		assertEquals(Bond.LOVER, Bond.level(new Memory(4, 1, 3, 1, 1, 0, 0), false));
		assertEquals(Bond.PARTNER, Bond.level(Memory.NONE, true));
	}

	@Test
	void aLoverNeedsLessLikingToBeAskedAndHurtNeedsMore() {
		Memory none = Memory.NONE;
		assertEquals(Courtship.FOR_LOVE, Bond.loveNeeds(Bond.STRANGER, none, 0));
		assertTrue(Bond.loveNeeds(Bond.LOVER, none, 0) < Bond.loveNeeds(Bond.ACQUAINTANCE, none, 0));
		assertTrue(Bond.loveNeeds(Bond.PARTNER, none, 0) < Bond.loveNeeds(Bond.LOVER, none, 0));
		assertTrue(Bond.loveNeeds(Bond.ACQUAINTANCE, none.hurtBy(30, 0), 0) > Bond.loveNeeds(Bond.ACQUAINTANCE, none, 0));
		assertTrue(Bond.loveNeeds(Bond.PARTNER, new Memory(9, 1, 9, 0, 1, 0, 0), 1) >= Courtship.FOR_KISS);
	}

	@Test
	void notTodayAfterABadEndOrADeepHurt() {
		assertFalse(Bond.refusesToday(Memory.NONE, 0));
		assertTrue(Bond.refusesToday(Memory.NONE.after(Memory.Outcome.BAD, 3), 3));
		assertFalse(Bond.refusesToday(Memory.NONE.after(Memory.Outcome.BAD, 3), 4));
		assertTrue(Bond.refusesToday(Memory.NONE.hurtBy(60, 3), 3));
	}

	@Test
	void perksGrowWithTheLevel() {
		assertEquals(0, Bond.tradeGossip(Bond.ACQUAINTANCE));
		assertTrue(Bond.tradeGossip(Bond.PARTNER) > Bond.tradeGossip(Bond.LOVER));
	}

	@Test
	void onlyAPartnerIsJealous() {
		for (int bits = 0; bits < 300; bits++) {
			assertEquals(Bond.Jealousy.SHRUG, Bond.jealousy(Bond.LOVER, Onlookers.SHOCKED, bits));
		}
	}

	@Test
	void jealousyFollowsPersonality() {
		assertEquals(Bond.Jealousy.ANGRY, Bond.jealousy(Bond.PARTNER, Onlookers.SHOCKED, 5));
		java.util.Set<Bond.Jealousy> amused = new java.util.HashSet<>();
		java.util.Set<Bond.Jealousy> calm = new java.util.HashSet<>();
		for (int bits = 0; bits < 600; bits++) {
			amused.add(Bond.jealousy(Bond.PARTNER, Onlookers.AMUSED, bits));
			calm.add(Bond.jealousy(Bond.PARTNER, Onlookers.INDIFFERENT, bits));
		}
		assertTrue(amused.contains(Bond.Jealousy.TURNED_ON) && amused.contains(Bond.Jealousy.HURT));
		assertTrue(calm.contains(Bond.Jealousy.HURT) && calm.contains(Bond.Jealousy.SHRUG));
		assertFalse(calm.contains(Bond.Jealousy.ANGRY));
	}

	@Test
	void jealousyCostsAffectionButNeverMoreThanALittle() {
		assertTrue(Bond.likingLoss(Bond.Jealousy.ANGRY) > Bond.likingLoss(Bond.Jealousy.HURT));
		assertEquals(0, Bond.likingLoss(Bond.Jealousy.SHRUG));
		assertEquals(0, Bond.hurtGain(Bond.Jealousy.SHRUG));
		assertTrue(Bond.likingLoss(Bond.Jealousy.ANGRY) <= 10 && Bond.trustLoss(Bond.Jealousy.ANGRY) <= 3);
		assertTrue(Bond.hurtGain(Bond.Jealousy.ANGRY) > Bond.hurtGain(Bond.Jealousy.HURT));
	}

	@Test
	void aHomeIsReadBackInItsOwnWorldOnly() {
		String packed = Bond.packHome(-12, 64, 301, "minecraft:overworld");
		assertEquals(java.util.Arrays.toString(new int[] {-12, 64, 301}), java.util.Arrays.toString(Bond.unpackHome(packed, "minecraft:overworld")));
		assertEquals(null, Bond.unpackHome(packed, "minecraft:the_nether"));
		assertEquals(null, Bond.unpackHome(null, "minecraft:overworld"));
		assertEquals(null, Bond.unpackHome("1,2", "minecraft:overworld"));
		assertEquals(null, Bond.unpackHome("a,b,c,minecraft:overworld", "minecraft:overworld"));
	}
}
