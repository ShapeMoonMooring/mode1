package dev.golfgti.client.mixin;

import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.passive.VillagerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Two villagers the game has breeding are shown kissing (Couples), so the hearts it would put over them are left out. */
@Mixin(VillagerEntity.class)
public abstract class VillagerHeartsMixin {
	@Inject(method = "handleStatus", at = @At("HEAD"), cancellable = true)
	private void golfgti$noHearts(byte status, CallbackInfo ci) {
		if (status == EntityStatuses.ADD_VILLAGER_HEART_PARTICLES) {
			ci.cancel();
		}
	}
}
