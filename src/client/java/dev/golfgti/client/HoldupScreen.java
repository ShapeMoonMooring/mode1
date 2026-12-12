package dev.golfgti.client;

import dev.golfgti.net.HoldupChoicePayload;
import dev.golfgti.village.Holdup;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;

/** A villager at the point of a weapon: the villager on the left, and to the right what may be done with it. */
public class HoldupScreen extends Screen {
	private static final int WIDTH = 270;
	private static final int HEIGHT = 150;
	private static final int FIGURE = 76;
	private static final String[] KEYS = {"rob", "kill", "strip", "release"};

	private final int villager;
	private final int may;
	private int left;
	private int top;
	private boolean chosen;

	public HoldupScreen(int villager, int may) {
		super(Text.translatable("golfgti.holdup.title"));
		this.villager = villager;
		this.may = may;
	}

	private LivingEntity figure() {
		Entity entity = this.client == null || this.client.world == null ? null : this.client.world.getEntityById(this.villager);
		return entity instanceof LivingEntity living && living.isAlive() ? living : null;
	}

	private void choose(int action) {
		if (!this.chosen) {
			this.chosen = true;
			ClientPlayNetworking.send(new HoldupChoicePayload(this.villager, action));
		}
	}

	@Override
	protected void init() {
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - HEIGHT) / 2;
		int x = this.left + FIGURE + 8;
		int width = WIDTH - FIGURE - 20;
		for (int action = Holdup.ROB; action <= Holdup.LET_GO; action++) {
			int picked = action;
			ButtonWidget button = SkinButton.of(action == Holdup.LET_GO ? SkinButton.KEY : SkinButton.DARK, Text.translatable("golfgti.holdup." + KEYS[action]), pressed -> {
				choose(picked);
				close();
			}, x, this.top + 34 + action * 24 + (action == Holdup.LET_GO ? 6 : 0), width, 20);
			button.active = action == Holdup.ROB ? (this.may & Holdup.MAY_ROB) != 0 : action != Holdup.STRIP || (this.may & Holdup.MAY_STRIP) != 0;
			addDrawableChild(button);
		}
	}

	@Override
	public void tick() {
		if (figure() == null) {
			this.chosen = true;
			close();
		}
	}

	/** Walking away from the menu lets the villager go. */
	@Override
	public void removed() {
		choose(Holdup.LET_GO);
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, WIDTH, HEIGHT);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, WIDTH - 12, 20);
		context.fill(this.left + 8, this.top + 30, this.left + FIGURE, this.top + HEIGHT - 8, 0xFF16121A);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.top + 11, 0xFFFFFF);
		LivingEntity figure = figure();
		if (figure != null) {
			InventoryScreen.drawEntity(context, this.left + 8, this.top + 30, this.left + FIGURE, this.top + HEIGHT - 8, 42, 0.0625f, mouseX, mouseY, figure);
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
