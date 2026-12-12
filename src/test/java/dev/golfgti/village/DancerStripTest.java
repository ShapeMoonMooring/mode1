package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DancerStripTest {
	@Test
	void tipsTakeTheBraOffAtFifteenAndEverythingAtThirty() {
		assertEquals(-1, Tipping.stripped(0));
		assertEquals(-1, Tipping.stripped(14));
		assertEquals(DancerEntity.TOPLESS, Tipping.stripped(15));
		assertEquals(DancerEntity.TOPLESS, Tipping.stripped(29));
		assertEquals(DancerEntity.NUDE, Tipping.stripped(30));
	}
}
