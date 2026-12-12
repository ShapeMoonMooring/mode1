package dev.golfgti.village;

/**
 * How a dancer lies and stands in the acts that came after the first five, on the joints of {@link DancerRig} and
 * put where {@link FolkActs} has the man's: her mouth, her hand or the water she makes meet what they are to. Each
 * is fitted for her build, as {@link SceneFit} does the others.
 */
public final class DancerPose {
	/** The shares of a lean forward taken at her hips, her waist and her chest. */
	private static final float HIP = SceneFit.HIP_SHARE, WAIST = SceneFit.WAIST_SHARE, CHEST = SceneFit.CHEST_SHARE;
	private static final float SIXTY_APART = 0.75f, SIXTY_ROCK = 0.03f;

	private DancerPose() {
	}

	/** Her thirty-one joints in a pose at this moment of the stroke, -1 to 1, for this build. */
	public static float[] joints(int pose, float beat, Figure figure) {
		float[] p = switch (pose) {
			case Intimacy.SIXTY_OVER -> sixtyOver(figure, beat);
			case Intimacy.STAND_ON_HER -> standOn(figure, beat);
			case Intimacy.KNEEL_ON_HIM -> kneelOn(figure, beat);
			case Intimacy.STRADDLE_HER -> straddle(figure);
			case Intimacy.LYING -> lying(figure);
			case HoleActs.HER -> holeHer(figure, false, -HoleActs.SLIDE * beat);
			case HoleActs.ANAL_HER -> holeHer(figure, true, -HoleActs.SLIDE * beat);
			default -> CarActs.her(pose) ? carHer(figure, pose - Intimacy.BONNET_HER, false, 0f) : new float[DancerRig.JOINTS];
		};
		p[DancerRig.GROUND] = 1f;
		return p;
	}

	/** The same of her as {@link FolkActs#tensed} has it of the others: arched, her head back, her arms drawn in, shuddering. */
	public static float[] tensed(float[] p, int pose, float tension, float shudder) {
		if (tension <= 0f) {
			return p;
		}
		float[] t = p.clone();
		t[DancerRig.RAISE] += 0.15f * shudder;
		if (FolkActs.mouthful(pose)) {
			return t;
		}
		if (CarActs.her(pose) || HoleActs.hers(pose)) {
			// Her hands stay on the bonnet
			t[DancerRig.HEAD_P] -= 0.2f * tension;
			t[DancerRig.HEAD_R] += 0.1f * shudder;
			return t;
		}
		// Upright or on all fours the chest goes back; on her back it comes up off the ground
		float arch = t[DancerRig.HIP_P] < -1f ? 1f : -1f;
		t[DancerRig.WAIST_P] += arch * 0.15f * tension;
		t[DancerRig.CHEST_P] += arch * 0.1f * tension;
		t[DancerRig.HEAD_P] -= 0.2f * tension;
		t[DancerRig.HEAD_R] += 0.1f * shudder;
		if (arch < 0f) {
			t[DancerRig.R_ELBOW] -= 0.3f * tension;
			t[DancerRig.L_ELBOW] -= 0.3f * tension;
		}
		return t;
	}

	private static void legs(float[] p, float thigh, float knee, float apart) {
		p[DancerRig.R_LEG_P] = thigh;
		p[DancerRig.L_LEG_P] = thigh;
		p[DancerRig.R_KNEE] = knee;
		p[DancerRig.L_KNEE] = knee;
		p[DancerRig.R_LEG_R] = apart;
		p[DancerRig.L_LEG_R] = -apart;
	}

	private static void lean(float[] p, float total) {
		p[DancerRig.HIP_P] = HIP * total;
		p[DancerRig.WAIST_P] = WAIST * total;
		p[DancerRig.CHEST_P] = CHEST * total;
	}

	/** The head turned to look this way, whatever her back is at. */
	private static void look(float[] p, float pitch) {
		p[DancerRig.HEAD_P] = pitch - p[DancerRig.HIP_P] - p[DancerRig.WAIST_P] - p[DancerRig.CHEST_P];
	}

	private static void arms(float[] p, float pitch, float elbow, float yaw, float roll) {
		p[DancerRig.R_ARM_P] = pitch;
		p[DancerRig.L_ARM_P] = pitch;
		p[DancerRig.R_ELBOW] = elbow;
		p[DancerRig.L_ELBOW] = elbow;
		p[DancerRig.R_ARM_Y] = -yaw;
		p[DancerRig.L_ARM_Y] = yaw;
		p[DancerRig.R_ARM_R] = roll;
		p[DancerRig.L_ARM_R] = -roll;
	}

	// ---------------------------------------------------------------- on her back

	/** As she lies for the others: on her back, her legs out before her. */
	private static float[] lying(Figure figure) {
		float[] p = new float[DancerRig.JOINTS];
		p[DancerRig.HIP_P] = -1.5f;
		p[DancerRig.HEAD_P] = 0.1f;
		p[DancerRig.R_ARM_R] = 0.1f;
		p[DancerRig.L_ARM_R] = -0.1f;
		legs(p, -1.5f, 0f, 0.06f);
		p[DancerRig.GROUND] = 1f;
		DancerRig.ground(p, figure);
		return p;
	}

	/** Where the front of her chest is as she lies, how far before her. */
	public static double lyingChest(Figure figure) {
		return DancerRig.chest(joints(Intimacy.LYING, 0f, figure), figure)[1];
	}

	// ---------------------------------------------------------------- sixty-nine

	private static float[] sixtyAt(Figure figure, float thigh, float lean, float head, float elbow, float rock) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, thigh, -thigh, SIXTY_APART);
		lean(p, lean + rock);
		look(p, head);
		arms(p, -lean - rock, elbow, 0.1f, 0.15f);
		p[DancerRig.GROUND] = 1f;
		DancerRig.ground(p, figure);
		return p;
	}

	/** What was worked out for each build: working it out takes thousands of sums. */
	private static final java.util.Map<Figure, float[]> SOLVED = new java.util.concurrent.ConcurrentHashMap<>();

	private static float[] sixtySolved(Figure figure) {
		return SOLVED.computeIfAbsent(figure, DancerPose::solveSixty).clone();
	}

	private static float[] solveSixty(Figure figure) {
		double[][] him = FolkActs.underPoints(true);
		java.util.function.Function<double[], double[]> gap = v -> {
			float[] p = sixtyAt(figure, (float) v[0], (float) v[1], (float) v[2], 0f, 0f);
			double[] meet = DancerRig.crotch(p, figure);
			double[] mouth = DancerRig.mouth(p, figure);
			return new double[] {meet[0] - him[0][0], mouth[0] - him[1][0], (mouth[1] - meet[1]) - (him[1][1] - him[0][1])};
		};
		double[] x = null;
		double worst = Double.MAX_VALUE;
		for (double[] start : new double[][] {{-0.45, 1.8, 1.95}, {-0.05, 1.85, 1.85}, {-0.25, 1.8, 1.8}, {0.0, 1.9, 1.4}, {-0.8, 1.7, 1.6}}) {
			double[] found = FolkPose.newton(gap, start);
			double off = 0;
			for (double d : gap.apply(found)) {
				off = Math.max(off, Math.abs(d));
			}
			if (off < worst) {
				worst = off;
				x = found;
			}
		}
		double[] solved = x;
		float elbow = FolkPose.bisect(b -> armsLowest(sixtyAt(figure, (float) solved[0], (float) solved[1], (float) solved[2], (float) b, 0f), figure), -2.4, 0.0);
		return new float[] {(float) solved[0], (float) solved[1], (float) solved[2], elbow};
	}

	private static double armsLowest(float[] p, Figure figure) {
		double low = Double.MAX_VALUE;
		for (int side = 0; side < 2; side++) {
			low = Math.min(low, DancerRig.hand(p, figure, side)[0]);
			low = Math.min(low, DancerRig.point(p, figure, side == 0 ? DancerRig.R_FORE : DancerRig.L_FORE, 0, 0, 0)[0]);
		}
		return low;
	}

	private static float[] sixtyOver(Figure figure, float beat) {
		float[] s = sixtySolved(figure);
		// She rocks by leaning a little more and less
		return sixtyAt(figure, s[0], s[1], s[2], s[3], SIXTY_ROCK * beat);
	}

	/** How far before him she is put: her crotch is at his mouth. */
	public static double sixtyApart(Figure figure) {
		float[] s = sixtySolved(figure);
		return FolkActs.underPoints(true)[0][1] - DancerRig.crotch(sixtyAt(figure, s[0], s[1], s[2], s[3], 0f), figure)[1];
	}

	// ---------------------------------------------------------------- a hand

	private static float[] standOnAt(Figure figure, float squat, float beat) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, -squat, 2f * squat, SceneFit.STAND_APART);
		p[DancerRig.HIP_P] = -0.05f;
		look(p, 0.55f + 0.05f * beat);
		arms(p, -0.6f, -0.7f, 0.1f, 0.12f);
		p[DancerRig.GROUND] = 1f;
		DancerRig.ground(p, figure);
		return p;
	}

	private static float[] standOn(Figure figure, float beat) {
		float squat = FolkPose.bisect(s -> DancerRig.crotch(standOnAt(figure, (float) s, 0f), figure)[0] - FolkActs.HER_HEIGHT, 0.0, 1.3);
		return standOnAt(figure, squat, beat);
	}

	/** How far before a dancer standing to a hand her crotch is. */
	public static double standCrotch(Figure figure) {
		return DancerRig.crotch(standOn(figure, 0f), figure)[1];
	}

	/** How far apart she stands from one who kneels to put a hand to her. */
	public static double handApart(Figure figure) {
		return standCrotch(figure) + FolkActs.HAND_BEFORE;
	}

	private static float[] kneelOn(Figure figure, float beat) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, -0.2f, FolkPose.shinBack(-0.2f), 0.2f);
		lean(p, 0.45f);
		look(p, 0.5f);
		arms(p, -0.3f, -0.8f, 0.15f, 0.12f);
		p[DancerRig.GROUND] = 1f;
		DancerRig.ground(p, figure);
		double[] along = FolkActs.strokeDirection(true);
		double up = FolkActs.HIM_HEIGHT + along[0] * FolkActs.STROKE * beat;
		double before = FolkActs.HAND_BEFORE - along[1] * FolkActs.STROKE * beat;
		java.util.function.Function<double[], double[]> gap = v -> {
			float[] t = p.clone();
			t[DancerRig.R_ARM_P] = (float) v[0];
			t[DancerRig.R_ARM_Y] = (float) v[1];
			t[DancerRig.R_ELBOW] = (float) v[2];
			double[] h = DancerRig.hand(t, figure, 0);
			return new double[] {h[0] - up, h[1] - before, h[2]};
		};
		double[] x = null;
		double worst = Double.MAX_VALUE;
		for (double[] start : new double[][] {{-0.3, 0.0, -0.8}, {-1.2, 0.3, -0.5}, {-0.6, 0.2, -1.0}, {-1.5, 0.5, -1.2}, {-0.9, 0.4, -0.3}}) {
			double[] found = FolkPose.newton(gap, start);
			double off = 0;
			for (double d : gap.apply(found)) {
				off = Math.max(off, Math.abs(d));
			}
			if (off < worst) {
				worst = off;
				x = found;
			}
		}
		p[DancerRig.R_ARM_P] = (float) x[0];
		p[DancerRig.R_ARM_Y] = (float) x[1];
		p[DancerRig.R_ELBOW] = (float) Math.max(-2.4, Math.min(0.0, x[2]));
		return p;
	}

	// ---------------------------------------------------------------- on a car

	private static final java.util.Map<Long, double[]> CAR = new java.util.concurrent.ConcurrentHashMap<>();

	private static float[] carAt(float lean, float squat, float arm, float elbow) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, -squat, 2f * squat, 0.2f);
		lean(p, lean);
		look(p, 0.25f);
		arms(p, arm, elbow, 0.1f, 0.06f);
		p[DancerRig.GROUND] = 1f;
		return p;
	}

	/** Bent over the bonnet of this level, her arms on it, her crotch where {@link CarActs#CROTCH} has it. */
	private static float[] carHer(Figure figure, int level, boolean anal, float slide) {
		double[] s = CAR.computeIfAbsent((long) Math.round(figure.height() * 4096) << 8 | (anal ? 128 : 0) | level, key -> {
			double height = CarActs.height(level);
			double[] best = null;
			double worst = Double.MAX_VALUE;
			// A taller build leans a little further or less to come to the same bonnet
			for (double more : new double[] {0, 0.2, -0.2, 0.4, -0.4}) {
				float lean = CarActs.lean(level) + (float) more;
				java.util.function.Function<double[], double[]> gap = v -> {
					float[] p = carAt(lean, (float) v[0], (float) v[1], (float) v[2]);
					DancerRig.ground(p, figure);
					return new double[] {DancerRig.lowest(p, figure, DancerRig.R_ARM, DancerRig.L_ARM) - height - 0.01, DancerRig.hand(p, figure, 0)[1] - CarActs.HANDS_BEFORE,
							anal ? DancerRig.anus(p, figure)[0] - HoleActs.ANUS : DancerRig.crotch(p, figure)[0] - CarActs.CROTCH};
				};
				for (double squat : new double[] {0.1, 0.5, 0.9}) {
					for (double arm : new double[] {-lean - 0.4, -lean - 1.0, -lean + 0.2}) {
						for (double elbow : new double[] {-0.2, -0.8}) {
							double[] found = FolkPose.newton(gap, new double[] {squat, arm, elbow});
							double off = 0;
							for (double d : gap.apply(found)) {
								off = Math.max(off, Math.abs(d));
							}
							if (found[0] >= -0.05 && found[0] <= 1.4 && found[2] <= 0.0 && found[2] >= -2.4 && off < worst) {
								worst = off;
								best = new double[] {found[0], found[1], found[2], lean};
							}
						}
					}
				}
				if (worst < 0.004) {
					break;
				}
			}
			return best != null ? best : new double[] {0.2, -CarActs.lean(level) - 0.5, -0.3, CarActs.lean(level)};
		});
		float[] p = carAt((float) s[3], (float) s[0], (float) s[1], (float) s[2]);
		p[DancerRig.SLIDE] = slide;
		DancerRig.ground(p, figure);
		return p;
	}

	// ---------------------------------------------------------------- at the glory hole


	/** How far her back is bent over at the hips (the waist and chest only a little) for it to be level, her head and chest through the wall in front of her. */
	/** Her knees are a little bent at the hole: the rest of the way down to her sex being at the height of his is by standing with her feet apart, which keeps her knees back from the wall. */
	private static final float KNEES = 0.2f;
	private static final java.util.Map<Long, Double> HOLE = new java.util.concurrent.ConcurrentHashMap<>();
	private static final float BENT = FolkPose.bisect(angle -> {
		float[] p = new float[DancerRig.JOINTS];
		back(p, (float) angle);
		Figure figure = Figure.of(0);
		return DancerRig.point(p, figure, DancerRig.CHEST, 0, -6, 0)[0] - DancerRig.point(p, figure, DancerRig.HIPS, 0, 0, 0)[0];
	}, 1.0, 2.4);

	private static void back(float[] p, float total) {
		p[DancerRig.HIP_P] = 0.9f * total;
		p[DancerRig.WAIST_P] = 0.05f * total;
		p[DancerRig.CHEST_P] = 0.05f * total;
	}

	private static float[] holeAt(float apart, float sway) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, -KNEES, 2f * KNEES, apart);
		p[DancerRig.R_LEG_R] += sway;
		p[DancerRig.L_LEG_R] += sway;
		back(p, BENT);
		look(p, BENT + 0.9f);
		// Her arms stretched on before her, through the wall
		arms(p, -3.0f, -0.05f, 0.12f, 0.05f);
		p[DancerRig.GROUND] = 1f;
		return p;
	}

	/**
	 * Standing bent over at the hip with her back level, her feet on the floor. Her feet are apart as far as puts her sex (or for
	 * the second her anus) at the height of what meets it, the same whatever her build: the taller the build, the wider.
	 */
	private static float[] holeHer(Figure figure, boolean anal, float slide) {
		double squat = HOLE.computeIfAbsent((long) Math.round(figure.height() * 4096) << 1 | (anal ? 1 : 0), key -> {
			double target = HoleActs.height(anal ? HoleActs.ANAL : HoleActs.VAGINAL);
			return (double) FolkPose.bisect(s -> {
				float[] p = holeAt((float) s, 0f);
				DancerRig.ground(p, figure);
				return (anal ? DancerRig.anus(p, figure) : DancerRig.crotch(p, figure))[0] - target;
			}, 0.0, 1.2);
		});
		float[] p = holeAt((float) squat, 0f);
		p[DancerRig.SLIDE] = slide;
		DancerRig.ground(p, figure);
		return p;
	}

	/** How far before him she is put, bent over: his tip at her crotch. */
	public static double carApart(Figure figure, int level, Size size) {
		float[] him = FolkPose.rig(Intimacy.BONNET_HIM, 0f, FolkPose.MAN);
		float[] her = joints(Intimacy.BONNET_HER + level, 0f, figure);
		return FolkPose.sex(him, FolkPose.MAN, 2, FolkPose.ERECT, size)[1] - DancerRig.crotch(her, figure)[1];
	}

	// ---------------------------------------------------------------- water

	private static float[] straddle(Figure figure) {
		float[] p = new float[DancerRig.JOINTS];
		legs(p, -0.85f, 1.7f, 0.55f);
		lean(p, 0.25f);
		look(p, 0.8f);
		arms(p, -0.55f, -0.3f, 0.35f, 0.1f);
		p[DancerRig.GROUND] = 1f;
		DancerRig.ground(p, figure);
		return p;
	}

	/** Where the water leaves her: how high, and how far before her. */
	public static double[] spout(Figure figure) {
		return DancerRig.crotch(joints(Intimacy.STRADDLE_HER, 0f, figure), figure);
	}

	/** How far before the man lying she is put, squatting over him, her water falling on his chest. */
	public static double waterFromApart(Figure figure) {
		return FolkActs.lyingChest(FolkPose.MAN) - spout(figure)[1];
	}
}
