package dev.golfgti.crime;

/**
 * Protection money. A shopkeeper is offered "protection" and answers from its courage, its wealth and what the player
 * has made the village feel; it pays a weekly sum, collected in person. A late or refused payment is met with
 * pressure on the shop, and enough of that makes a shopkeeper pay, close, run, or go to the guards.
 */
public final class Racket {
	public enum Answer { PAY, REFUSE, REPORT }

	public enum Verdict { PAYS, PAYS_SULLENLY, STALLS, CLOSES, FLEES, RESISTS }

	public enum Incident {
		WINDOW(1), LATE(1), INJURY(3), FIRE(5);

		public final int pressure;

		Incident(int pressure) {
			this.pressure = pressure;
		}
	}

	public static final int WEEK = 7;
	/** Days a shop stays shut when its keeper is frightened into it, and when it has run. */
	public static final int CLOSED_DAYS = 3, GONE_DAYS = 14;
	private static final int WILLING = 45;

	private Racket() {
	}

	/** Emeralds a week. */
	public static int weekly(int wealth, int fear) {
		return Math.max(2, Math.min(14, wealth / 6 + fear / 25));
	}

	private static int willingness(int courage, int wealth, int fear, int pressure) {
		return fear + (100 - courage) / 2 - wealth / 5 + pressure * 4;
	}

	public static Answer offer(int courage, int wealth, int fear) {
		if (willingness(courage, wealth, fear, 0) >= WILLING) {
			return Answer.PAY;
		}
		return courage >= 80 && fear < 30 ? Answer.REPORT : Answer.REFUSE;
	}

	public static long nextDue(long paidDay) {
		return paidDay + WEEK;
	}

	public static boolean due(long today, long dueDay) {
		return today >= dueDay;
	}

	public static int lateDays(long today, long dueDay) {
		return (int) Math.max(0, today - dueDay);
	}

	/** What a shopkeeper does when the player comes for the money, or comes again after leaning on it. */
	public static Verdict collect(int courage, int wealth, int fear, int pressure) {
		if (pressure >= 16 && courage < 40) {
			return Verdict.FLEES;
		}
		if (courage >= 70 && pressure >= 6 && fear < Fear.MOB_FROM) {
			return Verdict.RESISTS;
		}
		if (pressure >= 10 && wealth < 40) {
			return Verdict.CLOSES;
		}
		if (Fear.obedient(fear)) {
			return Verdict.PAYS;
		}
		int will = willingness(courage, wealth, fear, pressure);
		return will >= WILLING + 15 ? Verdict.PAYS : will >= WILLING - 10 ? Verdict.PAYS_SULLENLY : Verdict.STALLS;
	}

	/** Whether this is a shop that can be asked: a shopkeeper of the mod, not a child, not one shut. */
	public static boolean mayAsk(boolean shopkeeper, boolean baby, boolean alive, boolean open) {
		return shopkeeper && !baby && alive && open;
	}
}
