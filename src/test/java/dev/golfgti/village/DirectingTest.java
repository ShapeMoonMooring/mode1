package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.village.Directing.Facts;
import dev.golfgti.village.Directing.Reply;
import dev.golfgti.village.Directing.Route;
import dev.golfgti.village.Directing.Status;
import dev.golfgti.village.Directing.Verdict;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DirectingTest {
	private static Facts facts(int level, int trust, int liking, boolean submissive, boolean threatened, int standing, int courage, int emeralds) {
		return new Facts(false, true, false, false, false, false, level, trust, liking, 0, courage, 0, submissive, threatened, standing, emeralds);
	}

	private static Facts stranger() {
		return facts(Bond.STRANGER, Consent.START_TRUST, 0, false, false, 0, 50, 0);
	}

	@Test
	void childrenAndTheUnfreeCannotBeDirected() {
		assertEquals(Reply.BABY, Directing.judge(new Facts(true, true, false, false, false, false, Bond.PARTNER, 100, 100, 0, 50, 0, false, true, 100, 9), Directing.STAND, 0).reply());
		assertFalse(Directing.eligible(true, true, false, false, false, false));
		assertEquals(Reply.CAPTIVE, Directing.judge(new Facts(false, true, false, false, true, true, Bond.PARTNER, 100, 100, 0, 50, 0, false, true, 100, 9), Directing.STAND, 0).reply());
		assertEquals(Reply.ASLEEP, Directing.judge(new Facts(false, true, true, false, false, false, Bond.PARTNER, 100, 100, 0, 50, 0, false, false, 0, 0), Directing.STAND, 0).reply());
		assertEquals(Reply.SHOP, Directing.judge(new Facts(false, true, false, true, false, false, Bond.PARTNER, 100, 100, 0, 50, 0, false, false, 0, 0), Directing.STAND, 0).reply());
		assertEquals(Reply.BUSY, Directing.judge(new Facts(false, true, false, false, true, false, Bond.PARTNER, 100, 100, 0, 50, 0, false, false, 0, 0), Directing.STAND, 0).reply());
		assertTrue(Directing.eligible(false, true, false, false, false, false));
	}

	@Test
	void aBabyIsNeverDirectedWhateverTheRoute() {
		for (int mode = 0; mode < Directing.MODES; mode++) {
			for (int roll = 0; roll < 100; roll += 9) {
				assertFalse(Directing.judge(new Facts(true, true, false, false, false, false, Bond.PARTNER, 100, 100, 0, 0, 0, true, true, 100, 99), mode, roll).ok());
			}
		}
	}

	@Test
	void partnersAndTrustingSubmissivesObeyWillingly() {
		Verdict partner = Directing.judge(facts(Bond.PARTNER, 50, 50, false, false, 0, 50, 0), Directing.LIE, 0);
		assertEquals(Route.BOND, partner.route());
		assertEquals(Route.BOND, Directing.judge(facts(Bond.LOVER, Directing.LOVER_TRUST, 0, false, false, 0, 50, 0), Directing.KNEEL, 0).route());
		assertEquals(Route.NONE, Directing.judge(facts(Bond.LOVER, Directing.LOVER_TRUST - 1, 0, false, false, 0, 50, 0), Directing.KNEEL, 0).route());
		assertEquals(Route.BOND, Directing.judge(facts(Bond.ACQUAINTANCE, Directing.SUBMISSIVE_TRUST, 0, true, false, 0, 50, 0), Directing.SIT, 0).route());
		assertNotEquals(Route.BOND, Directing.judge(facts(Bond.ACQUAINTANCE, Directing.SUBMISSIVE_TRUST, 0, true, false, 0, 50, 0), Directing.LIE, 0).route());
		assertEquals(Route.BOND, Directing.judge(facts(Bond.ACQUAINTANCE, Directing.SUBMISSIVE_LIE_TRUST, 0, true, false, 0, 50, 0), Directing.LIE, 0).route());
		assertNotEquals(Route.BOND, Directing.judge(facts(Bond.ACQUAINTANCE, 90, 90, false, false, 0, 50, 0), Directing.SIT, 0).route());
	}

	private static void assertNotEquals(Object a, Object b) {
		assertFalse(a.equals(b));
	}

	@Test
	void aWeaponOrADreadedPlayerFrightensPeopleIntoObeying() {
		Verdict armed = Directing.judge(facts(Bond.STRANGER, 20, 0, false, true, 0, 10, 0), Directing.LIE, 99);
		assertEquals(Route.FEAR, armed.route());
		assertTrue(armed.ok());
		assertEquals(Route.FEAR, Directing.judge(facts(Bond.STRANGER, 20, 0, false, false, Directing.FEAR_STANDING, 10, 0), Directing.KNEEL, 99).route());
		assertEquals(Route.NONE, Directing.judge(facts(Bond.STRANGER, 20, 0, false, false, Directing.FEAR_STANDING - 1, 10, 0), Directing.KNEEL, 99).route());
		// A bond is not coercion even with a weapon about
		assertEquals(Route.BOND, Directing.judge(facts(Bond.PARTNER, 80, 80, false, true, 90, 10, 0), Directing.STAND, 0).route());
	}

	@Test
	void theBraveDefyAndTheMoreFrightenedTheLessSo() {
		assertEquals(0, Directing.defiance(10, true, 0));
		assertTrue(Directing.defiance(100, false, 0) > Directing.defiance(100, true, 0));
		assertTrue(Directing.defiance(100, true, 0) > Directing.defiance(100, true, 80));
		assertTrue(Directing.defiance(100, false, 0) <= 90);
		Facts bold = facts(Bond.STRANGER, 20, 0, false, false, Directing.FEAR_STANDING, 100, 0);
		assertEquals(Reply.DEFY_REFUSE, Directing.judge(bold, Directing.STAND, 0).reply());
		assertEquals(Route.FEAR, Directing.judge(bold, Directing.STAND, 99).route());
		assertEquals(Reply.DEFY_REFUSE, Directing.defiantReply(80, 0));
		assertEquals(Reply.DEFY_HELP, Directing.defiantReply(50, 0));
		assertEquals(Reply.DEFY_RUN, Directing.defiantReply(50, 1 << 13));
	}

	@Test
	void aStrangerDoesASmallFavourForLikingOrEmeraldsAndNothingBig() {
		assertEquals(Route.FAVOUR, Directing.judge(facts(Bond.ACQUAINTANCE, 20, Directing.FAVOUR_LIKING, false, false, 0, 50, 0), Directing.STAND, 0).route());
		Verdict paid = Directing.judge(facts(Bond.STRANGER, 20, 0, false, false, 0, 50, Directing.PRICE), Directing.SIT, 0);
		assertEquals(Route.PAID, paid.route());
		assertEquals(Directing.PRICE, paid.cost());
		assertEquals(Reply.REFUSE_STRANGER, Directing.judge(stranger(), Directing.STAND, 0).reply());
		assertEquals(Reply.NEEDS_PAYMENT, Directing.judge(facts(Bond.ACQUAINTANCE, 20, 10, false, false, 0, 50, 1), Directing.STAND, 0).reply());
		for (int mode : new int[] {Directing.LIE, Directing.KNEEL, Directing.FOLLOW}) {
			assertEquals(Reply.REFUSE_BIG, Directing.judge(facts(Bond.ACQUAINTANCE, 20, 90, false, false, 0, 50, 9), mode, 0).reply());
		}
		Facts hurt = new Facts(false, true, false, false, false, false, Bond.ACQUAINTANCE, 20, 90, Directing.HURT_LIMIT, 50, 0, false, false, 0, 9);
		assertEquals(Reply.REFUSE_HURT, Directing.judge(hurt, Directing.STAND, 0).reply());
	}

	@Test
	void everyOrderEnds() {
		for (Route route : new Route[] {Route.BOND, Route.FEAR, Route.FAVOUR, Route.PAID}) {
			for (int mode = 0; mode < Directing.RELEASE; mode++) {
				long limit = Directing.holdLimit(route, mode);
				boolean unbounded = limit == 0;
				// Only following for a bond has no clock, and it ends when the player is gone
				assertEquals(route == Route.BOND && mode == Directing.FOLLOW, unbounded);
				if (!unbounded) {
					assertEquals(Directing.Release.TIMEOUT, Directing.release(route, mode, new Status(limit + 1, 0, 0, 0, false, false)));
				}
				assertEquals(Directing.Release.OWNER_GONE, Directing.release(route, mode, new Status(1, Directing.OWNER_AWAY_BOND + 1, 0, 0, false, false)));
				assertEquals(Directing.Release.HURT, Directing.release(route, mode, new Status(1, 0, 0, 0, true, false)));
				assertEquals(Directing.Release.STUCK, Directing.release(route, mode, new Status(1, 0, 0, 0, false, true)));
			}
		}
		assertEquals(Directing.Release.NONE, Directing.release(Route.BOND, Directing.SIT, new Status(100, 0, 0, 0, false, false)));
	}

	@Test
	void fearPassesWhenTheThreatIsGoneAndFavoursWhenThePlayerLeaves() {
		assertEquals(Directing.Release.NONE, Directing.release(Route.FEAR, Directing.STAND, new Status(10, 0, 0, Directing.THREAT_GRACE, false, false)));
		assertEquals(Directing.Release.THREAT_GONE, Directing.release(Route.FEAR, Directing.STAND, new Status(10, 0, 0, Directing.THREAT_GRACE + 1, false, false)));
		assertEquals(Directing.Release.OWNER_FAR, Directing.release(Route.PAID, Directing.STAND, new Status(10, 0, Directing.FAR_FOR + 1, 0, false, false)));
		assertEquals(Directing.Release.NONE, Directing.release(Route.BOND, Directing.STAND, new Status(10, 0, Directing.FAR_FOR + 1, 0, false, false)));
		assertEquals(Directing.Release.OWNER_GONE, Directing.release(Route.FAVOUR, Directing.STAND, new Status(10, Directing.OWNER_AWAY + 1, 0, 0, false, false)));
	}

	@Test
	void coercionLastsWhileUnderFearAndForACoolingOffAfter() {
		assertTrue(Directing.coerced(Route.FEAR, 100, 0));
		assertFalse(Directing.coerced(Route.BOND, 100, 0));
		assertFalse(Directing.coerced(Route.FAVOUR, 100, 0));
		assertFalse(Directing.coerced(Route.PAID, 100, 0));
		assertFalse(Directing.coerced(Route.NONE, 100, 0));
		long until = Directing.coolUntil(1000);
		assertTrue(Directing.coerced(Route.NONE, 1000 + Directing.COOL_OFF - 1, until));
		assertFalse(Directing.coerced(Route.NONE, 1000 + Directing.COOL_OFF, until));
		// What obeys out of fear is the one route that coerces
		for (Route route : Route.values()) {
			assertEquals(route == Route.FEAR, Directing.coerced(route, 5, 0));
		}
	}

	@Test
	void aGroupSpreadsOverDistinctFreeCellsNearestFirst() {
		List<int[]> cells = Directing.spread(6, 5, (x, z) -> true);
		assertEquals(6, cells.size());
		assertEquals(0, cells.get(0)[0]);
		assertEquals(0, cells.get(0)[1]);
		Set<String> seen = new HashSet<>();
		int last = -1;
		for (int[] cell : cells) {
			assertTrue(seen.add(cell[0] + "," + cell[1]));
			int d = cell[0] * cell[0] + cell[1] * cell[1];
			assertTrue(d >= last);
			last = d;
		}
		// Walls are skipped
		List<int[]> walled = Directing.spread(4, 5, (x, z) -> x != 0 || z != 0);
		assertEquals(4, walled.size());
		for (int[] cell : walled) {
			assertFalse(cell[0] == 0 && cell[1] == 0);
		}
		assertEquals(0, Directing.spread(3, 5, (x, z) -> false).size());
		assertEquals(1, Directing.spread(5, 0, (x, z) -> true).size());
	}

	@Test
	void arrivalAndProgress() {
		assertTrue(Directing.arrived(0.5, 0.5, 0.2));
		assertFalse(Directing.arrived(2, 0, 0));
		assertFalse(Directing.arrived(0, 0, 3));
		assertTrue(Directing.progressed(10, 9));
		assertFalse(Directing.progressed(10, 9.5));
	}

	@Test
	void modesCycleAndSomeNeedNoPlace() {
		int mode = Directing.STAND;
		Set<Integer> seen = new HashSet<>();
		for (int i = 0; i < Directing.MODES; i++) {
			seen.add(mode);
			mode = Directing.next(mode);
		}
		assertEquals(Directing.MODES, seen.size());
		assertEquals(Directing.STAND, mode);
		assertTrue(Directing.placeless(Directing.FOLLOW));
		assertTrue(Directing.placeless(Directing.RELEASE));
		assertFalse(Directing.placeless(Directing.LIE));
	}

	@Test
	void anOrderSurvivesBeingKeptAndOldOrBrokenOnesAreDropped() {
		UUID owner = UUID.randomUUID();
		Directing.Order order = new Directing.Order(owner, Directing.SIT, Route.FEAR, 123456L, 123999L, 10.5, 64.0, -3.25, 90f, true);
		Directing.Order back = Directing.Order.decode(order.encode());
		assertNotNull(back);
		assertEquals(order, back);
		assertNull(Directing.Order.decode(null));
		assertNull(Directing.Order.decode(""));
		assertNull(Directing.Order.decode("garbage"));
		assertNull(Directing.Order.decode(owner + "|99|1|0|0|0|0|0|0|0"));
		assertNull(Directing.Order.decode(owner + "|1|0|0|0|0|0|0|0|0"));
		assertNull(Directing.Order.decode(owner + "|1|1|0|0|NaN|0|0|0|0"));
		assertNull(Directing.Order.decode("not-a-uuid|1|1|0|0|0|0|0|0|0"));
	}
}
