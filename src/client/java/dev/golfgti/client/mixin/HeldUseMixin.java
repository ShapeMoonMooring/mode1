package dev.golfgti.client.mixin;

import dev.golfgti.client.render.UsePose;
import dev.golfgti.item.ChampagneItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What the player sees of binding a wound and of drinking: the bandage brought in front of the chest and wound
 * round by both hands, the bottle tipped further towards the mouth than the vanilla drink does.
 */
@Mixin(HeldItemRenderer.class)
public abstract class HeldUseMixin {
	@Shadow
	private void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, float equipProgress, float swingProgress, Arm arm) {
	}

	@Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/util/math/MatrixStack;push()V"))
	private void golfgti$bandage(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (!UsePose.bandaging(player) || player.getActiveHand() != hand) {
			return;
		}
		Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float side = arm == Arm.RIGHT ? 1f : -1f;
		float used = UsePose.progress(player, tickDelta) * item.getMaxUseTime(player);
		float in = MathHelper.clamp(used / 5f, 0f, 1f);
		in = in * in * (3f - 2f * in);
		float wind = (player.age + tickDelta) * 0.55f;
		// To the middle of the view and a little up, where it is wound round in a small circle
		matrices.translate(-0.4f * side * in + 0.03f * MathHelper.cos(wind) * in, 0.14f * in + 0.03f * MathHelper.sin(wind) * in, 0.1f * in);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 9f * MathHelper.sin(wind) * in));
		if (hand == Hand.MAIN_HAND && player.getStackInHand(Hand.OFF_HAND).isEmpty() && !player.isInvisible()) {
			// The other hand comes in from the other side and works against it
			matrices.push();
			matrices.translate(0.42f * side * in - 0.03f * MathHelper.cos(wind) * in, 0.12f * in - 0.03f * MathHelper.sin(wind) * in, 0.05f * in);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-side * 7f * MathHelper.sin(wind) * in));
			renderArmHoldingItem(matrices, vertexConsumers, light, 0f, 0f, arm.getOpposite());
			matrices.pop();
		}
	}

	@Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
	private void golfgti$tip(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (!(item.getItem() instanceof ChampagneItem) || !player.isUsingItem() || player.getActiveHand() != hand) {
			return;
		}
		Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float side = arm == Arm.RIGHT ? 1f : -1f;
		float p = UsePose.progress(player, tickDelta);
		float tip = MathHelper.clamp((p - 0.1f) / 0.25f, 0f, 1f) * MathHelper.clamp((1f - p) / 0.1f, 0f, 1f);
		tip = tip * tip * (3f - 2f * tip);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * 38f * tip));
	}
}
