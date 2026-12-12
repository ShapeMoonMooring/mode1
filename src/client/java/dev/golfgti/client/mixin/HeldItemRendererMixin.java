package dev.golfgti.client.mixin;

import dev.golfgti.client.Swordplay;
import dev.golfgti.combat.WeaponItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A weapon in the hand is brought up while the attack button is held, and leans the way it is swung. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Shadow
	private void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, float equipProgress, float swingProgress, net.minecraft.util.Arm arm) {
	}

	@Inject(method = "renderFirstPersonItem", cancellable = true, at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/util/math/MatrixStack;push()V"))
	private void golfgti$swing(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (hand == Hand.MAIN_HAND) {
			dev.golfgti.client.WeaponMotion.pose(matrices, player, item.getItem(), tickDelta, swingProgress, equipProgress);
		}
		if (dev.golfgti.client.render.KnucklesModel.worn(item)) {
			// Worn, not held: the hand itself is drawn, as when it is empty, and the brass is put on it there
			if (hand == Hand.MAIN_HAND && !player.isInvisible()) {
				Swordplay.pose(matrices, tickDelta);
				if (player.isUsingItem() && player.getActiveHand() == hand) {
					// The guard: the fist brought up in front of the face
					matrices.translate(-0.12f, 0.14f, 0.04f);
				}
				renderArmHoldingItem(matrices, vertexConsumers, light, equipProgress, swingProgress, player.getMainArm());
			}
			matrices.pop();
			ci.cancel();
		} else if (hand == Hand.MAIN_HAND && (item.getItem() instanceof WeaponItem || item.isEmpty())) {
			Swordplay.pose(matrices, tickDelta);
		} else if (hand == Hand.MAIN_HAND && item.getItem() instanceof dev.golfgti.combat.ShotgunItem) {
			dev.golfgti.client.Gunplay.pose(matrices, tickDelta, item);
		} else if (hand == Hand.MAIN_HAND && !item.isEmpty()) {
			dev.golfgti.client.render.ItemFx.pose(matrices, item, player, tickDelta);
		}
	}

	/** The hands go on a weapon where it is about to be drawn, after everything that moves it. */
	@Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
	private void golfgti$hands(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (hand == Hand.MAIN_HAND) {
			dev.golfgti.client.render.Hands.draw(player, item, matrices, vertexConsumers, light, tickDelta);
		}
	}
}
