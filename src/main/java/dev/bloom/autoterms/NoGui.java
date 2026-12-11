package dev.bloom.autoterms;

import dev.bloom.autoterms.terminal.TerminalType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.player.Inventory;
import org.joml.Vector2i;

public final class NoGui {

    private static final int NONE = -1;

    private static final float TOP_SHARE = 0.24f;

    private static final float TITLE_SCALE = 2.5f;

    private static final float COUNT_SCALE = 1.5f;
    private static final int BLUE = 0xFF5AA8F0;
    private static final String TITLE = "In Terminal";

    private final AutoTermsConfig config;
    private final AutoTerms autoTerms;

    private int containerId = NONE;

    private String leaveWhy;

    private String progress;

    private int needed;

    private int left = -1;

    private int slot = NONE;

    private final ScrollWheelHandler wheel = new ScrollWheelHandler();

    public NoGui(AutoTermsConfig config, AutoTerms autoTerms) {
        this.config = config;
        this.autoTerms = autoTerms;
    }

    public boolean holding() {
        return containerId != NONE;
    }

    public boolean refuses(Screen screen) {
        if (holding()) {
            return refusesWhileHolding(screen);
        }
        if (!config.noGui() || !(screen instanceof AbstractContainerScreen<?> menu) || terminal(menu) == null) {
            return false;
        }
        containerId = menu.getMenu().containerId;
        leaveWhy = null;
        refreshProgress();
        return true;
    }

    private boolean refusesWhileHolding(Screen screen) {
        if (screen instanceof PauseScreen && Minecraft.getInstance().getWindow().isFocused()) {
            leaveWhy = "escape";
            return true;
        }
        if (screen instanceof InventoryScreen) {
            return true;
        }
        if (screen instanceof AbstractContainerScreen<?> menu && terminal(menu) != null) {
            containerId = menu.getMenu().containerId;
            return true;
        }
        return false;
    }

    private static TerminalType terminal(AbstractContainerScreen<?> menu) {
        return TerminalType.identify(menu.getTitle().getString());
    }

    public void tickHead(Minecraft minecraft) {
        if (!holding()) {
            return;
        }
        LocalPlayer self = minecraft.player;
        if (self == null) {
            release();
            return;
        }
        if (leaveWhy != null || !config.noGui()) {
            leave();
            return;
        }
        if (self.containerMenu.containerId == containerId) {
            refreshProgress();
            return;
        }

        takeSlot(self);
        release();
    }

    public void onKeybinds(Minecraft minecraft) {
        if (!holding()) {
            return;
        }
        Options options = minecraft.options;
        drain(options.keyAttack);
        drain(options.keyUse);
        options.keyAttack.setDown(false);
        options.keyUse.setDown(false);
        drain(options.keyPickItem);
        drain(options.keyDrop);
        drain(options.keySwapOffhand);
        while (options.keyInventory.consumeClick()) {
            leaveWhy = "inventory-key";
        }
        KeyMapping[] hotbar = options.keyHotbarSlots;
        for (int key = 0; key < hotbar.length; key++) {
            while (hotbar[key].consumeClick()) {
                slot = key;
            }
        }
    }

    public int shownSlot(int selected) {
        return holding() && slot != NONE ? slot : selected;
    }

    public boolean scroll(double xOffset, double yOffset) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer self = minecraft.player;
        if (!holding() || self == null) {
            return false;
        }
        boolean discrete = minecraft.options.discreteMouseScroll().get();
        double sensitivity = minecraft.options.mouseWheelSensitivity().get();
        Vector2i steps = wheel.onMouseScroll(
                (discrete ? Math.signum(xOffset) : xOffset) * sensitivity,
                (discrete ? Math.signum(yOffset) : yOffset) * sensitivity);
        int step = steps.y != 0 ? steps.y : -steps.x;
        if (step != 0) {
            int from = shownSlot(self.getInventory().getSelectedSlot());
            slot = ScrollWheelHandler.getNextScrollWheelSelection(step, from, Inventory.getSelectionSize());
        }
        return true;
    }

    private void takeSlot(LocalPlayer self) {
        if (slot != NONE && slot != self.getInventory().getSelectedSlot()) {
            self.getInventory().setSelectedSlot(slot);
        }
    }

    private static void drain(KeyMapping key) {
        while (key.consumeClick()) {

        }
    }

    private void refreshProgress() {
        int now = autoTerms.remaining();
        if (now < 0 || now == left) {
            return;
        }
        needed = Math.max(needed, now);
        left = now;
        progress = "(" + (needed - now) + "/" + needed + ")";
    }

    public void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!holding() || minecraft.gui.hud.isHidden()) {
            return;
        }
        Font font = minecraft.font;
        float centre = graphics.guiWidth() / 2f;
        float top = graphics.guiHeight() * TOP_SHARE;
        line(graphics, font, TITLE, centre, top, TITLE_SCALE);
        if (progress != null) {
            line(graphics, font, progress, centre, top + font.lineHeight * TITLE_SCALE + 4f, COUNT_SCALE);
        }
    }

    private static void line(GuiGraphicsExtractor graphics, Font font, String text, float centre, float y, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(centre - font.width(text) * scale / 2f, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, BLUE, true);
        graphics.pose().popMatrix();
    }

    public void leave() {
        if (!holding()) {
            return;
        }
        LocalPlayer self = Minecraft.getInstance().player;
        if (self != null && self.containerMenu.containerId == containerId) {
            self.connection.send(new ServerboundContainerClosePacket(containerId));
            self.containerMenu = self.inventoryMenu;
        }
        if (self != null) {
            takeSlot(self);
        }
        release();
    }

    public void release() {
        containerId = NONE;
        leaveWhy = null;
        progress = null;
        needed = 0;
        left = -1;
        slot = NONE;
    }
}
