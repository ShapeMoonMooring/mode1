package dev.golfgti.client.mixin;

import dev.golfgti.client.render.RiderPose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sits those aboard a vehicle at its controls instead of in the pose of a rider on horseback. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void golfgti$reset(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
		RiderPose.reset((BipedEntityModel<?>) (Object) this);
	}

	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void golfgti$sitInCar(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
		RiderPose.apply((BipedEntityModel<?>) (Object) this, entity, animationProgress);
		dev.golfgti.client.render.PainPose.pose((BipedEntityModel<?>) (Object) this, entity, limbAngle);
		dev.golfgti.client.WeaponMotion.pose((BipedEntityModel<?>) (Object) this, entity, animationProgress);
		dev.golfgti.client.Gunplay.pose((BipedEntityModel<?>) (Object) this, entity);
		dev.golfgti.client.render.LovePose.pose((BipedEntityModel<?>) (Object) this, entity, animationProgress);
	}
}
