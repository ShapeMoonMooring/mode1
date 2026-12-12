package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.WeaponItem;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;

/**
 * Brass knuckles are not held but worn: whoever has them in a hand is drawn with that hand bare and closed and the
 * brass on it, a band round the fist and four studs along the knuckles. Seen from outside this is a layer on the
 * figure; seen from within it is put on the arm the game draws for an empty hand.
 */
public class KnucklesModel extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	private static final Identifier BRASS = GolfGti.id("textures/entity/brass_knuckles.png");
	private static final Identifier BLOODY = GolfGti.id("textures/entity/brass_knuckles_bloody.png");
	// Built on a right arm four wide (x -3 to 1, the hand at y 10): the knuckles are along its outer edge
	private static final ModelPart RIGHT = build(false);
	private static final ModelPart LEFT = build(true);

	public KnucklesModel(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	private static ModelPart build(boolean left) {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		ModelPartBuilder brass = ModelPartBuilder.create().uv(0, 0)
				.cuboid(-3.45f, 7.3f, -2.45f, 0.45f, 2.3f, 4.9f)
				.cuboid(1f, 7.3f, -2.45f, 0.45f, 2.3f, 4.9f)
				.cuboid(-3f, 7.3f, -2.45f, 4f, 2.3f, 0.45f)
				.cuboid(-3f, 7.3f, 2f, 4f, 2.3f, 0.45f);
		for (int stud = 0; stud < 4; stud++) {
			brass.cuboid(-3.75f, 8.9f, -2.3f + stud * 1.23f, 1.2f, 1.6f, 0.9f);
		}
		root.addChild("brass", brass, ModelTransform.NONE);
		ModelPart built = TexturedModelData.of(data, 16, 16).createModel().getChild("brass");
		if (left) {
			// The other hand is the same thing in a mirror, on an arm that lies two further out
			built.xScale = -1f;
		}
		return built;
	}

	public static boolean worn(ItemStack stack) {
		return stack.getItem() instanceof WeaponItem weapon && weapon.kind == WeaponItem.Kind.BRASS_KNUCKLES;
	}

	private static ItemStack in(AbstractClientPlayerEntity player, Arm arm) {
		return player.getMainArm() == arm ? player.getMainHandStack() : player.getOffHandStack();
	}

	/** The brass on one arm, drawn where that arm is. */
	public static void onArm(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, ModelPart arm, Arm side) {
		ItemStack stack = in(player, side);
		if (!worn(stack) || player.isInvisible()) {
			return;
		}
		matrices.push();
		arm.rotate(matrices);
		if (player.getSkinTextures().model() == SkinTextures.Model.SLIM) {
			// A slim arm is three wide, and what it lacks it lacks on the outside
			matrices.translate(side == Arm.RIGHT ? 0.5f / 16f : -0.5f / 16f, 0f, 0f);
		}
		(side == Arm.RIGHT ? RIGHT : LEFT).render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WeaponItem.bloody(stack) ? BLOODY : BRASS)), light, OverlayTexture.DEFAULT_UV);
		matrices.pop();
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
			float tickDelta, float animationProgress, float headYaw, float headPitch) {
		onArm(matrices, consumers, light, player, getContextModel().rightArm, Arm.RIGHT);
		onArm(matrices, consumers, light, player, getContextModel().leftArm, Arm.LEFT);
	}
}
