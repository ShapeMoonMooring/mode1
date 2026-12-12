package dev.golfgti.client.mixin;

import java.util.List;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game draws only the particle sheets in this list, so a sheet of the mod's own has to be added to it. */
@Mixin(ParticleManager.class)
public interface ParticleManagerAccessor {
	@Accessor("PARTICLE_TEXTURE_SHEETS")
	static List<ParticleTextureSheet> golfgti$getSheets() {
		throw new AssertionError();
	}

	@Mutable
	@Accessor("PARTICLE_TEXTURE_SHEETS")
	static void golfgti$setSheets(List<ParticleTextureSheet> sheets) {
		throw new AssertionError();
	}
}
