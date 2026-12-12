package dev.golfgti.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/** A push button drawn from the widget sheet; it behaves exactly like the vanilla one. */
public final class SkinButton extends ButtonWidget {
	public static final int DARK = 0;
	public static final int KEY = 1;
	public static final int LEATHER = 2;

	private final int kind;

	private SkinButton(int kind, int x, int y, int width, int height, Text message, PressAction onPress) {
		super(x, y, width, height, message, onPress, DEFAULT_NARRATION_SUPPLIER);
		this.kind = kind;
	}

	public static SkinButton of(int kind, Text message, PressAction onPress, int x, int y, int width, int height) {
		return new SkinButton(kind, x, y, width, height, message, onPress);
	}

	@Override
	protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
		MinecraftClient client = MinecraftClient.getInstance();
		boolean held = isHovered() && client.mouse.wasLeftButtonClicked();
		int state = !this.active ? 3 : held ? 2 : isHovered() || isFocused() ? 1 : 0;
		GuiKit.nine(context, GuiKit.button(this.kind, state), getX(), getY(), getWidth(), getHeight());
		int ink = this.active ? 0xFFFFFF : 0x8A8A92;
		drawMessage(context, client.textRenderer, ink | MathHelper.ceil(this.alpha * 255f) << 24);
	}
}
