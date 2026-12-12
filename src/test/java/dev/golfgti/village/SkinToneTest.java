package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkinToneTest {
	@Test
	void eachToneIsItsOwnNearest() {
		for (int i = 0; i < SkinTone.TONES.length; i++) {
			assertEquals(i, SkinTone.nearest(SkinTone.TONES[i]));
			for (float c : SkinTone.tint(i, SkinTone.TONES[i])) {
				assertEquals(1f, c, 1e-6);
			}
		}
	}

	@Test
	void aFaceIsReadWithoutItsHairAndEyes() {
		int[][] face = new int[64][];
		for (int i = 0; i < 64; i++) {
			face[i] = i < 8 ? new int[] {40, 30, 20} : i > 60 ? new int[] {20, 20, 30} : new int[] {228, 184, 148};
		}
		int[] tone = SkinTone.face(face);
		assertEquals(228, tone[0]);
		assertEquals(2, SkinTone.nearest(tone));
	}

	@Test
	void aTintOnlyDarkensAndOnlyALittle() {
		float[] tint = SkinTone.tint(2, new int[] {190, 150, 120});
		for (float c : tint) {
			assertTrue(c >= 0.88f - 1e-6 && c <= 1f);
		}
	}

	@Test
	void theGeneratedBodiesAreThereForEveryTone() {
		for (int i = 0; i < SkinTone.TONES.length; i++) {
			for (String sex : new String[] {"man", "woman"}) {
				assertTrue(SkinToneTest.class.getResource("/assets/golfgti/textures/entity/citizen/player_" + sex + "_" + i + ".png") != null, sex + " " + i);
			}
		}
	}
}
