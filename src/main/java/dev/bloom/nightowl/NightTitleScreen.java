package dev.bloom.nightowl;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

public final class NightTitleScreen extends Screen {
    private static final int BUTTON_HEIGHT = 22;
    private static final int GAP = 7;

    public NightTitleScreen() {
        super(Component.empty());
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();

        int buttonWidth = Math.max(110, Math.min(170, Math.round(this.width * 0.17f)));
        int centreX = Math.max(Math.round(this.width * 0.15f), buttonWidth / 2 + 10);
        int x = centreX - buttonWidth / 2;

        int count = 4;
        int total = count * BUTTON_HEIGHT + (count - 1) * GAP;
        int y = (this.height - total) / 2;
        int step = BUTTON_HEIGHT + GAP;

        this.addRenderableWidget(new SoftButton(x, y, buttonWidth, BUTTON_HEIGHT,
                Component.translatable("menu.singleplayer"),
                b -> mc.setScreenAndShow(new SelectWorldScreen(this))));

        this.addRenderableWidget(new SoftButton(x, y + step, buttonWidth, BUTTON_HEIGHT,
                Component.translatable("menu.multiplayer"),
                b -> mc.setScreenAndShow(new JoinMultiplayerScreen(this))));

        this.addRenderableWidget(new SoftButton(x, y + step * 2, buttonWidth, BUTTON_HEIGHT,
                Component.translatable("menu.options"),
                b -> mc.setScreenAndShow(new OptionsScreen(this, mc.options))));

        this.addRenderableWidget(new SoftButton(x, y + step * 3, buttonWidth, BUTTON_HEIGHT,
                Component.translatable("menu.quit"),
                b -> mc.stop()));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void extractBlurredBackground(GuiGraphicsExtractor graphics) {

    }

    public void extractMenuBackground(GuiGraphicsExtractor graphics) {

    }
}
