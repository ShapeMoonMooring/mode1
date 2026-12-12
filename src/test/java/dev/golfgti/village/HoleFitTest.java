package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The acts at the glory hole: what meets meets, whoever and whatever size, standing, the two rock on the one beat, none
 * of him is in the wall, and of her nothing above the waist is on his side and what is through the wall is in the opening.
 */
class HoleFitTest {
	private static final double MEET = 0.05;
	private static final float[] BEATS = {-1.25f, -1f, -0.5f, 0f, 0.5f, 1f, 1.25f};
	private static final Size[] SIZES = {Size.SMALLEST, Size.AVERAGE, Size.LARGEST};
	/** How far behind the opening the closed space goes, how far across, and how high. */
	private static final double CLOSET_DEEP = 2.9, CLOSET_HALF = 0.5, CLOSET_HIGH = 2.9, CELL_HIGH = 1.0;

	private static final float[][] HIS_BOXES = {
			{-4f, -8f, -4f, 4f, 0f, 4f}, {-4f, 0f, -2f, 4f, FolkRig.WAIST, 2f}, {-4f, 0f, -2f, 4f, FolkRig.PELVIS_DEPTH, 2f},
			{-3f, -2f, -2f, 1f, FolkRig.UPPER_ARM, 2f}, {-2f, 0f, -2f, 2f, FolkRig.FOREARM, 2f}, {-1f, -2f, -2f, 3f, FolkRig.UPPER_ARM, 2f},
			{-2f, 0f, -2f, 2f, FolkRig.FOREARM, 2f}, {-2f, 0f, -2f, 2f, FolkRig.THIGH, 2f}, {-2f, 0f, -2f, 2f, FolkRig.SHIN, 2f},
			{-2f, 0f, -2f, 2f, FolkRig.THIGH, 2f}, {-2f, 0f, -2f, 2f, FolkRig.SHIN, 2f}};
	private static final float[][] HER_BOXES = {
			{-4f, -3f, -2f, 4f, 0f, 2f}, {-3f, -3f, -1.5f, 3f, 0f, 1.5f}, {-4f, -6f, -1.5f, 4f, 0f, 1.5f}, {-4f, -8f, -4f, 4f, 0f, 4f},
			{-1.5f, -1.5f, -1.5f, 1.5f, 4.5f, 1.5f}, {-1.5f, 0f, -1.5f, 1.5f, 6f, 1.5f}, {-1.5f, -1.5f, -1.5f, 1.5f, 4.5f, 1.5f}, {-1.5f, 0f, -1.5f, 1.5f, 6f, 1.5f},
			{-2f, 0f, -2f, 2f, 6f, 2f}, {-2f, 0f, -3f, 2f, 7f, 2f}, {-2f, 0f, -2f, 2f, 6f, 2f}, {-2f, 0f, -3f, 2f, 7f, 2f}};

	private static boolean inOpening(double[] p) {
		return Math.abs(p[2]) <= HoleActs.HALF_WIDTH && p[0] >= HoleActs.SILL && p[0] <= HoleActs.TOP;
	}

	@Test
	void whatMeetsMeetsAtTheHeightOfHerSexForEveryBuildAndSize() {
		List<String> off = new ArrayList<>();
		for (int act = 0; act < HoleActs.ACTS; act++) {
			double stand = HoleActs.stand(act);
			for (int look = 0; look < Figure.count(); look++) {
				Figure figure = Figure.of(look);
				double apart = HoleActs.apart(act, figure, Size.AVERAGE);
				for (Size size : SIZES) {
					for (float beat : BEATS) {
						double[] his = HoleActs.his(act, beat, size);
						double[] hers = HoleActs.hers(act, beat, figure);
						String what = "act " + act + " look " + look + " " + size.length() + " beat " + beat;
						double up = his[0] - hers[0];
						double along = (stand + his[1]) - (stand + apart + hers[1]);
						double side = his[2] - hers[2];
						if (Math.abs(up) > MEET || Math.abs(along) > MEET || Math.abs(side) > MEET) {
							off.add(what + String.format(" up %.3f along %.3f side %.3f", up, along, side));
						}
						// Where it is: the same height and the same place before the wall whoever she is
						if (Math.abs(hers[0] - HoleActs.height(act)) > 0.03) {
							off.add(what + String.format(" her contact is at %.3f", hers[0]));
						}
						if (Math.abs(stand + apart + hers[1] - HoleActs.contact(act)) > MEET) {
							off.add(what + String.format(" her contact is at %.3f", stand + apart + hers[1]));
						}
					}
				}
			}
		}
		assertTrue(off.isEmpty(), off.size() + " off: " + off.subList(0, Math.min(8, off.size())));
	}

	@Test
	void sheIsAtTheSameStationWhoeverSheIs() {
		for (int act = 0; act < HoleActs.ACTS; act++) {
			for (int look = 0; look < Figure.count(); look++) {
				double origin = HoleActs.stand(act) + HoleActs.apart(act, Figure.of(look), Size.AVERAGE);
				assertEquals(HoleActs.station(), origin, 0.06, "act " + act + " look " + look);
				assertEquals(-0.306, HoleActs.station(), 0.01, "where the club template has her");
			}
		}
	}

	@Test
	void heStandsOnBothFeetAndNoneOfHimIsInTheWall() {
		List<String> off = new ArrayList<>();
		for (int act = 0; act < HoleActs.ACTS; act++) {
			double stand = HoleActs.stand(act);
			for (float beat : BEATS) {
				float[] rig = FolkPose.rig(HoleActs.him(act), beat, FolkPose.MAN);
				assertEquals(0, FolkRig.lowest(rig, FolkPose.MAN), 0.03, "his feet, act " + act);
				if (act != HoleActs.MOUTH) {
					assertTrue(Math.abs(rig[FolkRig.leg(0, FolkRig.PITCH)]) < 0.45, "knees at most slightly bent, act " + act);
				}
				for (int part = 0; part < FolkRig.PARTS; part++) {
					for (int c = 0; c < 8; c++) {
						float[] b = HIS_BOXES[part];
						double[] p = FolkRig.scene(rig, FolkPose.MAN, part, (c & 1) == 0 ? b[0] : b[3], (c & 2) == 0 ? b[1] : b[4], (c & 4) == 0 ? b[2] : b[5]);
						if (stand + p[1] > -0.02) {
							off.add(String.format("act %d beat %.2f part %d is at %.3f", act, beat, part, stand + p[1]));
						}
					}
				}
			}
		}
		assertTrue(off.isEmpty(), off.size() + " in the wall: " + off.subList(0, Math.min(8, off.size())));
	}

	@Test
	void ofHerNothingAboveTheWaistIsOnHisSideAndWhatIsInTheWallIsInTheOpening() {
		List<String> off = new ArrayList<>();
		for (int act = 0; act < HoleActs.ACTS; act++) {
			double stand = HoleActs.stand(act);
			for (int look = 0; look < Figure.count(); look++) {
				Figure figure = Figure.of(look);
				double origin = stand + HoleActs.apart(act, figure, Size.AVERAGE);
				for (float beat : new float[] {-1.25f, 0f, 1.25f}) {
					float[] p = DancerPose.joints(HoleActs.her(act), beat, figure);
					for (int part = 0; part < DancerRig.PARTS; part++) {
						for (int c = 0; c < 8; c++) {
							float[] b = HER_BOXES[part];
							double[] q = DancerRig.point(p, figure, part, (c & 1) == 0 ? b[0] : b[3], (c & 2) == 0 ? b[1] : b[4], (c & 4) == 0 ? b[2] : b[5]);
							double x = origin + q[1];
							String what = String.format("act %d look %d beat %.2f part %d at %.3f height %.2f across %.2f", act, look, beat, part, x, q[0], q[2]);
							boolean upper = part == DancerRig.CHEST || part == DancerRig.HEAD || part >= DancerRig.R_ARM && part <= DancerRig.L_FORE;
							boolean lower = part == DancerRig.HIPS || part >= DancerRig.R_LEG;
							if (upper && x < 0.0) {
								off.add("upper body before the wall: " + what);
							}
							if (x >= 0.0 && x <= HoleActs.THICK && !inOpening(q)) {
								off.add("in the solid of the wall: " + what);
							}
							if (!lower && x > HoleActs.THICK && (x > CLOSET_DEEP || Math.abs(q[2]) > CLOSET_HALF || q[0] > (x < 1.0 ? CELL_HIGH : CLOSET_HIGH) || q[0] < 0.02)) {
								off.add("out of the closed space: " + what);
							}
							if (lower && x > 0.0) {
								off.add("legs or hips past the wall: " + what);
							}
						}
					}
				}
			}
		}
		assertTrue(off.isEmpty(), off.size() + " wrong: " + off.subList(0, Math.min(8, off.size())));
	}

	@Test
	void theyRockOnTheOneBeatTheSameWay() {
		for (int act = 0; act < HoleActs.ACTS; act++) {
			double him = HoleActs.his(act, 1f, Size.AVERAGE)[1] - HoleActs.his(act, -1f, Size.AVERAGE)[1];
			for (int look = 0; look < Figure.count(); look++) {
				double her = HoleActs.hers(act, 1f, Figure.of(look))[1] - HoleActs.hers(act, -1f, Figure.of(look))[1];
				assertTrue(him * her > 0, "act " + act + " look " + look + " rock opposite ways: " + him + " " + her);
				assertTrue(Math.abs(him - her) < 0.04, "act " + act + " look " + look + " rock unequally: " + him + " " + her);
			}
		}
	}

	@Test
	void sheStandsOnTheFloorWithHerBackLevel() {
		for (int look = 0; look < Figure.count(); look++) {
			Figure figure = Figure.of(look);
			for (int her : new int[] {HoleActs.HER, HoleActs.ANAL_HER}) {
				for (float beat : BEATS) {
					float[] p = DancerPose.joints(her, beat, figure);
					assertEquals(0, DancerRig.lowest(p, figure), 0.03, "feet, look " + look + " pose " + her + " beat " + beat);
					double[] hips = DancerRig.point(p, figure, DancerRig.HIPS, 0, 0, 0);
					double[] head = DancerRig.point(p, figure, DancerRig.CHEST, 0, -6, 0);
					assertEquals(hips[0], head[0], 0.04, "her back is level, look " + look + " pose " + her);
				}
			}
		}
	}
}
