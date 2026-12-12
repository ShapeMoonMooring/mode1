package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.village.FolkPose;
import dev.golfgti.village.Body;
import dev.golfgti.village.BodyChoice;
import dev.golfgti.village.Intimacy;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * A player undressed for a scene: its own head on a bare body, a man's or a woman's as its part in the scene has
 * it. The body is a villager's, jointed as theirs is and put in the same poses, drawn where the player's own, which
 * is hidden meanwhile, would have been.
 */
public class BarePlayerLayer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	/** The body in each of the tones it is generated in, for a man and for a woman: the one nearest the player's own skin. */
	private static final Identifier[] MAN = bodies("man"), WOMAN = bodies("woman");
	private static final CitizenModel.Look MAN_LOOK = new CitizenModel.Look("man_0", false, false, 0, 1f, 0.98f);
	private static final CitizenModel.Look WOMAN_LOOK = new CitizenModel.Look("woman_0", true, false, 0, 1.12f, 1.06f);

	private final CitizenModel body;

	public BarePlayerLayer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
		this.body = new CitizenModel(CitizenModel.data().createModel());
	}

	private static Identifier[] bodies(String sex) {
		Identifier[] all = new Identifier[dev.golfgti.village.SkinTone.TONES.length];
		for (int i = 0; i < all.length; i++) {
			all[i] = GolfGti.id("textures/entity/citizen/player_" + sex + "_" + i + ".png");
		}
		return all;
	}

	/** Whether this player's own body and clothes are left undrawn, this layer standing in for them. */
	public static boolean shown(AbstractClientPlayerEntity player) {
		return Intimacy.undressed(player) && !player.isInvisible() && !player.isSpectator();
	}

	/** Whether this player is making water: his sex is drawn held out, over his clothes and nothing else of the bare body. */
	public static boolean exposed(AbstractClientPlayerEntity player) {
		return dev.golfgti.village.Relief.going(player) && !player.isInvisible() && !player.isSpectator() && !player.isSneaking();
	}

	/** The tone the player chose, or else the one nearest their own skin. */
	private static PlayerTone.Match tone(AbstractClientPlayerEntity player, Body.Options choice) {
		return choice.tone() > 0 ? new PlayerTone.Match(choice.tone() - 1, 0xFFFFFFFF) : PlayerTone.of(player.getSkinTextures().texture());
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, AbstractClientPlayerEntity player, float limbAngle, float limbDistance,
			float tickDelta, float animationProgress, float headYaw, float headPitch) {
		if (!shown(player)) {
			if (exposed(player)) {
				this.body.put(dev.golfgti.village.FolkRig.stand());
				Body.Options choice = BodyChoice.of(player);
				this.body.show(MAN_LOOK, true, true, dev.golfgti.village.FolkActs.HELD, 0f, choice.size(dev.golfgti.village.Size.of(player)), BodyChoice.body(player, true));
				PlayerTone.Match shade = tone(player, choice);
				VertexConsumer skin = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(MAN[shade.tone()]));
				this.body.drawSex(matrices, skin, light, OverlayTexture.DEFAULT_UV, shade.color());
			}
			return;
		}
		boolean man = Intimacy.man(player);
		Body.Options choice = BodyChoice.of(player);
		Body figure = BodyChoice.body(player, man);
		float[] rig = LovePose.rig(player, FolkPose.MAN, animationProgress);
		this.body.put(rig);
		this.body.show(man ? MAN_LOOK : WOMAN_LOOK, true, true, Intimacy.sexTurn(player), CitizenModel.parted(rig),
				man ? choice.size(dev.golfgti.village.Size.of(player)) : dev.golfgti.village.Size.AVERAGE, figure);
		this.body.soft(SoftBody.at(player, animationProgress, limbAngle, limbDistance, Intimacy.roused(player)), figure, !man);
		PlayerTone.Match tone = tone(player, choice);
		VertexConsumer buffer = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull((man ? MAN : WOMAN)[tone.tone()]));
		this.body.drawBody(matrices, buffer, light, OverlayTexture.DEFAULT_UV, tone.color());
		BodyDetail.draw(vertexConsumers, figure, !man, (pass, color) -> this.body.drawBody(matrices, pass, light, OverlayTexture.DEFAULT_UV, color));
	}
}
