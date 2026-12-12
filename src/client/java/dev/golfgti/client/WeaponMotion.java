package dev.golfgti.client;

import dev.golfgti.combat.DynamiteItem;
import dev.golfgti.combat.Molotov;
import dev.golfgti.combat.MolotovItem;
import dev.golfgti.combat.ShotgunItem;
import dev.golfgti.combat.WeaponItem;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Additive first-person arcs, applied before the hand and item split into separate draws. */
public final class WeaponMotion {
	private WeaponMotion() {
	}

	static float ease(float t) {
		t = MathHelper.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	static float pulse(float t, float start, float peak, float end) {
		return t < peak ? ease((t - start) / (peak - start)) : 1f - ease((t - peak) / (end - peak));
	}

	public static void pose(BipedEntityModel<?> model, LivingEntity entity, float age) {
		if (!entity.isAlive() || entity.isSleeping() || entity.hasVehicle()) {
			return;
		}
		Item item = entity.getMainHandStack().getItem();
		boolean right = entity.getMainArm() == Arm.RIGHT;
		ModelPart arm = right ? model.rightArm : model.leftArm;
		float side = right ? 1f : -1f;
		if (item instanceof WeaponItem weapon && entity.preferredHand == Hand.MAIN_HAND) {
			float swing = model.handSwingProgress;
			float lift = pulse(swing, 0f, 0.16f, 0.37f);
			float follow = pulse(swing, 0.18f, 0.52f, 1f);
			switch (weapon.kind) {
				case MACHETE -> arm.roll += side * (0.4f * lift - 0.55f * follow);
				case FIRE_AXE -> {
					arm.pitch += 0.32f * follow - 0.4f * lift;
					arm.roll -= side * 0.28f * follow;
				}
				case SLEDGEHAMMER -> arm.pitch += 0.5f * follow - 0.6f * lift;
				case BRASS_KNUCKLES -> arm.pitch -= pulse(swing, 0f, 0.33f, 0.8f) * 0.45f;
				default -> { }
			}
		} else if ((item instanceof DynamiteItem || item instanceof MolotovItem)
				&& entity.isUsingItem() && entity.getActiveHand() == Hand.MAIN_HAND) {
			float draw = ease((entity.getItemUseTime() + age - entity.age) / (item instanceof MolotovItem ? Molotov.CHARGE_TICKS : 8f));
			arm.pitch = MathHelper.lerp(draw, arm.pitch, -2.4f + 0.04f * MathHelper.sin(age * 0.36f));
			arm.roll += side * 0.42f * draw;
		}
	}

	public static void pose(MatrixStack m, AbstractClientPlayerEntity player, Item item, float tickDelta, float swing, float equip) {
		boolean bottle = item instanceof MolotovItem;
		boolean thrown = bottle || item instanceof DynamiteItem;
		boolean gun = item instanceof ShotgunItem;
		if (!thrown && !gun && !(item instanceof WeaponItem)) {
			return;
		}
		float side = player.getMainArm() == Arm.RIGHT ? 1f : -1f;
		float age = player.age + tickDelta;
		float rest = (1f - equip) * (gun ? 1f - Gunplay.aimed(tickDelta) : 1f - MathHelper.sin(swing * MathHelper.PI));
		float breath = MathHelper.sin(age * 0.093f) * rest;
		float sway = MathHelper.sin(age * 0.065f) * rest;
		float pitch = 0.5f * breath;
		float roll = 0.65f * sway - 14f * pulse(equip, 0f, 0.55f, 1f);
		float yaw = 0f;
		m.translate(side * 0.006f * sway, 0.008f * breath, 0f);

		if (item instanceof WeaponItem weapon) {
			float wind = pulse(swing, 0f, 0.17f, 0.38f);
			float sweep = pulse(swing, 0.16f, 0.47f, 0.91f);
			float settle = pulse(swing, 0.6f, 0.83f, 1f);
			switch (weapon.kind) {
				case MACHETE -> {
					roll += 15f * wind - 28f * sweep + 5f * settle;
					yaw = -12f * wind + 17f * sweep;
				}
				case FIRE_AXE -> {
					roll += 12f * wind - 17f * sweep;
					pitch += 17f * wind - 22f * sweep + 4f * settle;
				}
				case SLEDGEHAMMER -> {
					float weight = pulse(swing, 0.22f, 0.54f, 1f);
					pitch += 21f * wind - 24f * weight;
					m.translate(0f, 0.045f * wind - 0.075f * weight, 0.035f * settle);
				}
				case BRASS_KNUCKLES -> {
					float jab = pulse(swing, 0.1f, 0.34f, 0.72f);
					m.translate(-side * 0.05f * jab, 0.025f * jab, -0.14f * jab + 0.04f * settle);
					roll -= 14f * jab;
				}
				default -> { }
			}
		} else if (thrown) {
			float held = player.isUsingItem() && player.getActiveHand() == Hand.MAIN_HAND && player.getActiveItem().isOf(item)
					? player.getItemUseTime() + tickDelta : 0f;
			float draw = ease(held / (bottle ? Molotov.CHARGE_TICKS : 8f));
			float arc = pulse(swing, 0f, 0.35f, 1f);
			pitch += (bottle ? 14f : 21f) * draw - 18f * arc;
			roll += (bottle ? -10f : 13f) * draw + 2f * MathHelper.sin(age * 0.36f) * draw;
			m.translate(side * 0.04f * draw, 0.06f * draw, 0.09f * draw - 0.1f * arc);
		}

		m.translate(side * 0.56f, -0.52f, -0.72f);
		m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * roll));
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * yaw));
		m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
		m.translate(-side * 0.56f, 0.52f, 0.72f);
	}
}
