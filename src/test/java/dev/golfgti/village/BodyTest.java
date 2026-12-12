package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BodyTest {
	private static UUID id(long n) {
		Random random = new Random(n);
		return new UUID(random.nextLong(), random.nextLong());
	}

	@Test
	void sameIdSameBody() {
		for (int i = 0; i < 50; i++) {
			assertEquals(Body.of(id(i), true, false), Body.of(id(i), true, false));
			assertEquals(Body.of(id(i), false, true), Body.of(id(i), false, true));
		}
	}

	@Test
	void everyFieldStaysInItsRange() {
		for (int i = 0; i < 5000; i++) {
			for (boolean female : new boolean[] {false, true}) {
				for (boolean elder : new boolean[] {false, true}) {
					Body b = Body.of(id(i), female, elder);
					assertTrue(b.height() >= 0.91f && b.height() <= 1.06f, "height " + b.height());
					assertTrue(b.build() >= 0 && b.build() < Body.BUILDS);
					assertTrue(b.hair() >= 0 && b.hair() < Body.HAIRS);
					assertTrue(b.age() >= Body.YOUNG && b.age() <= Body.OLDER);
					assertTrue(b.bust() >= Body.MIN_BUST && b.bust() <= Body.MAX_BUST + 0.08f);
					assertTrue(b.hips() >= Body.MIN_HIPS && b.hips() <= Body.MAX_HIPS + 0.05f);
					assertEquals(elder, b.age() == Body.OLDER, "only an elder is old");
				}
			}
		}
	}

	@Test
	void theSpreadIsNotDegenerate() {
		Set<Integer> builds = new HashSet<>();
		Set<Integer> hairs = new HashSet<>();
		int[] ages = new int[3];
		float minHeight = 9, maxHeight = 0, minBust = 9, maxBust = 0;
		for (int i = 0; i < 4000; i++) {
			Body man = Body.of(id(i), false, false);
			Body woman = Body.of(id(i + 100000), true, false);
			builds.add(man.build());
			hairs.add(man.hair());
			ages[man.age()]++;
			minHeight = Math.min(minHeight, man.height());
			maxHeight = Math.max(maxHeight, man.height());
			minBust = Math.min(minBust, woman.bust());
			maxBust = Math.max(maxBust, woman.bust());
		}
		assertEquals(Body.BUILDS, builds.size());
		assertEquals(Body.HAIRS, hairs.size());
		assertTrue(ages[Body.YOUNG] > 1200 && ages[Body.MATURE] > 1200 && ages[Body.OLDER] == 0);
		assertTrue(maxHeight - minHeight > 0.08f, "heights differ");
		assertTrue(maxBust - minBust > 0.3f, "busts differ");
	}

	@Test
	void womenAndMenDifferWhereTheyShould() {
		double menBust = 0, womenBust = 0, menHair = 0, womenHair = 0;
		for (int i = 0; i < 3000; i++) {
			Body man = Body.of(id(i), false, false);
			Body woman = Body.of(id(i), true, false);
			assertEquals(1f, man.bust(), 0f, "a man has no bust to vary");
			assertTrue(man.hips() >= 0.94f && man.hips() <= 1.06f);
			assertTrue(woman.hair() <= 2);
			menBust += man.bust();
			womenBust += woman.bust();
			menHair += man.hair();
			womenHair += woman.hair();
		}
		assertTrue(womenBust / 3000 > 0.9 && womenBust / 3000 < 1.2);
		assertTrue(menHair > womenHair, "men are hairier");
	}

	@Test
	void oneIdIsNotOneBodyForBothSexes() {
		assertNotEquals(Body.of(id(1), true, false), Body.of(id(1), false, false));
	}

	@Test
	void aPlayersChoiceReplacesWhatTheIdGivesAndZeroLeavesIt() {
		Body ofId = Body.of(id(7), false, false);
		assertEquals(ofId, ofId.with(Body.Options.NONE, false));
		Body chosen = ofId.with(new Body.Options(Body.MUSCULAR + 1, 0, 4, 0), false);
		assertEquals(Body.MUSCULAR, chosen.build());
		assertEquals(3, chosen.hair());
		assertEquals(Body.Options.NONE.pack(), 0);
		Body woman = Body.of(id(7), true, false);
		assertEquals(woman, woman.with(new Body.Options(Body.MUSCULAR + 1, 3, 4, 0), true), "a woman's build and hair choices change nothing");
	}

	@Test
	void optionsPackAndUnpackAndBadBitsAreClamped() {
		Body.Options o = new Body.Options(4, 8, 4, 3);
		assertEquals(o, Body.Options.unpack(o.pack()));
		Body.Options wild = Body.Options.unpack(-1);
		assertTrue(wild.build() <= Body.BUILDS && wild.tone() <= Body.Options.TONES && wild.hair() <= Body.HAIRS && wild.size() <= 3);
		assertEquals(Size.AVERAGE, new Body.Options(0, 0, 0, 2).size(Size.LARGEST));
		assertEquals(Size.LARGEST, Body.Options.NONE.size(Size.LARGEST));
	}

	@Test
	void onlyMenHaveTheRoundedBodies() {
		assertTrue(Body.rounded(false));
		assertFalse(Body.rounded(true));
		Body.Options all = new Body.Options(3, 5, 4, 2);
		assertEquals(all, all.forSex(false));
		assertEquals(new Body.Options(0, 5, 0, 2), all.forSex(true), "a woman keeps her tone only; build and hair are left to the id");
	}

	@Test
	void aChildIsNeverNude() {
		assertFalse(Body.nude(false, true));
		assertFalse(Body.nude(false, false));
		assertFalse(Body.nude(true, false));
		assertTrue(Body.nude(true, true));
	}
}
