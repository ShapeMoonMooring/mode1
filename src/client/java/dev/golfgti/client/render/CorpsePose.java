package dev.golfgti.client.render;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * How a body's limbs hang while it is hauled. By the arm, that arm is stretched out over the head to whoever has
 * hold of it, the other trails, the head lolls back and the legs drag and flop. On a rope by the ankles the legs are
 * together and both arms trail out behind the head. Lifted into a boot, it is folded up.
 */
public final class CorpsePose {
	private static float amount;
	private static float phase;
	private static boolean byHand;
	private static float stow;

	private CorpsePose() {
	}

	/** Set by the body's renderer round the drawing of it; nothing else is posed. */
	static void begin(float hauled, float heave, boolean hand, float stowed) {
		amount = hauled;
		phase = heave;
		byHand = hand;
		stow = stowed;
	}

	static void end() {
		amount = 0f;
	}

	private static void ease(ModelPart part, float pitch, float yaw, float roll) {
		part.pitch = MathHelper.lerp(amount, part.pitch, pitch);
		part.yaw = MathHelper.lerp(amount, part.yaw, yaw);
		part.roll = MathHelper.lerp(amount, part.roll, roll);
	}

	/** Called once the model is posed by its own creature. */
	public static void apply(EntityModel<?> model) {
		if (amount <= 0f || !(model instanceof BipedEntityModel<?> biped)) {
			return;
		}
		float sway = MathHelper.sin(phase);
		float lag = MathHelper.sin(phase - 1.1f);
		if (stow > 0f) {
			// Knees up and arms in, to go through the opening
			float fold = MathHelper.clamp(stow * 1.6f, 0f, 1f);
			ease(biped.rightArm, -0.5f * fold, 0f, 0.1f);
			ease(biped.leftArm, -0.5f * fold, 0f, -0.1f);
			ease(biped.rightLeg, -1.3f * fold, 0f, 0.05f);
			ease(biped.leftLeg, -1.1f * fold, 0f, -0.05f);
			ease(biped.head, 0.5f * fold, 0f, 0f);
		} else if (byHand) {
			ease(biped.rightArm, -MathHelper.PI + 0.2f + 0.08f * sway, 0f, -0.12f);
			ease(biped.leftArm, -0.35f + 0.2f * lag, 0f, -0.45f);
			ease(biped.rightLeg, 0.1f * sway, 0.1f, 0.12f + 0.06f * lag);
			ease(biped.leftLeg, -0.1f * lag, -0.1f, -0.12f - 0.06f * sway);
			ease(biped.head, -0.55f + 0.12f * sway, 0.35f * MathHelper.sin(phase * 0.5f), 0f);
		} else {
			ease(biped.rightArm, -MathHelper.PI + 0.35f + 0.2f * sway, 0f, 0.4f + 0.12f * lag);
			ease(biped.leftArm, -MathHelper.PI + 0.35f + 0.2f * lag, 0f, -0.4f - 0.12f * sway);
			ease(biped.rightLeg, 0.05f * sway, 0f, 0.02f);
			ease(biped.leftLeg, 0.05f * sway, 0f, -0.02f);
			ease(biped.head, -0.3f + 0.25f * sway, 0.5f * MathHelper.sin(phase * 0.7f), 0f);
		}
		biped.hat.copyTransform(biped.head);
		if (model instanceof PlayerEntityModel<?> player) {
			player.rightSleeve.copyTransform(biped.rightArm);
			player.leftSleeve.copyTransform(biped.leftArm);
			player.rightPants.copyTransform(biped.rightLeg);
			player.leftPants.copyTransform(biped.leftLeg);
		}
	}
}
