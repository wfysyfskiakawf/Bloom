package dev.bloom;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class LeapOrderClient implements ClientModInitializer {

    private static final String[] ORDER = {"arch", "bers", "heal", "mage", "tank"};

    private static final Pattern PARTY =
            Pattern.compile("^Party > (?:\\[[^\\]]+\\] )?(\\w{1,16}): (.+)$");

    private static final Map<String, String> ALIASES = Map.of(
            "arch", "arch", "archer", "arch",
            "bers", "bers", "berserk", "bers", "berserker", "bers", "zerk", "bers",
            "heal", "heal", "healer", "heal",
            "mage", "mage",
            "tank", "tank");

    private static final long IDLE_RESET_MS = 90_000;

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("Bloom").resolve("leaporder.txt");
    private static final Path NAMES_CONFIG = FabricLoader.getInstance().getConfigDir().resolve("Bloom").resolve("leaporder-names.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, String> configuredNames = new HashMap<>();

    private static final Map<String, String> called = new HashMap<>();
    private static volatile boolean enabled = true;
    private static long lastCallAt = 0;
    private static String lastText = "";
    private static long lastTextAt = 0;

    @Override
    public void onInitializeClient() {
        loadState();
        loadNames();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("leaporder")
                        .executes(ctx -> { setEnabled(!enabled); return 1; })
                        .then(ClientCommands.literal("on").executes(ctx -> { setEnabled(true); return 1; }))
                        .then(ClientCommands.literal("off").executes(ctx -> { setEnabled(false); return 1; }))
                        .then(ClientCommands.literal("status").executes(ctx -> { status(); return 1; }))
                        .then(ClientCommands.literal("reset").executes(ctx -> { reset(); return 1; }))
                        .then(ClientCommands.literal("send").executes(ctx -> { forceSend(); return 1; }))));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            onMessage(message.getString());
        });

        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) ->
                onMessage(message.getString()));
    }

    private static synchronized void onMessage(String raw) {
        if (!enabled) return;

        String text = raw.replaceAll("\u00a7.", "").replace('\u00a0', ' ').strip();

        text = text.replaceAll("\\s*\\(x\\d+\\)$", "");
        long now = System.currentTimeMillis();
        if (text.equals(lastText) && now - lastTextAt < 150) return;
        lastText = text;
        lastTextAt = now;

        Matcher m = PARTY.matcher(text);
        if (!m.matches()) return;

        String cls = ALIASES.get(m.group(2).strip().toLowerCase(Locale.ROOT));
        if (cls == null) return;

        String player = m.group(1);

        if (now - lastCallAt > IDLE_RESET_MS) called.clear();
        lastCallAt = now;

        called.values().removeIf(p -> p.equalsIgnoreCase(player));
        called.put(cls, player);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;

        int otherCalls = 0;
        for (String playerName : called.values()) if (!playerName.equalsIgnoreCase(mc.getUser().getName())) otherCalls++;
        List<String> names = orderedOthers(mc.getUser().getName());
        if (otherCalls >= 4 && names.size() >= 4) {
            send(mc, names);
        }
    }

    private static List<String> orderedOthers(String self) {
        List<String> names = new ArrayList<>();
        for (String cls : ORDER) {
            String configured = configuredNames.getOrDefault(cls, "").strip();
            String p = configured.isEmpty() ? called.get(cls) : configured;
            if (p != null && !p.isBlank() && !p.equalsIgnoreCase(self)) names.add(p);
        }
        return names;
    }

    private static void send(Minecraft mc, List<String> names) {
        mc.getConnection().sendCommand("na leaporder name " + String.join(" ", names));
        called.clear();
    }

    private static synchronized void forceSend() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        List<String> names = orderedOthers(mc.getUser().getName());
        if (names.isEmpty()) {
            say("No other players have called a class yet.");
            return;
        }
        send(mc, names);
    }

    private static synchronized void status() {
        Minecraft mc = Minecraft.getInstance();
        String self = mc.getUser().getName();
        StringBuilder sb = new StringBuilder(enabled ? "ON" : "OFF").append(" | called: ");
        boolean any = false;
        for (String cls : ORDER) {
            String p = called.get(cls);
            if (p == null) continue;
            sb.append(cls).append('=').append(p.equalsIgnoreCase(self) ? p + " (you)" : p).append(' ');
            any = true;
        }
        if (!any) sb.append("nobody");
        say(sb.toString().trim());
    }

    private static synchronized void reset() {
        called.clear();
        say("Cleared collected class calls.");
    }

    public static boolean isEnabled() { return enabled; }

    public static void setEnabledFromGui(boolean value) { setEnabled(value); }

    private static void setEnabled(boolean value) {
        enabled = value;
        saveState();
        say(enabled ? "ON - sends the leap order once 4 players have called" : "OFF");
    }

    private static void say(String msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.sendSystemMessage(Component.literal("[LeapOrder] " + msg));
    }

    public static synchronized Map<String, String> getConfiguredNames() { return new HashMap<>(configuredNames); }

    public static synchronized void setConfiguredNames(Map<String, String> names) {
        configuredNames.clear();
        for (String cls : ORDER) {
            String value = names.getOrDefault(cls, "").strip();
            if (!value.isEmpty()) configuredNames.put(cls, value);
        }
        saveNames();
    }

    private static void loadNames() {
        try {
            if (Files.exists(NAMES_CONFIG)) {
                JsonObject o = GSON.fromJson(Files.readString(NAMES_CONFIG), JsonObject.class);
                configuredNames.clear();
                if (o != null) for (String cls : ORDER) if (o.has(cls)) configuredNames.put(cls, o.get(cls).getAsString());
            }
        } catch (Exception e) { BloomClient.LOGGER.error("Failed to load LeapOrder names", e); }
    }

    private static void saveNames() {
        try {
            Files.createDirectories(NAMES_CONFIG.getParent());
            JsonObject o = new JsonObject();
            for (String cls : ORDER) o.addProperty(cls, configuredNames.getOrDefault(cls, ""));
            Files.writeString(NAMES_CONFIG, GSON.toJson(o));
        } catch (IOException e) { BloomClient.LOGGER.error("Failed to save LeapOrder names", e); }
    }

    private static void loadState() {
        try {
            if (Files.exists(CONFIG)) enabled = Boolean.parseBoolean(Files.readString(CONFIG).strip());
        } catch (Exception ignored) {
        }
    }

    private static void saveState() {
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, Boolean.toString(enabled));
        } catch (IOException ignored) {
        }
    }
}
