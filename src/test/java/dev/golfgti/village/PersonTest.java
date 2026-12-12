package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PersonTest {
	@Test
	void aManAndAWomanMarryUnlessEitherLooksToItsOwnSex() {
		assertTrue(Person.suited(false, false, true, false));
		assertTrue(Person.suited(true, false, false, false));
		assertFalse(Person.suited(false, true, true, false));
		assertFalse(Person.suited(false, true, true, true));
	}

	@Test
	void twoAlikeMarryOnlyIfBothLookToTheirOwnSex() {
		assertTrue(Person.suited(false, true, false, true));
		assertTrue(Person.suited(true, true, true, true));
		assertFalse(Person.suited(false, false, false, false));
		assertFalse(Person.suited(true, true, true, false));
	}
}
