package dev.golfgti.client.mixin;

import dev.golfgti.client.render.RiderPose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Draws the player's own figure in first person aboard a vehicle, so that the hands on the controls are seen. */
@Mixin(WorldRenderer.class)
public abstract class OwnFigureMixin {
	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;isThirdPerson()Z"))
	private boolean golfgti$drawOwnFigure(Camera camera) {
		return camera.isThirdPerson() || RiderPose.seenFromWithin(MinecraftClient.getInstance().getCameraEntity());
	}
}
