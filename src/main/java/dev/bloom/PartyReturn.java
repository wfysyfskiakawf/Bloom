package dev.bloom;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PartyReturn {
	private static final Pattern TRANSFER = Pattern.compile(
		"^The party was transferred to (?:\\[[^\\]]+\\] )?(\\w{1,16}) by (?:\\[[^\\]]+\\] )?(\\w{1,16})$");

	private static final Pattern LEFT_TRANSFER = Pattern.compile(
		"^The party was transferred to (?:\\[[^\\]]+\\] )?(\\w{1,16}) because (?:\\[[^\\]]+\\] )?(\\w{1,16}) left$");

	private static final Pattern PROMOTED = Pattern.compile(
		"^(?:\\[[^\\]]+\\] )?(\\w{1,16}) has promoted (?:\\[[^\\]]+\\] )?(\\w{1,16}) to Party Leader$");

	private static final Pattern PARTY_CHAT = Pattern.compile(
		"^Party > (?:\\[[^\\]]+\\] )?(\\w{1,16}): (.*)$");
	private static final Pattern REINV = Pattern.compile("(?i)^!reinv(?:\\s.*)?$");
	private static final Pattern JOINED = Pattern.compile(
		"^(?:\\[[^\\]]+\\] )?(\\w{1,16}) joined the party\\.$");

	private static final Pattern LIST_ENTRY = Pattern.compile(
		"(?:\\[[^\\]]+\\] )?(\\w{1,16}) (?:\u00A7.)*(\u25CF)");

	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir()
		.resolve("Bloom").resolve("partyreturn.txt");

	private static final long REINV_WINDOW_MS = 120_000;

	private static final long JOIN_WAIT_MS = 300_000;

	private static final int LIST_TIMEOUT_TICKS = 60;

	private static final int LIST_QUIET_TICKS = 5;

	private static final int OFFLINE_RED = 0xFF5555;

	private static final Random RANDOM = new Random();

	private static boolean enabled = true;

	private static String reinvPlayer = null;
	private static long reinvAt = 0;
	private static String awaitingJoin = null;
	private static long awaitingJoinAt = 0;

	private static boolean awaitingList = false;
	private static boolean sawListLine = false;
	private static int listTicks = 0;
	private static int quietTicks = 0;
	private static final List<String> candidates = new ArrayList<>();

	private PartyReturn() {}

	public static void init() {
		loadState();

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
			dispatcher.register(ClientCommands.literal("partyreturn")
				.executes(ctx -> { setEnabled(!enabled); return 1; })
				.then(ClientCommands.literal("on").executes(ctx -> { setEnabled(true); return 1; }))
				.then(ClientCommands.literal("off").executes(ctx -> { setEnabled(false); return 1; }))
				.then(ClientCommands.literal("status").executes(ctx -> { say(); return 1; }))));

		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!enabled || overlay) return;
			String line = message.getString().replaceAll("\u00A7.", "").strip();
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || mc.getConnection() == null) return;
			onMessage(mc, message, line);
		});

		ClientTickEvents.END_CLIENT_TICK.register(PartyReturn::tick);
	}

	private static void onMessage(Minecraft mc, Component message, String line) {
		String me = mc.getUser().getName();

		Matcher m = TRANSFER.matcher(line);
		if (m.matches()) {
			if (m.group(1).equalsIgnoreCase(me)) mc.getConnection().sendCommand("party transfer " + m.group(2));
			return;
		}

		Matcher p = PROMOTED.matcher(line);
		if (p.matches()) {
			if (p.group(2).equalsIgnoreCase(me)) mc.getConnection().sendCommand("party promote " + p.group(1));
			return;
		}

		Matcher c = PARTY_CHAT.matcher(line);
		if (c.matches()) {
			String sender = c.group(1);
			if (!sender.equalsIgnoreCase(me) && REINV.matcher(c.group(2).strip()).matches()) {
				reinvPlayer = sender;
				reinvAt = System.currentTimeMillis();
			}
			return;
		}

		Matcher l = LEFT_TRANSFER.matcher(line);
		if (l.matches()) {
			if (!l.group(1).equalsIgnoreCase(me)) return;
			String leaver = l.group(2);
			if (reinvPlayer != null && reinvPlayer.equalsIgnoreCase(leaver)
					&& System.currentTimeMillis() - reinvAt <= REINV_WINDOW_MS) {

				awaitingJoin = reinvPlayer;
				awaitingJoinAt = System.currentTimeMillis();
				reinvPlayer = null;
				return;
			}
			startRandomTransfer(mc);
			return;
		}

		Matcher j = JOINED.matcher(line);
		if (j.matches()) {
			if (awaitingJoin != null) {
				if (System.currentTimeMillis() - awaitingJoinAt > JOIN_WAIT_MS) {
					awaitingJoin = null;
				} else if (j.group(1).equalsIgnoreCase(awaitingJoin)) {
					String target = awaitingJoin;
					awaitingJoin = null;
					mc.getConnection().sendCommand("party transfer " + target);
				}
			}
			return;
		}

		if (line.startsWith("You left the party") || line.contains("disbanded")) {
			awaitingJoin = null;
			reinvPlayer = null;
			awaitingList = false;
			return;
		}

		if (awaitingList) collectList(message, line, me);
	}

	private static void startRandomTransfer(Minecraft mc) {
		if (awaitingList) return;
		awaitingList = true;
		sawListLine = false;
		listTicks = 0;
		quietTicks = 0;
		candidates.clear();
		mc.getConnection().sendCommand("pl");
	}

	private static void collectList(Component message, String line, String me) {
		if (line.contains("not in a party")) {
			awaitingList = false;
			return;
		}
		boolean members = line.startsWith("Party Members:");
		boolean mods = line.startsWith("Party Moderators:");
		if (line.startsWith("Party Leader:")) {
			sawListLine = true;
			quietTicks = 0;
			return;
		}
		if (!members && !mods) return;
		sawListLine = true;
		quietTicks = 0;

		StringBuilder plain = new StringBuilder();
		Set<Integer> redDots = new HashSet<>();
		message.visit((style, text) -> {
			TextColor color = style.getColor();
			boolean red = color != null && color.getValue() == OFFLINE_RED;
			for (int i = 0; i < text.length(); i++) {
				if (red && text.charAt(i) == '\u25CF') redDots.add(plain.length());
				plain.append(text.charAt(i));
			}
			return Optional.empty();
		}, Style.EMPTY);

		String all = plain.toString();
		int colon = all.indexOf(':');
		if (colon < 0) return;
		Matcher e = LIST_ENTRY.matcher(all);
		e.region(colon + 1, all.length());
		while (e.find()) {
			String name = e.group(1);
			if (name.equalsIgnoreCase(me)) continue;
			if (redDots.contains(e.start(2))) continue;
			candidates.add(name);
		}
	}

	private static void tick(Minecraft mc) {
		if (!awaitingList) return;
		if (mc.player == null || mc.getConnection() == null) {
			awaitingList = false;
			return;
		}
		listTicks++;
		if (sawListLine) quietTicks++;

		if (sawListLine && quietTicks >= LIST_QUIET_TICKS) {
			awaitingList = false;
			if (!candidates.isEmpty()) {
				String target = candidates.get(RANDOM.nextInt(candidates.size()));
				mc.getConnection().sendCommand("party transfer " + target);
			}
		} else if (listTicks > LIST_TIMEOUT_TICKS) {
			awaitingList = false;
		}
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static void set(boolean value) {
		enabled = value;
		if (!value) {
			awaitingList = false;
			awaitingJoin = null;
			reinvPlayer = null;
		}
		saveState();
	}

	private static void setEnabled(boolean value) {
		set(value);
		say();
	}

	private static void say() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		mc.player.sendSystemMessage(Component.literal(
			"[PartyReturn] " + (enabled
				? "ON - transfers and promotions to leader are returned instantly; leave-transfers are passed on to a random member; !reinv hands the party back on rejoin"
				: "OFF")));
	}

	private static void loadState() {
		try {
			if (Files.exists(CONFIG)) enabled = Boolean.parseBoolean(Files.readString(CONFIG).strip());
		} catch (Exception ignored) {}
	}

	private static void saveState() {
		try {
			Files.createDirectories(CONFIG.getParent());
			Files.writeString(CONFIG, Boolean.toString(enabled));
		} catch (Exception ignored) {}
	}
}
