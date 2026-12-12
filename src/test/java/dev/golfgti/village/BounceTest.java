package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BounceTest {
	@Test
	void aPushedWeightSwingsOutAndSettlesBack() {
		Bounce weight = new Bounce(0.2f, 0.2f, 1.2f, 2.6f);
		weight.follow(0f, 0f, 0f, 1f);
		weight.push(0f, 0f, 0.8f);
		float most = 0f;
		for (int i = 0; i < 400; i++) {
			weight.follow(0f, 0f, 0f, 0.5f);
			most = Math.max(most, Math.abs(weight.dz()));
		}
		assertTrue(most > 0.8f && most <= 2.6f, "swung " + most);
		assertEquals(0f, weight.dz(), 0.01f);
	}

	private static Bounce weight() {
		return new Bounce(0.2f, 0.2f, 1.2f, 2.6f);
	}

	@Test
	void atRestItHangsItsSagBelowThePoint() {
		Bounce b = weight();
		for (int i = 0; i < 200; i++) {
			b.follow(3f, 5f, -2f, 0.5f);
		}
		assertEquals(0f, b.dx(), 1e-3f);
		assertEquals(-1.2f, b.dy(), 1e-3f);
		assertEquals(0f, b.dz(), 1e-3f);
	}

	@Test
	void carriedSteadilyItDoesNotTrail() {
		Bounce b = weight();
		for (int i = 0; i < 400; i++) {
			b.follow(i * 0.2f, 0f, 0f, 0.5f);
		}
		assertEquals(0f, b.dx(), 1e-2f);
	}

	@Test
	void itLagsBehindAPointThatStartsOffThenSwingsPastAndSettles() {
		Bounce b = weight();
		b.follow(0f, 0f, 0f, 1f);
		float x = 0f;
		float behind = 0f;
		float ahead = 0f;
		for (int i = 0; i < 400; i++) {
			// Three ticks of going up, then held
			x = Math.min(3f, x + 0.25f);
			b.follow(0f, x, 0f, 0.25f);
			behind = Math.min(behind, b.dy() + b.sag());
			ahead = Math.max(ahead, b.dy() + b.sag());
		}
		assertTrue(behind < -0.5f, "left behind as the point rises: " + behind);
		assertTrue(ahead > 0.15f, "carries on past it when the point stops: " + ahead);
		assertEquals(-b.sag(), b.dy(), 1e-2f);
	}

	@Test
	void itIsHeldWithinItsTetherAndALeapPutsItAtRest() {
		Bounce b = weight();
		b.follow(0f, 0f, 0f, 1f);
		for (int i = 1; i <= 20; i++) {
			b.follow(i * 6f, 0f, 0f, 1f);
			float far = (float) Math.sqrt(b.dx() * b.dx() + b.dy() * b.dy() + b.dz() * b.dz());
			assertTrue(far <= 2.6f + 1e-3f, "tether: " + far);
		}
		b.follow(1000f, 0f, 0f, 1f);
		assertEquals(0f, b.dx(), 0f);
		assertEquals(-1.2f, b.dy(), 0f);
	}

	@Test
	void theFrameRateDoesNotChangeTheMotion() {
		Bounce coarse = weight();
		Bounce fine = weight();
		coarse.follow(0f, 0f, 0f, 1f);
		fine.follow(0f, 0f, 0f, 1f);
		for (int i = 1; i <= 40; i++) {
			float y = 2f * (float) Math.sin(i * 0.25);
			float before = 2f * (float) Math.sin((i - 0.5) * 0.25);
			coarse.follow(0f, y, 0f, 1f);
			fine.follow(0f, before, 0f, 0.5f);
			fine.follow(0f, y, 0f, 0.5f);
		}
		assertEquals(coarse.dy(), fine.dy(), 0.15f);
	}
}
