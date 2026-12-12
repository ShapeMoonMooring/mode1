package dev.golfgti.client;

import dev.golfgti.net.ReliefPayload;
import dev.golfgti.village.Bladder;
import dev.golfgti.village.Relief;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** The key to relieve yourself, held for as long as it takes, and the small bar of the bladder, shown only when it is fairly full. */
final class ReliefClient {
	private static KeyBinding relieve;
	private static boolean sent;

	private ReliefClient() {
	}

	static void register() {
		relieve = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.relieve", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.golfgti"));
		ClientTickEvents.END_CLIENT_TICK.register(ReliefClient::tick);
		HudRenderCallback.EVENT.register(ReliefClient::render);
	}

	private static void tick(MinecraftClient client) {
		boolean down = client.player != null && client.currentScreen == null && relieve.isPressed();
		if (down != sent) {
			sent = down;
			if (client.player != null) {
				ClientPlayNetworking.send(new ReliefPayload(down));
			}
		}
	}

	private static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden) {
			return;
		}
		int level = Relief.bladder(client.player);
		if (!Bladder.noticed(level) && !Relief.going(client.player)) {
			return;
		}
		int x = 8;
		int y = client.getWindow().getScaledHeight() - 68;
		context.fill(x - 1, y - 1, x + 61, y + 6, 0xAA000000);
		context.fill(x, y, x + 60 * level / Bladder.MAX, y + 5, Bladder.urgent(level) ? 0xFFE8C020 : 0xFFC8B040);
		context.drawTextWithShadow(client.textRenderer, Text.translatable("golfgti.bladder"), x + 66, y - 1, 0xFFFFFF);
	}
}
