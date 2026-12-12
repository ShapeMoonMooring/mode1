package dev.golfgti.client;

import dev.golfgti.net.SafewordPayload;
import dev.golfgti.village.Arousal;
import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.Intimacy;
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

/** The safeword key, and the two small bars of arousal and stamina, shown only where they matter. */
final class IntimacyClient {
	private static KeyBinding safeword;
	private static boolean inClub;

	private IntimacyClient() {
	}

	static void register() {
		safeword = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.safeword", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_END, "key.categories.golfgti"));
		ClientTickEvents.END_CLIENT_TICK.register(IntimacyClient::tick);
		HudRenderCallback.EVENT.register(IntimacyClient::render);
	}

	private static void tick(MinecraftClient client) {
		while (safeword.wasPressed()) {
			if (client.player != null) {
				ClientPlayNetworking.send(new SafewordPayload());
			}
		}
		if (client.player != null && client.world != null && client.player.age % 20 == 0) {
			inClub = !client.world.getEntitiesByClass(DancerEntity.class, client.player.getBoundingBox().expand(16), each -> !each.isBaby()).isEmpty();
		}
	}

	private static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden) {
			return;
		}
		int arousal = Arousal.arousal(client.player);
		int stamina = Arousal.stamina(client.player);
		if (arousal <= 0 && Intimacy.pose(client.player) == 0 && !inClub) {
			return;
		}
		int x = 8;
		int y = client.getWindow().getScaledHeight() - 44;
		bar(context, client, x, y, arousal, 0xFFE84C9A, "golfgti.arousal");
		bar(context, client, x, y + 12, stamina, 0xFF4CB0E8, "golfgti.stamina");
	}

	private static void bar(DrawContext context, MinecraftClient client, int x, int y, int value, int colour, String label) {
		context.fill(x - 1, y - 1, x + 61, y + 6, 0xAA000000);
		context.fill(x, y, x + 60 * value / 100, y + 5, colour);
		context.drawTextWithShadow(client.textRenderer, Text.translatable(label), x + 66, y - 1, 0xFFFFFF);
	}
}
