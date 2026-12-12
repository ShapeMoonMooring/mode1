package dev.golfgti.client.render;

import dev.golfgti.village.SkinTone;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * The skin tone of a player's own face, read once from the skin texture on the graphics card, so that the body drawn
 * for them undressed is of the tone nearest to it and tinted the rest of the way. A skin that cannot be read gets none.
 */
public final class PlayerTone {
	/** What is found for one skin: the generated body to draw, and the tint of it. */
	public record Match(int tone, int color) {
		static final Match DEFAULT = new Match(2, 0xFFFFFFFF);
	}

	private static final Map<Identifier, Match> CACHE = new HashMap<>();

	private PlayerTone() {
	}

	public static Match of(Identifier skin) {
		return CACHE.computeIfAbsent(skin, PlayerTone::read);
	}

	private static Match read(Identifier skin) {
		try {
			AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(skin);
			com.mojang.blaze3d.systems.RenderSystem.bindTexture(texture.getGlId());
			int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
			int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
			if (width < 64 || height < 32 || width > 1024 || height > 1024) {
				return Match.DEFAULT;
			}
			try (NativeImage image = new NativeImage(width, height, false)) {
				image.loadFromTextureImage(0, false);
				// The front of the face is the square of 8 at (8, 8) of a sheet 64 wide
				int unit = width / 64;
				int[][] pixels = new int[64 * unit * unit][];
				int n = 0;
				for (int y = 8 * unit; y < 16 * unit; y++) {
					for (int x = 8 * unit; x < 16 * unit; x++) {
						int abgr = image.getColor(x, y);
						if ((abgr >>> 24) > 0) {
							pixels[n++] = new int[] {abgr & 0xFF, abgr >> 8 & 0xFF, abgr >> 16 & 0xFF};
						}
					}
				}
				if (n < 16) {
					return Match.DEFAULT;
				}
				int[] face = SkinTone.face(java.util.Arrays.copyOf(pixels, n));
				int tone = SkinTone.nearest(face);
				float[] tint = SkinTone.tint(tone, face);
				int color = 0xFF000000 | Math.round(tint[0] * 255) << 16 | Math.round(tint[1] * 255) << 8 | Math.round(tint[2] * 255);
				return new Match(tone, color);
			}
		} catch (Throwable error) {
			return Match.DEFAULT;
		}
	}
}
