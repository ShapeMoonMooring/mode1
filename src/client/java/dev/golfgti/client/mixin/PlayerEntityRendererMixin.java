package dev.golfgti.client.mixin;

import dev.golfgti.client.render.BloodLayer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player's own hand, seen from within, has on it what the rest of the figure has. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
	@Inject(method = "renderArm", at = @At("TAIL"))
	private void golfgti$bloodOnTheHand(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve,
			CallbackInfo ci) {
		BloodLayer.arm(matrices, vertexConsumers, light, player, arm, sleeve);
		PlayerEntityRenderer self = (PlayerEntityRenderer) (Object) this;
		dev.golfgti.client.render.KnucklesModel.onArm(matrices, vertexConsumers, light, player, arm, arm == self.getModel().rightArm ? net.minecraft.util.Arm.RIGHT : net.minecraft.util.Arm.LEFT);
	}

	/** A player undressed for a scene has a bare body drawn in place of its own, which is left out with what is worn over it. */
	@Inject(method = "setModelPose", at = @At("TAIL"))
	private void golfgti$bare(AbstractClientPlayerEntity player, CallbackInfo ci) {
		if (!dev.golfgti.client.render.BarePlayerLayer.shown(player)) {
			return;
		}
		net.minecraft.client.render.entity.model.PlayerEntityModel<AbstractClientPlayerEntity> model = ((PlayerEntityRenderer) (Object) this).getModel();
		for (ModelPart part : new ModelPart[] {model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg,
				model.jacket, model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants}) {
			part.visible = false;
		}
	}
}
