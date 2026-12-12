package dev.golfgti.client;

import dev.golfgti.net.BodyChoicePayload;
import dev.golfgti.village.Body;
import dev.golfgti.village.BodyChoice;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.SkinTone;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

/**
 * The player's own body, for when they are undressed in a scene: build, skin tone, body hair and (for a man) size. Each button
 * steps through its choices, the first of which leaves it as it was before the choices existed; every step is sent to the
 * server, which keeps it on the player and shows it to everyone who sees them.
 */
public class BodyScreen extends Screen {
	private static final int HEADER = 34, FOOTER = 10, PAD = 8;

	private Body.Options options = Body.Options.NONE;
	private int left;
	private int top;
	private int tall;
	private int step;
	private int rows = 4;

	public BodyScreen() {
		super(Text.translatable("golfgti.body.title"));
	}

	@Override
	protected void init() {
		if (this.client != null && this.client.player != null && this.options == Body.Options.NONE) {
			this.options = BodyChoice.of(this.client.player);
		}
		// A woman keeps her earlier body: only her skin tone is hers to choose
		this.rows = this.client != null && this.client.player != null && Intimacy.woman(this.client.player) ? 1 : 4;
		int wide = MathHelper.clamp(this.width - 32, 120, 204);
		this.step = MathHelper.clamp((this.height - 8 - HEADER - FOOTER) / (this.rows + 2), 12, 22);
		this.tall = HEADER + (this.rows + 2) * this.step + FOOTER;
		this.left = Math.max(4, (this.width - wide) / 2);
		this.top = Math.max(4, (this.height - this.tall) / 2);
		int inner = wide - 2 * PAD;
		Body.Options o = this.options;
		if (this.rows == 4) {
			row(0, wide, "build", o.build(), Body.BUILDS + 1, () -> change(new Body.Options(next(o.build(), Body.BUILDS + 1), o.tone(), o.hair(), o.size())));
		}
		int at = this.rows == 4 ? 1 : 0;
		row(at, wide, "tone", o.tone(), Body.Options.TONES + 1, () -> change(new Body.Options(o.build(), next(o.tone(), Body.Options.TONES + 1), o.hair(), o.size())));
		if (this.rows == 4) {
			row(2, wide, "hair", o.hair(), Body.HAIRS + 1, () -> change(new Body.Options(o.build(), o.tone(), next(o.hair(), Body.HAIRS + 1), o.size())));
			row(3, wide, "size", o.size(), Body.Options.SIZES + 1, () -> change(new Body.Options(o.build(), o.tone(), o.hair(), next(o.size(), Body.Options.SIZES + 1))));
		}
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.body.done"), pressed -> close(), this.left + PAD,
				this.top + HEADER + (this.rows + 1) * this.step + 2, inner, this.step - 2));
	}

	private void row(int index, int wide, String name, int value, int count, Runnable press) {
		Text label = Text.translatable("golfgti.body." + name, Text.translatable("golfgti.body." + name + "." + value));
		addDrawableChild(SkinButton.of(SkinButton.DARK, label, pressed -> press.run(), this.left + PAD, this.top + HEADER + index * this.step, wide - 2 * PAD, this.step - 2));
	}

	private static int next(int value, int count) {
		return (value + 1) % count;
	}

	private void change(Body.Options to) {
		this.options = to;
		ClientPlayNetworking.send(new BodyChoicePayload(to.pack()));
		clearAndInit();
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		int wide = MathHelper.clamp(this.width - 32, 120, 204);
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left, this.top, wide, this.tall);
		GuiKit.nine(context, GuiKit.BAND, this.left + 6, this.top + 5, wide - 12, 20);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		int wide = MathHelper.clamp(this.width - 32, 120, 204);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.left + wide / 2, this.top + 11, 0xFFFFFF);
		if (this.options.tone() > 0) {
			// The tone chosen, as a swatch at the end of its row
			int[] rgb = SkinTone.TONES[this.options.tone() - 1];
			int x = this.left + wide - PAD - this.step + 4, y = this.top + HEADER + (this.rows == 4 ? this.step : 0) + 3;
			context.fill(x, y, x + this.step - 8, y + this.step - 8, 0xFF000000 | rgb[0] << 16 | rgb[1] << 8 | rgb[2]);
		}
		context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.body.note"), this.left + wide / 2, this.top + HEADER + this.rows * this.step + 2, 0xB0B0B0);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
