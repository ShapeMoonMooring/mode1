package dev.golfgti.client;

import dev.golfgti.net.PlayChoicePayload;
import dev.golfgti.net.PlayStatePayload;
import dev.golfgti.village.Consent;
import dev.golfgti.village.Intimacy;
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
 * The harder plays of a session: tying the other to furniture, a blindfold, a gag, wax, clamps and a timed hold. Coloured and
 * greyed as {@link PlayScreen} is, by what the other has said of each and the trust each needs; the server asks them, and
 * a no is a no.
 */
public class KinkScreen extends Screen {
	private static final int HEADER = 34, FOOTER = 10, PAD = 8, ROWS = 5;

	private int left;
	private int top;
	private int wide;
	private int tall;
	private int step;
	private int row;
	private int[] shown;

	public KinkScreen() {
		super(Text.translatable("golfgti.kink.title"));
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

	private void button(int column, int columns, String key, int play, boolean enabled, Runnable press) {
		Text label = Text.translatable(key);
		boolean refused = false;
		if (play >= 0) {
			if ((v(PlayStatePayload.KNOWN) & 1 << play) != 0) {
				int attitude = v(PlayStatePayload.ATTITUDES) >> 2 * play & 3;
				label = label.copy().formatted(attitude == Consent.ENJOYS ? Formatting.GREEN : attitude == Consent.TOLERATES ? Formatting.YELLOW : Formatting.RED);
				refused = attitude == Consent.REFUSES && (v(PlayStatePayload.REFUSED) & 1 << play) != 0;
			}
			if (v(PlayStatePayload.TRUST) < Consent.needs(play)) {
				label = Text.translatable("golfgti.play.locked", label, Consent.needs(play));
				enabled = false;
			}
		}
		int each = (panelWidth() - 2 * PAD - (columns - 1) * PAD) / columns;
		ButtonWidget widget = SkinButton.of(SkinButton.DARK, label, pressed -> press.run(), this.left + PAD + column * (each + PAD), this.top + HEADER + this.row * this.step, each, this.step - 2);
		widget.active = enabled && !refused;
		addDrawableChild(widget);
	}

	private void send(int action) {
		ClientPlayNetworking.send(new PlayChoicePayload(action, 0));
	}

	@Override
	protected void init() {
		this.shown = PlayClient.state;
		this.wide = MathHelper.clamp((this.width - 16 - 3 * PAD) / 2, 80, 172);
		this.step = MathHelper.clamp((this.height - 8 - HEADER - FOOTER) / (ROWS + 1), 12, 22);
		this.tall = HEADER + (ROWS + 1) * this.step + FOOTER;
		this.left = Math.max(4, this.width - panelWidth() - 16);
		this.top = Math.max(4, (this.height - this.tall) / 2);
		this.row = 0;
		boolean bound = flag(PlayStatePayload.BOUND);
		button(0, 2, "golfgti.kink.bind", Consent.BOND, !bound, () -> send(Play.BIND));
		button(1, 2, "golfgti.kink.unbind", -1, bound, () -> send(Play.UNBIND));
		this.row++;
		button(0, 2, flag(PlayStatePayload.BLINDED) ? "golfgti.kink.blind.off" : "golfgti.kink.blind.on", Consent.BLIND,
				flag(PlayStatePayload.BLINDED) || flag(PlayStatePayload.HAS_BLIND), () -> send(Play.BLIND_ACT));
		button(1, 2, flag(PlayStatePayload.GAGGED) ? "golfgti.kink.gag.off" : "golfgti.kink.gag.on", Consent.GAG,
				flag(PlayStatePayload.GAGGED) || flag(PlayStatePayload.HAS_GAG), () -> send(Play.GAG_ACT));
		this.row++;
		button(0, 2, "golfgti.kink.wax", Consent.WAX, flag(PlayStatePayload.BARE) && flag(PlayStatePayload.HAS_CANDLE), () -> send(Play.WAX_ACT));
		button(1, 2, flag(PlayStatePayload.CLAMPED) ? "golfgti.kink.clamps.off" : "golfgti.kink.clamps.on", Consent.CLAMP,
				flag(PlayStatePayload.CLAMPED) || flag(PlayStatePayload.HAS_CLAMPS) && flag(PlayStatePayload.BARE), () -> send(Play.CLAMP_ACT));
		this.row++;
		button(0, 2, "golfgti.kink.edge", Consent.EDGE, flag(PlayStatePayload.WINDOW), () -> send(Play.EDGE_ACT));
		button(1, 2, "golfgti.play.grant", -1, flag(PlayStatePayload.WINDOW) || flag(PlayStatePayload.HELD), () -> send(Play.GRANT));
		this.row++;
		button(0, 1, "golfgti.kink.back", -1, true, () -> {
			if (this.client != null) {
				this.client.setScreen(new PlayScreen());
			}
		});
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.play.leave"), pressed -> close(), this.left + PAD,
				this.top + HEADER + (this.row + 1) * this.step + 2, panelWidth() - 2 * PAD, this.step - 2));
	}

	@Override
	public void tick() {
		if (this.client == null || this.client.player == null || !PlayClient.active(this.client.player) || !Intimacy.choosing(this.client.player)) {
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
