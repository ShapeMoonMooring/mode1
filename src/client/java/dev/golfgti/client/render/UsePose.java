package dev.golfgti.client.render;

import dev.golfgti.combat.DressingItem;
import dev.golfgti.item.ChampagneItem;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;

/**
 * How a creature holds itself while it binds a wound or drinks from a bottle: both hands at the work, winding a
 * bandage round, or the bottle brought up to the lips with the head going back.
 */
public final class UsePose {
	private UsePose() {
	}

	public static boolean bandaging(LivingEntity entity) {
		return entity.isUsingItem() && entity.getActiveItem().getItem() instanceof DressingItem dressing && !dressing.tourniquet;
	}

	public static boolean drinking(LivingEntity entity) {
		return entity.isUsingItem() && entity.getActiveItem().getItem() instanceof ChampagneItem;
	}

	/** How far into the use a creature is, 0 to 1. */
	public static float progress(LivingEntity entity, float tickDelta) {
		int max = entity.getActiveItem().getMaxUseTime(entity);
		return max <= 0 ? 0f : MathHelper.clamp((entity.getItemUseTime() + tickDelta) / max, 0f, 1f);
	}

	/** Called once the model is posed. */
	public static void pose(BipedEntityModel<?> model, LivingEntity entity, float age) {
		boolean bandage = bandaging(entity);
		if (!entity.isAlive() || !(bandage || drinking(entity))) {
			return;
		}
		Arm arm = entity.getActiveHand() == Hand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
		ModelPart used = arm == Arm.RIGHT ? model.rightArm : model.leftArm;
		ModelPart other = arm == Arm.RIGHT ? model.leftArm : model.rightArm;
		// The way an arm held out in front turns in: the right one by a negative yaw, the left by a positive
		float in = arm == Arm.RIGHT ? -1f : 1f;
		float frac = age - MathHelper.floor(age);
		float p = progress(entity, frac);
		int max = entity.getActiveItem().getMaxUseTime(entity);
		float usedTicks = p * max;
		float raise = ease(usedTicks / 5f);
		if (bandage) {
			float w = age * 0.55f;
			used.pitch = lerp(used.pitch, -0.95f + 0.14f * MathHelper.cos(w), raise);
			used.yaw = lerp(used.yaw, in * (0.55f + 0.18f * MathHelper.sin(w)), raise);
			used.roll = lerp(used.roll, 0f, raise);
			// The other hand passes the bandage round, a half turn behind
			other.pitch = lerp(other.pitch, -0.9f - 0.14f * MathHelper.cos(w), raise);
			other.yaw = lerp(other.yaw, -in * (0.5f + 0.18f * MathHelper.sin(w + MathHelper.PI)), raise);
			other.roll = lerp(other.roll, 0f, raise);
			model.head.pitch = lerp(model.head.pitch, model.head.pitch + 0.35f, raise);
		} else {
			// Up to the lips in the first moments, down again at the end; the head goes back while it is tipped
			float lower = ease((max - usedTicks) / 4f);
			float up = raise * lower;
			float gulp = 0.05f * MathHelper.sin(age * 0.9f) * ease((usedTicks - 10f) / 4f);
			used.pitch = lerp(used.pitch, -1.8f + gulp, up);
			used.yaw = lerp(used.yaw, in * 0.62f, up);
			used.roll = lerp(used.roll, 0f, up);
			model.head.pitch = lerp(model.head.pitch, model.head.pitch - 0.42f, up * ease((usedTicks - 5f) / 6f));
		}
		model.hat.copyTransform(model.head);
	}

	private static float ease(float x) {
		float t = MathHelper.clamp(x, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	private static float lerp(float from, float to, float by) {
		return from + (to - from) * by;
	}
}
