package dev.bloom.icantee;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class LeapHighlight {
    private LeapHighlight() {}

    private static final Pattern PLAYER_NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Map<String, Field> FIELDS = new HashMap<>();

    public static boolean isLeapScreen(AbstractContainerScreen<?> screen) {
        String title = screen.getTitle() == null ? null : screen.getTitle().getString();
        return title != null && (title.contains("Leap") || "Teleport to Player".equals(title));
    }

    public static void drawHud(GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().gui.screen() != null) return;
        drawRecore(g);
    }

    public static void drawHudOverScreen(net.minecraft.client.gui.screens.Screen s, GuiGraphicsExtractor g) {
        IcanteeConfig.Leap leap = IcanteeConfig.get().leap;
        if (!leap.hudOverMenus) return;
        if (!leap.hudOverLeap && s instanceof AbstractContainerScreen<?> c && isLeapScreen(c)) return;
        drawRecore(g);
    }

    private static void drawRecore(GuiGraphicsExtractor g) {
        IcanteeConfig cfg = IcanteeConfig.get();
        IcanteeConfig.Leap leap = cfg.leap;
        if (!cfg.enabled || !leap.hudEnabled) return;
        List<Detector.Hit> hits = Detector.hits();
        if (hits.isEmpty()) return;
        List<String> order = OdinBridge.leapOrder();
        if (order == null) {
            long t = System.currentTimeMillis();
            if (t - lastDiag > 4000) { lastDiag = t; Icantee.LOGGER.info("[icantee] Odin leap order unavailable - glow cannot be placed"); }
            return;
        }

        long now = System.currentTimeMillis();
        int w = g.guiWidth(), h = g.guiHeight();
        Set<Integer> drawn = new HashSet<>();
        int shown = 0;
        for (Detector.Hit hit : hits) {
            if (!cfg.cat(hit.type).enabled) continue;
            int i = -1;
            for (int k = 0; k < order.size(); k++) if (order.get(k).equalsIgnoreCase(hit.name)) { i = k; break; }
            if (i < 0 || i > 3) {
                if (now - lastDiag > 4000) {
                    lastDiag = now;
                    Icantee.LOGGER.info("[icantee] no leap quadrant for " + hit.name + " (Odin order " + order + ")");
                }
                continue;
            }
            if (!leap.hudAllPlayers && shown >= 1) break;
            shown++;

            float f = 1f;
            if (leap.hudFadeInMs > 0) f *= Logic.clamp((now - hit.since) / (float) leap.hudFadeInMs, 0f, 1f);
            if (leap.hudPulse) {
                double wave = 0.5 + 0.5 * Math.sin(now / 1000.0 * leap.hudPulseSpeed * Math.PI);
                f *= (float) (leap.hudPulseMin + (1 - leap.hudPulseMin) * wave);
            }
            if (f <= 0f) continue;
            int color = Logic.withAlpha(Logic.parseColor(cfg.cat(hit.type).hudColor, 0xCCFFAA00), f);

            boolean right = i % 2 == 1, bottom = i / 2 == 1;
            int gap = leap.quadrantGap;
            int qx1 = right ? w / 2 + gap : 0, qx2 = right ? w : w / 2 - gap;
            int qy1 = bottom ? h / 2 + gap : 0, qy2 = bottom ? h : h / 2 - gap;
            int cx, cy;

            switch (leap.hudStyle) {
                case EDGE_GLOW: {

                    int d = Math.max(2, Math.min(w, h) * leap.hudDepth / 100);
                    int hx1 = right ? w / 2 : 0, hx2 = right ? w : w / 2;
                    int vy1 = bottom ? h / 2 : 0, vy2 = bottom ? h : h / 2;
                    if (!drawn.add(i)) break;
                    if (bottom) fadeRect(g, hx1, h - d, hx2, h, color, 0, 1);
                    else fadeRect(g, hx1, 0, hx2, d, color, 0, -1);
                    if (right) fadeRect(g, w - d, vy1, w, vy2, color, 1, 0);
                    else fadeRect(g, 0, vy1, d, vy2, color, -1, 0);
                    qx1 = hx1; qx2 = hx2; qy1 = vy1; qy2 = vy2;
                    break;
                }
                case VERTICAL: {
                    if (!drawn.add(right ? 1 : 0)) break;
                    g.fill(0, qy1, w, qy2, color);
                    qx1 = 0; qx2 = w;
                    break;
                }
                case SIDE: {
                    if (!drawn.add(bottom ? 2 : 0)) break;
                    g.fill(qx1, 0, qx2, h, color);
                    qy1 = 0; qy2 = h;
                    break;
                }
                default: {
                    if (!drawn.add(i)) break;
                    g.fill(qx1, qy1, qx2, qy2, color);
                }
            }
            cx = (qx1 + qx2) / 2;
            cy = (qy1 + qy2) / 2;

            if (leap.hudShowName) {
                Minecraft mc = Minecraft.getInstance();
                String label = hit.name;
                float sc = Math.max(0.5f, leap.hudNameScale);
                g.pose().pushMatrix();
                g.pose().translate(cx - mc.font.width(label) * sc / 2f, cy - 9f * sc / 2f);
                g.pose().scale(sc, sc);
                g.text(mc.font, label, 0, 0, 0xFFFFFFFF, true);
                g.pose().popMatrix();
            }
        }
    }

    private static void fadeRect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int argb, int dx, int dy) {
        final int steps = 24;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        int layerAlpha = Math.round((float) (1.0 - Math.pow(1.0 - a, 1.0 / steps)) * 255f);
        if (layerAlpha <= 0) return;
        int layer = (layerAlpha << 24) | (argb & 0xFFFFFF);
        for (int k = 0; k < steps; k++) {
            float f = (steps - k) / (float) steps;
            int dw = (int) ((x2 - x1) * f), dh = (int) ((y2 - y1) * f);
            int rx1 = dx == 1 ? x2 - dw : x1;
            int rx2 = dx == -1 ? x1 + dw : x2;
            int ry1 = dy == 1 ? y2 - dh : y1;
            int ry2 = dy == -1 ? y1 + dh : y2;
            if (rx2 > rx1 && ry2 > ry1) g.fill(rx1, ry1, rx2, ry2, layer);
        }
    }

    private static Object loggedScreen;
    private static long lastDiag;

    public static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
        IcanteeConfig cfg = IcanteeConfig.get();
        IcanteeConfig.Leap leap = cfg.leap;
        if (!cfg.enabled || !leap.enabled || !isLeapScreen(screen)) return;

        Map<String, AlertType> wanted = new HashMap<>();
        for (AlertType t : AlertType.values()) {
            if (!cfg.cat(t).enabled) continue;
            for (String n : Detector.names(t)) wanted.putIfAbsent(n.toLowerCase(Locale.ROOT), t);
        }

        List<String> odin = OdinBridge.leapOrder();
        boolean quadrants = leap.layout == IcanteeConfig.LeapLayout.QUADRANT
            || (leap.layout == IcanteeConfig.LeapLayout.AUTO && odin != null);

        if (loggedScreen != screen) {
            loggedScreen = screen;
            Icantee.LOGGER.info("[icantee] leap menu opened: title='" + screen.getTitle().getString()
                + "' tracked=" + wanted + " odinOrder=" + odin + " quadrants=" + quadrants);
        }
        if (wanted.isEmpty()) return;

        if (quadrants && odin != null) {

            float pl = pulseFactor(leap);
            for (Map.Entry<String, AlertType> e : wanted.entrySet()) {
                int index = -1;
                for (int k = 0; k < odin.size(); k++) if (odin.get(k).equalsIgnoreCase(e.getKey())) { index = k; break; }
                if (index < 0 || index > 3) continue;
                int[] r = quadrant(g, leap, index);
                drawTarget(g, cfg.cat(e.getValue()), e.getValue(), r[0], r[1], r[2], r[3], pl);
            }
            return;
        }

        NonNullList<Slot> slots = screen.getMenu().slots;
        int menuSlots = Math.max(0, slots.size() - 36);
        int left = fieldInt(screen, "leftPos", (screen.width - 176) / 2);
        int top = fieldInt(screen, "topPos", (screen.height - (114 + (menuSlots / 9) * 18)) / 2);

        float pulse = pulseFactor(leap);

        int headIndex = 0;
        for (int i = 0; i < menuSlots; i++) {
            Slot slot = slots.get(i);
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) continue;
            String name = Logic.stripFormatting(stack.getHoverName().getString());
            if (!PLAYER_NAME.matcher(name).matches()) continue;
            int slotOrder = headIndex++;
            AlertType type = wanted.get(name.toLowerCase(Locale.ROOT));
            if (type == null) continue;

            int x1, y1, x2, y2, pad;
            if (quadrants) {
                int index = slotOrder;
                if (odin != null) {
                    index = -1;
                    for (int k = 0; k < odin.size(); k++) if (odin.get(k).equalsIgnoreCase(name)) { index = k; break; }
                }
                if (index < 0 || index > 3) continue;
                int[] r = quadrant(g, leap, index);
                x1 = r[0]; y1 = r[1]; x2 = r[2]; y2 = r[3];
                pad = 0;
            } else {
                x1 = left + slot.x;
                y1 = top + slot.y;
                x2 = x1 + 16;
                y2 = y1 + 16;
                pad = leap.expand;
            }
            drawTarget(g, cfg.cat(type), type, x1 - pad, y1 - pad, x2 + pad, y2 + pad, pulse);
        }
    }

    public static int leapIndex(AlertType type) {
        for (Detector.Hit h : Detector.hits()) {
            if (h.type != type) continue;
            int i = OdinBridge.indexOf(h.name);
            if (i >= 0) return i;
        }
        return -1;
    }

    private static float pulseFactor(IcanteeConfig.Leap leap) {
        if (!leap.pulse) return 1f;
        double wave = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 1000.0 * leap.pulseSpeed * Math.PI);
        return (float) (leap.pulseMin + (1 - leap.pulseMin) * wave);
    }

    public static int[] quadrant(GuiGraphicsExtractor g, IcanteeConfig.Leap leap, int index) {
        int halfW = g.guiWidth() / 2, halfH = g.guiHeight() / 2;
        boolean right = index % 2 == 1, bottom = index / 2 == 1;
        return new int[] {
            right ? halfW + leap.quadrantGap : 0, bottom ? halfH + leap.quadrantGap : 0,
            right ? g.guiWidth() : halfW - leap.quadrantGap, bottom ? g.guiHeight() : halfH - leap.quadrantGap};
    }

    private static void drawTarget(GuiGraphicsExtractor g, IcanteeConfig.Cat c, AlertType type, int x1, int y1, int x2, int y2, float pulse) {
        IcanteeConfig.Leap leap = IcanteeConfig.get().leap;
        int fill = Logic.withAlpha(Logic.parseColor(c.leapFill, 0x5500FFFF), pulse);
        int line = Logic.withAlpha(Logic.parseColor(c.leapOutline, 0xFF00FFFF), pulse);
        int ow = Math.max(0, leap.outlineWidth);

        switch (leap.style) {
            case BRACKET: {
                if (leap.fill) g.fill(x1, y1, x2, y2, fill);
                int len = Math.max(2, leap.bracketLength);
                int t = Math.max(1, ow);

                g.fill(x1, y1, x1 + len, y1 + t, line);         g.fill(x1, y1, x1 + t, y1 + len, line);
                g.fill(x2 - len, y1, x2, y1 + t, line);         g.fill(x2 - t, y1, x2, y1 + len, line);
                g.fill(x1, y2 - t, x1 + len, y2, line);         g.fill(x1, y2 - len, x1 + t, y2, line);
                g.fill(x2 - len, y2 - t, x2, y2, line);         g.fill(x2 - t, y2 - len, x2, y2, line);
                break;
            }
            case GLOW: {
                int depth = Math.max(1, leap.glowDepth);
                for (int i = depth; i >= 1; i--) {
                    float a = (1f - (float) i / (depth + 1)) * 0.5f;
                    outline(g, x1 - i, y1 - i, x2 + i, y2 + i, 1, Logic.withAlpha(line, a));
                }
                if (leap.fill) g.fill(x1, y1, x2, y2, fill);
                if (ow > 0) outline(g, x1, y1, x2, y2, ow, line);
                break;
            }
            default: {
                if (leap.fill) g.fill(x1, y1, x2, y2, fill);
                if (ow > 0) outline(g, x1, y1, x2, y2, ow, line);
            }
        }

        if (leap.showLabel) {
            Minecraft mc = Minecraft.getInstance();
            String label = type.label;
            float s = Math.max(0.25f, leap.labelScale);
            float lx = (x1 + x2) / 2f - mc.font.width(label) * s / 2f;
            float ly = y1 - 9f * s - 2f;
            if (ly < 0) ly = y2 + 2f;
            g.pose().pushMatrix();
            g.pose().translate(lx, ly);
            g.pose().scale(s, s);
            g.text(mc.font, label, 0, 0, (line | 0xFF000000), true);
            g.pose().popMatrix();
        }
    }

    private static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int w, int color) {
        g.fill(x1, y1, x2, y1 + w, color);
        g.fill(x1, y2 - w, x2, y2, color);
        g.fill(x1, y1 + w, x1 + w, y2 - w, color);
        g.fill(x2 - w, y1 + w, x2, y2 - w, color);
    }

    private static int fieldInt(Object screen, String name, int fallback) {
        try {
            Field f = FIELDS.get(name);
            if (f == null) {
                f = AbstractContainerScreen.class.getDeclaredField(name);
                f.setAccessible(true);
                FIELDS.put(name, f);
            }
            return f.getInt(screen);
        } catch (Throwable t) {
            return fallback;
        }
    }
}
