package dev.golfgti.village;

/**
 * What a woman of the village streets offers and for how much: her company for a moment, a quick one, the
 * whole night. The dearer, the longer the screen stays dark and the more good it does.
 */
public final class Services {
	public static final int COUNT = 3;
	public static final int COMPANY = 0;
	public static final int QUICK = 1;
	public static final int NIGHT = 2;
	/** Offered beside the three, not among them: a session of play, for one who has the trait and agrees. */
	public static final int PLAY = 3;
	private static final String[] KEYS = {"company", "quick", "night", "play"};
	private static final int[] PRICES = {5, 12, 30, 40};
	private static final int[] TICKS = {80, 140, 220, 300};

	private Services() {
	}

	public static boolean valid(int service) {
		return service >= 0 && service < COUNT;
	}

	/** Any of the services she lists, play included. */
	public static boolean offered(int service) {
		return valid(service) || service == PLAY;
	}

	public static String key(int service) {
		return KEYS[service];
	}

	/** In emeralds. */
	public static int price(int service) {
		return PRICES[service];
	}

	/** How long it takes, the screen dark. */
	public static int ticks(int service) {
		return TICKS[service];
	}

	/** The dearest that so many emeralds pay for, or -1 if they pay for none. */
	public static int best(int emeralds) {
		int best = -1;
		for (int service = 0; service < COUNT; service++) {
			if (PRICES[service] <= emeralds) {
				best = service;
			}
		}
		return best;
	}
}
