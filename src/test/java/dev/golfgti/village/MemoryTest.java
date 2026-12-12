package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MemoryTest {
	@Test
	void packsAndReadsBack() {
		Memory memory = new Memory(5, 12, 3, 1, 1, 30, 11);
		assertEquals(memory, Memory.decode(memory.encode()));
	}

	@Test
	void oldOrBrokenDataReadsAsNothing() {
		assertEquals(Memory.NONE, Memory.decode(null));
		assertEquals(Memory.NONE, Memory.decode(""));
		assertEquals(Memory.NONE, Memory.decode("garbage;x"));
		assertEquals(2, Memory.decode("2;4").count());
	}

	@Test
	void aMeetingThatRunsItsCourseIsGoodAndAPushedOneIsBad() {
		assertEquals(Memory.Outcome.GOOD, Memory.outcome(true, false, false, 0, 0, false));
		assertEquals(Memory.Outcome.GOOD, Memory.outcome(false, true, false, 1, 0, false));
		assertEquals(Memory.Outcome.BAD, Memory.outcome(true, true, false, 2, 2, false));
		assertEquals(Memory.Outcome.BAD, Memory.outcome(false, false, false, 0, 0, true));
		assertEquals(Memory.Outcome.NEUTRAL, Memory.outcome(false, false, false, 0, 0, false));
	}

	@Test
	void aSafewordIsNeitherGoodNorBad() {
		assertEquals(Memory.Outcome.NEUTRAL, Memory.outcome(false, false, true, 3, 0, false));
		assertEquals(Memory.Outcome.NEUTRAL, Memory.outcome(true, true, true, 3, 0, false));
	}

	@Test
	void eachMeetingIsCountedAndRemembered() {
		Memory memory = Memory.NONE.after(Memory.Outcome.GOOD, 4).after(Memory.Outcome.BAD, 5).after(Memory.Outcome.NEUTRAL, 9);
		assertEquals(3, memory.count());
		assertEquals(9, memory.lastDay());
		assertEquals(1, memory.good());
		assertEquals(1, memory.bad());
		assertEquals(0, memory.daysSince(9));
		assertEquals(Integer.MAX_VALUE, Memory.NONE.daysSince(9));
	}

	@Test
	void aHurtFadesWithTheDaysAndIsEasedByKindness() {
		Memory hurt = Memory.NONE.hurtBy(50, 10);
		assertEquals(50, hurt.hurtAt(10));
		assertEquals(30, hurt.hurtAt(11));
		assertEquals(0, hurt.hurtAt(13));
		assertEquals(20, hurt.mended(30, 10).hurtAt(10));
		assertEquals(0, hurt.mended(80, 10).hurtAt(10));
	}

	@Test
	void historySwaysTheMoodWithinBounds() {
		assertEquals(0, Memory.NONE.mood());
		assertTrue(new Memory(9, 1, 9, 0, 1, 0, 0).mood() <= 15);
		assertEquals(-10, new Memory(9, 1, 0, 9, 2, 0, 0).mood());
		assertTrue(new Memory(2, 3, 0, 1, 2, 0, 0).sourToday(3));
		assertFalse(new Memory(2, 3, 0, 1, 2, 0, 0).sourToday(4));
	}
}
