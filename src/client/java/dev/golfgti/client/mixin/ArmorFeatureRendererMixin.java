package dev.golfgti.client.mixin;

import dev.golfgti.client.render.RiderPose;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A helmet is left off a figure that is looked out of, as its head is, and all of it off one undressed for a scene. */
@Mixin(ArmorFeatureRenderer.class)
public abstract class ArmorFeatureRendererMixin {
	@Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
	private void golfgti$noHelmet(MatrixStack matrices, VertexConsumerProvider vertexConsumers, LivingEntity entity, EquipmentSlot slot, int light,
			BipedEntityModel<?> model, CallbackInfo ci) {
		if (slot == EquipmentSlot.HEAD && RiderPose.seenFromWithin(entity) || dev.golfgti.village.Intimacy.undressed(entity)) {
			ci.cancel();
		}
	}
}
