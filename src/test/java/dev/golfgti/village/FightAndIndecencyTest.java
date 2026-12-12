package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.village.FightBack.Answer;
import dev.golfgti.village.FightBack.Role;
import dev.golfgti.village.Indecency.Mood;
import org.junit.jupiter.api.Test;

/** Who hits back, how hard, and how those who see a man making water take it. */
class FightAndIndecencyTest {
	@Test
	void theBartenderIsTheBraveAndTheOldAndTheDancersAreNot() {
		float bartender = FightBack.braveness(Role.BARTENDER, false, false);
		float shop = FightBack.braveness(Role.SHOPKEEPER, false, false);
		float man = FightBack.braveness(Role.VILLAGER, false, false);
		float woman = FightBack.braveness(Role.VILLAGER, true, false);
		float elder = FightBack.braveness(Role.VILLAGER, true, true);
		assertTrue(bartender > shop && shop > man && man > woman && woman > elder);
		assertTrue(FightBack.braveness(Role.DANCER, true, false) <= elder);
		assertTrue(FightBack.braveness(Role.STREETWALKER, true, false) < woman);
	}

	@Test
	void theSameOneAlwaysDoesTheSameAndAboutAsManyFightAsTheBraveness() {
		for (Role role : Role.values()) {
			int fought = 0;
			for (int bits = 0; bits < 1 << 16; bits += 7) {
				Answer first = FightBack.choose(role, false, false, bits);
				assertEquals(first, FightBack.choose(role, false, false, bits));
				if (first == Answer.FIGHT) {
					fought++;
				}
			}
			double share = fought / (double) ((1 << 16) / 7 + 1);
			assertEquals(FightBack.braveness(role, false, false), share, 0.04, role.name());
		}
		// Those who do not fight either call out or run, both in numbers
		int calls = 0;
		int flees = 0;
		for (int bits = 0; bits < 1 << 16; bits += 3) {
			Answer answer = FightBack.choose(Role.DANCER, true, false, bits);
			calls += answer == Answer.CALL ? 1 : 0;
			flees += answer == Answer.FLEE ? 1 : 0;
		}
		assertTrue(calls > 5000 && flees > 5000);
	}

	@Test
	void aBlowIsAFistsHarmAndNeverTakesTheOneHitBelowThreeHearts() {
		for (Role role : Role.values()) {
			for (float roll = 0f; roll <= 1f; roll += 0.25f) {
				float harm = FightBack.punch(role, roll);
				assertTrue(harm >= 2f && harm <= 4f, role + " " + harm);
			}
		}
		assertEquals(3f, FightBack.allowed(3f, 20f));
		assertEquals(2f, FightBack.allowed(3f, 8f));
		assertEquals(0f, FightBack.allowed(3f, 6.5f));
		assertEquals(0f, FightBack.allowed(3f, 3f));
	}

	@Test
	void whoeverIsMadeWaterOnIsAngry() {
		for (Role role : Role.values()) {
			assertEquals(Mood.ANGRY, Indecency.mood(role, 12345, false, true));
		}
	}

	@Test
	void theKeeperOfThePlaceIsAngryThereAndShockedElsewhere() {
		assertEquals(Mood.ANGRY, Indecency.mood(Role.BARTENDER, 1, true, false));
		assertEquals(Mood.SHOCKED, Indecency.mood(Role.BARTENDER, 1, false, false));
		assertEquals(Mood.ANGRY, Indecency.mood(Role.SHOPKEEPER, 1, true, false));
		assertEquals(Mood.SHOCKED, Indecency.mood(Role.SHOPKEEPER, 1, false, false));
	}

	@Test
	void dancersAndStreetwalkersAreAmusedOrDoNotCareAndNeverShocked() {
		for (int bits = 0; bits < 4096; bits++) {
			for (Role role : new Role[] {Role.DANCER, Role.STREETWALKER}) {
				Mood mood = Indecency.mood(role, bits, true, false);
				assertTrue(mood == Mood.AMUSED || mood == Mood.INDIFFERENT, role + " " + mood);
			}
		}
	}

	@Test
	void aVillagerIsAsItsTemperamentHasItAndAShockedOneIndoorsIsAngry() {
		for (int bits = 0; bits < 4096; bits++) {
			int temperament = Onlookers.temperament(bits);
			Mood out = Indecency.mood(Role.VILLAGER, bits, false, false);
			Mood in = Indecency.mood(Role.VILLAGER, bits, true, false);
			assertEquals(temperament == Onlookers.SHOCKED ? Mood.SHOCKED : temperament == Onlookers.AMUSED ? Mood.AMUSED : Mood.INDIFFERENT, out);
			assertEquals(temperament == Onlookers.SHOCKED ? Mood.ANGRY : out, in);
		}
	}

	@Test
	void onlyAKeeperAngryASecondTimePutsHimOut() {
		assertEquals(false, Indecency.putsOut(Role.BARTENDER, 1));
		assertTrue(Indecency.putsOut(Role.BARTENDER, 2));
		assertTrue(Indecency.putsOut(Role.SHOPKEEPER, 3));
		assertEquals(false, Indecency.putsOut(Role.VILLAGER, 5));
		assertEquals(false, Indecency.putsOut(Role.DANCER, 5));
	}

	@Test
	void beingMadeWaterOnCostsTheMostWithTheVillage() {
		assertTrue(Indecency.gossip(Mood.ANGRY, true) > Indecency.gossip(Mood.ANGRY, false));
		assertTrue(Indecency.gossip(Mood.ANGRY, false) > Indecency.gossip(Mood.SHOCKED, false));
		assertEquals(0, Indecency.gossip(Mood.AMUSED, false));
	}
}
