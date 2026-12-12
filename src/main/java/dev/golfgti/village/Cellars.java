package dev.golfgti.village;

import net.minecraft.util.Identifier;

/** Which village pool elements are a club, and the template of the VIP area under it: found from what the element says of itself. */
final class Cellars {
	/** The village types the buildings are made for: their directory under data/golfgti/structure/village. */
	static final String[] TYPES = {"plains", "desert", "savanna", "snowy", "taiga"};

	private Cellars() {
	}

	/**
	 * The cellar of the pool element that describes itself so ({@code Single[Left[golfgti:village/plains/vanilla_unicorn]]}),
	 * or null: the club's own template, not its cellar's.
	 */
	static Identifier of(String described) {
		for (String type : TYPES) {
			if (described.contains("golfgti:village/" + type + "/vanilla_unicorn]")) {
				return Identifier.of("golfgti", "village/" + type + "/vanilla_unicorn_vip");
			}
		}
		return null;
	}
}
