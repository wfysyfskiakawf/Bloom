package dev.bloom.icantee;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class IcanteeConfig {
    public enum DetectionMode {

        POSITION_WITH_CHAT_FALLBACK("Position, chat as fallback"),
        POSITION_ONLY("Position only"),
        CHAT_ONLY("Chat only"),

        POSITION_AND_CHAT("Position + chat (both)");
        public final String label;
        DetectionMode(String l) { label = l; }
    }

    public enum BlinkMode {
        BLINK("Blink on/off"), SOLID("Solid"), PULSE("Pulse (fade in/out)"),
        ALTERNATE("Alternate 2 colours"), FADE_OUT("Fade out");
        public final String label;
        BlinkMode(String l) { label = l; }
    }

    public enum LeapStyle {
        BOX("Box"), BRACKET("Corner brackets"), GLOW("Glow");
        public final String label;
        LeapStyle(String l) { label = l; }
    }

    public enum AlertAnchor {
        OFF("Normal position"), QUADRANT_CENTER("Centre of the leap quadrant"), CORNER("Corner of the leap quadrant");
        public final String label;
        AlertAnchor(String l) { label = l; }
    }

    public enum HudStyle {
        EDGE_GLOW("Edge glow"), QUADRANT("Quadrant"), SIDE("Side (full height)"), VERTICAL("Vertical (full width)");
        public final String label;
        HudStyle(String l) { label = l; }
    }

    public enum LeapLayout {
        AUTO("Auto (Odin quadrants if Odin is installed)"),
        SLOT("On the player's head slot"),
        QUADRANT("Screen quadrants (Odin-style menu)");
        public final String label;
        LeapLayout(String l) { label = l; }
    }

    public static class Box {
        public int x1, y1, z1, x2, y2, z2;
        public Box() {}
        public Box(int x1, int y1, int z1, int x2, int y2, int z2) {
            this.x1 = x1; this.y1 = y1; this.z1 = z1; this.x2 = x2; this.y2 = y2; this.z2 = z2;
        }
        public boolean contains(double x, double y, double z, double margin) {
            return x >= Math.min(x1, x2) - margin && x < Math.max(x1, x2) + 1 + margin
                && y >= Math.min(y1, y2) - margin && y < Math.max(y1, y2) + 1 + margin
                && z >= Math.min(z1, z2) - margin && z < Math.max(z1, z2) + 1 + margin;
        }
    }

    public static class Cat {
        public boolean enabled = true;

        public String text = "";
        public String color = "#FFFFFF";
        public String color2 = "#FF3030";
        public float scale = 6.0f;
        public float verticalPosition = 0.5f;
        public float horizontalPosition = 0.5f;

        public AlertAnchor leapAnchor = AlertAnchor.OFF;
        public boolean shadow = true;

        public int durationMs = 2500;
        public BlinkMode blinkMode = BlinkMode.BLINK;
        public int blinkOnMs = 120;
        public int blinkOffMs = 120;
        public float pulseMin = 0.15f;

        public boolean flash = false;
        public String flashColor = "#FFFFFF";
        public float flashAlpha = 0.25f;

        public String sound = "none";
        public float volume = 1.0f;
        public float pitch = 1.0f;

        public String chatPattern = "";
        public Box box = new Box();

        public String leapFill = "#5500FFFF";
        public String leapOutline = "#00FFFF";

        public String hudColor = "#CCFFAA00";

        public transient java.util.regex.Pattern compiled;
        public transient String compiledFrom;

        public java.util.regex.Pattern pattern() {
            if (compiled == null || !chatPattern.equals(compiledFrom)) {
                try {
                    compiled = java.util.regex.Pattern.compile(chatPattern);
                } catch (Exception e) {
                    compiled = java.util.regex.Pattern.compile("(?!)");
                }
                compiledFrom = chatPattern;
            }
            return compiled;
        }
    }

    public static class Leap {

        public boolean hudEnabled = true;
        public HudStyle hudStyle = HudStyle.EDGE_GLOW;

        public int hudDepth = 18;
        public boolean hudAllPlayers = true;
        public boolean hudOverMenus = true;
        public boolean hudOverLeap = true;
        public boolean hudShowName = false;
        public float hudNameScale = 1.0f;
        public int hudFadeInMs = 0;

        public boolean clearAfterLeap = false;
        public boolean hudPulse = false;
        public float hudPulseSpeed = 4.0f;
        public float hudPulseMin = 0.45f;

        public boolean enabled = false;
        public LeapLayout layout = LeapLayout.AUTO;
        public LeapStyle style = LeapStyle.BOX;

        public int expand = 2;
        public boolean fill = true;
        public int outlineWidth = 2;
        public int bracketLength = 6;
        public int glowDepth = 6;
        public boolean pulse = true;
        public float pulseSpeed = 4.0f;
        public float pulseMin = 0.45f;
        public boolean showLabel = true;
        public float labelScale = 1.0f;
        public int quadrantGap = 6;

        public int holdMs = 8000;

        public int chatHoldMs = 15000;
    }

    public int schema = 4;
    public boolean enabled = true;
    public DetectionMode mode = DetectionMode.POSITION_WITH_CHAT_FALLBACK;
    public boolean onlyPartyChat = false;
    public boolean ignoreOwnChat = true;
    public boolean includeSelf = false;
    public boolean skipNpcs = true;
    public boolean flightFilter = true;
    public boolean showOverScreens = true;
    public int cooldownMs = 3000;
    public int dwellMs = 100;
    public int dedupeMs = 5000;

    public float margin = 0.25f;

    public Cat ee2 = defaults(AlertType.EE2);
    public Cat ee3 = defaults(AlertType.EE3);
    public Cat at1 = defaults(AlertType.AT1);
    public Cat at3 = defaults(AlertType.AT3);
    public Leap leap = new Leap();

    public Cat cat(AlertType t) {
        switch (t) {
            case EE2: return ee2;
            case EE3: return ee3;
            case AT1: return at1;
            default: return at3;
        }
    }

    public static Cat defaults(AlertType t) {
        Cat c = new Cat();
        switch (t) {
            case EE2:
                c.text = "EE2"; c.color = "#FFAA00"; c.color2 = "#FFFFFF"; c.verticalPosition = 0.30f;
                c.sound = "alert1"; c.chatPattern = "(?i)\\bee\\s*2\\b";
                c.box = new Box(57, 132, 138, 61, 133, 142);
                c.leapFill = "#55FFAA00"; c.leapOutline = "#FFAA00"; c.hudColor = "#CCFFAA00";
                break;
            case EE3:
                c.text = "EE3"; c.color = "#00FFFF"; c.color2 = "#FFFFFF"; c.verticalPosition = 0.42f;
                c.sound = "alert2"; c.chatPattern = "(?i)\\bee\\s*3\\b";
                c.box = new Box(1, 109, 98, 2, 110, 107);
                c.leapFill = "#5500FFFF"; c.leapOutline = "#00FFFF"; c.hudColor = "#CC00FFFF";
                break;
            case AT1:
                c.text = "ONEONEONEONE"; c.color = "#FFFFFF"; c.color2 = "#55FF55"; c.verticalPosition = 0.54f;
                c.sound = "alert3"; c.chatPattern = "(?i)\\bat\\s*1\\b(?![.:,]\\d)";
                c.box = new Box(40, 109, 32, 41, 110, 35);
                c.leapFill = "#5555FF55"; c.leapOutline = "#55FF55"; c.hudColor = "#CC55FF55";
                break;
            default:
                c.text = "THREETHREETHREE"; c.color = "#FF55FF"; c.color2 = "#FFFFFF"; c.verticalPosition = 0.66f;
                c.sound = "alert4"; c.chatPattern = "(?i)\\bat\\s*3\\b(?![.:,]\\d)";
                c.box = new Box(64, 109, 32, 67, 110, 33);
                c.leapFill = "#55FF55FF"; c.leapOutline = "#FF55FF"; c.hudColor = "#CCFF55FF";
                break;
        }
        return c;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;
    private static IcanteeConfig instance;

    private static class Legacy {
        Integer schema;
        String pattern, text, color;
        Boolean onlyPartyChat, shadow, playSound;
        Integer cooldownMs, durationMs, blinkIntervalMs;
        Float scale, verticalPosition, volume, pitch;
    }

    public static IcanteeConfig get() {
        if (instance == null) load();
        return instance;
    }

    private static Path file() {
        if (file == null) {
            Path dir = FabricLoader.getInstance().getConfigDir();
            file = dir.resolve("icantee.json");
            Path old = dir.resolve("icantee.json");
            try {
                if (!Files.exists(file) && Files.exists(old)) Files.copy(old, file);
            } catch (IOException ignored) { }
        }
        return file;
    }

    public static void load() {
        IcanteeConfig cfg = null;
        try {
            if (Files.exists(file())) {
                String json = Files.readString(file());
                Legacy probe = GSON.fromJson(json, Legacy.class);
                if (probe != null && probe.schema == null) {
                    cfg = migrate(probe);
                    Files.writeString(file().resolveSibling("icantee.v1.json.bak"), json);
                } else {
                    cfg = GSON.fromJson(json, IcanteeConfig.class);
                }
            }
        } catch (Exception e) {
            Icantee.LOGGER.warn("Could not read icantee.json, using defaults", e);
        }
        if (cfg == null) cfg = new IcanteeConfig();
        cfg.sanitize();
        instance = cfg;
        cfg.save();
    }

    private static IcanteeConfig migrate(Legacy l) {
        IcanteeConfig c = new IcanteeConfig();
        Cat a = c.at1;
        if (l.pattern != null) a.chatPattern = l.pattern;
        if (l.text != null) a.text = l.text;
        if (l.color != null) a.color = l.color;
        if (l.scale != null) a.scale = l.scale;
        if (l.durationMs != null) a.durationMs = l.durationMs;
        if (l.blinkIntervalMs != null) { a.blinkOnMs = l.blinkIntervalMs; a.blinkOffMs = l.blinkIntervalMs; }
        if (l.verticalPosition != null) a.verticalPosition = l.verticalPosition;
        if (l.shadow != null) a.shadow = l.shadow;
        if (l.playSound != null && !l.playSound) a.sound = "none"; else a.sound = "trumpet";
        if (l.volume != null) a.volume = l.volume;
        if (l.pitch != null) a.pitch = l.pitch;
        if (l.onlyPartyChat != null) c.onlyPartyChat = l.onlyPartyChat;
        if (l.cooldownMs != null) c.cooldownMs = l.cooldownMs;
        return c;
    }

    public void sanitize() {
        if (schema < 3) {

            if (leap != null && leap.layout == LeapLayout.SLOT) leap.layout = LeapLayout.AUTO;
            schema = 3;
        }
        if (schema < 4) {

            if (leap != null) leap.enabled = false;
            schema = 4;
        }
        if (leap != null && leap.hudStyle == null) leap.hudStyle = HudStyle.EDGE_GLOW;
        if (leap != null) { leap.holdMs = Logic.clamp(leap.holdMs, 500, 300000); leap.chatHoldMs = Logic.clamp(leap.chatHoldMs, 500, 300000); }
        if (mode == null) mode = DetectionMode.POSITION_WITH_CHAT_FALLBACK;
        if (leap == null) leap = new Leap();
        if (leap.layout == null) leap.layout = LeapLayout.SLOT;
        if (leap.style == null) leap.style = LeapStyle.BOX;
        for (AlertType t : AlertType.values()) {
            Cat d = defaults(t);
            Cat c = cat(t);
            if (c == null) {
                switch (t) { case EE2: ee2 = d; break; case EE3: ee3 = d; break; case AT1: at1 = d; break; default: at3 = d; }
                c = d;
            }
            if (c.text == null) c.text = d.text;
            if (c.color == null) c.color = d.color;
            if (c.color2 == null) c.color2 = d.color2;
            if (c.flashColor == null) c.flashColor = d.flashColor;
            if (c.leapFill == null) c.leapFill = d.leapFill;
            if (c.hudColor == null) c.hudColor = d.hudColor;
            if (c.leapOutline == null) c.leapOutline = d.leapOutline;
            if (c.sound == null) c.sound = d.sound;
            if (c.chatPattern == null) c.chatPattern = d.chatPattern;
            if (c.blinkMode == null) c.blinkMode = BlinkMode.BLINK;
            if (c.leapAnchor == null) c.leapAnchor = AlertAnchor.OFF;
            if (c.box == null) c.box = d.box;
            c.scale = Logic.clamp(c.scale, 0.5f, 20f);
            c.blinkOnMs = Math.max(20, c.blinkOnMs);
            c.blinkOffMs = Math.max(0, c.blinkOffMs);
            c.durationMs = Math.max(100, c.durationMs);
        }
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            Icantee.LOGGER.warn("Could not write icantee.json", e);
        }
    }

    public static void resetToDefaults() {
        instance = new IcanteeConfig();
        instance.save();
    }
}
