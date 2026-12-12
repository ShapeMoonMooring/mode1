package dev.golfgti.client.mixin;

import dev.golfgti.client.render.Dismember;
import dev.golfgti.client.render.Ragdoll;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A body is drawn by its creature's own renderer; here the parts it has lost are left out of the posed model, and
 * whoever a vehicle has thrown is turned over and laid down.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	private static final String RENDER = "render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V";

	@Inject(method = RENDER, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V"))
	private void golfgti$sever(LivingEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		dev.golfgti.client.render.CorpsePose.apply(((LivingEntityRenderer<?, ?>) (Object) this).getModel());
		Dismember.apply(((LivingEntityRenderer<?, ?>) (Object) this).getModel(), dev.golfgti.combat.Trauma.lost(entity));
	}

	@Inject(method = "setupTransforms", at = @At("TAIL"))
	private void golfgti$thrown(LivingEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, float scale, CallbackInfo ci) {
		Ragdoll.pose(entity, matrices, tickDelta);
		dev.golfgti.client.render.PainPose.transform(entity, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), matrices);
		dev.golfgti.client.render.LovePose.transform(entity, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), matrices, bodyYaw, tickDelta);
	}

	@Inject(method = RENDER, at = @At("RETURN"))
	private void golfgti$makeWhole(LivingEntity entity, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		Dismember.restore();
	}
}
