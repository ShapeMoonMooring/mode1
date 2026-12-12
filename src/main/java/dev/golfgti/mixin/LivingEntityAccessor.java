package dev.golfgti.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a creature remembers of having been hurt, which is what a villager takes fright by. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Accessor("lastDamageSource")
	void golfgti$setLastDamageSource(DamageSource source);

	@Accessor("lastDamageTime")
	void golfgti$setLastDamageTime(long time);
}
