package dev.bloom.nonstar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.bloom.ModulesConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

public final class NonStarTracker {
    private static final String STAR = "\u272F";

    private static final Set<String> PLAYER_MOB_NAMES = Set.of(
            "Crypt Dreadlord", "Crypt Souleater", "Zombie Commander");

    private static final class Entry {
        final long first;
        long nextCheck;
        boolean starred;
        boolean logged;
        Entry(long first) { this.first = first; }
    }

    private static final class SkullDecision {
        final boolean skull;
        final long at;
        SkullDecision(boolean skull, long at) { this.skull = skull; this.at = at; }
    }

    private static final Map<UUID, Entry> CACHE = new HashMap<>();
    private static final Map<Integer, SkullDecision> SKULLS = new HashMap<>();
    private static ClientLevel lastLevel;
    private static boolean inCatacombs;
    private static boolean active;
    private static long nextStateCheck;
    private static boolean loggedFirstCall;
    private static int hideLogs;
    private static int skullLogs;

    private NonStarTracker() {}

    public static boolean shouldHide(Entity entity) {

        if (!ModulesConfig.nonStarHider) return false;
        EntityType<?> type = entity.getType();

        if (type == EntityTypes.ARROW || type == EntityTypes.SPECTRAL_ARROW
                || type == EntityTypes.FISHING_BOBBER || type == EntityTypes.WITHER_SKULL) {
            return true;
        }

        boolean stand = type == EntityTypes.ARMOR_STAND;
        boolean display = type == EntityTypes.ITEM_DISPLAY;
        boolean item = type == EntityTypes.ITEM;
        boolean playerMob = type == EntityTypes.PLAYER;
        if (!stand && !display && !item && !playerMob && type != EntityTypes.ZOMBIE
                && type != EntityTypes.SKELETON && type != EntityTypes.ENDERMAN) {
            return false;
        }

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return false;

        if (!loggedFirstCall) {
            loggedFirstCall = true;
            System.out.println("[nonstarhider] hook is running (first mob render check)");
        }

        if (level != lastLevel) {
            lastLevel = level;
            CACHE.clear();
            SKULLS.clear();
            inCatacombs = false;
            active = false;
            nextStateCheck = 0;
        }

        long now = level.getGameTime();
        if (now >= nextStateCheck) {
            nextStateCheck = now + 20;
            refreshState(level);
        }

        if (display) return inCatacombs;
        if (item) return inCatacombs && entity.getName().getString().equals("Bone");
        if (stand) return inCatacombs && isHiddenStand(entity, now);

        if (!active) return false;
        if (playerMob && !PLAYER_MOB_NAMES.contains(entity.getName().getString())) return false;

        if (CACHE.size() > 4096) CACHE.clear();
        Entry entry = CACHE.computeIfAbsent(entity.getUUID(), k -> new Entry(now));
        if (entry.starred) return false;

        if (isStarStand(level.getEntity(entity.getId() + 1))) {
            entry.starred = true;
        } else if (now >= entry.nextCheck) {
            long age = now - entry.first;
            entry.nextCheck = now + (age < 100 ? 3 : 20);
            if (hasStarNametag(entity, level)) entry.starred = true;
        }
        if (entry.starred) return false;

        if (!entry.logged && hideLogs < 40) {
            entry.logged = true;
            hideLogs++;
            System.out.println("[nonstarhider] hiding " + type + " id=" + entity.getId() + " (no star nametag)");
        }
        return true;
    }

    private static boolean isHiddenStand(Entity entity, long now) {
        int id = entity.getId();
        SkullDecision d = SKULLS.get(id);
        if (d == null || now - d.at > 100) {
            boolean skull = false;
            if (entity instanceof ArmorStand st) {
                if (st.getCustomName() != null && st.getCustomName().getString().trim().equals("???")) {
                    skull = true;
                } else if (st.isInvisible()) {
                    ItemStack head = st.getItemBySlot(EquipmentSlot.HEAD);
                    if (!head.isEmpty()) {
                        String headItem = head.getItem().toString();
                        skull = headItem.equals("minecraft:skeleton_skull")
                                || headItem.equals("minecraft:wither_skeleton_skull");
                    }
                }
            }
            if (SKULLS.size() > 8192) SKULLS.clear();
            d = new SkullDecision(skull, now);
            SKULLS.put(id, d);
            if (skull && skullLogs < 10) {
                skullLogs++;
                System.out.println("[nonstarhider] hiding stand id=" + id + " name=" + (entity.getCustomName() == null ? "-" : entity.getCustomName().getString()));
            }
        }
        return d.skull;
    }

    private static boolean isStarStand(Entity e) {
        return e instanceof ArmorStand st
                && st.getCustomName() != null
                && st.getCustomName().getString().contains(STAR);
    }

    private static boolean hasStarNametag(Entity mob, ClientLevel level) {
        AABB box = mob.getBoundingBox().inflate(0.6, 0.0, 0.6).expandTowards(0.0, 1.2, 0.0);
        for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, box)) {
            if (stand.getCustomName() == null) continue;
            if (stand.getCustomName().getString().contains(STAR)) return true;
        }
        return false;
    }

    private static void refreshState(ClientLevel level) {
        boolean cat = false;
        boolean clear = false;
        Scoreboard sb = level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj != null) {
            List<String> lines = new ArrayList<>();
            for (ScoreHolder h : sb.getTrackedPlayers()) {
                if (!sb.listPlayerScores(h).containsKey(obj)) continue;
                PlayerTeam team = sb.getPlayersTeam(h.getScoreboardName());
                lines.add(team == null
                        ? h.getScoreboardName()
                        : team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString());
            }
            String joined = String.join("\n", lines).replaceAll("\u00A7.", "");
            cat = joined.contains("Catacombs");
            clear = cat && joined.contains("Cleared:");
        }
        if (cat != inCatacombs) System.out.println("[nonstarhider] inCatacombs = " + cat);
        if (clear != active) System.out.println("[nonstarhider] active (Catacombs clear phase) = " + clear);
        inCatacombs = cat;
        active = clear;
    }
}
