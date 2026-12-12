package dev.golfgti.mixin;

import com.mojang.datafixers.util.Either;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.structure.processor.RuleStructureProcessor;
import net.minecraft.structure.processor.StructureProcessorRule;
import net.minecraft.structure.rule.AlwaysTrueRuleTest;
import net.minecraft.structure.rule.BlockMatchRuleTest;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SinglePoolElement.class)
abstract class VillagePavingMixin {
	@Shadow @Final protected Either<Identifier, StructureTemplate> location;

	// Apply after vanilla's terrain rules so bridges and water crossings are left alone.
	@Unique
	private static final RuleStructureProcessor GOLFGTI_PAVING = new RuleStructureProcessor(List.of(
			new StructureProcessorRule(new BlockMatchRuleTest(Blocks.DIRT_PATH), AlwaysTrueRuleTest.INSTANCE, Blocks.STONE_BRICKS.getDefaultState()),
			new StructureProcessorRule(new BlockMatchRuleTest(Blocks.SMOOTH_SANDSTONE), AlwaysTrueRuleTest.INSTANCE, Blocks.CUT_SANDSTONE.getDefaultState())));

	@Inject(method = "createPlacementData", at = @At("RETURN"))
	private void golfgti$pave(CallbackInfoReturnable<StructurePlacementData> info) {
		Identifier id = location.left().orElse(null);
		if (id != null && id.getNamespace().equals("minecraft") && id.getPath().startsWith("village/") && id.getPath().contains("/streets/")) {
			info.getReturnValue().addProcessor(GOLFGTI_PAVING);
		}
	}
}
