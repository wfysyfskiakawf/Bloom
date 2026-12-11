package dev.bloom.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Vig {
	private Vig() {}

	public static final int BG = 0xFF171717;
	public static final int FRAME = 0xFF262626;
	public static final int TOPBAR = 0xFF222222;
	public static final int DIVIDER = 0xFF2B2B2B;
	public static final int CARD = 0xFF222222;
	public static final int CARD_BORDER = 0xFF3C3C3C;
	public static final int BOX = 0xFF1A1A1A;
	public static final int BOX_BORDER = 0xFF555555;
	public static final int BLUE = 0xFF1E90FF;
	public static final int TEXT = 0xFFFFFFFF;
	public static final int TEXT_SIDE = 0xFFD9D9D9;
	public static final int TEXT_DIM = 0xFFB0B0B0;
	public static final int TEXT_OFF = 0xFF777777;
	public static final int LINE = 0xFF8C8C8C;
	public static final int SCROLL = 0xFF3A3A3A;
	public static final int KNOB = 0xFFE6E6E6;

	public static void border(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int fill, int border) {
		g.fill(x0, y0, x1, y1, border);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
	}

	public static int lerp(int from, int to, float t) {
		int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
		int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
		int g = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
		return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
	}
}
