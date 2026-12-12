package dev.golfgti.client;

import dev.golfgti.net.CourtChoicePayload;
import dev.golfgti.village.Courtship;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** A villager spoken to: the villager on the left with how well it likes the player, and to the right what may be said and done. */
public class CourtScreen extends Screen {
	private static final Identifier HEART = Identifier.ofVanilla("hud/heart/full");
	private static final Identifier HALF = Identifier.ofVanilla("hud/heart/half");
	private static final Identifier EMPTY = Identifier.ofVanilla("hud/heart/container");
	private static final int WIDTH = 300;
	private static final int FIGURE = 76;

	private final int villager;
	private final int liking;
	private final int state;
	private int tall;
	private int left;
	private int top;

	public CourtScreen(int villager, int liking, int state) {
		super(Text.translatable("golfgti.court.title"));
		this.villager = villager;
		this.liking = liking;
		this.state = state;
	}

	private LivingEntity figure() {
		Entity entity = this.client == null || this.client.world == null ? null : this.client.world.getEntityById(this.villager);
		return entity instanceof LivingEntity living && living.isAlive() ? living : null;
	}

	private boolean is(int bit) {
		return (this.state & bit) != 0;
	}

	private int row;
	private int step = 22;

	private void option(String key, int action, boolean active, Object... args) {
		ButtonWidget button = SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.court." + key, args), pressed -> {
			ClientPlayNetworking.send(new CourtChoicePayload(this.villager, action));
			close();
		}, this.left + FIGURE + 8, this.top + 34 + this.row++ * this.step, WIDTH - FIGURE - 20, this.step - 2);
		button.active = active;
		addDrawableChild(button);
	}

	@Override
	protected void init() {
		boolean partner = is(Courtship.IS_PARTNER);
		int rows = partner ? 13 : 7;
		// Closer rows where the window is too low for them all
		this.step = Math.max(16, Math.min(22, (this.height - 52) / rows));
		this.tall = 34 + rows * this.step + 14;
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - this.tall) / 2;
		this.row = 0;
		option("talk", Courtship.TALK, true);
		option("gift", Courtship.GIFT, true);
		option("kiss", Courtship.KISS, this.liking >= Courtship.FOR_KISS, Courtship.FOR_KISS);
		option("love", Courtship.LOVE, this.liking >= Courtship.FOR_LOVE, Courtship.FOR_LOVE);
		if (partner) {
			option(is(Courtship.IS_FOLLOWING) ? "wait" : "follow", Courtship.FOLLOW, true);
			option(is(Courtship.IS_BARE) ? "dress" : "undress", Courtship.UNDRESS, true);
			option("bed", Courtship.BED, true);
			option(is(Courtship.IS_HOMED) ? "moveout" : "movein", Courtship.MOVE_IN, true);
			option(is(Courtship.IS_RIDING) ? "rideoff" : "ride", Courtship.RIDE, true);
			option("lead", Courtship.LEAD, true);
			option("part", Courtship.PART, true);
		} else {
			option("propose", Courtship.PROPOSE, this.liking >= Courtship.FOR_PARTNER, Courtship.FOR_PARTNER);
		}
		option("play", Courtship.PLAY, this.liking >= dev.golfgti.village.Consent.FOR_PLAY, dev.golfgti.village.Consent.FOR_PLAY);
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.court.leave"), pressed -> close(),
				this.left + FIGURE + 8, this.top + 34 + this.row * this.step + 6, WIDTH - FIGURE - 20, this.step - 2));
	}

	@Override
	public void tick() {
		if (figure() == null) {
			close();
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, WIDTH, this.tall);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, WIDTH - 12, 20);
		context.fill(this.left + 8, this.top + 30, this.left + FIGURE, this.top + this.tall - 22, 0xFF16121A);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		LivingEntity figure = figure();
		context.drawCenteredTextWithShadow(this.textRenderer, figure == null ? this.title : figure.getDisplayName(), this.width / 2, this.top + 11, 0xFFFFFF);
		if (figure != null) {
			InventoryScreen.drawEntity(context, this.left + 8, this.top + 30, this.left + FIGURE, this.top + this.tall - 22, 42, 0.0625f, mouseX, mouseY, figure);
		}
		// Seven hearts for a hundred
		for (int i = 0; i < 7; i++) {
			int x = this.left + 10 + i * 9;
			int y = this.top + this.tall - 17;
			context.drawGuiTexture(EMPTY, x, y, 9, 9);
			float filled = this.liking / 100f * 7f - i;
			if (filled >= 0.75f) {
				context.drawGuiTexture(HEART, x, y, 9, 9);
			} else if (filled >= 0.25f) {
				context.drawGuiTexture(HALF, x, y, 9, 9);
			}
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
