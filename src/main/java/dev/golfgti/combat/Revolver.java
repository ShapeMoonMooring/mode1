package dev.golfgti.combat;

/**
 * What a double-action revolver is, apart from the game. Six chambers go round under the hammer: each pull of the
 * trigger lets it fall on the one that is up and brings the next one round, whatever is in either. Nothing is thrown
 * out as it fires: the empties stay where they were until the cylinder is swung out and they are shaken from it,
 * and rounds then go in one at a time.
 */
public final class Revolver {
	public static final int CHAMBERS = 6;
	/** The trigger pulled through and let out again, in ticks: no shot follows another sooner. */
	public static final int PULL_TICKS = 5;
	/** One round thumbed into a chamber, or the empties shaken out. */
	public static final int LOAD_TICKS = 9;

	static final char NONE = '-';
	static final char LIVE = Shotgun.Shell.MAGNUM.code;
	static final char FIRED = 'M';

	/** What the trigger finger gets. */
	public enum Pull {
		FIRE, CLICK
	}

	/** The cylinder as it stands: what is in each chamber, the one the hammer falls on next first. */
	public record State(String cylinder) {
		public static final State EMPTY = new State(String.valueOf(NONE).repeat(CHAMBERS));

		public State {
			if (cylinder == null || cylinder.length() != CHAMBERS) {
				cylinder = String.valueOf(NONE).repeat(CHAMBERS);
			}
		}

		public Pull pull() {
			return this.cylinder.charAt(0) == LIVE ? Pull.FIRE : Pull.CLICK;
		}

		/** The round that was up is an empty case now, and has gone round to the back of the queue. */
		public State fired() {
			return new State(this.cylinder.substring(1) + FIRED);
		}

		/** The hammer fell on nothing, or on a case fired before: the cylinder has turned all the same. */
		public State clicked() {
			return new State(this.cylinder.substring(1) + this.cylinder.charAt(0));
		}

		public int rounds() {
			return count(LIVE);
		}

		public int empties() {
			return count(FIRED);
		}

		private int count(char what) {
			return (int) this.cylinder.chars().filter(c -> c == what).count();
		}

		/** Nothing more goes in while every chamber holds something, fired or not. */
		public boolean full() {
			return this.cylinder.indexOf(NONE) < 0;
		}

		/** Swung out and the rod struck: the fired cases fall, the live rounds stay. */
		public State emptied() {
			return new State(this.cylinder.replace(FIRED, NONE));
		}

		/** A round into the first chamber free, counting from the one that comes up next. */
		public State loaded() {
			int free = this.cylinder.indexOf(NONE);
			return free < 0 ? this : new State(this.cylinder.substring(0, free) + LIVE + this.cylinder.substring(free + 1));
		}
	}

	private Revolver() {
	}
}
