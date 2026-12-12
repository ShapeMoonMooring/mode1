package dev.golfgti.crime;

import dev.golfgti.block.VillageDecorBlock;

/** A plain heavy chair, built for tying someone to: a villager bound to it can be questioned. */
public class InterrogationChairBlock extends VillageDecorBlock {
	/** The boxes of the chair facing north, in sixteenths: seat, back, and four legs. */
	static final double[][] BOXES = {{3, 8, 3, 13, 10, 13}, {3, 10, 11, 13, 16, 13}, {3, 0, 3, 5, 8, 5}, {11, 0, 3, 13, 8, 5}, {3, 0, 11, 5, 8, 13}, {11, 0, 11, 13, 8, 13}};

	public InterrogationChairBlock(Settings settings) {
		super(settings, false, BOXES);
	}
}
