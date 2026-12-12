package dev.golfgti.client;

import dev.golfgti.crime.Interrogate;
import dev.golfgti.net.InterrogationChoicePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;

/** A villager tied to a chair on the left, and to the right what may be done to get something out of it. Stays open, so it can be pressed again. */
public class InterrogationScreen extends Screen {
	private static final int WIDTH = 270;
	private static final int HEIGHT = 150;
	private static final int FIGURE = 76;
	private static final String[] KEYS = {"threaten", "beat", "finger", "free"};
	/** Ticks between two presses, so that a held button is not a flood. */
	private static final int COOL = 12;

	private final int villager;
	private final int may;
	private int left;
	private int top;
	private int cool;
	private final ButtonWidget[] buttons = new ButtonWidget[4];

	public InterrogationScreen(int villager, int may) {
		super(Text.translatable("golfgti.quiz.title"));
		this.villager = villager;
		this.may = may;
	}

	private LivingEntity figure() {
		Entity entity = this.client == null || this.client.world == null ? null : this.client.world.getEntityById(this.villager);
		return entity instanceof LivingEntity living && living.isAlive() ? living : null;
	}

	@Override
	protected void init() {
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - HEIGHT) / 2;
		int x = this.left + FIGURE + 8;
		int width = WIDTH - FIGURE - 20;
		for (int action = Interrogate.THREATEN; action <= Interrogate.FREE; action++) {
			int picked = action;
			ButtonWidget button = SkinButton.of(action == Interrogate.FREE ? SkinButton.KEY : SkinButton.DARK, Text.translatable("golfgti.quiz." + KEYS[action]), pressed -> {
				ClientPlayNetworking.send(new InterrogationChoicePayload(this.villager, picked));
				if (picked == Interrogate.FREE) {
					close();
				} else {
					this.cool = COOL;
				}
			}, x, this.top + 34 + action * 24 + (action == Interrogate.FREE ? 6 : 0), width, 20);
			if (action == Interrogate.THREATEN) {
				button.active = (this.may & Interrogate.MAY_THREATEN) != 0;
			} else if (action == Interrogate.FINGER) {
				button.active = (this.may & Interrogate.MAY_FINGER) != 0;
			}
			this.buttons[action] = button;
			addDrawableChild(button);
		}
	}

	@Override
	public void tick() {
		if (figure() == null) {
			close();
			return;
		}
		if (this.cool > 0) {
			this.cool--;
		}
		for (int action = Interrogate.THREATEN; action < Interrogate.FREE; action++) {
			boolean allowed = action == Interrogate.BEAT || (this.may & (action == Interrogate.THREATEN ? Interrogate.MAY_THREATEN : Interrogate.MAY_FINGER)) != 0;
			this.buttons[action].active = allowed && this.cool == 0;
		}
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
