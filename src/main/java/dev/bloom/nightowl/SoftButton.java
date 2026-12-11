package dev.bloom.nightowl;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public final class SoftButton extends Button {
    private static final int RADIUS = 5;

    private static final int BODY_TOP        = argb(165, 84, 70, 205);
    private static final int BODY_BOTTOM     = argb(185, 46, 36, 135);
    private static final int BODY_TOP_HOT    = argb(215, 126, 108, 255);
    private static final int BODY_BOTTOM_HOT = argb(225, 78, 60, 205);
    private static final int BORDER          = argb(120, 170, 150, 255);
    private static final int BORDER_HOT      = argb(230, 205, 190, 255);
    private static final int GLOW            = argb(255, 120, 100, 255);

    private float hover;

    public SoftButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, Supplier::get);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();

        boolean over = this.active && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        boolean lit = over || (this.active && this.isFocused());
        hover += ((lit ? 1f : 0f) - hover) * 0.28f;

        for (int i = 3; i >= 1; i--) {
            int a = Math.round((8 + 26 * hover) / i);
            roundedFill(g, x - i, y - i, x + w + i, y + h + i, RADIUS + i, withAlpha(GLOW, a), withAlpha(GLOW, a));
        }

        int border = lerpColour(BORDER, BORDER_HOT, hover);
        if (!this.active) border = argb(70, 150, 150, 170);
        roundedFill(g, x - 1, y - 1, x + w + 1, y + h + 1, RADIUS + 1, border, border);

        int top = lerpColour(BODY_TOP, BODY_TOP_HOT, hover);
        int bottom = lerpColour(BODY_BOTTOM, BODY_BOTTOM_HOT, hover);
        if (!this.active) {
            top = argb(120, 70, 66, 100);
            bottom = argb(130, 40, 38, 70);
        }
        roundedFill(g, x, y, x + w, y + h, RADIUS, top, bottom);

        g.fill(x + RADIUS, y + 1, x + w - RADIUS, y + 2, argb(55, 255, 255, 255));

        Minecraft mc = Minecraft.getInstance();
        int textColour = !this.active ? 0xFF8C88A8 : (lit ? 0xFFFFFFFF : 0xFFE0DBFF);
        g.centeredText(mc.font, getMessage().getString(),
                x + w / 2, y + (h - mc.font.lineHeight) / 2 + 1, textColour);
    }

    private static void roundedFill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1,
                                    int radius, int topColour, int bottomColour) {
        int height = y1 - y0;
        if (height <= 0) return;
        int r = Math.max(0, Math.min(radius, Math.min(height, x1 - x0) / 2));
        for (int row = 0; row < height; row++) {
            int d = Math.min(row, height - 1 - row);
            int inset = 0;
            if (d < r) {
                double dy = r - d - 0.5;
                double dx = Math.sqrt(Math.max(0.0, (double) r * r - dy * dy));
                inset = (int) Math.ceil(r - dx);
            }
            float t = height <= 1 ? 0f : (float) row / (height - 1);
            g.fill(x0 + inset, y0 + row, x1 - inset, y0 + row + 1, lerpColour(topColour, bottomColour, t));
        }
    }

    private static int argb(int a, int r, int g, int b) {
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    private static int withAlpha(int colour, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (colour & 0x00FFFFFF);
    }

    private static int lerpColour(int from, int to, float t) {
        int a = Math.round(lerp(from >>> 24, to >>> 24, t));
        int r = Math.round(lerp((from >> 16) & 255, (to >> 16) & 255, t));
        int g = Math.round(lerp((from >> 8) & 255, (to >> 8) & 255, t));
        int b = Math.round(lerp(from & 255, to & 255, t));
        return argb(a, r, g, b);
    }

    private static float lerp(int a, int b, float t) {
        return a + (b - a) * t;
    }
}
