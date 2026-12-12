package dev.golfgti.mixin;

import dev.golfgti.combat.Trauma;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A creature on its knee, reeling, running from the fight or without a sound arm does not strike. */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin {
	@Inject(method = "tryAttack", at = @At("HEAD"), cancellable = true)
	private void golfgti$inNoStateToStrike(Entity target, CallbackInfoReturnable<Boolean> cir) {
		if (Trauma.cannotStrike((MobEntity) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
