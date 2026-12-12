package dev.golfgti.client.mixin;

import dev.golfgti.client.render.UsePose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Binding a wound and drinking from a bottle are shown on the arms. */
@Mixin(BipedEntityModel.class)
public abstract class BipedUseMixin {
	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void golfgti$use(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
		dev.golfgti.client.AccessoryMotion.pose((BipedEntityModel<?>) (Object) this, entity, animationProgress);
		UsePose.pose((BipedEntityModel<?>) (Object) this, entity, animationProgress);
	}
}
