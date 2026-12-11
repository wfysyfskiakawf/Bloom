package dev.bloom.icantee;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditorScreen extends Screen {
    private static int selected = 0;
    private int dragging = -1;
    private boolean resizing;
    private float grabX, grabY;

    private final Screen parent;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("icantee - edit HUD"));
        this.parent = parent;
    }

    private IcanteeConfig.Cat cat(int i) { return IcanteeConfig.get().cat(AlertType.values()[i]); }

    private String shown(int i) {
        String t = cat(i).text;
        return t == null || t.isEmpty() ? AlertType.values()[i].label : t;
    }

    private float[] box(int i) {
        Minecraft mc = Minecraft.getInstance();
        int tw = Math.max(1, mc.font.width(shown(i)));
        float[] p = AlertOverlay.layout(cat(i), width, height, tw);
        return new float[] {p[0], p[1], tw * p[2], 9f * p[2], p[2]};
    }

    @Override
    protected void init() {
        int y = height - 26;
        int w = 74, g = 4;
        int total = 5 * w + 4 * g;
        int x = (width - total) / 2;
        addRenderableWidget(Button.builder(Component.literal("Size -"), b -> resize(-0.5f)).bounds(x, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Size +"), b -> resize(0.5f)).bounds(x + (w + g), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Centre"), b -> {
            cat(selected).horizontalPosition = 0.5f;
        }).bounds(x + 2 * (w + g), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            IcanteeConfig.Cat d = IcanteeConfig.defaults(AlertType.values()[selected]);
            IcanteeConfig.Cat c = cat(selected);
            c.horizontalPosition = d.horizontalPosition; c.verticalPosition = d.verticalPosition; c.scale = d.scale;
        }).bounds(x + 3 * (w + g), y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b ->
            Minecraft.getInstance().gui.setScreen(new IcanteeScreen(parent))).bounds(x + 4 * (w + g), y, w, 20).build());
    }

    private void resize(float delta) {
        IcanteeConfig.Cat c = cat(selected);
        c.scale = Logic.clamp(c.scale + delta, 0.5f, 20f);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        double mx = event.x(), my = event.y();

        float[] s = box(selected);
        if (mx >= s[0] + s[2] - 3 && mx <= s[0] + s[2] + 7 && my >= s[1] + s[3] - 3 && my <= s[1] + s[3] + 7) {
            resizing = true;
            dragging = selected;
            return true;
        }
        for (int i = AlertType.values().length - 1; i >= 0; i--) {
            float[] b = box(i);
            if (mx >= b[0] - 2 && mx <= b[0] + b[2] + 2 && my >= b[1] - 2 && my <= b[1] + b[3] + 2) {
                selected = i;
                dragging = i;
                resizing = false;
                grabX = (float) mx - (b[0] + b[2] / 2f);
                grabY = (float) my - (b[1] + b[3] / 2f);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = -1;
        resizing = false;
        return super.mouseReleased(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        Minecraft mc = Minecraft.getInstance();

        if (dragging >= 0) {
            IcanteeConfig.Cat c = cat(dragging);
            if (resizing) {
                int tw = Math.max(1, mc.font.width(shown(dragging)));
                float centreX = width * c.horizontalPosition;
                float sc = 2f * Math.abs(mouseX - centreX) / tw;
                c.scale = Logic.clamp(Math.round(sc * 2f) / 2f, 0.5f, 20f);
            } else {
                float h = Logic.clamp((mouseX - grabX) / width, 0f, 1f);
                if (Math.abs(h - 0.5f) < 0.01f) h = 0.5f;
                c.horizontalPosition = h;
                c.verticalPosition = Logic.clamp((mouseY - grabY) / height, 0f, 1f);
            }
        }

        g.fill(width / 2, 0, width / 2 + 1, height, 0x33FFFFFF);
        g.fill(0, height / 2, width, height / 2 + 1, 0x33FFFFFF);

        for (int i = 0; i < AlertType.values().length; i++) {
            IcanteeConfig.Cat c = cat(i);
            float[] b = box(i);
            int x1 = Math.round(b[0]), y1 = Math.round(b[1]), x2 = Math.round(b[0] + b[2]), y2 = Math.round(b[1] + b[3]);
            boolean sel = i == selected;
            float alpha = c.enabled ? 1f : 0.4f;
            int color = Logic.withAlpha(Logic.parseColor(c.color, 0xFFFFFFFF), alpha);
            int edge = sel ? 0xFFFFFFFF : 0x88AAAAAA;
            g.fill(x1 - 2, y1 - 2, x2 + 2, y2 + 2, sel ? 0x55000000 : 0x33000000);
            g.fill(x1 - 2, y1 - 2, x2 + 2, y1 - 1, edge);
            g.fill(x1 - 2, y2 + 1, x2 + 2, y2 + 2, edge);
            g.fill(x1 - 2, y1 - 2, x1 - 1, y2 + 2, edge);
            g.fill(x2 + 1, y1 - 2, x2 + 2, y2 + 2, edge);

            g.pose().pushMatrix();
            g.pose().translate(b[0], b[1]);
            g.pose().scale(b[4], b[4]);
            g.text(mc.font, shown(i), 0, 0, color, c.shadow);
            g.pose().popMatrix();

            String tag = AlertType.values()[i].label + (c.enabled ? "" : " (off)");
            g.text(mc.font, tag, x1 - 2, y1 - 12, sel ? 0xFFFFFFFF : 0xFFAAAAAA, true);
            if (sel) g.fill(x2 - 1, y2 - 1, x2 + 6, y2 + 6, 0xFFFFFF55);
        }

        IcanteeConfig.Cat c = cat(selected);
        String info = AlertType.values()[selected].label + ":  x " + String.format("%.2f", c.horizontalPosition)
            + "   y " + String.format("%.2f", c.verticalPosition) + "   size " + String.format("%.1f", c.scale) + "x";
        g.text(mc.font, info, (width - mc.font.width(info)) / 2, 6, 0xFFFFFFFF, true);
        String hint = "Drag a message to move it. Drag the yellow square to resize. Esc or Done to finish.";
        g.text(mc.font, hint, (width - mc.font.width(hint)) / 2, 18, 0xFFAAAAAA, true);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(new IcanteeScreen(parent));
    }

    @Override
    public void removed() {
        IcanteeConfig.get().sanitize();
        IcanteeConfig.get().save();
        super.removed();
    }
}
