package dev.bloom.icantee;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AlertOverlay {
    private AlertOverlay() {}

    private static final Map<AlertType, Long> ACTIVE = new ConcurrentHashMap<>();

    public static void start(AlertType type) {
        ACTIVE.put(type, System.currentTimeMillis());
    }

    public static void drawHud(GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().gui.screen() != null) return;
        draw(g);
    }

    public static void drawOverScreen(GuiGraphicsExtractor g) {
        if (IcanteeConfig.get().showOverScreens) draw(g);
    }

    private static void draw(GuiGraphicsExtractor g) {
        if (ACTIVE.isEmpty()) return;
        IcanteeConfig cfg = IcanteeConfig.get();
        long now = System.currentTimeMillis();
        for (AlertType type : AlertType.values()) {
            Long start = ACTIVE.get(type);
            if (start == null) continue;
            IcanteeConfig.Cat c = cfg.cat(type);
            long elapsed = now - start;
            if (!c.enabled || elapsed >= c.durationMs) {
                ACTIVE.remove(type);
                continue;
            }
            drawOne(g, type, c, elapsed);
        }
    }

    public static float[] layout(IcanteeConfig.Cat c, int w, int h, int textWidth) {
        float scale = Math.min(c.scale, w * 0.95f / Math.max(1, textWidth));
        float x = w * c.horizontalPosition - textWidth * scale / 2f;
        x = Logic.clamp(x, 0f, Math.max(0f, w - textWidth * scale));
        float y = h * c.verticalPosition - 9f * scale / 2f;
        return new float[] {x, y, scale};
    }

    private static void drawOne(GuiGraphicsExtractor g, AlertType type, IcanteeConfig.Cat c, long elapsed) {
        float vis = Logic.visibility(c.blinkMode, elapsed, c.blinkOnMs, c.blinkOffMs, c.durationMs, c.pulseMin);
        if (vis <= 0.01f) return;
        boolean on = Logic.onPhase(elapsed, c.blinkOnMs, c.blinkOffMs);
        int w = g.guiWidth();
        int h = g.guiHeight();

        if (c.flash) {
            int flash = Logic.withAlpha(Logic.parseColor(c.flashColor, 0xFFFFFFFF), c.flashAlpha * vis);
            if ((flash >>> 24) >= 4) g.fill(0, 0, w, h, flash);
        }

        if (c.text == null || c.text.isEmpty()) return;
        String base = (c.blinkMode == IcanteeConfig.BlinkMode.ALTERNATE && !on) ? c.color2 : c.color;
        int argb = Logic.withAlpha(Logic.parseColor(base, 0xFFFFFFFF), vis);
        if ((argb >>> 24) < 4) return;

        Font font = Minecraft.getInstance().font;
        int textWidth = font.width(c.text);
        if (textWidth <= 0) return;
        float[] pos = layout(c, w, h, textWidth);
        float x = pos[0], y = pos[1], scale = pos[2];

        if (c.leapAnchor != IcanteeConfig.AlertAnchor.OFF) {
            int q = LeapHighlight.leapIndex(type);
            if (q >= 0) {
                int[] r = LeapHighlight.quadrant(g, IcanteeConfig.get().leap, q);
                int qw = Math.max(1, r[2] - r[0]);
                scale = Math.min(c.scale, qw * 0.95f / textWidth);
                float tw = textWidth * scale, th = 9f * scale;
                if (c.leapAnchor == IcanteeConfig.AlertAnchor.CORNER) {
                    boolean right = q % 2 == 1, bottom = q / 2 == 1;
                    x = right ? r[2] - tw - 6 : r[0] + 6;
                    y = bottom ? r[3] - th - 6 : r[1] + 6;
                } else {
                    x = (r[0] + r[2]) / 2f - tw / 2f;
                    y = (r[1] + r[3]) / 2f - th / 2f;
                }
            }
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, c.text, 0, 0, argb, c.shadow);
        g.pose().popMatrix();
    }
}
