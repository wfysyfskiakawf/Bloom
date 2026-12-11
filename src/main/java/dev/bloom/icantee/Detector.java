package dev.bloom.icantee;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Detector {
    private Detector() {}

    private static final Map<AlertType, Long> LAST_FIRE = new ConcurrentHashMap<>();
    private static final Map<AlertType, Long> LAST_POSITION_FIRE = new ConcurrentHashMap<>();

    private static final Map<AlertType, Map<String, Long>> TRACKED = new EnumMap<>(AlertType.class);
    private static final Map<AlertType, Map<UUID, Long>> SINCE = new EnumMap<>(AlertType.class);
    private static final Map<AlertType, Set<UUID>> FIRED = new EnumMap<>(AlertType.class);
    private static final Map<AlertType, Map<String, Long>> FIRST = new EnumMap<>(AlertType.class);
    private static ClientLevel lastLevel;
    private static Object lastPlayer;
    private static boolean wasLeapScreen;

    public static final class Hit {
        public final String name;
        public final AlertType type;
        public final long since;
        Hit(String name, AlertType type, long since) { this.name = name; this.type = type; this.since = since; }
    }

    static {
        for (AlertType t : AlertType.values()) {
            TRACKED.put(t, new ConcurrentHashMap<>());
            FIRST.put(t, new ConcurrentHashMap<>());
            SINCE.put(t, new HashMap<>());
            FIRED.put(t, new HashSet<>());
        }
    }

    public static List<String> names(AlertType type) {
        long now = System.currentTimeMillis();
        Map<String, Long> map = TRACKED.get(type);
        List<String> out = new ArrayList<>();
        map.entrySet().removeIf(e -> e.getValue() < now);
        out.addAll(map.keySet());
        return out;
    }

    public static void track(AlertType type, String name) {
        remember(type, name, System.currentTimeMillis() + IcanteeConfig.get().leap.holdMs);
    }

    public static List<Hit> hits() {
        long now = System.currentTimeMillis();
        List<Hit> out = new ArrayList<>();
        for (AlertType t : AlertType.values()) {
            Map<String, Long> map = TRACKED.get(t);
            map.entrySet().removeIf(e -> e.getValue() < now);
            FIRST.get(t).keySet().retainAll(map.keySet());
            for (String n : map.keySet()) out.add(new Hit(n, t, FIRST.get(t).getOrDefault(n, now)));
        }
        out.sort((a, b) -> Long.compare(a.since, b.since));
        return out;
    }

    private static void remember(AlertType type, String name, long until) {
        if (FIRST.get(type).putIfAbsent(name, System.currentTimeMillis()) == null) {
            Icantee.LOGGER.info("[icantee] tracking " + name + " as " + type.label + " (keeps for "
                + Math.max(0, until - System.currentTimeMillis()) + " ms)");
        }
        TRACKED.get(type).merge(name, until, Math::max);
    }

    public static void tick(Minecraft mc) {
        if (mc.level != lastLevel || mc.player != lastPlayer) {
            lastLevel = mc.level;
            lastPlayer = mc.player;
            Icantee.LOGGER.info("[icantee] new world/player - cleared tracked players");
            LAST_FIRE.clear();
            LAST_POSITION_FIRE.clear();
            for (AlertType t : AlertType.values()) {
                SINCE.get(t).clear();
                FIRED.get(t).clear();
                TRACKED.get(t).clear();
                FIRST.get(t).clear();
            }
        }
        IcanteeConfig cfg = IcanteeConfig.get();

        net.minecraft.client.gui.screens.Screen screen = mc.gui.screen();
        boolean leapOpen = screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> c
            && LeapHighlight.isLeapScreen(c);
        if (wasLeapScreen && !leapOpen && screen == null && cfg.leap.clearAfterLeap) {
            for (AlertType t : AlertType.values()) {
                TRACKED.get(t).clear();
                FIRST.get(t).clear();
            }
        }
        wasLeapScreen = leapOpen;

        if (mc.level == null || mc.player == null || !cfg.enabled) return;
        if (cfg.mode == IcanteeConfig.DetectionMode.CHAT_ONLY) return;

        long now = System.currentTimeMillis();
        UUID self = mc.player.getUUID();
        List<AbstractClientPlayer> players = mc.level.players();

        for (AlertType type : AlertType.values()) {
            IcanteeConfig.Cat c = cfg.cat(type);
            Map<UUID, Long> since = SINCE.get(type);
            Set<UUID> fired = FIRED.get(type);
            if (!c.enabled) {
                since.clear();
                fired.clear();
                continue;
            }
            Set<UUID> present = new HashSet<>();
            for (AbstractClientPlayer p : players) {
                if (p.isRemoved() || !p.isAlive()) continue;
                UUID id = p.getUUID();
                if (!cfg.includeSelf && id.equals(self)) continue;

                if (cfg.skipNpcs && id.version() != 4) continue;
                if (!c.box.contains(p.getX(), p.getY(), p.getZ(), cfg.margin)) continue;
                if (cfg.flightFilter && inFlight(p)) continue;

                present.add(id);
                long enteredAt = since.computeIfAbsent(id, k -> now);
                if (now - enteredAt < cfg.dwellMs) continue;

                String name = p.getName().getString();
                remember(type, name, now + cfg.leap.holdMs);
                if (fired.add(id)) {
                    LAST_POSITION_FIRE.put(type, now);
                    trigger(type, now, false);
                }
            }
            since.keySet().retainAll(present);
            fired.retainAll(present);
        }
    }

    private static boolean inFlight(AbstractClientPlayer p) {
        double dx = p.getX() - p.xOld;
        double dy = p.getY() - p.yOld;
        double dz = p.getZ() - p.zOld;
        return dx * dx + dy * dy + dz * dz > 4.0;
    }

    public static void onChat(Component component) {
        IcanteeConfig cfg = IcanteeConfig.get();
        if (!cfg.enabled || cfg.mode == IcanteeConfig.DetectionMode.POSITION_ONLY) return;
        String line = component.getString();
        if (cfg.onlyPartyChat && !line.contains("Party >")) return;

        Minecraft mc = Minecraft.getInstance();
        String sender = Logic.senderOf(line);
        if (cfg.ignoreOwnChat && sender != null && mc.player != null
            && sender.equalsIgnoreCase(mc.player.getName().getString())) return;

        long now = System.currentTimeMillis();
        for (AlertType type : AlertType.values()) {
            IcanteeConfig.Cat c = cfg.cat(type);
            if (!c.enabled || !Logic.chatMatches(c.pattern(), line)) continue;
            if (sender != null) remember(type, sender, now + cfg.leap.chatHoldMs);
            if (cfg.mode == IcanteeConfig.DetectionMode.POSITION_WITH_CHAT_FALLBACK) {
                Long lastPos = LAST_POSITION_FIRE.get(type);
                if (lastPos != null && now - lastPos < cfg.dedupeMs) continue;
            }
            trigger(type, now, false);
        }
    }

    private static void trigger(AlertType type, long now, boolean force) {
        IcanteeConfig cfg = IcanteeConfig.get();
        Long last = LAST_FIRE.get(type);
        if (!force && last != null && now - last < cfg.cooldownMs) return;
        LAST_FIRE.put(type, now);
        IcanteeConfig.Cat c = cfg.cat(type);
        Minecraft.getInstance().execute(() -> {
            Sounds.play(c);
            AlertOverlay.start(type);
        });
    }

    public static List<String> debugLines() {
        List<String> out = new ArrayList<>();
        out.add("Odin leap order: " + OdinBridge.leapOrder());
        List<Hit> hits = hits();
        if (hits.isEmpty()) out.add("Tracked players: none");
        for (Hit h : hits) out.add("Tracked: " + h.name + " as " + h.type.label + " -> quadrant " + OdinBridge.indexOf(h.name));
        IcanteeConfig cfg = IcanteeConfig.get();
        out.add("mode=" + cfg.mode + " glow=" + cfg.leap.hudEnabled + " style=" + cfg.leap.hudStyle
            + " keep=" + cfg.leap.holdMs + "/" + cfg.leap.chatHoldMs + " ms");
        return out;
    }

    public static void test(AlertType type) {
        trigger(type, System.currentTimeMillis(), true);
    }
}
