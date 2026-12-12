package dev.golfgti.client;

import dev.golfgti.net.PlayChoicePayload;
import dev.golfgti.net.PlayStatePayload;
import dev.golfgti.village.Consent;
import dev.golfgti.village.Play;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

/**
 * In a session of play: the plays, two to a row, at the side so that the two are seen past it. What the other has said of what
 * she likes is shown in colour; what trust does not yet allow is greyed with the trust it needs. The menu stays open, and is
 * made again whenever the server says something has changed.
 */
public class PlayScreen extends Screen {
	private static final int HEADER = 34, FOOTER = 10, PAD = 8;
	private static int place;
	private static int phrase;

	private int left;
	private int top;
	private int wide;
	private int tall;
	private int step;
	private int row;
	private int[] shown;

	public PlayScreen() {
		super(Text.translatable("golfgti.play.title"));
	}

	private int panelWidth() {
		return 2 * this.wide + 3 * PAD;
	}

	private int v(int index) {
		return PlayClient.state[index];
	}

	private boolean flag(int bit) {
		return (v(PlayStatePayload.FLAGS) & bit) != 0;
	}

	/** A play's button: coloured by what is known of how she takes it, greyed where trust is short of what it needs or she has said no. */
	private void button(int column, int columns, String key, int play, boolean enabled, Runnable press, Object... args) {
		Text label = Text.translatable(key, args);
		boolean refused = false;
		if (play >= 0) {
			int trust = v(PlayStatePayload.TRUST);
			if ((v(PlayStatePayload.KNOWN) & 1 << play) != 0) {
				int attitude = v(PlayStatePayload.ATTITUDES) >> 2 * play & 3;
				label = label.copy().formatted(attitude == Consent.ENJOYS ? Formatting.GREEN : attitude == Consent.TOLERATES ? Formatting.YELLOW : Formatting.RED);
				refused = attitude == Consent.REFUSES && (v(PlayStatePayload.REFUSED) & 1 << play) != 0;
			}
			if (trust < Consent.needs(play)) {
				label = Text.translatable("golfgti.play.locked", label, Consent.needs(play));
				enabled = false;
			}
		}
		int each = (panelWidth() - 2 * PAD - (columns - 1) * PAD) / columns;
		ButtonWidget widget = SkinButton.of(SkinButton.DARK, label, pressed -> press.run(), this.left + PAD + column * (each + PAD), this.top + HEADER + this.row * this.step, each, this.step - 2);
		widget.active = enabled && !refused;
		addDrawableChild(widget);
	}

	private void send(int action, int arg) {
		ClientPlayNetworking.send(new PlayChoicePayload(action, arg));
	}

	private void next() {
		this.row++;
	}

	@Override
	protected void init() {
		this.shown = PlayClient.state;
		int ask = v(PlayStatePayload.ASK);
		int rows = 10 + (ask != 0 ? 1 : 0);
		this.wide = MathHelper.clamp((this.width - 16 - 3 * PAD) / 2, 80, 172);
		this.step = MathHelper.clamp((this.height - 8 - HEADER - FOOTER) / (rows + 1), 12, 22);
		this.tall = HEADER + (rows + 1) * this.step + FOOTER;
		this.left = Math.max(4, this.width - panelWidth() - 16);
		this.top = Math.max(4, (this.height - this.tall) / 2);
		this.row = 0;
		if (ask != 0) {
			Text what = Text.translatable("golfgti.play.ask." + ask);
			button(0, 2, "golfgti.play.yes", -1, true, () -> send(Play.ANSWER, 1), what);
			button(1, 2, "golfgti.play.no", -1, true, () -> send(Play.ANSWER, 0), what);
			next();
		}
		button(0, 2, "golfgti.play.order.0", Consent.ORDER, true, () -> send(Play.ORDER, 0));
		button(1, 2, "golfgti.play.order.1", Consent.ORDER, true, () -> send(Play.ORDER, 1));
		next();
		button(0, 2, "golfgti.play.order.2", Consent.ORDER, true, () -> send(Play.ORDER, 2));
		button(1, 2, "golfgti.play.order.3", Consent.ORDER, true, () -> send(Play.ORDER, 3));
		next();
		boolean collared = flag(PlayStatePayload.COLLARED);
		button(0, 2, "golfgti.play.order.4", Consent.ORDER, true, () -> send(Play.ORDER, 4));
		button(1, 2, collared ? "golfgti.play.collar.off" : flag(PlayStatePayload.HAS_COLLAR) ? "golfgti.play.collar.on" : "golfgti.play.collar.none", collared ? -1 : Consent.COLLAR,
				collared || flag(PlayStatePayload.HAS_COLLAR), () -> send(Play.COLLAR_TOGGLE, 0));
		next();
		button(0, 2, "golfgti.play.spank", Consent.SPANK, true, () -> send(Play.SPANK_ACT, 0));
		button(1, 2, "golfgti.play.beg", Consent.BEG, true, () -> send(Play.BEG_ACT, 0));
		next();
		button(0, 2, "golfgti.play.place", -1, true, () -> {
			place = (place + 1) % Play.PLACES;
			clearAndInit();
		}, Text.translatable("golfgti.play.place." + place));
		button(1, 2, "golfgti.play.phrase", -1, true, () -> {
			phrase = (phrase + 1) % Play.PHRASES.length;
			clearAndInit();
		}, Text.translatable("golfgti.play.phrase." + phrase));
		next();
		button(0, 2, "golfgti.play.write", Consent.WRITE, flag(PlayStatePayload.BARE), () -> send(Play.WRITE_ACT, place << 3 | phrase));
		button(1, 2, "golfgti.play.wash", -1, flag(PlayStatePayload.WRITTEN), () -> send(Play.WASH, 0));
		next();
		button(0, 2, "golfgti.play.deny", Consent.DENY, flag(PlayStatePayload.WINDOW), () -> send(Play.DENY_ACT, 0));
		button(1, 2, "golfgti.play.grant", -1, flag(PlayStatePayload.WINDOW) || flag(PlayStatePayload.HELD), () -> send(Play.GRANT, 0));
		next();
		button(0, 2, "golfgti.play.ask", -1, true, () -> send(Play.ASK, 0));
		button(1, 2, "golfgti.play.acts", -1, true, () -> {
			if (this.client != null) {
				this.client.setScreen(new PositionScreen());
			}
		});
		next();
		button(0, 1, "golfgti.play.kink", -1, true, () -> {
			if (this.client != null) {
				this.client.setScreen(new KinkScreen());
			}
		});
		next();
		button(0, 1, "golfgti.play.finish", -1, true, () -> {
			send(Play.FINISH, 0);
			close();
		});
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.play.leave"), pressed -> close(), this.left + PAD,
				this.top + HEADER + (this.row + 1) * this.step + 2, panelWidth() - 2 * PAD, this.step - 2));
	}

	@Override
	public void tick() {
		if (this.client == null || this.client.player == null || !PlayClient.active(this.client.player) || !dev.golfgti.village.Intimacy.choosing(this.client.player)) {
			close();
			return;
		}
		if (this.shown != PlayClient.state) {
			clearAndInit();
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, panelWidth(), this.tall);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, panelWidth() - 12, 20);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		Entity with = this.client == null || this.client.world == null ? null : this.client.world.getEntityById(v(PlayStatePayload.PARTNER));
		Text name = with == null ? this.title : with.getDisplayName();
		context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.play.header", name, v(PlayStatePayload.TRUST)), this.left + panelWidth() / 2, this.top + 11, 0xFFFFFF);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
