package dev.golfgti.village;

/**
 * What {@link Intimacy#POSE} holds in its one number: the pose in the low byte; above it, in nine bits, the heading it
 * is held at in degrees, or {@link #ANY_WAY} where it is free to turn; and then single flags. Bit 17 says the other of
 * the two is a woman, bit 20 that the player may ask for a position.
 */
public final class PoseBits {
	/** The heading that stands for none. */
	public static final int ANY_WAY = 400;
	private static final int WOMAN = 1 << 17, CHOICE = 1 << 20;

	private PoseBits() {
	}

	public static int pack(int pose, boolean rooted, float yaw, boolean choice, boolean woman) {
		return pose | (rooted ? Math.floorMod(Math.round(yaw), 360) : ANY_WAY) << 8 | (choice && woman ? WOMAN : 0) | (choice ? CHOICE : 0);
	}

	public static int pose(int bits) {
		return bits & 0xFF;
	}

	/** The heading, in degrees; NaN if the one in the pose is free to turn. */
	public static float heading(int bits) {
		int way = bits >>> 8 & 0x1FF;
		return way >= 360 ? Float.NaN : way;
	}

	public static boolean choosing(int bits) {
		return (bits & CHOICE) != 0;
	}

	public static boolean woman(int bits) {
		return (bits & WOMAN) != 0;
	}
}
