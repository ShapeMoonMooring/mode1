package dev.golfgti.village;

/** What tips do to the dancer of the VIP room: so many emeralds and her bra is off, so many more and everything. */
public final class Tipping {
	public static final int TOP = 15;
	public static final int ALL = 30;
	/** What she asks for letting a guest touch her breast. */
	public static final int TOUCH = 45;
	/** And for going all the way with him. */
	public static final int MORE = 90;
	/** And for being taken to the bedroom, and having her there on the bed. */
	public static final int BED = 120;

	private Tipping() {
	}

	/** What so many emeralds have her down to: {@link DancerEntity#TOPLESS}, {@link DancerEntity#NUDE}, or -1 for what she had on. */
	public static int stripped(int tips) {
		return tips >= ALL ? DancerEntity.NUDE : tips >= TOP ? DancerEntity.TOPLESS : -1;
	}
}
