package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ActFitTest {
	@Test
	void eachActBringsToTheEndWhoItIsFor() {
		assertEquals(Pace.HIS, ActFit.climaxers(Intimacy.STAND, Intimacy.KNEEL), "her mouth on him");
		assertEquals(Pace.HERS, ActFit.climaxers(Intimacy.KNEEL_LOW, Intimacy.RECEIVE), "his mouth on her");
		assertEquals(Pace.HERS, ActFit.climaxers(Intimacy.KNEEL, Intimacy.STAND), "his mouth on another man");
		assertEquals(Pace.BOTH, ActFit.climaxers(Intimacy.KNEEL_BEHIND, Intimacy.BENT));
		assertEquals(Pace.BOTH, ActFit.climaxers(Intimacy.LYING, Intimacy.ASTRIDE));
		assertEquals(Pace.BOTH, ActFit.climaxers(Intimacy.OVER, Intimacy.SPREAD));
		for (ActFit.Subject with : FolkFitTest.everyone()) {
			assertEquals(Pace.BOTH, ActFit.climaxers(ActFit.sixtyUnder(with), ActFit.sixtyOver(with)), "sixty-nine");
			assertEquals(Pace.HIS, ActFit.climaxers(Intimacy.STAND_ON_HIM, Intimacy.KNEEL_ON_HIM), "their hand on him");
			assertEquals(Pace.HERS, ActFit.climaxers(ActFit.kneelPose(with.man()), ActFit.standPose(with.man())), "his hand on them");
			assertEquals(0, ActFit.climaxers(Intimacy.STRADDLE_HIM, Intimacy.LYING), "water on them ends with no climax");
			assertEquals(0, ActFit.climaxers(Intimacy.LYING, ActFit.straddlePose(with)), "water on him ends with no climax");
		}
	}

	@Test
	void aKissHandsHeldAndLyingTogetherHaveNone() {
		assertEquals(0, ActFit.climaxers(Intimacy.KISS, Intimacy.KISS));
		assertEquals(0, ActFit.climaxers(Intimacy.HAND_RIGHT, Intimacy.HAND_LEFT));
		assertEquals(0, ActFit.climaxers(Intimacy.ASLEEP, Intimacy.ASLEEP));
	}

	@Test
	void everyNewPoseHasAnIdOfItsOwnThatFitsTheLowByte() {
		int[] ids = {Intimacy.SIXTY_UNDER, Intimacy.SIXTY_OVER, Intimacy.SIXTY_OVER_MAN, Intimacy.STAND_ON_HIM, Intimacy.STAND_ON_HER, Intimacy.KNEEL_ON_HIM,
				Intimacy.KNEEL_ON_HER, Intimacy.STRADDLE_HIM, Intimacy.STRADDLE_HER, Intimacy.SIXTY_UNDER_BACK};
		java.util.Set<Integer> seen = new java.util.HashSet<>();
		for (int id : ids) {
			assertTrue(id > Intimacy.RECEIVE && id < 256, "id " + id);
			assertTrue(seen.add(id), "id " + id + " is taken twice");
		}
	}

	@Test
	void theNewPosesDrawSomethingOfTheirOwn() {
		float[] stand = FolkRig.stand();
		for (int pose : new int[] {Intimacy.SIXTY_UNDER, Intimacy.SIXTY_OVER, Intimacy.SIXTY_OVER_MAN, Intimacy.STAND_ON_HIM, Intimacy.STAND_ON_HER, Intimacy.KNEEL_ON_HIM,
				Intimacy.KNEEL_ON_HER, Intimacy.STRADDLE_HIM, Intimacy.STRADDLE_HER, Intimacy.SIXTY_UNDER_BACK}) {
			assertTrue(!java.util.Arrays.equals(stand, FolkPose.rig(pose, 0f, FolkPose.MAN)), "pose " + pose + " is not just standing");
		}
	}

	@Test
	void theFlagsOfTheSyncedPoseLeaveTheOthersAlone() {
		for (int pose : new int[] {0, Intimacy.KISS, Intimacy.STAND_ON_HER, Intimacy.SIXTY_UNDER_BACK, 255}) {
			for (float yaw : new float[] {0f, 45f, 179.6f, 359f, -90f, 720f}) {
				for (boolean choice : new boolean[] {false, true}) {
					for (boolean woman : new boolean[] {false, true}) {
						int bits = PoseBits.pack(pose, true, yaw, choice, woman);
						assertEquals(pose, PoseBits.pose(bits));
						assertEquals(Math.floorMod(Math.round(yaw), 360), PoseBits.heading(bits), 0f);
						assertEquals(choice, PoseBits.choosing(bits));
						assertEquals(choice && woman, PoseBits.woman(bits), "the sex of the other is only told where the player may choose");
						assertTrue(bits >= 0);
					}
				}
			}
			int free = PoseBits.pack(pose, false, 123f, true, true);
			assertTrue(Float.isNaN(PoseBits.heading(free)), "free to turn");
			assertEquals(pose, PoseBits.pose(free));
			assertTrue(PoseBits.choosing(free) && PoseBits.woman(free));
		}
	}
}
