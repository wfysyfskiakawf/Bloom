package dev.bloom.icantee;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class IcanteeScreen extends Screen {
    private static int tab = 0;
    private static int sub = 0;

    private static final String[] TABS = {"General", "EE2", "EE3", "AT 1", "AT 3", "Leap highlight"};
    private static final String[] CAT_SUBS = {"Message", "Blinking", "Sound", "Detection"};
    private static final String[] LEAP_SUBS = {"HUD glow", "HUD timing", "HUD colours", "Menu box", "Menu colours"};
    private static final int[] PRESETS = {0xFFFFFF, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00FFFF, 0x5555FF, 0xFF55FF};
    private static final int ROW = 22;
    private static final int GAP = 8;

    private static final class Slider {
        int x, y, w;
        final double min, max, step;
        final String label, suffix;
        final int decimals;
        final DoubleSupplier get;
        final DoubleConsumer set;

        Slider(int x, int y, int w, String label, double min, double max, double step, int decimals, String suffix,
               DoubleSupplier get, DoubleConsumer set) {
            this.x = x; this.y = y; this.w = w; this.label = label; this.min = min; this.max = max;
            this.step = step; this.decimals = decimals; this.suffix = suffix; this.get = get; this.set = set;
        }

        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 18; }

        void setFrom(double mx) {
            double t = Logic.clamp((mx - x) / (double) w, 0, 1);
            double v = min + t * (max - min);
            v = Math.round(v / step) * step;
            set.accept(Logic.clamp(v, min, max));
        }

        String text() {
            double v = get.getAsDouble();
            String n = decimals == 0 ? Long.toString(Math.round(v)) : String.format("%." + decimals + "f", v);
            return label + ": " + n + suffix;
        }
    }

    private static final class TextRow {
        final EditBox box;
        final Predicate<String> apply;
        final int x, y, w;
        String last;
        boolean ok = true;

        TextRow(EditBox box, Predicate<String> apply, String initial, int x, int y, int w) {
            this.box = box; this.apply = apply; this.last = initial; this.x = x; this.y = y; this.w = w;
        }

        void poll() {
            String v = box.getValue();
            if (!v.equals(last)) {
                last = v;
                ok = apply.test(v);
            }
        }
    }

    private static final class ColorRow {
        int x, y, w;
        final Supplier<String> get;
        final Consumer<String> set;
        final boolean translucent;
        TextRow field;

        ColorRow(int x, int y, int w, Supplier<String> get, Consumer<String> set, boolean translucent) {
            this.x = x; this.y = y; this.w = w; this.get = get; this.set = set; this.translucent = translucent;
        }

        int swatchX(int i) { return x + w - (PRESETS.length - i) * 15; }

        int hit(double mx, double my) {
            if (my < y + 3 || my >= y + 17) return -1;
            for (int i = 0; i < PRESETS.length; i++) if (mx >= swatchX(i) && mx < swatchX(i) + 13) return i;
            return -1;
        }
    }

    private static final class Lbl {
        final String text; final int x, y; final int color;
        Lbl(String t, int x, int y, int color) { this.text = t; this.x = x; this.y = y; this.color = color; }
    }

    private final List<Slider> sliders = new ArrayList<>();
    private final List<TextRow> fields = new ArrayList<>();
    private final List<ColorRow> colors = new ArrayList<>();
    private final List<Lbl> labels = new ArrayList<>();
    private Slider dragging;

    private int left, panelW, colW, top, col, row;

    private final Screen parent;

    public IcanteeScreen(Screen parent) {
        super(Component.literal("icantee"));
        this.parent = parent;
    }

    private void reopen() {
        Minecraft.getInstance().gui.setScreen(new IcanteeScreen(parent));
    }

    private int[] cell(int span) {
        if (span == 2) {
            if (col != 0) { col = 0; row++; }
            int[] r = {left, top + row * ROW, panelW};
            row++;
            return r;
        }
        int[] r = {col == 0 ? left : left + colW + GAP, top + row * ROW, colW};
        if (++col == 2) { col = 0; row++; }
        return r;
    }

    private Button button(String text, int x, int y, int w, Button.OnPress press) {
        Button b = Button.builder(Component.literal(text), press).bounds(x, y, w, 20).build();
        addRenderableWidget(b);
        return b;
    }

    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        int[] c = cell(1);
        button(label + ": " + (get.getAsBoolean() ? "ON" : "OFF"), c[0], c[1], c[2], b -> {
            set.accept(!get.getAsBoolean());
            reopen();
        });
    }

    private void cycle(String label, String[] names, IntSupplier get, IntConsumer set) {
        int[] c = cell(1);
        button(label + ": " + names[Math.floorMod(get.getAsInt(), names.length)], c[0], c[1], c[2], b -> {
            set.accept((get.getAsInt() + 1) % names.length);
            reopen();
        });
    }

    private void action(String label, Runnable run, boolean closeAfter) {
        int[] c = cell(1);
        button(label, c[0], c[1], c[2], b -> {
            run.run();
            if (!closeAfter) reopen();
        });
    }

    private void slider(String label, double min, double max, double step, int decimals, String suffix,
                        DoubleSupplier get, DoubleConsumer set) {
        int[] c = cell(1);
        sliders.add(new Slider(c[0], c[1] + 1, c[2], label, min, max, step, decimals, suffix, get, set));
    }

    private TextRow text(String label, int span, int labelW, int maxLen, Supplier<String> get, Predicate<String> apply) {
        int[] c = cell(span);
        labels.add(new Lbl(label, c[0], c[1] + 6, 0xFFDDDDDD));
        EditBox box = new EditBox(Minecraft.getInstance().font, c[0] + labelW, c[1], c[2] - labelW, 20, Component.literal(label));
        box.setMaxLength(maxLen);
        String initial = get.get();
        box.setValue(initial);
        addRenderableWidget(box);
        TextRow t = new TextRow(box, apply, initial, c[0] + labelW, c[1], c[2] - labelW);
        fields.add(t);
        return t;
    }

    private void intField(String label, int labelW, IntSupplier get, IntConsumer set) {
        text(label, 1, labelW, 6, () -> Integer.toString(get.getAsInt()), v -> {
            try { set.accept(Integer.parseInt(v.trim())); return true; } catch (NumberFormatException e) { return false; }
        });
    }

    private void color(String label, boolean translucent, Supplier<String> get, Consumer<String> set) {
        int[] c = cell(2);
        ColorRow r = new ColorRow(c[0], c[1], c[2], get, set, translucent);
        labels.add(new Lbl(label, c[0], c[1] + 6, 0xFFDDDDDD));
        int boxX = c[0] + 96;
        EditBox box = new EditBox(Minecraft.getInstance().font, boxX, c[1], 72, 20, Component.literal(label));
        box.setMaxLength(9);
        String initial = get.get();
        box.setValue(initial);
        addRenderableWidget(box);
        TextRow t = new TextRow(box, v -> {
            if (Logic.parseColor(v, 0x01020304) == 0x01020304) return false;
            set.accept(v.trim().startsWith("#") ? v.trim() : "#" + v.trim());
            return true;
        }, initial, boxX, c[1], 72);
        fields.add(t);
        r.field = t;
        colors.add(r);
    }

    @Override
    protected void init() {
        sliders.clear(); fields.clear(); colors.clear(); labels.clear();
        dragging = null;
        col = 0; row = 0;

        panelW = Math.min(width - 16, 430);
        left = (width - panelW) / 2;
        colW = (panelW - GAP) / 2;

        int tw = (panelW - 5 * 3) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            button((i == tab ? "> " : "") + TABS[i], left + i * (tw + 3), 6, tw, b -> {
                tab = idx; sub = 0; reopen();
            });
        }
        top = 32;
        String[] subs = tab >= 1 && tab <= 4 ? CAT_SUBS : tab == 5 ? LEAP_SUBS : null;
        if (subs != null) {
            int sw = (panelW - (subs.length - 1) * 3) / subs.length;
            for (int i = 0; i < subs.length; i++) {
                final int idx = i;
                button((i == sub ? "> " : "") + subs[i], left + i * (sw + 3), 30, sw, b -> {
                    sub = idx; reopen();
                });
            }
            top = 58;
        }

        IcanteeConfig cfg = IcanteeConfig.get();
        if (tab == 0) buildGeneral(cfg);
        else if (tab <= 4) buildCategory(cfg, AlertType.values()[tab - 1]);
        else buildLeap(cfg);

        button("Done", width / 2 - 50, height - 26, 100, b -> onClose());
    }

    private void buildGeneral(IcanteeConfig cfg) {
        toggle("Mod enabled", () -> cfg.enabled, v -> cfg.enabled = v);
        cycle("Detection", detectionNames(), () -> cfg.mode.ordinal(), i -> cfg.mode = IcanteeConfig.DetectionMode.values()[i]);
        toggle("Party chat only", () -> cfg.onlyPartyChat, v -> cfg.onlyPartyChat = v);
        toggle("Ignore own chat", () -> cfg.ignoreOwnChat, v -> cfg.ignoreOwnChat = v);
        toggle("Alert on myself", () -> cfg.includeSelf, v -> cfg.includeSelf = v);
        toggle("Skip NPCs", () -> cfg.skipNpcs, v -> cfg.skipNpcs = v);
        toggle("Ignore teleporting", () -> cfg.flightFilter, v -> cfg.flightFilter = v);
        toggle("Show over menus", () -> cfg.showOverScreens, v -> cfg.showOverScreens = v);
        slider("Cooldown", 0, 15000, 250, 0, " ms", () -> cfg.cooldownMs, v -> cfg.cooldownMs = (int) v);
        slider("Stand-still time", 0, 2000, 50, 0, " ms", () -> cfg.dwellMs, v -> cfg.dwellMs = (int) v);
        slider("Chat fallback delay", 0, 15000, 250, 0, " ms", () -> cfg.dedupeMs, v -> cfg.dedupeMs = (int) v);
        slider("Box margin", 0, 2, 0.05, 2, " blk", () -> cfg.margin, v -> cfg.margin = (float) v);
        action("Edit HUD positions/sizes", () -> Minecraft.getInstance().gui.setScreen(new HudEditorScreen(parent)), true);
        action("Reset ALL settings", IcanteeConfig::resetToDefaults, false);
        labels.add(new Lbl("Chat fallback delay = how long a position alert blocks the same chat alert.", left, top + (row + 1) * ROW + 2, 0xFF999999));
    }

    private static String[] detectionNames() {
        IcanteeConfig.DetectionMode[] m = IcanteeConfig.DetectionMode.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    private void buildCategory(IcanteeConfig cfg, AlertType type) {
        IcanteeConfig.Cat c = cfg.cat(type);
        switch (sub) {
            case 0: {
                toggle(type.label + " enabled", () -> c.enabled, v -> c.enabled = v);
                text("Message", 1, 52, 40, () -> c.text, v -> { c.text = v; return true; });
                color("Colour", false, () -> c.color, v -> c.color = v);
                color("2nd colour", false, () -> c.color2, v -> c.color2 = v);
                slider("Size", 0.5, 14, 0.5, 1, "x", () -> c.scale, v -> c.scale = (float) v);
                cycle("Place at", anchorNames(), () -> c.leapAnchor.ordinal(), i -> c.leapAnchor = IcanteeConfig.AlertAnchor.values()[i]);
                slider("Height", 0, 1, 0.01, 2, "", () -> c.verticalPosition, v -> c.verticalPosition = (float) v);
                slider("Horizontal", 0, 1, 0.01, 2, "", () -> c.horizontalPosition, v -> c.horizontalPosition = (float) v);
                toggle("Shadow", () -> c.shadow, v -> c.shadow = v);
                toggle("Screen flash", () -> c.flash, v -> c.flash = v);
                slider("Flash strength", 0.02, 1, 0.01, 2, "", () -> c.flashAlpha, v -> c.flashAlpha = (float) v);
                action("Test " + type.label, () -> Detector.test(type), false);
                color("Flash colour", false, () -> c.flashColor, v -> c.flashColor = v);
                break;
            }
            case 1: {
                cycle("Blink mode", blinkNames(), () -> c.blinkMode.ordinal(), i -> c.blinkMode = IcanteeConfig.BlinkMode.values()[i]);
                slider("Duration", 200, 10000, 100, 0, " ms", () -> c.durationMs, v -> c.durationMs = (int) v);
                slider("Visible for", 20, 1000, 10, 0, " ms", () -> c.blinkOnMs, v -> c.blinkOnMs = (int) v);
                slider("Hidden for", 0, 1000, 10, 0, " ms", () -> c.blinkOffMs, v -> c.blinkOffMs = (int) v);
                slider("Pulse minimum", 0, 1, 0.05, 2, "", () -> c.pulseMin, v -> c.pulseMin = (float) v);
                action("Test " + type.label, () -> Detector.test(type), false);
                action("Move / resize on screen", () -> Minecraft.getInstance().gui.setScreen(new HudEditorScreen(parent)), true);
                labels.add(new Lbl("Blink = on/off; Pulse = fade; Alternate = swap colours; Fade out = once.", left, top + 5 * ROW + 6, 0xFF999999));
                break;
            }
            case 2: {
                cycle("Sound", Sounds.LABELS, () -> Sounds.indexOf(c.sound), i -> c.sound = Sounds.IDS[i]);
                slider("Volume", 0, 2, 0.05, 2, "", () -> c.volume, v -> c.volume = (float) v);
                slider("Pitch", 0.5, 2, 0.05, 2, "", () -> c.pitch, v -> c.pitch = (float) v);
                action("Play sound", () -> Sounds.play(c), false);
                break;
            }
            default: {
                text("Chat regex", 2, 80, 120, () -> c.chatPattern, v -> {
                    try { java.util.regex.Pattern.compile(v); c.chatPattern = v; return true; } catch (Exception e) { return false; }
                });
                labels.add(new Lbl("Detection box (block coordinates, both corners inclusive):", left, top + row * ROW + 6, 0xFFDDDDDD));
                row++;
                intField("X1", 24, () -> c.box.x1, v -> c.box.x1 = v);
                intField("X2", 24, () -> c.box.x2, v -> c.box.x2 = v);
                intField("Y1", 24, () -> c.box.y1, v -> c.box.y1 = v);
                intField("Y2", 24, () -> c.box.y2, v -> c.box.y2 = v);
                intField("Z1", 24, () -> c.box.z1, v -> c.box.z1 = v);
                intField("Z2", 24, () -> c.box.z2, v -> c.box.z2 = v);
                action("Reset " + type.label + " to default", () -> {
                    IcanteeConfig fresh = IcanteeConfig.get();
                    IcanteeConfig.Cat d = IcanteeConfig.defaults(type);
                    switch (type) { case EE2: fresh.ee2 = d; break; case EE3: fresh.ee3 = d; break; case AT1: fresh.at1 = d; break; default: fresh.at3 = d; }
                }, false);
            }
        }
    }

    private static String[] blinkNames() {
        IcanteeConfig.BlinkMode[] m = IcanteeConfig.BlinkMode.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    private void buildLeap(IcanteeConfig cfg) {
        IcanteeConfig.Leap l = cfg.leap;
        if (sub == 0) {
            toggle("HUD glow", () -> l.hudEnabled, v -> l.hudEnabled = v);
            cycle("Style", hudStyleNames(), () -> l.hudStyle.ordinal(), i -> l.hudStyle = IcanteeConfig.HudStyle.values()[i]);
            slider("Glow depth", 1, 50, 1, 0, "%", () -> l.hudDepth, v -> l.hudDepth = (int) v);
            toggle("All players", () -> l.hudAllPlayers, v -> l.hudAllPlayers = v);
            toggle("Over screens", () -> l.hudOverMenus, v -> l.hudOverMenus = v);
            toggle("Over leap menu", () -> l.hudOverLeap, v -> l.hudOverLeap = v);
            toggle("Show name", () -> l.hudShowName, v -> l.hudShowName = v);
            slider("Name size", 0.5, 4, 0.25, 2, "x", () -> l.hudNameScale, v -> l.hudNameScale = (float) v);
            slider("Quadrant gap", 0, 40, 1, 0, " px", () -> l.quadrantGap, v -> l.quadrantGap = (int) v);
            labels.add(new Lbl("Needs Odin's leap menu order. Test: /icantee track ee3 <name>", left, top + 5 * ROW + 6, 0xFF999999));
        } else if (sub == 1) {
            slider("Highlight time (detected)", 0.5, 120, 0.5, 1, " s", () -> l.holdMs / 1000.0, v -> l.holdMs = (int) Math.round(v * 1000));
            slider("Highlight time (chat only)", 0.5, 120, 0.5, 1, " s", () -> l.chatHoldMs / 1000.0, v -> l.chatHoldMs = (int) Math.round(v * 1000));
            toggle("Clear after leaping", () -> l.clearAfterLeap, v -> l.clearAfterLeap = v);
            slider("Fade in", 0, 2000, 50, 0, " ms", () -> l.hudFadeInMs, v -> l.hudFadeInMs = (int) v);
            toggle("Pulse", () -> l.hudPulse, v -> l.hudPulse = v);
            slider("Pulse speed", 0.5, 12, 0.5, 1, "", () -> l.hudPulseSpeed, v -> l.hudPulseSpeed = (float) v);
            slider("Pulse minimum", 0, 1, 0.05, 2, "", () -> l.hudPulseMin, v -> l.hudPulseMin = (float) v);
            labels.add(new Lbl("Detected = still standing at the spot; the time counts from the last sighting.", left, top + 4 * ROW + 6, 0xFF999999));
        } else if (sub == 2) {
            for (AlertType t : AlertType.values()) {
                IcanteeConfig.Cat c = cfg.cat(t);
                color(t.label + " glow", true, () -> c.hudColor, v -> c.hudColor = v);
            }
            labels.add(new Lbl("Colour accepts #AARRGGBB (AA = opacity, like Recore's colour picker).", left, top + row * ROW + 4, 0xFF999999));
        } else if (sub == 3) {
            toggle("Menu box", () -> l.enabled, v -> l.enabled = v);
            cycle("Layout", layoutNames(), () -> l.layout.ordinal(), i -> l.layout = IcanteeConfig.LeapLayout.values()[i]);
            cycle("Style", styleNames(), () -> l.style.ordinal(), i -> l.style = IcanteeConfig.LeapStyle.values()[i]);
            slider("Size (slot padding)", -6, 16, 1, 0, " px", () -> l.expand, v -> l.expand = (int) v);
            toggle("Filled", () -> l.fill, v -> l.fill = v);
            slider("Outline width", 0, 8, 1, 0, " px", () -> l.outlineWidth, v -> l.outlineWidth = (int) v);
            slider("Bracket length", 2, 20, 1, 0, " px", () -> l.bracketLength, v -> l.bracketLength = (int) v);
            slider("Glow depth", 1, 16, 1, 0, " px", () -> l.glowDepth, v -> l.glowDepth = (int) v);
            toggle("Pulse", () -> l.pulse, v -> l.pulse = v);
            slider("Pulse speed", 0.5, 12, 0.5, 1, "", () -> l.pulseSpeed, v -> l.pulseSpeed = (float) v);
            slider("Pulse minimum", 0, 1, 0.05, 2, "", () -> l.pulseMin, v -> l.pulseMin = (float) v);
            toggle("Show label", () -> l.showLabel, v -> l.showLabel = v);
            slider("Label size", 0.5, 3, 0.25, 2, "x", () -> l.labelScale, v -> l.labelScale = (float) v);
        } else {
            for (AlertType t : AlertType.values()) {
                IcanteeConfig.Cat c = cfg.cat(t);
                color(t.label + " fill", true, () -> c.leapFill, v -> c.leapFill = v);
                color(t.label + " outline", false, () -> c.leapOutline, v -> c.leapOutline = v);
            }
        }
    }

    private static String[] anchorNames() {
        IcanteeConfig.AlertAnchor[] m = IcanteeConfig.AlertAnchor.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    private static String[] hudStyleNames() {
        IcanteeConfig.HudStyle[] m = IcanteeConfig.HudStyle.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    private static String[] layoutNames() {
        IcanteeConfig.LeapLayout[] m = IcanteeConfig.LeapLayout.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    private static String[] styleNames() {
        IcanteeConfig.LeapStyle[] m = IcanteeConfig.LeapStyle.values();
        String[] n = new String[m.length];
        for (int i = 0; i < m.length; i++) n[i] = m[i].label;
        return n;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        double mx = event.x(), my = event.y();
        for (Slider s : sliders) {
            if (s.hit(mx, my)) {
                dragging = s;
                s.setFrom(mx);
                return true;
            }
        }
        for (ColorRow r : colors) {
            int i = r.hit(mx, my);
            if (i >= 0) {
                int rgb = PRESETS[i];
                r.set.accept(r.translucent ? Logic.hex((0x55 << 24) | rgb) : Logic.hex(0xFF000000 | rgb));
                reopen();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        Minecraft mc = Minecraft.getInstance();
        if (dragging != null) dragging.setFrom(mouseX);
        for (TextRow t : fields) t.poll();

        for (Lbl l : labels) g.text(mc.font, l.text, l.x, l.y, l.color, true);

        for (Slider s : sliders) {
            double t = (Logic.clamp(s.get.getAsDouble(), s.min, s.max) - s.min) / (s.max - s.min);
            g.fill(s.x, s.y, s.x + s.w, s.y + 18, 0xFF000000);
            g.fill(s.x + 1, s.y + 1, s.x + s.w - 1, s.y + 17, 0xFF2B2B2B);
            g.fill(s.x + 1, s.y + 1, s.x + 1 + (int) ((s.w - 2) * t), s.y + 17, s == dragging ? 0xFF3C8DBF : 0xFF2E6F95);
            String text = s.text();
            g.text(mc.font, text, s.x + (s.w - mc.font.width(text)) / 2, s.y + 5, 0xFFFFFFFF, true);
        }

        for (ColorRow r : colors) {
            int argb = Logic.parseColor(r.get.get(), 0xFF808080);
            g.fill(r.x + 172, r.y + 2, r.x + 190, r.y + 18, 0xFF000000);
            g.fill(r.x + 173, r.y + 3, r.x + 189, r.y + 17, 0xFF555555);
            g.fill(r.x + 173, r.y + 3, r.x + 189, r.y + 17, argb);
            for (int i = 0; i < PRESETS.length; i++) {
                int sx = r.swatchX(i);
                g.fill(sx - 1, r.y + 2, sx + 14, r.y + 18, 0xFF000000);
                g.fill(sx, r.y + 3, sx + 13, r.y + 17, 0xFF000000 | PRESETS[i]);
            }
        }
        for (TextRow t : fields) {
            if (!t.ok) g.fill(t.x, t.y + 20, t.x + t.w, t.y + 22, 0xFFFF3030);
        }
    }

    @Override
    public void removed() {
        IcanteeConfig.get().sanitize();
        IcanteeConfig.get().save();
        super.removed();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

}
