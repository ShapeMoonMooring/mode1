package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import dev.golfgti.village.Body;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;

/**
 * Body hair and the marks of age, drawn over a bare body as sheets of their own on the same layout as its skin
 * (tools/gen_citizens.py): how much hair there is, and how old the body looks, are then a matter of which sheet and which tint.
 */
public final class BodyDetail {
	private static final Identifier[] HAIR_MAN = hairs("man", 3);
	private static final Identifier AGE_MAN = GolfGti.id("textures/entity/citizen/age_man.png");
	private static final int[] BROWN = {66, 46, 34}, GREY = {158, 156, 152};

	/** Draws the model once with the sheet and the colour it is given. */
	public interface Pass {
		void draw(VertexConsumer buffer, int color);
	}

	private BodyDetail() {
	}

	private static Identifier[] hairs(String sex, int levels) {
		Identifier[] all = new Identifier[levels + 1];
		for (int i = 1; i <= levels; i++) {
			all[i] = GolfGti.id("textures/entity/citizen/hair_" + sex + "_" + i + ".png");
		}
		return all;
	}

	/** The colour of body hair: dark, going grey with the years. */
	static int hairColor(Body figure) {
		float grey = figure.age() == Body.OLDER ? 0.75f : figure.age() == Body.MATURE ? 0.3f : 0f;
		int r = Math.round(BROWN[0] + (GREY[0] - BROWN[0]) * grey);
		int g = Math.round(BROWN[1] + (GREY[1] - BROWN[1]) * grey);
		int b = Math.round(BROWN[2] + (GREY[2] - BROWN[2]) * grey);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** Draws the hair and the age of a bare grown body, if it has any; the caller has made sure it is one. */
	public static void draw(VertexConsumerProvider consumers, Body figure, boolean female, Pass pass) {
		// A woman's bare sheet has her own hair and age painted in, as before
		if (!Body.rounded(female)) {
			return;
		}
		Identifier[] hair = HAIR_MAN;
		if (figure.hair() > 0 && figure.hair() < hair.length) {
			pass.draw(consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(hair[figure.hair()])), hairColor(figure));
		}
		if (figure.age() >= Body.MATURE) {
			int alpha = figure.age() == Body.OLDER ? 255 : 110;
			pass.draw(consumers.getBuffer(RenderLayer.getEntityTranslucent(AGE_MAN)), alpha << 24 | 0xFFFFFF);
		}
	}
}
