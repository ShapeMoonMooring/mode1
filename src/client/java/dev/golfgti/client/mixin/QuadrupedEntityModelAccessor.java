package dev.golfgti.client.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.QuadrupedEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The head, body and legs of a four-legged creature, for drawing a body that has lost some of them. */
@Mixin(QuadrupedEntityModel.class)
public interface QuadrupedEntityModelAccessor {
	@Accessor("head")
	ModelPart golfgti$head();

	@Accessor("body")
	ModelPart golfgti$body();

	@Accessor("rightHindLeg")
	ModelPart golfgti$rightHindLeg();

	@Accessor("leftHindLeg")
	ModelPart golfgti$leftHindLeg();

	@Accessor("rightFrontLeg")
	ModelPart golfgti$rightFrontLeg();

	@Accessor("leftFrontLeg")
	ModelPart golfgti$leftFrontLeg();
}
