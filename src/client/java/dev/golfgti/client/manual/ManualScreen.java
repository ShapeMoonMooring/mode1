package dev.golfgti.client.manual;

import dev.golfgti.client.GuiKit;
import dev.golfgti.client.SkinButton;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/** The owner's manual: a list of topics on the left, the chosen topic's text on the right. */
public final class ManualScreen extends Screen {
	private static final int LIST_WIDTH = 116;
	private static final int ROW = 13;
	private static int rememberedTopic;

	private final Screen parent;
	private List<ManualPages.Page> pages = List.of();
	private int topic;
	private int listScroll;
	private int textScroll;
	private List<OrderedText> lines = List.of();
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;

	public ManualScreen(Screen parent) {
		super(Text.translatable("golfgti.manual.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.pages = ManualPages.load();
		this.panelWidth = Math.min(this.width - 16, 420);
		this.panelHeight = Math.min(this.height - 40, 250);
		this.left = (this.width - this.panelWidth) / 2;
		this.top = (this.height - this.panelHeight) / 2 - 8;
		int buttons = this.top + this.panelHeight + 4;
		addDrawableChild(SkinButton.of(SkinButton.LEATHER, Text.literal("<"), button -> select(this.topic - 1), this.left, buttons, 40, 20));
		addDrawableChild(SkinButton.of(SkinButton.LEATHER, Text.literal(">"), button -> select(this.topic + 1), this.left + 44, buttons, 40, 20));
		addDrawableChild(SkinButton.of(SkinButton.LEATHER, Text.translatable("gui.done"), button -> close(), this.left + this.panelWidth - 100, buttons, 100, 20));
		select(MathHelper.clamp(rememberedTopic, 0, Math.max(0, this.pages.size() - 1)));
	}

	private int visibleRows() {
		return (this.panelHeight - 8) / ROW;
	}

	private int textWidth() {
		return this.panelWidth - LIST_WIDTH - 24;
	}

	private int visibleLines() {
		return (this.panelHeight - 36) / (this.textRenderer.fontHeight + 2);
	}

	private void select(int index) {
		if (this.pages.isEmpty()) {
			return;
		}
		this.topic = Math.floorMod(index, this.pages.size());
		rememberedTopic = this.topic;
		this.textScroll = 0;
		int rows = visibleRows();
		if (this.topic < this.listScroll) {
			this.listScroll = this.topic;
		} else if (this.topic >= this.listScroll + rows) {
			this.listScroll = this.topic - rows + 1;
		}
		wrap();
	}

	private void wrap() {
		List<OrderedText> wrapped = new ArrayList<>();
		for (String paragraph : ManualPages.resolve(this.pages.get(this.topic).text()).split("\n", -1)) {
			if (paragraph.isEmpty()) {
				wrapped.add(OrderedText.EMPTY);
			} else if (paragraph.startsWith("# ")) {
				wrapped.addAll(this.textRenderer.wrapLines(Text.literal(paragraph.substring(2)).formatted(Formatting.GOLD, Formatting.BOLD), textWidth()));
			} else {
				wrapped.addAll(this.textRenderer.wrapLines(StringVisitable.plain(paragraph), textWidth()));
			}
		}
		this.lines = wrapped;
	}

	private int maxTextScroll() {
		return Math.max(0, this.lines.size() - visibleLines());
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		GuiKit.nine(context, GuiKit.PANEL_PAPER, this.left, this.top, this.panelWidth, this.panelHeight);
		context.fill(this.left + 4, this.top + 4, this.left + LIST_WIDTH, this.top + this.panelHeight - 4, 0x1E6A4A22);
		context.fill(this.left + LIST_WIDTH, this.top + 4, this.left + LIST_WIDTH + 1, this.top + this.panelHeight - 4, 0xFF8A6A3A);
		context.fill(this.left + LIST_WIDTH + 1, this.top + 4, this.left + LIST_WIDTH + 2, this.top + this.panelHeight - 4, 0xAAF7EDD0);
		GuiKit.nine(context, GuiKit.BAND, this.left + LIST_WIDTH + 6, this.top + 4, this.panelWidth - LIST_WIDTH - 12, 18);
		GuiKit.dogEar(context, this.left + this.panelWidth - 2, this.top + this.panelHeight - 2);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		TextRenderer font = this.textRenderer;
		if (this.pages.isEmpty()) {
			context.drawCenteredTextWithShadow(font, Text.translatable("golfgti.manual.empty"), this.width / 2, this.height / 2, 0xFFFFFFFF);
			return;
		}
		int rows = Math.min(visibleRows(), this.pages.size() - this.listScroll);
		for (int i = 0; i < rows; i++) {
			int index = this.listScroll + i;
			int y = this.top + 4 + i * ROW;
			boolean hover = mouseX >= this.left && mouseX < this.left + LIST_WIDTH && mouseY >= y && mouseY < y + ROW;
			if (index == this.topic) {
				GuiKit.nine(context, GuiKit.ROW_PAPER_PICKED, this.left + 3, y, LIST_WIDTH - 6, ROW);
			} else if (hover) {
				GuiKit.nine(context, GuiKit.ROW_PAPER_HOVER, this.left + 3, y, LIST_WIDTH - 6, ROW);
			}
			context.drawText(font, font.trimToWidth(this.pages.get(index).title(), LIST_WIDTH - 10), this.left + 5, y + 3, index == this.topic ? 0xFF2A1400 : 0xFF5A4630, false);
		}
		int x = this.left + LIST_WIDTH + 10;
		context.drawText(font, Text.literal(font.trimToWidth(this.pages.get(this.topic).title(), this.panelWidth - LIST_WIDTH - 30)).formatted(Formatting.BOLD), x, this.top + 9, 0xFFF6E7C4, true);
		int y = this.top + 24;
		int shown = Math.min(visibleLines(), this.lines.size() - this.textScroll);
		for (int i = 0; i < shown; i++) {
			context.drawText(font, this.lines.get(this.textScroll + i), x, y + i * (font.fontHeight + 2), 0xFF2A1E10, false);
		}
		if (maxTextScroll() > 0) {
			int track = this.panelHeight - 54;
			int thumb = Math.max(8, track * visibleLines() / this.lines.size());
			int thumbY = this.top + 24 + (track - thumb) * this.textScroll / maxTextScroll();
			GuiKit.scrollbar(context, true, this.left + this.panelWidth - 11, this.top + 24, track, thumbY, thumb);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (!this.pages.isEmpty() && mouseX >= this.left && mouseX < this.left + LIST_WIDTH && mouseY >= this.top + 4) {
			int row = (int) ((mouseY - this.top - 4) / ROW);
			int index = this.listScroll + row;
			if (row < visibleRows() && index < this.pages.size()) {
				select(index);
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (mouseX < this.left + LIST_WIDTH) {
			this.listScroll = MathHelper.clamp(this.listScroll - (int) Math.signum(verticalAmount), 0, Math.max(0, this.pages.size() - visibleRows()));
		} else {
			this.textScroll = MathHelper.clamp(this.textScroll - 3 * (int) Math.signum(verticalAmount), 0, maxTextScroll());
		}
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		switch (keyCode) {
			case GLFW.GLFW_KEY_LEFT -> select(this.topic - 1);
			case GLFW.GLFW_KEY_RIGHT -> select(this.topic + 1);
			case GLFW.GLFW_KEY_DOWN -> this.textScroll = Math.min(maxTextScroll(), this.textScroll + 1);
			case GLFW.GLFW_KEY_UP -> this.textScroll = Math.max(0, this.textScroll - 1);
			case GLFW.GLFW_KEY_PAGE_DOWN -> this.textScroll = Math.min(maxTextScroll(), this.textScroll + visibleLines() - 1);
			case GLFW.GLFW_KEY_PAGE_UP -> this.textScroll = Math.max(0, this.textScroll - visibleLines() + 1);
			default -> {
				return super.keyPressed(keyCode, scanCode, modifiers);
			}
		}
		return true;
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(this.parent);
	}
}
