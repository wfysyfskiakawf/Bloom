package dev.bloom.autoterms;

import dev.bloom.autoterms.AutoTermsConfig.Mode;
import dev.bloom.autoterms.terminal.TerminalBoard;
import dev.bloom.autoterms.terminal.TerminalSolve;
import dev.bloom.autoterms.terminal.TerminalType;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AutoTerms {

    private static final Logger LOG = LoggerFactory.getLogger("Bloom.autoterms");

    private static final long REOPEN_GRACE_MS = 400L;

    private static final long BOARD_GRACE_MS = 600L;

    private static final int OPEN_SERVER_TICKS = 4;

    private static final long STALL_MS = 2500L;

    private static final boolean MELODY_SKIP_EDGES = true;

    private static final int HIGHLIGHT = 0xFF4CD471;

    private final AutoTermsConfig config;
    private final PingClock clock;
    private final TerminalBoard terminal = new TerminalBoard();

    private final Set<Integer> highlighted = ConcurrentHashMap.newKeySet();

    private int lastMelodySlot = -1;

    private long lastMelodyAt;

    private int clicksSent;

    private int tokens;

    private long drainedAt;

    private long lastClickAt;

    private long sessionStartAt;

    private long sessionStartTicks;

    private TerminalType lastSessionType;

    private int sessionRubixTarget = -1;

    private boolean reopenRegime;

    private long lastTerminalOpenedAt;

    public AutoTerms(AutoTermsConfig config, PingClock clock) {
        this.config = config;
        this.clock = clock;
    }

    public void onPacketReceived(Packet<?> packet) {
        terminal.onPacket(packet);
    }

    public void onPacketSend(Packet<?> packet) {
        if (packet instanceof ServerboundContainerClosePacket close
                && terminal.open()
                && close.getContainerId() == terminal.containerId()) {
            terminal.reset();
        }
    }

    public void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || !terminal.open()) {
            highlighted.clear();
            lastMelodySlot = -1;
            return;
        }

        int containerId = terminal.containerId();
        if (player.containerMenu == null || player.containerMenu.containerId != containerId) {
            return;
        }
        TerminalType type = terminal.type();
        if (type == null) {
            highlighted.clear();
            return;
        }
        noteSession(type);
        lastSessionType = type;

        if (type == TerminalType.MELODY) {
            solveMelody(player, containerId);
            return;
        }
        lastMelodySlot = -1;
        terminal.resync(config.resyncDelay());

        List<TerminalSolve.Click> solution = solveBoard(type);
        if (solution.isEmpty() || !firstClickReady(config.fcDelay())) {
            return;
        }
        if (clicksSent > 0 && System.currentTimeMillis() - lastClickAt > STALL_MS) {
            unstick(solution.size());
            return;
        }
        if (config.mode() == Mode.BURST) {
            paceBurst(player, containerId, solution);
        } else {
            paceNormal(player, containerId, solution);
        }
    }

    private void noteSession(TerminalType type) {
        long openedAt = terminal.openedAt();
        if (openedAt == lastTerminalOpenedAt) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean continuation = lastClickAt != 0L && now - lastClickAt <= REOPEN_GRACE_MS && type == lastSessionType;
        lastTerminalOpenedAt = openedAt;
        tokens = config.burstAmount();
        drainedAt = 0L;
        if (continuation) {
            reopenRegime = true;

            if (type == TerminalType.RUBIX && sessionRubixTarget >= 0) {
                terminal.rubixTarget(sessionRubixTarget);
            }
            return;
        }
        sessionStartAt = openedAt;
        sessionStartTicks = clock.ticks();
        sessionRubixTarget = -1;
        clicksSent = 0;
        lastClickAt = 0L;
        reopenRegime = false;
    }

    private List<TerminalSolve.Click> solveBoard(TerminalType type) {

        ItemStack[] board = terminal.board();
        if (type == TerminalType.RUBIX && terminal.rubixTarget() < 0) {
            terminal.rubixTarget(TerminalSolve.rubixTarget(board));
        }
        if (type == TerminalType.RUBIX) {
            sessionRubixTarget = terminal.rubixTarget();
        }
        List<TerminalSolve.Click> solution =
                TerminalSolve.solve(type, board, terminal.capture(), terminal.pending(), terminal.rubixTarget());
        highlighted.clear();
        for (TerminalSolve.Click click : solution) {
            highlighted.add(click.slot());
        }
        return solution;
    }

    private void paceBurst(LocalPlayer player, int containerId, List<TerminalSolve.Click> solution) {
        int allowance = spendable();
        if (allowance <= 0) {
            return;
        }
        int cap = reopenRegime ? 1 : allowance;
        int sent = 0;
        for (TerminalSolve.Click click : solution) {
            if (sent >= cap) {
                break;
            }
            send(player, containerId, click);
            sent++;
        }
        tokens -= sent;
        if (tokens <= 0) {
            drainedAt = System.currentTimeMillis();
        }
        clicksSent += sent;
    }

    private int spendable() {
        if (tokens <= 0 && System.currentTimeMillis() - drainedAt >= config.clickDelay()) {
            tokens = config.burstAmount();
        }
        return tokens;
    }

    private void paceNormal(LocalPlayer player, int containerId, List<TerminalSolve.Click> solution) {
        if (System.currentTimeMillis() - lastClickAt < config.clickDelay()) {
            return;
        }
        send(player, containerId, solution.get(0));
        clicksSent++;
    }

    private void unstick(int left) {
        terminal.resync(0L);
        tokens = config.burstAmount();
        drainedAt = 0L;
        lastClickAt = 0L;
        reopenRegime = false;
        LOG.warn("terminal stalled, restarting its clicks type={} left={} sent={}", terminal.type(), left, clicksSent);
    }

    private boolean firstClickReady(long openingDelay) {
        if (clicksSent > 0) {
            return true;
        }
        long waited = System.currentTimeMillis() - sessionStartAt;
        if (waited < openingDelay) {
            return false;
        }
        if (!terminal.loaded() && waited < openingDelay + BOARD_GRACE_MS) {
            return false;
        }
        return !clock.healthy() || clock.ticks() - sessionStartTicks >= openServerTicks(openingDelay);
    }

    static int openServerTicks(long openingDelayMs) {
        return (int) Math.min(OPEN_SERVER_TICKS, Math.max(0L, openingDelayMs) / 50L);
    }

    private void solveMelody(LocalPlayer player, int containerId) {
        if (!firstClickReady(config.fcDelay())) {
            return;
        }
        int[] press = TerminalSolve.melody(terminal.board(), MELODY_SKIP_EDGES);
        highlighted.clear();
        for (int slot : press) {
            highlighted.add(slot);
        }
        long now = System.currentTimeMillis();
        if (press.length == 0 || (press[0] == lastMelodySlot && now - lastMelodyAt < config.resyncDelay())) {
            return;
        }

        for (int slot : press) {
            send(player, containerId, TerminalSolve.Click.forward(slot));
        }
        clicksSent += press.length;
        lastMelodySlot = press[0];
        lastMelodyAt = now;
    }

    private void send(LocalPlayer player, int containerId, TerminalSolve.Click click) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractContainerMenu menu = player.containerMenu;

        if (minecraft.gameMode == null || click.slot() < 0 || click.slot() >= menu.slots.size()) {
            return;
        }
        minecraft.gameMode.handleContainerInput(containerId, click.slot(), click.button(), click.input(), player);
        lastClickAt = System.currentTimeMillis();
        terminal.clicked(click.slot());
        if (click.input() == ContainerInput.PICKUP) {

            menu.setCarried(ItemStack.EMPTY);
        }
    }

    public void paintSlot(GuiGraphicsExtractor graphics, Slot slot) {
        if (!highlighted.isEmpty() && highlighted.contains(slot.index)) {
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, HIGHLIGHT);
        }
    }

    public boolean blocksManualClick(AbstractContainerScreen<?> screen) {
        return terminal.open() && terminal.type() != null && screen.getMenu().containerId == terminal.containerId();
    }

    public int remaining() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !terminal.loaded() || player.containerMenu.containerId != terminal.containerId()) {
            return -1;
        }
        return TerminalSolve.remaining(terminal.type(), terminal.board(), terminal.capture(), terminal.rubixTarget());
    }

    public TerminalBoard terminal() {
        return terminal;
    }

    public void reset() {
        terminal.reset();
        highlighted.clear();
        lastMelodySlot = -1;
        lastMelodyAt = 0L;
        clicksSent = 0;
        tokens = 0;
        drainedAt = 0L;
        lastClickAt = 0L;
        sessionStartAt = 0L;
        sessionStartTicks = 0L;
        lastSessionType = null;
        sessionRubixTarget = -1;
        reopenRegime = false;
        lastTerminalOpenedAt = 0L;
    }
}
