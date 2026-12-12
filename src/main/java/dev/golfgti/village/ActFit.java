package dev.golfgti.village;

/**
 * Where the two of each of the acts the player may choose are put, and what the one who is not the player does in
 * it, for the partner there is: a dancer of one of the builds, a village woman or a village man at the size they
 * are drawn. The player is a man, drawn at {@link FolkPose#MAN}, and has the first part of each.
 */
public final class ActFit {
	/** Who the player is with: a dancer of this build (else null), the size a villager is drawn at, and whether the partner is a man. */
	public record Subject(Figure dancer, float scale, boolean man, Size sex) {
		public Subject(Figure dancer, float scale, boolean man) {
			this(dancer, scale, man, Size.AVERAGE);
		}

		public static Subject dancer(Figure figure) {
			return new Subject(figure, figure.height(), false);
		}

		public static Subject folk(float scale, boolean man) {
			return new Subject(null, scale, man);
		}

		public static Subject folk(float scale, boolean man, Size sex) {
			return new Subject(null, scale, man, sex);
		}
	}

	private ActFit() {
	}

	// ---------------------------------------------------------------- the stage of each

	/** The poses of a sixty-nine: the player's, and the partner's over him. */
	public static int sixtyUnder(Subject with) {
		return with.dancer() != null ? Intimacy.SIXTY_UNDER_BACK : Intimacy.SIXTY_UNDER;
	}

	public static int sixtyOver(Subject with) {
		return with.man() ? Intimacy.SIXTY_OVER_MAN : Intimacy.SIXTY_OVER;
	}

	/** How far before him the partner is put, over him. */
	public static double sixtyApart(Subject with) {
		return with.dancer() != null ? DancerPose.sixtyApart(with.dancer()) : FolkActs.sixtyApart(with.scale(), with.man());
	}

	/** Their hand on his sex: he stands, they kneel before him, put so that the hand is where it is to be. */
	public static double handOnHimApart() {
		return FolkActs.handApart(true);
	}

	/** His hand on them: he kneels before them as they stand. */
	public static int standPose(boolean man) {
		return man ? Intimacy.STAND_ON_HIM : Intimacy.STAND_ON_HER;
	}

	public static int kneelPose(boolean man) {
		return man ? Intimacy.KNEEL_ON_HIM : Intimacy.KNEEL_ON_HER;
	}

	public static double handOnThemApart(Subject with) {
		return with.dancer() != null ? DancerPose.handApart(with.dancer()) : FolkActs.handApart(with.man());
	}

	/** Water on them: how far before him, who stands over them, the one lying is put. */
	public static double waterOnThemApart(Subject with) {
		double chest = with.dancer() != null ? DancerPose.lyingChest(with.dancer()) : FolkActs.lyingChest(with.scale());
		return FolkActs.waterOnApart(chest, FolkPose.MAN);
	}

	/** Water on him: how far before him who lies they are put, over his chest. */
	public static int straddlePose(Subject with) {
		return with.man() ? Intimacy.STRADDLE_HIM : Intimacy.STRADDLE_HER;
	}

	public static double waterOnHimApart(Subject with) {
		return with.dancer() != null ? DancerPose.waterFromApart(with.dancer()) : FolkActs.waterFromApart(with.scale(), with.man());
	}

	// ---------------------------------------------------------------- where things are in a pose

	/** The tip of a man's sex in a pose, as the player or a villager man is drawn: how high, how far before him and to the left. */
	public static double[] tip(int pose, float beat, float scale) {
		return tip(pose, beat, scale, Size.AVERAGE);
	}

	/** The same of a man whose sex is of this size. */
	public static double[] tip(int pose, float beat, float scale, Size size) {
		float[] rig = FolkPose.rig(pose, beat, scale);
		return FolkPose.sex(rig, scale, 2, pose == Intimacy.STRADDLE_HIM ? FolkActs.HELD : FolkPose.ERECT, size);
	}

	/** Where the water leaves one over another lying: a man's tip, or a woman's crotch, as that one is drawn. */
	public static double[] spout(int pose, Subject who) {
		if (who.dancer() != null) {
			return DancerPose.spout(who.dancer());
		}
		return FolkActs.spout(FolkPose.rig(pose, 0f, who.scale()), who.scale(), who.man(), who.sex());
	}

	/** The front of the chest of one lying on his or her back, for the water to fall on. */
	public static double[] lyingChest(Subject who) {
		if (who.dancer() != null) {
			float[] p = DancerPose.joints(Intimacy.LYING, 0f, who.dancer());
			return DancerRig.chest(p, who.dancer());
		}
		return FolkActs.chest(FolkPose.rig(Intimacy.LYING, 0f, who.scale()), who.scale());
	}

	/**
	 * Who the act of these two poses brings to the end of it: the first of the two ({@link Pace#HIS}), the second
	 * ({@link Pace#HERS}) or both; 0 where it is not an act that does, a kiss, hands held, or water made.
	 */
	public static int climaxers(int his, int hers) {
		int sixtyUnder = his == Intimacy.SIXTY_UNDER || his == Intimacy.SIXTY_UNDER_BACK ? 1 : 0;
		if (his == Intimacy.STAND && hers == Intimacy.KNEEL || his == Intimacy.STAND_ON_HIM && hers == Intimacy.KNEEL_ON_HIM) {
			return Pace.HIS;
		}
		if (his == Intimacy.KNEEL_LOW && (hers == Intimacy.RECEIVE || hers == Intimacy.STAND) || his == Intimacy.KNEEL && hers == Intimacy.STAND
				|| (his == Intimacy.KNEEL_ON_HIM || his == Intimacy.KNEEL_ON_HER) && (hers == Intimacy.STAND_ON_HIM || hers == Intimacy.STAND_ON_HER)) {
			return Pace.HERS;
		}
		if (HoleActs.his(his) && HoleActs.hers(hers)) {
			// At a window: the one on the far side is the one who is touched by mouth or hand, and both go on to the end otherwise
			int act = his - HoleActs.HIM;
			return act == HoleActs.MOUTH || act == HoleActs.HAND ? Pace.HERS : Pace.BOTH;
		}
		if (his == Intimacy.BONNET_HIM && CarActs.her(hers) || his == Intimacy.KNEEL_BEHIND && hers == Intimacy.BENT || his == Intimacy.LYING && hers == Intimacy.ASTRIDE || his == Intimacy.OVER && hers == Intimacy.SPREAD
				|| sixtyUnder == 1 && (hers == Intimacy.SIXTY_OVER || hers == Intimacy.SIXTY_OVER_MAN)) {
			return Pace.BOTH;
		}
		return 0;
	}

	/** Whether a pose is one where the sex of its man is held out to make water, not roused. */
	public static boolean passing(int pose) {
		return pose == Intimacy.STRADDLE_HIM;
	}
}
