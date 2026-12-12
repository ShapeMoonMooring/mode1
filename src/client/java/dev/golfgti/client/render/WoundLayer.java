package dev.golfgti.client.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.golfgti.GolfGti;
import dev.golfgti.combat.Trauma;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;

/**
 * Where a creature has been shot, on the creature: the parts of it that were hit are drawn once more with holes
 * and blood on them, and those that were laid open with torn flesh. It is the creature's own model that is drawn,
 * so the wounds are on whatever shape it has and move as it moves. Old wounds that healed leave scars, drawn first and fainter.
 */
public class WoundLayer<T extends LivingEntity, M extends EntityModel<T>> extends FeatureRenderer<T, M> {
	private static final Identifier SHOT = GolfGti.id("textures/entity/wound_shot.png");
	private static final Identifier OPEN = GolfGti.id("textures/entity/wound_open.png");
	private static final Identifier SCAR = GolfGti.id("textures/entity/wound_scar.png");
	private final List<ModelPart> unseen = new ArrayList<>();
	private final List<ModelPart> bare = new ArrayList<>();

	public WoundLayer(FeatureRendererContext<T, M> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, T entity, float limbAngle, float limbDistance, float tickDelta,
			float animationProgress, float headYaw, float headPitch) {
		int torn = Trauma.torn(entity);
		int scars = dev.golfgti.crime.Scars.scars(entity);
		if (torn == 0 && scars == 0 || entity.isInvisible()) {
			return;
		}
		int all = (1 << Trauma.TORN_BITS) - 1;
		draw(matrices, consumers, light, scars & all, SCAR);
		draw(matrices, consumers, light, torn & all, SHOT);
		draw(matrices, consumers, light, torn >> Trauma.TORN_BITS & all, OPEN);
	}

	/** Draws the model with only these of its parts to be seen, and leaves it as it was. */
	private void draw(MatrixStack matrices, VertexConsumerProvider consumers, int light, int wounded, Identifier texture) {
		if (wounded == 0) {
			return;
		}
		M model = getContextModel();
		for (Map.Entry<Integer, List<ModelPart>> entry : Dismember.parts(model).entrySet()) {
			int part = entry.getKey();
			if ((wounded & (part == 0 ? Trauma.TORSO : part)) != 0) {
				continue;
			}
			for (ModelPart hide : entry.getValue()) {
				if (part == 0) {
					// The trunk may hold the limbs: only its own boxes are left out
					if (!hide.hidden) {
						hide.hidden = true;
						this.bare.add(hide);
					}
				} else if (hide.visible) {
					hide.visible = false;
					this.unseen.add(hide);
				}
			}
		}
		// The small curves of a bare body have no place on a wound sheet, which has other things where theirs lie
		ModelPart[] curves = model instanceof CitizenModel citizen ? citizen.curves() : model instanceof DancerModel dancer ? dancer.curves() : new ModelPart[0];
		for (ModelPart curve : curves) {
			if (curve.visible) {
				curve.visible = false;
				this.unseen.add(curve);
			}
		}
		model.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(texture)), light, OverlayTexture.DEFAULT_UV);
		for (ModelPart part : this.unseen) {
			part.visible = true;
		}
		this.unseen.clear();
		for (ModelPart part : this.bare) {
			part.hidden = false;
		}
		this.bare.clear();
	}
}
