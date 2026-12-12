package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class InteractionMotionTest {
	@Test
	void armsMeetAcrossHeightBuildAndBreathingDifferences() {
		for (float left : new float[]{0.81f, 0.91f, 1f}) {
			for (float right : new float[]{0.81f, 0.94f, 1f}) {
				for (float beat : new float[]{-1, 0, 1}) {
					double[] a = hand(0, left, right, beat);
					double[] b = hand(1, right, left, beat);
					assertEquals(a[0], b[0], 0.002);
					assertEquals(a[1], b[1], 0.002);
					assertEquals(SceneFit.HANDS_APART, b[2] - a[2], 0.002);
				}
			}
		}
	}

	private double[] hand(int side, float scale, float other, float beat) {
		int pose = Intimacy.HAND_RIGHT + side;
		float[] rig = FolkPose.rig(pose, beat, scale);
		InteractionMotion.animate(rig, pose, InteractionMotion.sample(side, pose, 40), side == 0 ? 0.93f : 1.07f, 0, 0, true);
		InteractionMotion.joinHands(rig, side, scale, other, beat);
		return FolkPose.hand(rig, scale, side);
	}

	@Test
	void interruptedBlendsContinueFromLastFrame() {
		var blend = new InteractionMotion.Blend();
		float[] target = {1, 2};
		blend.apply(1, target, 0, 10);
		float[] middle = blend.apply(1, target, 5, 10);
		assertArrayEquals(new float[]{0.5f, 1}, middle);
		assertArrayEquals(middle, blend.apply(2, new float[]{3, 4}, 5, 10));
		assertArrayEquals(target, blend.apply(2, target, 15, 10));
	}

	@Test
	void stylesAreRepeatableAndDistinct() {
		var a = InteractionMotion.sample(5, 2, 7);
		assertEquals(a, InteractionMotion.sample(5, 2, 7));
		assertNotEquals(a, InteractionMotion.sample(6, 2, 7));
		assertNotEquals(a, InteractionMotion.sample(5, 3, 7));
	}
}
