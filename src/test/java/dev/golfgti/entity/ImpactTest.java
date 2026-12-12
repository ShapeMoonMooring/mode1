package dev.golfgti.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ImpactTest {
	private static final double COUPE = 1310;
	private static final double BULLDOZER = 20500;

	@Test
	void equalWeightsShareTheBlow() {
		assertEquals(0.5, Impact.share(1000, 1000), 1.0e-9);
		assertEquals(Impact.loss(1000, 1000, 20), Impact.loss(1000, 1000, 20), 1.0e-9);
	}

	@Test
	void momentumIsKept() {
		double closing = 25;
		double lost = COUPE * Impact.loss(COUPE, BULLDOZER, closing);
		double gained = BULLDOZER * Impact.loss(BULLDOZER, COUPE, closing);
		assertEquals(lost, gained, 1.0e-6);
	}

	@Test
	void aSportsCarHardlyMovesABulldozer() {
		// At 100 km/h the car is stopped and thrown back; the bulldozer is nudged by under 2 m/s
		assertTrue(Impact.loss(COUPE, BULLDOZER, 27.8) > 27.8);
		assertTrue(Impact.loss(BULLDOZER, COUPE, 27.8) < 2.0);
	}

	@Test
	void aBulldozerCarriesASportsCarOff() {
		// At walking pace the bulldozer loses next to nothing and the car is given all of its speed
		assertTrue(Impact.loss(BULLDOZER, COUPE, 2.0) < 0.15);
		assertTrue(Impact.loss(COUPE, BULLDOZER, 2.0) > 2.0);
	}

	@Test
	void theHeavierOneIsCrushedLess() {
		double car = Impact.barrierSpeed(COUPE, BULLDOZER, 20);
		double dozer = Impact.barrierSpeed(BULLDOZER, COUPE, 20);
		assertTrue(car > 19 && car <= 20);
		assertTrue(dozer > 4 && dozer < 6);
	}

	@Test
	void closingSpeedComesBackFromTheBarrierSpeed() {
		assertEquals(17.5, Impact.closing(COUPE, 10300, Impact.barrierSpeed(COUPE, 10300, 17.5)), 1.0e-9);
	}

	@Test
	void aCarStovesInTheSideOfABus() {
		// A one-tonne car at 108 km/h: the bus as a whole is moved by under 3 m/s, but its side is hit as at 50 km/h
		double bus = 10300;
		double stiffness = Math.sqrt(3.0);
		assertTrue(Impact.loss(bus, 1000, 30) < 3.0);
		double crush = Impact.crushSpeed(bus, 1000, stiffness, 30);
		assertTrue(crush > 12 && crush < 16);
		assertEquals(30, Impact.closingOfCrush(bus, 1000, stiffness, crush), 1.0e-9);
		// The car itself takes nearly all of it, and never more than the closing speed
		assertTrue(Impact.crushSpeed(1000, bus, 1.0, 30) > 28);
		assertTrue(Impact.crushSpeed(bus, 11000, stiffness, 30) <= 30);
	}

	@Test
	void creaturesWeighWhatTheirSizeSuggests() {
		assertEquals(84, Impact.bodyMass(0.6, 1.8, 0), 2);
		assertTrue(Impact.bodyMass(0.9, 1.4, 0) > 120);
		assertTrue(Impact.bodyMass(0.4, 0.7, 0) < 20);
		assertEquals(1500, Impact.bodyMass(3, 3, 0), 1.0e-9);
		// An iron golem is not knocked back: it stands like a wall
		assertTrue(Impact.bodyMass(1.4, 2.7, 1.0) > 5000);
	}

	@Test
	void onlyTheWheelThatPassesOverCrushes() {
		// A hatchback: wheels 0.7 either side of the middle line, axles 1.25 ahead of and behind the middle
		assertEquals(0, Impact.wheelOver(0.7, 1.25, 0.7, 1.25, -1.25, 0.4, 0.3));
		assertEquals(1, Impact.wheelOver(-0.6, 1.4, 0.7, 1.25, -1.25, 0.4, 0.3));
		assertEquals(2, Impact.wheelOver(0.9, -1.2, 0.7, 1.25, -1.25, 0.4, 0.3));
		assertEquals(3, Impact.wheelOver(-0.7, -1.25, 0.7, 1.25, -1.25, 0.1, 0.0));
		// Between the wheels and between the axles nothing bears on it
		assertEquals(-1, Impact.wheelOver(0.0, 1.25, 0.7, 1.25, -1.25, 0.1, 0.3));
		assertEquals(-1, Impact.wheelOver(0.7, 0.0, 0.7, 1.25, -1.25, 0.4, 0.3));
		// A scrap of flesh is missed by a tyre that a whole body would be under
		assertEquals(-1, Impact.wheelOver(0.3, 1.25, 0.7, 1.25, -1.25, 0.1, 0.3));
		assertEquals(0, Impact.wheelOver(0.3, 1.25, 0.7, 1.25, -1.25, 0.4, 0.3));
	}
}
