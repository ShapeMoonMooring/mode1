package dev.golfgti.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.golfgti.GolfGti;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Drawing for the shared widget sheet (textures/gui/widgets.png, laid out by tools/gen_gui.py). */
public final class GuiKit {
	public static final Identifier WIDGETS = GolfGti.id("textures/gui/widgets.png");
	private static final int SHEET = 256;

	/** A nine-slice cut from the sheet: its rectangle, the border width, and whether the middle repeats vertically or stretches. */
	public record Slice(int u, int v, int w, int h, int border, boolean tileY) {
	}

	public static final Slice PANEL_DARK = new Slice(0, 0, 28, 28, 6, true);
	public static final Slice PANEL_PAPER = new Slice(32, 0, 28, 28, 6, true);
	public static final Slice PANEL_FACE = new Slice(64, 0, 28, 28, 6, true);
	public static final Slice PANEL_LCD = new Slice(96, 0, 28, 28, 6, true);
	public static final Slice BAND = new Slice(128, 0, 24, 20, 4, false);

	public static final Slice ROW_DARK_HOVER = row(0);
	public static final Slice ROW_DARK_PICKED = row(1);
	public static final Slice ROW_PAPER_HOVER = row(2);
	public static final Slice ROW_PAPER_PICKED = row(3);
	public static final Slice ROW_CARD = row(4);
	public static final Slice ROW_CARD_HOVER = row(5);
	public static final Slice ROW_LCD_PICKED = row(6);

	public static final int SEP_DARK = 0;
	public static final int SEP_PAPER = 16;
	public static final int SEP_ORANGE = 32;

	private GuiKit() {
	}

	private static Slice row(int n) {
		return new Slice(24 * n, 80, 24, 16, 4, false);
	}

	/** Button faces: 0 dark, 1 rubber key, 2 leather; state 0 normal, 1 hovered, 2 pressed, 3 disabled. */
	public static Slice button(int kind, int state) {
		return new Slice((kind == 1 ? 96 : 0) + 24 * state, kind == 2 ? 56 : 32, 24, 20, 4, false);
	}

	private static void tex(DrawContext context, int x, int y, int w, int h, int u, int v, int rw, int rh) {
		if (w > 0 && h > 0) {
			context.drawTexture(WIDGETS, x, y, w, h, (float) u, (float) v, rw, rh, SHEET, SHEET);
		}
	}

	private static void tile(DrawContext context, int x, int y, int w, int h, int u, int v, int rw, int rh, boolean tileX, boolean tileY) {
		int stepX = tileX ? rw : w;
		int stepY = tileY ? rh : h;
		for (int dy = 0; dy < h; dy += stepY) {
			int ch = Math.min(stepY, h - dy);
			for (int dx = 0; dx < w; dx += stepX) {
				int cw = Math.min(stepX, w - dx);
				tex(context, x + dx, y + dy, cw, ch, u, v, tileX ? cw : rw, tileY ? ch : rh);
			}
		}
	}

	/** Draws the slice over the given rectangle; corners keep their size, edges and the middle repeat. */
	public static void nine(DrawContext context, Slice s, int x, int y, int w, int h) {
		RenderSystem.enableBlend();
		int b = s.border();
		if (w < 2 * b || h < 2 * b) {
			tex(context, x, y, w, h, s.u(), s.v(), s.w(), s.h());
			return;
		}
		int cw = s.w() - 2 * b;
		int ch = s.h() - 2 * b;
		int mw = w - 2 * b;
		int mh = h - 2 * b;
		tex(context, x, y, b, b, s.u(), s.v(), b, b);
		tex(context, x + w - b, y, b, b, s.u() + s.w() - b, s.v(), b, b);
		tex(context, x, y + h - b, b, b, s.u(), s.v() + s.h() - b, b, b);
		tex(context, x + w - b, y + h - b, b, b, s.u() + s.w() - b, s.v() + s.h() - b, b, b);
		tile(context, x + b, y, mw, b, s.u() + b, s.v(), cw, b, true, false);
		tile(context, x + b, y + h - b, mw, b, s.u() + b, s.v() + s.h() - b, cw, b, true, false);
		tile(context, x, y + b, b, mh, s.u(), s.v() + b, b, ch, false, s.tileY());
		tile(context, x + w - b, y + b, b, mh, s.u() + s.w() - b, s.v() + b, b, ch, false, s.tileY());
		tile(context, x + b, y + b, mw, mh, s.u() + b, s.v() + b, cw, ch, true, s.tileY());
	}

	/** A scroll bar: groove and thumb, drawn as three parts each so the caps stay round. */
	public static void scrollbar(DrawContext context, boolean paper, int x, int y, int height, int thumbY, int thumbHeight) {
		RenderSystem.enableBlend();
		bar(context, paper ? 8 : 0, x, y, height);
		bar(context, paper ? 24 : 16, x, thumbY, thumbHeight);
	}

	private static void bar(DrawContext context, int u, int x, int y, int h) {
		if (h < 6) {
			tex(context, x, y, 6, h, u, 100, 6, 16);
			return;
		}
		tex(context, x, y, 6, 3, u, 100, 6, 3);
		tile(context, x, y + 3, 6, h - 6, u, 103, 6, 10, false, true);
		tex(context, x, y + h - 3, 6, 3, u, 113, 6, 3);
	}

	/** A one pixel groove, tiled across the width; kind is one of the SEP constants. */
	public static void separator(DrawContext context, int kind, int x, int y, int w) {
		RenderSystem.enableBlend();
		tile(context, x, y, w, 2, kind, 120, 16, 2, true, false);
	}

	/** The 32px knob, turned by the given angle about its centre. */
	public static void knob(DrawContext context, int cx, int cy, float degrees) {
		RenderSystem.enableBlend();
		MatrixStack matrices = context.getMatrices();
		matrices.push();
		matrices.translate(cx, cy, 0);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees));
		tex(context, -16, -16, 32, 32, 0, 128, 32, 32);
		matrices.pop();
	}

	/** The turned-down corner of a paper page, drawn with its bottom right at the given corner. */
	public static void dogEar(DrawContext context, int right, int bottom) {
		RenderSystem.enableBlend();
		tex(context, right - 24, bottom - 24, 24, 24, 40, 128, 24, 24);
	}
}
