package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServicesTest {
	@Test
	void theDearerTakesLonger() {
		for (int service = 1; service < Services.COUNT; service++) {
			assertTrue(Services.price(service) > Services.price(service - 1));
			assertTrue(Services.ticks(service) > Services.ticks(service - 1));
		}
	}

	@Test
	void emeraldsPayForTheDearestTheyCover() {
		assertEquals(-1, Services.best(Services.price(Services.COMPANY) - 1));
		assertEquals(Services.COMPANY, Services.best(Services.price(Services.QUICK) - 1));
		assertEquals(Services.QUICK, Services.best(Services.price(Services.QUICK)));
		assertEquals(Services.NIGHT, Services.best(64));
	}

	@Test
	void onlyWhatIsOfferedCanBeAsked() {
		assertFalse(Services.valid(-1));
		assertTrue(Services.valid(Services.NIGHT));
		assertFalse(Services.valid(Services.COUNT));
	}
}
