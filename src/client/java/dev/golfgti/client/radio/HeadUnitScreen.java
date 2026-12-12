package dev.golfgti.client.radio;

import dev.golfgti.client.GuiKit;
import dev.golfgti.client.SkinButton;
import dev.golfgti.entity.GolfEntity;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/**
 * The head unit's front panel: an amber display, transport and volume keys, and the list of the player's own
 * tracks. Everything it does goes through the server, so the other occupants hear the same thing.
 */
public class HeadUnitScreen extends Screen {
	private static final int WIDTH = 264;
	private static final int HEIGHT = 190;
	private static final int ROW = 12;
	private static final int ROWS = 6;
	private static final int AMBER = 0xFFFFB84A;
	private static final int AMBER_DIM = 0xFF7A5520;

	private final GolfEntity car;
	private List<String> tracks = List.of();
	private String playlist = "";
	private ButtonWidget shuffleButton;
	private ButtonWidget playlistButton;
	private int scroll;
	private boolean scanned;
	private String resolvedTrack;
	private java.nio.file.Path resolvedFile;
	private int left;
	private int top;

	public HeadUnitScreen(GolfEntity car) {
		super(Text.translatable("screen.golfgti.head_unit"));
		this.car = car;
	}

	@Override
	protected void init() {
		this.left = (this.width - WIDTH) / 2;
		this.top = (this.height - HEIGHT) / 2;
		if (!this.scanned) {
			this.scanned = true;
			TrackLibrary.rescan();
		}
		// Open on the playlist of whatever is playing
		if (!this.car.getRadioTrack().isEmpty() && TrackLibrary.tracks().contains(this.car.getRadioTrack())) {
			this.playlist = TrackLibrary.playlist(this.car.getRadioTrack());
		}
		showPlaylist();
		int y = this.top + 56;
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.literal("<<"), button -> step(-1), this.left + 12, y, 28, 18));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.literal("\u25B6 / \u25A0"), button -> playOrStop(), this.left + 43, y, 40, 18));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.literal(">>"), button -> step(1), this.left + 86, y, 28, 18));
		this.shuffleButton = addDrawableChild(SkinButton.of(SkinButton.KEY, shuffleLabel(), button -> {
			RadioPlayer.shuffle = !RadioPlayer.shuffle;
			button.setMessage(shuffleLabel());
		}, this.left + 117, y, 55, 18));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.literal("\u2212"), button -> volume(-1), this.left + 176, y, 36, 18));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.literal("+"), button -> volume(1), this.left + 216, y, 36, 18));
		int bottom = this.top + HEIGHT - 26;
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.radio.folder"), button -> Util.getOperatingSystem().open(TrackLibrary.folder().toFile()),
					this.left + 12, bottom, 60, 18));
		this.playlistButton = addDrawableChild(SkinButton.of(SkinButton.KEY, playlistLabel(), button -> {
			List<String> lists = TrackLibrary.playlists();
			this.playlist = lists.get((lists.indexOf(this.playlist) + 1) % lists.size());
			showPlaylist();
			button.setMessage(playlistLabel());
		}, this.left + 75, bottom, 112, 18));
		addDrawableChild(SkinButton.of(SkinButton.KEY, Text.translatable("golfgti.radio.rescan"), button -> {
			TrackLibrary.rescan();
			showPlaylist();
			this.playlistButton.setMessage(playlistLabel());
		}, this.left + 190, bottom, 62, 18));
	}

	private void showPlaylist() {
		if (!TrackLibrary.playlists().contains(this.playlist)) {
			this.playlist = "";
		}
		this.tracks = TrackLibrary.tracks(this.playlist);
		this.scroll = 0;
	}

	private Text shuffleLabel() {
		return Text.translatable(RadioPlayer.shuffle ? "golfgti.radio.shuffle" : "golfgti.radio.in_order");
	}

	private Text playlistLabel() {
		return this.playlist.isEmpty() ? Text.translatable("golfgti.radio.all_tracks") : Text.literal(this.textRenderer.trimToWidth(this.playlist.replace('_', ' '), 104));
	}

	/** Length of the playing track in seconds, or 0 while that is not known. */
	/** Looks the playing track's file up again only when the track changes or its file is still missing. */
	private void resolve() {
		String track = this.car.getRadioTrack();
		if (!track.equals(this.resolvedTrack) || this.resolvedFile == null) {
			this.resolvedTrack = track;
			this.resolvedFile = track.isEmpty() ? null : TrackLibrary.find(track);
		}
	}

	private float length() {
		java.nio.file.Path file = this.resolvedFile;
		return file == null ? 0f : TrackLibrary.duration(file);
	}

	private static String clock(float seconds) {
		int whole = Math.max(0, (int) seconds);
		return whole / 60 + ":" + (whole % 60 < 10 ? "0" : "") + whole % 60;
	}

	private void play(String track) {
		RadioPlayer.send(track, this.car.getRadioVolume(), true);
	}

	private void playOrStop() {
		if (!this.car.getRadioTrack().isEmpty()) {
			RadioPlayer.send("", this.car.getRadioVolume(), false);
		} else if (!this.tracks.isEmpty()) {
			play(this.tracks.get(0));
		}
	}

	private void step(int direction) {
		String current = this.car.getRadioTrack();
		String next = TrackLibrary.neighbour(current.isEmpty() && !this.tracks.isEmpty() ? this.tracks.get(0) : current, direction, RadioPlayer.shuffle);
		if (next != null) {
			play(next);
		}
	}

	private void volume(int change) {
		RadioPlayer.send(this.car.getRadioTrack(), MathHelper.clamp(this.car.getRadioVolume() + change, 0, GolfEntity.RADIO_MAX_VOLUME), false);
	}

	@Override
	public void tick() {
		if (this.client == null || this.client.player == null || this.client.player.getVehicle() != this.car) {
			close();
			return;
		}
		resolve();
	}

	private int listTop() {
		return this.top + 82;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		// The bar under the title: click where in the track to go
		float length = length();
		if (button == 0 && length > 0f && mouseX >= this.left + 16 && mouseX < this.left + WIDTH - 16 && mouseY >= this.top + 26 && mouseY < this.top + 34) {
			RadioPlayer.seek(this.car, (float) ((mouseX - this.left - 16) / (WIDTH - 32)) * length);
			return true;
		}
		if (button == 0 && mouseX >= this.left + 12 && mouseX < this.left + WIDTH - 12 && mouseY >= listTop() && mouseY < listTop() + ROWS * ROW) {
			int index = this.scroll + (int) ((mouseY - listTop()) / ROW);
			if (index < this.tracks.size()) {
				play(this.tracks.get(index));
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		this.scroll = MathHelper.clamp(this.scroll - (int) Math.signum(verticalAmount), 0, Math.max(0, this.tracks.size() - ROWS));
		return true;
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		// Faceplate, display window and track list well
		GuiKit.nine(context, GuiKit.PANEL_FACE, this.left, this.top, WIDTH, HEIGHT);
		GuiKit.nine(context, GuiKit.PANEL_LCD, this.left + 10, this.top + 10, WIDTH - 20, 42);
		GuiKit.nine(context, GuiKit.PANEL_LCD, this.left + 10, listTop() - 4, WIDTH - 20, ROWS * ROW + 8);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		String playing = this.car.getRadioTrack();
		int inner = WIDTH - 32;

		// Display: what is playing, and the volume as a row of bars
		Text line;
		if (playing.isEmpty()) {
			line = Text.translatable("golfgti.radio.stopped");
		} else if (this.resolvedFile == null) {
			line = Text.translatable("golfgti.radio.missing", TrackLibrary.displayName(playing));
		} else {
			line = Text.translatable("golfgti.radio.now_playing", TrackLibrary.displayName(playing));
		}
		context.drawText(this.textRenderer, this.textRenderer.trimToWidth(line.getString(), inner), this.left + 16, this.top + 17, AMBER, true);
		context.drawText(this.textRenderer, Text.translatable("golfgti.radio.volume"), this.left + 16, this.top + 35, AMBER, true);
		int bars = this.left + 16 + this.textRenderer.getWidth(Text.translatable("golfgti.radio.volume")) + 6;
		for (int i = 0; i < GolfEntity.RADIO_MAX_VOLUME; i++) {
			context.fill(bars + i * 6, this.top + 35, bars + i * 6 + 4, this.top + 43, i < this.car.getRadioVolume() ? AMBER : AMBER_DIM);
		}
		String count = "";
		if (!this.tracks.isEmpty()) {
			int index = this.tracks.indexOf(playing);
			count = (index < 0 ? "--" : Integer.toString(index + 1)) + "/" + this.tracks.size();
		}
		if (!playing.isEmpty()) {
			// How far through the track, as a bar to click on and as a clock
			float length = length();
			float at = this.car.getRadioPosition() / 20f;
			context.fill(this.left + 16, this.top + 29, this.left + WIDTH - 16, this.top + 31, AMBER_DIM);
			if (length > 0f) {
				int done = (int) (inner * MathHelper.clamp(at / length, 0f, 1f));
				context.fill(this.left + 16, this.top + 29, this.left + 16 + done, this.top + 31, AMBER);
				context.fill(this.left + 15 + done, this.top + 27, this.left + 17 + done, this.top + 33, AMBER);
				count = clock(Math.min(at, length)) + " / " + clock(length) + "   " + count;
			} else {
				count = clock(at) + "   " + count;
			}
		}
		context.drawText(this.textRenderer, count, this.left + WIDTH - 16 - this.textRenderer.getWidth(count), this.top + 35, AMBER, true);
		levels(context, bars + GolfEntity.RADIO_MAX_VOLUME * 6 + 6, this.left + WIDTH - 20 - this.textRenderer.getWidth(count), playing);

		if (this.tracks.isEmpty()) {
			context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("golfgti.radio.no_tracks"), this.left + WIDTH / 2, listTop() + 14, 0xFFD8B070);
			context.drawTextWrapped(this.textRenderer, Text.translatable("golfgti.radio.hint"), this.left + 18, listTop() + 30, inner, 0xFF8A7048);
			return;
		}
		for (int row = 0; row < ROWS && this.scroll + row < this.tracks.size(); row++) {
			String track = this.tracks.get(this.scroll + row);
			int y = listTop() + row * ROW;
			boolean hovered = mouseX >= this.left + 12 && mouseX < this.left + WIDTH - 12 && mouseY >= y && mouseY < y + ROW;
			boolean current = track.equals(playing);
			if (current) {
				GuiKit.nine(context, GuiKit.ROW_LCD_PICKED, this.left + 13, y, WIDTH - 26, ROW);
			} else if (hovered) {
				context.fill(this.left + 14, y, this.left + WIDTH - 14, y + ROW, 0x24FFB84A);
			}
			String name = this.textRenderer.trimToWidth((current ? "\u25B6 " : "") + TrackLibrary.displayName(track), inner);
			context.drawText(this.textRenderer, name, this.left + 16, y + 2, current ? AMBER : hovered ? 0xFFFFD890 : 0xFFA89880, false);
		}
		if (this.tracks.size() > ROWS) {
			// Scroll position
			int span = ROWS * ROW;
			int thumb = Math.max(8, span * ROWS / this.tracks.size());
			int offset = (span - thumb) * this.scroll / (this.tracks.size() - ROWS);
			GuiKit.scrollbar(context, false, this.left + WIDTH - 20, listTop(), span, listTop() + offset, thumb);
		}
	}

	/** A row of level bars between the volume and the clock; they only dance while something plays. */
	private void levels(DrawContext context, int from, int to, String playing) {
		int count = Math.min(8, (to - from - 6) / 5);
		if (count < 3) {
			return;
		}
		double t = Util.getMeasuringTimeMs() / 1000.0;
		float gain = this.car.getRadioVolume() / (float) GolfEntity.RADIO_MAX_VOLUME;
		boolean live = !playing.isEmpty() && this.resolvedFile != null;
		int x = from + (to - from - count * 5 + 1) / 2;
		for (int i = 0; i < count; i++) {
			int lit = 0;
			if (live) {
				double wave = Math.abs(Math.sin(t * (2.1 + i * 0.73) + i * 1.9)) * 0.6 + Math.abs(Math.sin(t * (4.3 - i * 0.31) + i)) * 0.4;
				lit = Math.round((float) wave * 3f * (0.35f + 0.65f * gain));
			}
			for (int seg = 0; seg < 3; seg++) {
				int y = this.top + 41 - seg * 3;
				context.fill(x + i * 5, y, x + i * 5 + 4, y + 2, seg < lit ? (seg == 2 ? 0xFFFFE0A0 : AMBER) : AMBER_DIM);
			}
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
