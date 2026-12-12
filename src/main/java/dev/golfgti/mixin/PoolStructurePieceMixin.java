package dev.golfgti.mixin;

import dev.golfgti.village.Village;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.pool.StructurePoolElement;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Digs the cellar of a village building under it. The cellar cannot be part of the building's own template:
 * a house whose box goes below the street is never given a plot.
 */
@Mixin(PoolStructurePiece.class)
abstract class PoolStructurePieceMixin {
	@Shadow
	@Final
	protected StructurePoolElement poolElement;
	@Shadow
	protected BlockPos pos;
	@Shadow
	@Final
	protected BlockRotation rotation;

	@Inject(method = "generate(Lnet/minecraft/world/StructureWorldAccess;Lnet/minecraft/world/gen/StructureAccessor;Lnet/minecraft/world/gen/chunk/ChunkGenerator;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/BlockBox;Lnet/minecraft/util/math/BlockPos;Z)V",
			at = @At("TAIL"))
	private void golfgti$cellar(StructureWorldAccess world, StructureAccessor structureAccessor, ChunkGenerator chunkGenerator, Random random,
			BlockBox boundingBox, BlockPos pivot, boolean keepJigsaws, CallbackInfo info) {
		Village.digCellar(world, this.poolElement, this.pos, this.rotation, boundingBox, random);
	}
}
