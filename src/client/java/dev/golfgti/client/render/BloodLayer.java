package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;

/**
 * The blood on someone who has been drawing it, laid over their own skin: on the hands from the first blow, then up
 * the arms and across the body and the face as there is more of it.
 */
public class BloodLayer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	private static final Identifier HANDS = GolfGti.id("textures/entity/blood_hands.png");
	private static final Identifier BODY = GolfGti.id("textures/entity/blood_body.png");

	public BloodLayer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	/** How strongly the hands and the rest are marked at this much blood (0 to 100), each 0 to 1. */
	public static float hands(int blood) {
		return MathHelper.clamp(blood / 20f, 0f, 1f);
	}

	public static float body(int blood) {
		return MathHelper.clamp((blood - 15) / 55f, 0f, 1f);
	}

	private static int tint(float strength) {
		return ColorHelper.Argb.getArgb((int) (strength * 255f), 255, 255, 255);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
			float tickDelta, float animationProgress, float headYaw, float headPitch) {
		int blood = Trauma.bloody(player);
		if (blood <= 0 || player.isInvisible()) {
			return;
		}
		getContextModel().render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(HANDS)), light, OverlayTexture.DEFAULT_UV, tint(hands(blood)));
		float body = body(blood);
		if (body > 0f) {
			getContextModel().render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(BODY)), light, OverlayTexture.DEFAULT_UV, tint(body));
		}
	}

	/** The arm that is seen from within, drawn once more with what is on it. */
	public static void arm(MatrixStack matrices, VertexConsumerProvider consumers, int light, AbstractClientPlayerEntity player, ModelPart arm, ModelPart sleeve) {
		int blood = Trauma.bloody(player);
		if (blood <= 0) {
			return;
		}
		arm.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(HANDS)), light, OverlayTexture.DEFAULT_UV, tint(hands(blood)));
		sleeve.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(HANDS)), light, OverlayTexture.DEFAULT_UV, tint(hands(blood)));
		float body = body(blood);
		if (body > 0f) {
			arm.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(BODY)), light, OverlayTexture.DEFAULT_UV, tint(body));
			sleeve.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(BODY)), light, OverlayTexture.DEFAULT_UV, tint(body));
		}
	}
}
