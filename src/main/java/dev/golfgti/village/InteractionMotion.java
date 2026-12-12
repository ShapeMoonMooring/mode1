package dev.golfgti.village;

import static dev.golfgti.village.FolkRig.*;

/** Secondary motion stays separate from the authored, shared pose cache. */
public final class InteractionMotion {
	private InteractionMotion() {
	}

	public record Sample(float breath, float tilt, float glance, float smile) {
	}

	public static Sample sample(int seed, int pose, float time) {
		int key = seed ^ pose * 0x45d9f3b;
		int style = Math.floorMod(key, 3);
		double t = time + Math.floorMod(key, 157);
		double phase = t * (0.125 + style * 0.013) + 0.22 * Math.sin(t * 0.037);
		float breath = (float) (Math.sin(phase) - 0.14 * Math.cos(2 * phase));
		float tilt = (float) (Math.sin(t * 0.061) * (0.025 + style * 0.015));
		float glance = (float) Math.max(0, Math.sin(t * 0.059) - 0.62) * 2.6f;
		float smile = (float) Math.max(0, Math.sin(t * 0.047 + style) - 0.55) * 2.2f;
		return new Sample(breath, tilt, glance, smile);
	}

	/** Snapshot the displayed pose, not the previous target, when a transition is interrupted. */
	public static final class Blend {
		private int state;
		private float since;
		private float[] from;
		private float[] last;

		public float[] apply(int next, float[] target, float now, float duration) {
			if (next != state) {
				state = next;
				since = now;
				from = last == null ? new float[target.length] : last;
			}
			float t = (now - since) / duration;
			float[] result = target.clone();
			if (from != null && t >= 0 && t < 1) {
				float amount = t * t * (3 - 2 * t);
				for (int i = 0; i < result.length; i++) {
					result[i] = from[i] + (target[i] - from[i]) * amount;
				}
			} else {
				from = null;
			}
			last = result;
			return result;
		}
	}

	public static void animate(float[] rig, int pose, Sample motion, float width, float yaw, float pitch, boolean free) {
		float breath = motion.breath() * (pose == Intimacy.ASLEEP ? 0.009f : 0.017f);
		rig[WAIST_P] += breath;
		rig[HEAD_P] -= breath * 0.7f;
		rig[HEAD_R] += motion.tilt();
		if (pose == Intimacy.ASLEEP) return;
		float focus = 0.58f - 0.36f * motion.glance();
		rig[HEAD_Y] += (yaw - rig[HEAD_Y]) * focus;
		rig[HEAD_P] += pitch * focus;
		if (!free) return;
		for (int side = 0; side < 2; side++) {
			if (pose == Intimacy.HAND_RIGHT + side) continue;
			float outward = (width - 1f) * 0.58f + breath * 0.6f;
			rig[arm(side, ROLL)] += side == 0 ? outward : -outward;
			rig[arm(side, BEND)] -= Math.abs(motion.tilt()) * 0.65f;
		}
	}

	/** Both hands aim at the same world height and a shared point halfway between the actors. */
	public static void joinHands(float[] rig, int side, float scale, float partnerScale, float beat) {
		double height = 0.95 * Math.max(scale, partnerScale);
		double forward = 0.14 + 0.035 * beat;
		double lateral = (side == 0 ? -0.5 : 0.5) * SceneFit.HANDS_APART;
		int a = arm(side, 0);
		float[] probe = rig.clone();
		double[] angles = FolkPose.newton(v -> {
			probe[a + PITCH] = (float) v[0];
			probe[a + BEND] = (float) v[1];
			probe[a + ROLL] = (float) v[2];
			double[] point = FolkPose.hand(probe, scale, side);
			return new double[]{point[0] - height, point[1] - forward, point[2] - lateral};
		}, new double[]{0.4, -1.3, rig[a + ROLL]});
		if (Math.abs(angles[0]) < 1.6 && angles[1] >= -2.6 && angles[1] <= 0 && Math.abs(angles[2]) < 1.3) {
			rig[a + PITCH] = (float) angles[0];
			rig[a + BEND] = (float) angles[1];
			rig[a + ROLL] = (float) angles[2];
		}
	}
}
