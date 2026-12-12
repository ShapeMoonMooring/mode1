package dev.golfgti.client.render;

import dev.golfgti.combat.Trauma;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * How the badly hurt hold themselves. A two-legged creature that has lost a leg lies on its front and drags itself
 * along by its arms; one that a blow has brought down is on one knee with its head hanging.
 */
public final class PainPose {
	private PainPose() {
	}

	private static boolean crawls(LivingEntity entity) {
		return (Trauma.lost(entity) & Trauma.LEGS) != 0 && !entity.hasVehicle() && !entity.isSleeping();
	}

	private static boolean kneels(LivingEntity entity) {
		return (Trauma.state(entity) & Trauma.KNEEL) != 0 && !entity.hasVehicle();
	}

	/** Called with the creature's own turn already applied: lays it down or lowers it. */
	public static void transform(LivingEntity entity, EntityModel<?> model, MatrixStack matrices) {
		if (!(model instanceof BipedEntityModel<?>) || !entity.isAlive()) {
			return;
		}
		if (crawls(entity)) {
			// On its front, its middle where it stood
			matrices.translate(0f, 0.14f, 0.9f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f));
		} else if (kneels(entity)) {
			matrices.translate(0f, -0.56f, 0f);
		}
	}

	/** Called once the model is posed. */
	public static void pose(BipedEntityModel<?> model, LivingEntity entity, float limbAngle) {
		if (!entity.isAlive()) {
			return;
		}
		if (crawls(entity)) {
			float reach = MathHelper.cos(limbAngle * 0.6662f) * 0.4f;
			model.rightArm.pitch = -2.85f + reach;
			model.leftArm.pitch = -2.85f - reach;
			model.rightArm.roll = 0.15f;
			model.leftArm.roll = -0.15f;
			model.rightArm.yaw = 0f;
			model.leftArm.yaw = 0f;
			model.rightLeg.pitch = 0.05f;
			model.leftLeg.pitch = 0.05f;
			model.rightLeg.yaw = 0f;
			model.leftLeg.yaw = 0f;
			// It looks where it is going, not into the ground
			model.head.pitch = -1.15f;
			model.hat.pitch = model.head.pitch;
		} else if (kneels(entity)) {
			model.rightLeg.pitch = -1.35f;
			model.leftLeg.pitch = 1.35f;
			model.rightLeg.yaw = 0f;
			model.leftLeg.yaw = 0f;
			model.rightArm.pitch = -0.35f;
			model.leftArm.pitch = -0.2f;
			model.head.pitch = 0.6f;
			model.hat.pitch = model.head.pitch;
		}
	}
}
