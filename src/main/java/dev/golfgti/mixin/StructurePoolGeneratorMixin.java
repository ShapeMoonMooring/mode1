package dev.golfgti.mixin;

import dev.golfgti.village.Village;
import java.util.List;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.pool.StructurePool;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Gives a village one car shop and one garage: each is tried first until it fits somewhere, and never again after. */
@Mixin(targets = "net.minecraft.structure.pool.StructurePoolBasedGenerator$StructurePoolGenerator")
abstract class StructurePoolGeneratorMixin {
	@Shadow
	@Final
	private List<? super PoolStructurePiece> children;

	@Redirect(method = "generatePiece", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/structure/pool/StructurePool;getElementIndicesInRandomOrder(Lnet/minecraft/util/math/random/Random;)Ljava/util/List;"))
	private List<StructurePoolElement> golfgti$buildingsFirst(StructurePool pool, Random random) {
		return Village.buildingsFirst(pool.getElementIndicesInRandomOrder(random), children);
	}
}
