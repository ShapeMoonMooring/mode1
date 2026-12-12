package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.util.math.Box;
import org.junit.jupiter.api.Test;

class OutlineSweepTest {
	private static final Box ME = new Box(0, 0, 0, 1, 1, 1);

	private static double sweep(Box other, boolean alongX, double move) {
		return OutlineSweep.sweep(List.of(ME), List.of(other), alongX, move, 0, 0);
	}

	@Test
	void stopsExactlyAtContactMovingUpX() {
		assertEquals(3, sweep(new Box(4, 0, 0, 5, 1, 1), true, 5), 1e-9);
	}

	@Test
	void stopsExactlyAtContactMovingDownX() {
		assertEquals(-2, sweep(new Box(-3, 0, 0, -2, 1, 1), true, -5), 1e-9);
	}

	@Test
	void stopsExactlyAtContactAlongZ() {
		assertEquals(1.5, sweep(new Box(0, 0, 2.5, 1, 1, 3), false, 4), 1e-9);
		assertEquals(-0.5, sweep(new Box(0, 0, -1.5, 1, 1, -0.5), false, -4), 1e-9);
	}

	@Test
	void aShortMoveIsLeftAlone() {
		assertEquals(2, sweep(new Box(4, 0, 0, 5, 1, 1), true, 2), 0);
	}

	@Test
	void aZeroMoveStaysZero() {
		assertEquals(0, sweep(new Box(4, 0, 0, 5, 1, 1), true, 0), 0);
	}

	@Test
	void movingAwayFromABoxIsNeverLimited() {
		assertEquals(-5, sweep(new Box(4, 0, 0, 5, 1, 1), true, -5), 0);
		assertEquals(5, sweep(new Box(-3, 0, 0, -2, 1, 1), true, 5), 0);
	}

	@Test
	void aBoxInAnotherLaneDoesNotStopTheMove() {
		assertEquals(5, sweep(new Box(4, 0, 1.5, 5, 1, 2.5), true, 5), 0);
		assertEquals(5, sweep(new Box(1.5, 0, 4, 2.5, 1, 5), false, 5), 0);
	}

	@Test
	void aBoxAboveOrBelowDoesNotStopTheMove() {
		assertEquals(5, sweep(new Box(4, 1, 0, 5, 2, 1), true, 5), 0);
		assertEquals(5, sweep(new Box(4, -1, 0, 5, 0, 1), true, 5), 0);
		assertEquals(3, sweep(new Box(4, 0.5, 0, 5, 2, 1), true, 5), 1e-9);
	}

	@Test
	void theShiftedPositionIsWhatMeets() {
		assertEquals(2, OutlineSweep.sweep(List.of(ME), List.of(new Box(4, 0, 0, 5, 1, 1)), true, 5, 1, 0), 1e-9);
		assertEquals(5, OutlineSweep.sweep(List.of(ME), List.of(new Box(4, 0, 0, 5, 1, 1)), true, 5, 0, 2), 0);
	}

	@Test
	void theNearestOfSeveralBoxesDecides() {
		List<Box> theirs = List.of(new Box(6, 0, 0, 7, 1, 1), new Box(3, 0, 0, 3.5, 1, 1), new Box(5, 0, 0, 6, 1, 1));
		assertEquals(2, OutlineSweep.sweep(List.of(ME), theirs, true, 10, 0, 0), 1e-9);
	}

	@Test
	void everyOfMyBoxesIsChecked() {
		List<Box> mine = List.of(ME, new Box(1, 0, 0, 2, 1, 1));
		assertEquals(2, OutlineSweep.sweep(mine, List.of(new Box(4, 0, 0, 5, 1, 1)), true, 5, 0, 0), 1e-9);
	}

	@Test
	void boxesAlreadyOverlappingDoNotStopEachOther() {
		assertEquals(0.5, sweep(new Box(0.5, 0, 0, 1.5, 1, 1), true, 0.5), 0);
	}

	@Test
	void touchingBoxesDoNotOverlap() {
		assertFalse(OutlineSweep.overlaps(List.of(ME), List.of(new Box(1, 0, 0, 2, 1, 1)), 0, 0));
	}

	@Test
	void overlapsIgnoresPenetrationWithinTheInset() {
		assertFalse(OutlineSweep.overlaps(List.of(ME), List.of(new Box(0.95, 0, 0, 2, 1, 1)), 0, 0));
		assertTrue(OutlineSweep.overlaps(List.of(ME), List.of(new Box(0.8, 0, 0, 2, 1, 1)), 0, 0));
	}

	@Test
	void overlapsAfterTheMove() {
		Box other = new Box(2, 0, 0, 3, 1, 1);
		assertFalse(OutlineSweep.overlaps(List.of(ME), List.of(other), 0.5, 0));
		assertTrue(OutlineSweep.overlaps(List.of(ME), List.of(other), 1.5, 0));
		assertTrue(OutlineSweep.overlaps(List.of(ME), List.of(new Box(0, 0, 2, 1, 1, 3)), 0, 1.5));
	}

	@Test
	void overlapsNeedsHeightInCommon() {
		assertFalse(OutlineSweep.overlaps(List.of(ME), List.of(new Box(0, 1, 0, 1, 2, 1)), 0, 0));
		assertTrue(OutlineSweep.overlaps(List.of(ME), List.of(new Box(0, 0.5, 0, 1, 2, 1)), 0, 0));
	}
}
