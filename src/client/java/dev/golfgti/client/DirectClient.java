package dev.golfgti.client;

import dev.golfgti.net.DirectPayload;
import dev.golfgti.net.DirectStatePayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * The keys for pointing villagers where to go: one selects the villager under the crosshair or sends the selected to the block
 * aimed at, the other chooses what they do on arrival (with sneak it clears the selection). What is selected is the server's;
 * it is told here only for the marks over their heads and the line of text.
 */
final class DirectClient {
	private static KeyBinding direct;
	private static KeyBinding mode;
	private static int chosen;
	private static List<Integer> selected = new ArrayList<>();

	private DirectClient() {
	}

	static void register() {
		direct = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.direct", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "key.categories.golfgti"));
		mode = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.direct_mode", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, "key.categories.golfgti"));
		ClientPlayNetworking.registerGlobalReceiver(DirectStatePayload.ID, (payload, context) -> {
			chosen = payload.mode();
			selected = new ArrayList<>(payload.selected());
		});
		ClientTickEvents.END_CLIENT_TICK.register(DirectClient::tick);
		HudRenderCallback.EVENT.register(DirectClient::render);
	}

	private static void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			selected.clear();
			return;
		}
		boolean free = client.currentScreen == null;
		while (direct.wasPressed()) {
			if (free) {
				ClientPlayNetworking.send(new DirectPayload(DirectPayload.PRESS));
			}
		}
		while (mode.wasPressed()) {
			if (free) {
				ClientPlayNetworking.send(new DirectPayload(client.player.isSneaking() ? DirectPayload.CLEAR : DirectPayload.CYCLE));
			}
		}
		// A mark over each selected villager, for this player alone
		if (client.player.age % 8 == 0) {
			selected.removeIf(id -> {
				Entity entity = client.world.getEntityById(id);
				if (entity == null || !entity.isAlive()) {
					return true;
				}
				client.world.addParticle(ParticleTypes.END_ROD, entity.getX(), entity.getY() + entity.getHeight() + 0.45, entity.getZ(), 0, 0.02, 0);
				return false;
			});
		}
	}

	private static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null || client.options.hudHidden || selected.isEmpty()) {
			return;
		}
		Text line = Text.translatable("golfgti.direct.hud", selected.size(), Text.translatable("golfgti.direct.mode." + chosen));
		int x = (context.getScaledWindowWidth() - client.textRenderer.getWidth(line)) / 2;
		int y = context.getScaledWindowHeight() - 62;
		context.fill(x - 3, y - 2, x + client.textRenderer.getWidth(line) + 3, y + 10, 0x88000000);
		context.drawTextWithShadow(client.textRenderer, line, x, y, 0xFFE8C020);
	}
}
