package dev.golfgti.village;

/**
 * What a villager remembers of a player: how many times they have been together, when last, how they went, and a hurt
 * that fades. Packed in one string for the villager, and read back from any older form.
 */
public record Memory(int count, int lastDay, int good, int bad, int last, int hurt, int hurtDay) {
	public static final Memory NONE = new Memory(0, -1, 0, 0, 0, 0, 0);
	public enum Outcome { NEUTRAL, GOOD, BAD }
	/** How much of a hurt is let go of each day. */
	public static final int MENDS_PER_DAY = 20;

	public String encode() {
		return count + ";" + lastDay + ";" + good + ";" + bad + ";" + last + ";" + hurt + ";" + hurtDay;
	}

	public static Memory decode(String text) {
		if (text == null || text.isEmpty()) {
			return NONE;
		}
		String[] part = text.split(";");
		int[] value = new int[7];
		value[1] = -1;
		for (int i = 0; i < part.length && i < value.length; i++) {
			try {
				value[i] = Integer.parseInt(part[i].trim());
			} catch (NumberFormatException e) {
				return NONE;
			}
		}
		return new Memory(Math.max(0, value[0]), value[1], Math.max(0, value[2]), Math.max(0, value[3]), Math.max(0, Math.min(2, value[4])),
				Math.max(0, Math.min(100, value[5])), value[6]);
	}

	/** How a meeting went: well if it was seen through or ended in a climax with nobody pushed, badly if the other was pushed or had to call a stop. */
	public static Outcome outcome(boolean whole, boolean climax, boolean safeword, int liked, int pressed, boolean stopped) {
		if (stopped || pressed >= 2) {
			return Outcome.BAD;
		}
		if (safeword) {
			return Outcome.NEUTRAL;
		}
		if (pressed == 0 && (whole || climax || liked > 1)) {
			return Outcome.GOOD;
		}
		return Outcome.NEUTRAL;
	}

	public Memory after(Outcome outcome, int day) {
		int hurtNow = hurtAt(day);
		return new Memory(count + 1, day, good + (outcome == Outcome.GOOD ? 1 : 0), bad + (outcome == Outcome.BAD ? 1 : 0), outcome.ordinal(),
				outcome == Outcome.GOOD ? Math.max(0, hurtNow - 10) : outcome == Outcome.BAD ? Math.min(100, hurtNow + 15) : hurtNow, day);
	}

	/** The hurt as it is on a day: it lessens with the days since it was last changed. */
	public int hurtAt(int day) {
		return Math.max(0, hurt - Math.max(0, day - hurtDay) * MENDS_PER_DAY);
	}

	public Memory hurtBy(int amount, int day) {
		return new Memory(count, lastDay, good, bad, last, Math.min(100, hurtAt(day) + amount), day);
	}

	public Memory mended(int amount, int day) {
		return new Memory(count, lastDay, good, bad, last, Math.max(0, hurtAt(day) - amount), day);
	}

	public int daysSince(int day) {
		return lastDay < 0 ? Integer.MAX_VALUE : Math.max(0, day - lastDay);
	}

	/** How history sways willingness, from -10 for a bad one to +15 for a good one. */
	public int mood() {
		return Math.max(-10, Math.min(15, good * 2 - bad * 4));
	}

	/** Whether the last meeting went badly and was today or yesterday. */
	public boolean sourToday(int day) {
		return count > 0 && last == Outcome.BAD.ordinal() && daysSince(day) < 1;
	}
}
