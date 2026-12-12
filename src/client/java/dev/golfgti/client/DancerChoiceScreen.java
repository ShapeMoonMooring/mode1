package dev.golfgti.client;

import dev.golfgti.net.ChooseDancerPayload;
import dev.golfgti.net.OpenDancerChoicePayload;
import dev.golfgti.net.BedroomDancerPayload;
import dev.golfgti.net.TouchDancerPayload;
import dev.golfgti.village.DancerEntity;
import dev.golfgti.village.Tipping;
import dev.golfgti.village.Village;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Who dances in the VIP room: every look there is, each dancing in her card under her name, and below them what she is to
 * wear. A card is picked by clicking it; the button under the costumes sends the choice.
 */
public class DancerChoiceScreen extends Screen {
	// Those that can be asked for: she is not asked to wear nothing, but tipped
	private static final String[] COSTUMES = {"sequins", "bodysuit", "bikini", "lingerie", "topless"};
	private static final int CARD_W = 60;
	private static final int CARD_H = 116;
	private static final int GAP = 5;
	private static final int ASK_W = 104;
	private static final int WIDTH = DancerEntity.LOOKS * CARD_W + (DancerEntity.LOOKS - 1) * GAP;

	private final OpenDancerChoicePayload offer;
	private final DancerEntity[] figures = new DancerEntity[DancerEntity.LOOKS];
	private int look;
	private int costume;
	private int left;
	private int top;

	public DancerChoiceScreen(OpenDancerChoicePayload offer) {
		super(Text.translatable("golfgti.dancer.title"));
		this.offer = offer;
		this.look = Math.floorMod(offer.look(), DancerEntity.LOOKS);
		this.costume = offer.costume() >= 0 && offer.costume() < COSTUMES.length ? offer.costume() : DancerEntity.TOPLESS;
	}

	@Override
	protected void init() {
		this.left = (this.width - WIDTH) / 2;
		// A row more to fit where there is more on offer
		boolean more = this.offer.adult();
		this.top = more ? Math.max(32, (this.height - CARD_H - 164) / 2 + 30) : Math.max(34, (this.height - CARD_H - 96) / 2 + 30);
		if (this.client != null && this.client.world != null) {
			for (int i = 0; i < this.figures.length; i++) {
				if (this.figures[i] == null) {
					this.figures[i] = new DancerEntity(Village.DANCER, this.client.world);
					this.figures[i].age = i * 37;
				}
				this.figures[i].show(i, this.costume);
			}
		}
		int count = this.offer.adult() ? COSTUMES.length : DancerEntity.COSTUMES;
		int width = (WIDTH - (count - 1) * 4) / count;
		int y = this.top + CARD_H + 20;
		for (int i = 0; i < count; i++) {
			int which = i;
			ButtonWidget button = SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.dancer.costume." + COSTUMES[i]), pressed -> {
				this.costume = which;
				clearAndInit();
			}, this.left + i * (width + 4), y, width, 20);
			button.active = i != this.costume;
			addDrawableChild(button);
		}
		boolean touch = this.offer.adult();
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.dancer.choose", name(this.look)), pressed -> {
			ClientPlayNetworking.send(new ChooseDancerPayload(this.offer.dancer(), this.look, this.costume));
			close();
		}, touch ? this.left : this.width / 2 - 80, touch ? y + 24 : y + 26, touch ? ASK_W : 160, 20));
		if (touch) {
			// Of her who is on the podium now, whichever card is picked
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.dancer.touch", Tipping.TOUCH), pressed -> {
				ClientPlayNetworking.send(new TouchDancerPayload(this.offer.dancer(), false));
				close();
			}, this.left + ASK_W + 4, y + 24, WIDTH - ASK_W - 4, 20));
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.dancer.more", Tipping.MORE), pressed -> {
				ClientPlayNetworking.send(new TouchDancerPayload(this.offer.dancer(), true));
				close();
			}, this.left, y + 46, WIDTH, 20));
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.dancer.bedroom", Tipping.BED), pressed -> {
				ClientPlayNetworking.send(new BedroomDancerPayload(this.offer.dancer()));
				close();
			}, this.left, y + 68, WIDTH, 20));
			addDrawableChild(SkinButton.of(SkinButton.DARK, Text.translatable("golfgti.dancer.play", Tipping.BED), pressed -> {
				ClientPlayNetworking.send(new dev.golfgti.net.PlayStartPayload(this.offer.dancer()));
				close();
			}, this.left, y + 90, WIDTH, 20));
		}
	}

	private String name(int look) {
		return look < this.offer.names().size() ? this.offer.names().get(look) : "";
	}

	private int cardAt(double mouseX, double mouseY) {
		if (mouseY < this.top || mouseY >= this.top + CARD_H) {
			return -1;
		}
		for (int i = 0; i < DancerEntity.LOOKS; i++) {
			int x = this.left + i * (CARD_W + GAP);
			if (mouseX >= x && mouseX < x + CARD_W) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int card = cardAt(mouseX, mouseY);
		if (button == 0 && card >= 0) {
			if (card != this.look) {
				this.look = card;
				clearAndInit();
			}
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public void tick() {
		for (DancerEntity figure : this.figures) {
			if (figure != null) {
				figure.age++;
			}
		}
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		GuiKit.nine(context, GuiKit.PANEL_DARK, this.left - 12, this.top - 30, WIDTH + 24, CARD_H + (this.offer.adult() ? 164 : 112));
		GuiKit.nine(context, GuiKit.BAND, this.left - 6, this.top - 25, WIDTH + 12, 20);
		int hover = cardAt(mouseX, mouseY);
		for (int i = 0; i < DancerEntity.LOOKS; i++) {
			int x = this.left + i * (CARD_W + GAP);
			if (i == this.look) {
				context.fill(x - 2, this.top - 2, x + CARD_W + 2, this.top + CARD_H + 2, 0xFFE84C9A);
			}
			context.fill(x, this.top, x + CARD_W, this.top + CARD_H, i == this.look ? 0xFF2A1426 : i == hover ? 0xFF241C28 : 0xFF16121A);
		}
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.top - 19, 0xFFFFFF);
		for (int i = 0; i < DancerEntity.LOOKS; i++) {
			int x = this.left + i * (CARD_W + GAP);
			if (this.figures[i] != null) {
				InventoryScreen.drawEntity(context, x, this.top, x + CARD_W, this.top + CARD_H - 14, 42, 0.0625f, mouseX, mouseY, this.figures[i]);
			}
			context.drawCenteredTextWithShadow(this.textRenderer, name(i), x + CARD_W / 2, this.top + CARD_H - 12, i == this.look ? 0xFFE84C9A : 0xFFD8D0DC);
		}
		context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.dancer.costume"), this.width / 2, this.top + CARD_H + 8, 0xFFB8B0BC);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
