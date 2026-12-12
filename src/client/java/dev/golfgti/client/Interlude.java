package dev.golfgti.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** The screen gone dark over what is not shown, fading out and back in, with hearts drifting up over it. */
public final class Interlude {
	private static final Identifier HEART = Identifier.ofVanilla("hud/heart/full");
	private static final int FADE = 20;
	private static final int HEARTS = 14;
	/** Ticks to a heartbeat: the hearts swell on it. */
	private static final float PULSE = 16f;
	private static int total;
	private static int left;

	private Interlude() {
	}

	static void begin(int ticks) {
		total = Math.max(ticks, 2 * FADE);
		left = total;
	}

	static void tick(MinecraftClient client) {
		if (client.world == null) {
			left = 0;
		} else if (left > 0 && !client.isPaused()) {
			left--;
		}
	}

	static void render(DrawContext context, RenderTickCounter tickCounter) {
		if (left <= 0) {
			return;
		}
		int width = context.getScaledWindowWidth();
		int height = context.getScaledWindowHeight();
		float time = total - left + tickCounter.getTickDelta(false);
		float dark = MathHelper.clamp(Math.min(time, total - time) / FADE, 0f, 1f);
		context.fill(0, 0, width, height, (int) (255 * dark) << 24);
		// Two quick swells and a rest, as a heart goes
		float phase = time % PULSE / PULSE;
		float beat = Math.max(0f, MathHelper.sin(phase * MathHelper.TAU * 2f)) * (phase < 0.5f ? 1f : 0f);
		RenderSystem.enableBlend();
		for (int i = 0; i < HEARTS; i++) {
			float speed = 0.5f + 0.09f * (i * 7 % 5);
			float travel = height + 40f;
			float rise = (time * speed + i * 53f) % travel;
			float x = (i * 0.618034f % 1f) * (width - 40) + 20 + 6f * MathHelper.sin(time * 0.05f + i);
			float y = height + 20f - rise;
			float size = 1.5f + 0.5f * (i % 3) + 0.35f * beat;
			// Each comes up out of the dark and is gone into it before the top
			float alpha = dark * 0.85f * MathHelper.clamp(Math.min(rise, travel - rise) / 40f, 0f, 1f);
			context.getMatrices().push();
			context.getMatrices().translate(x, y, 0f);
			context.getMatrices().scale(size, size, 1f);
			context.setShaderColor(1f, 1f, 1f, alpha);
			context.drawGuiTexture(HEART, -4, -4, 9, 9);
			context.getMatrices().pop();
		}
		context.setShaderColor(1f, 1f, 1f, 1f);
	}
}
