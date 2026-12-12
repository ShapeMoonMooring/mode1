package dev.golfgti.village;

import java.util.UUID;
import net.minecraft.entity.Entity;

/** Who a villager is, told from its id: the same on the server and on every client, and for good. */
public final class Person {
	private Person() {
	}

	public static int bits(Entity entity) {
		return bits(entity.getUuid());
	}

	/** The same bits for a creature that is no more, told from the id it had. */
	public static int bits(UUID uuid) {
		long id = uuid.getLeastSignificantBits() ^ uuid.getMostSignificantBits();
		return (int) ((id * 0x9E3779B97F4A7C15L) >>> 40);
	}

	public static boolean female(Entity entity) {
		return entity instanceof DancerEntity || (bits(entity) & 1) != 0;
	}

	/** One villager in eight looks to its own sex for a spouse. */
	public static boolean ownSex(Entity entity) {
		return (bits(entity) >>> 9 & 7) == 0;
	}

	/** Whether two could marry: both drawn to the other's sex, be that their own or not. */
	public static boolean suited(Entity one, Entity other) {
		return suited(female(one), ownSex(one), female(other), ownSex(other));
	}

	static boolean suited(boolean female, boolean ownSex, boolean otherFemale, boolean otherOwnSex) {
		return ownSex == otherOwnSex && (female == otherFemale) == ownSex;
	}

	/** One grown villager in five is old. */
	public static boolean elder(Entity entity) {
		return (bits(entity) >>> 1 & 0xFF) % 5 == 0;
	}
}
