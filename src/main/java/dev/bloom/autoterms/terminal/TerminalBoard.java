package dev.bloom.autoterms.terminal;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.world.item.ItemStack;

public final class TerminalBoard {

    private static final int NONE = -1;

    private volatile TerminalType type;
    private volatile String capture;
    private volatile int containerId = NONE;
    private volatile int stateId;
    private volatile ItemStack[] slots = new ItemStack[0];
    private volatile long openedAt;
    private volatile long lastUpdateAt;

    private final Set<Integer> pending = ConcurrentHashMap.newKeySet();

    private final Map<Integer, ItemStack> clickedAs = new ConcurrentHashMap<>();

    private final Map<Integer, Long> clickedAt = new ConcurrentHashMap<>();

    private volatile int rubixTarget = -1;

    private final Set<Integer> described = ConcurrentHashMap.newKeySet();

    private volatile boolean loaded;
    private volatile long loadedAt;

    public TerminalBoard() {}

    public TerminalType type() {
        return type;
    }

    public String capture() {
        return capture;
    }

    public int containerId() {
        return containerId;
    }

    public ItemStack[] board() {
        return slots;
    }

    public Set<Integer> pending() {
        return pending;
    }

    public int ackedTotal() {
        return ackedTotal.get();
    }

    public int droppedTotal() {
        return droppedTotal.get();
    }

    private final AtomicInteger ackedTotal = new AtomicInteger();

    private final AtomicInteger droppedTotal = new AtomicInteger();

    public long openedAt() {
        return openedAt;
    }

    public boolean open() {
        return type != null && containerId != NONE;
    }

    public boolean loaded() {
        return loaded;
    }

    public long loadedAt() {
        return loadedAt;
    }

    public int described() {
        return described.size();
    }

    public int rubixTarget() {
        return rubixTarget;
    }

    public void rubixTarget(int target) {
        rubixTarget = target;
    }

    public void onPacket(Packet<?> packet) {

        if (packet instanceof ClientboundBundlePacket bundle) {
            for (Packet<?> inner : bundle.subPackets()) {
                onPacket(inner);
            }
            return;
        }
        if (packet instanceof ClientboundOpenScreenPacket open) {
            onOpen(open);
        } else if (packet instanceof ClientboundContainerSetSlotPacket slot) {
            onSetSlot(slot);
        } else if (packet instanceof ClientboundContainerSetContentPacket content) {
            onSetContent(content);
        } else if (packet instanceof ClientboundContainerClosePacket close) {
            if (close.getContainerId() == containerId) {
                reset();
            }
        }
    }

    private void onOpen(ClientboundOpenScreenPacket open) {
        TerminalType opened = TerminalType.identify(open.getTitle().getString());
        if (opened == null) {

            reset();
            return;
        }
        type = opened;
        capture = opened.capture(open.getTitle().getString());
        containerId = open.getContainerId();
        ItemStack[] fresh = new ItemStack[opened.windowSize()];
        Arrays.fill(fresh, ItemStack.EMPTY);
        slots = fresh;
        pending.clear();
        clickedAs.clear();
        clickedAt.clear();
        rubixTarget = -1;
        described.clear();
        loaded = false;
        loadedAt = 0L;
        stateId = 0;
        openedAt = System.currentTimeMillis();
        lastUpdateAt = openedAt;
    }

    private void onSetSlot(ClientboundContainerSetSlotPacket packet) {
        ItemStack[] current = slots;
        if (packet.getContainerId() != containerId || containerId == NONE) {
            return;
        }
        int slot = packet.getSlot();
        if (slot < 0 || slot >= current.length) {

            return;
        }
        ItemStack[] next = current.clone();
        next[slot] = packet.getItem();
        slots = next;
        stateId = packet.getStateId();
        acknowledge(slot, packet.getItem());
        lastUpdateAt = System.currentTimeMillis();
        if (described.add(slot) && !loaded && described.size() >= current.length) {
            loaded = true;
            loadedAt = lastUpdateAt;
        }
    }

    private void onSetContent(ClientboundContainerSetContentPacket packet) {
        if (packet.containerId() != containerId || containerId == NONE) {
            return;
        }
        List<ItemStack> items = packet.items();
        ItemStack[] next = new ItemStack[slots.length];
        for (int slot = 0; slot < next.length; slot++) {
            next[slot] = slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
        }
        slots = next;
        stateId = packet.stateId();

        int before = pending.size();
        for (int slot = 0; slot < next.length; slot++) {
            acknowledge(slot, next[slot]);
        }
        int acked = before - pending.size();
        int dropped = 0;

        if (acked > 0 && !pending.isEmpty()) {
            dropped = pending.size();
            droppedTotal.addAndGet(dropped);
            pending.clear();
            clickedAs.clear();
            clickedAt.clear();
        }
        lastUpdateAt = System.currentTimeMillis();
        if (!loaded) {
            loaded = true;
            loadedAt = lastUpdateAt;
        }
    }

    public void adopt(String title, int menuContainerId, List<ItemStack> items) {
        TerminalType opened = TerminalType.identify(title);
        if (opened == null) {
            reset();
            return;
        }
        type = opened;
        capture = opened.capture(title);
        containerId = menuContainerId;
        ItemStack[] fresh = new ItemStack[opened.windowSize()];
        for (int slot = 0; slot < fresh.length; slot++) {
            fresh[slot] = slot < items.size() ? items.get(slot) : ItemStack.EMPTY;
        }
        slots = fresh;
        pending.clear();
        clickedAs.clear();
        clickedAt.clear();
        rubixTarget = -1;
        described.clear();
        openedAt = System.currentTimeMillis();
        lastUpdateAt = openedAt;

        loaded = true;
        loadedAt = openedAt;
    }

    public void clicked(int slot) {
        ItemStack[] current = slots;
        pending.add(slot);
        clickedAs.put(slot, slot >= 0 && slot < current.length ? current[slot] : ItemStack.EMPTY);
        clickedAt.put(slot, System.currentTimeMillis());
    }

    private void acknowledge(int slot, ItemStack now) {
        if (!pending.contains(slot)) {
            return;
        }
        ItemStack before = clickedAs.get(slot);
        if (before == null || !ItemStack.matches(before, now == null ? ItemStack.EMPTY : now)) {
            pending.remove(slot);
            clickedAs.remove(slot);
            clickedAt.remove(slot);
            ackedTotal.incrementAndGet();
        }
    }

    public void resync(long thresholdMs) {
        if (pending.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int dropped = 0;
        for (int slot : Set.copyOf(pending)) {
            Long sentAt = clickedAt.get(slot);
            if (sentAt == null || now - sentAt > thresholdMs) {
                pending.remove(slot);
                clickedAs.remove(slot);
                clickedAt.remove(slot);
                dropped++;
            }
        }
        if (dropped == 0) {
            return;
        }
        droppedTotal.addAndGet(dropped);
    }

    public void reset() {
        type = null;
        capture = null;
        containerId = NONE;
        stateId = 0;
        slots = new ItemStack[0];
        pending.clear();
        clickedAs.clear();
        clickedAt.clear();
        rubixTarget = -1;
        described.clear();
        loaded = false;
        loadedAt = 0L;
        openedAt = 0L;
        lastUpdateAt = 0L;
    }
}
