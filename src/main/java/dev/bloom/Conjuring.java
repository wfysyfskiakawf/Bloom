package dev.bloom;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class Conjuring {
	private static final String BLESS_REPLY = "bless the conjuring!";
	private static final String PRAISE_REPLY = "praise the conjuring!";
	private static final long COOLDOWN_MS = 3000L;

	private static long lastSentAt = 0L;
	private static long lastKickAt = 0L;

	private Conjuring() {}

	public static void init() {
		ensureConfigExists();
		ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, timestamp) -> {
			String senderName = null;
			try {
				if (sender != null) senderName = sender.name();
			} catch (Throwable ignored) {}
			handle(message, senderName);
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) handle(message, null);
		});
	}

	private static void handle(Component message, String senderName) {
		try {
			String plain = message.getString().replaceAll("\u00a7.", "");
			String lower = plain.toLowerCase(Locale.ROOT);

			if (lower.contains(BLESS_REPLY) || lower.contains(PRAISE_REPLY)) return;

			if (lower.contains("adg")) {
				log("saw 'adg' in: [" + plain + "] (senderName=" + senderName + ")");
			}

			boolean alreadyKick = lower.contains("!kick ") || lower.contains("fym adg");
			if (!alreadyKick) checkKick(plain, senderName);

			checkConjuring(lower);
		} catch (Throwable t) {
			log("handler error: " + t);
			t.printStackTrace();
		}
	}

	private static void checkConjuring(String lower) {
		if (!lower.contains("conjuring")) return;
		long now = System.currentTimeMillis();
		if (now - lastSentAt < COOLDOWN_MS) return;
		lastSentAt = now;
		send(currentReply());
	}

	private static void checkKick(String plain, String senderName) {
		String name = senderName;
		String msg = null;
		boolean isParty = plain.startsWith("Party >");

		int gt = plain.indexOf("> ");
		if (plain.startsWith("<") && gt > 1) {

			if (name == null) name = plain.substring(1, gt);
			msg = plain.substring(gt + 2);
		} else {

			int colon = plain.indexOf(": ");
			if (colon > 0) {
				String left = plain.substring(0, colon).trim();
				while (left.endsWith("]") && left.lastIndexOf(" [") > 0) {
					left = left.substring(0, left.lastIndexOf(" [")).trim();
				}
				int sp = left.lastIndexOf(' ');
				String candidate = sp >= 0 ? left.substring(sp + 1) : left;
				if (name == null) name = candidate;
				msg = plain.substring(colon + 2);
			}
		}

		if (name == null || msg == null || !name.matches("[A-Za-z0-9_]{1,16}")) return;
		if (!msg.toLowerCase(Locale.ROOT).contains("adg")) return;

		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null && name.equalsIgnoreCase(mc.player.getName().getString())) return;
		} catch (Throwable t) {
			log("self-name check failed: " + t);
		}

		long now = System.currentTimeMillis();
		if (now - lastKickAt < COOLDOWN_MS) return;
		lastKickAt = now;

		log("kicking '" + name + "' (party=" + isParty + ")");
		String cmd = "!kick " + name + " fym adg";
		if (isParty) sendCommand("pc " + cmd);
		else send(cmd);
	}

	private static void sendCommand(String command) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (mc.player != null && mc.player.connection != null) {
				try {
					mc.player.connection.sendCommand(command);
				} catch (Throwable t) {
					log("sendCommand failed (" + t + "), falling back to sendChat");
					mc.player.connection.sendChat("/" + command);
				}
			}
		});
	}

	private static void send(String message) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (mc.player != null && mc.player.connection != null) {
				mc.player.connection.sendChat(message);
			}
		});
	}

	private static void log(String s) {
		BloomClient.LOGGER.info("[Conjuring] {}", s);
	}

	private static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve("Bloom").resolve("conjuring.properties");
	}

	private static void ensureConfigExists() {
		try {
			if (!Files.exists(configPath())) writeConfig("bless");
		} catch (Throwable ignored) {}
	}

	private static void writeConfig(String mode) {
		try {
			Path p = configPath();
			Files.createDirectories(p.getParent());
			String text = "# Conjuring settings\n"
				+ "# reply = bless  -> \"bless the conjuring!\"\n"
				+ "# reply = praise -> \"praise the conjuring!\"\n"
				+ "# (changes apply live, no restart needed)\n"
				+ "reply=" + mode + "\n";
			try (OutputStream out = Files.newOutputStream(p)) {
				out.write(text.getBytes(StandardCharsets.UTF_8));
			}
		} catch (Throwable ignored) {}
	}

	public static boolean isPraise() {
		return currentReply().equals(PRAISE_REPLY);
	}

	public static void setPraise(boolean praise) {
		writeConfig(praise ? "praise" : "bless");
	}

	public static String currentReplyText() {
		return currentReply();
	}

	private static String currentReply() {
		try {
			Path p = configPath();
			if (Files.exists(p)) {
				Properties props = new Properties();
				try (InputStream in = Files.newInputStream(p)) {
					props.load(in);
				}
				String v = props.getProperty("reply", "bless").trim().toLowerCase(Locale.ROOT);
				if (v.equals("praise")) return PRAISE_REPLY;
			}
		} catch (Throwable ignored) {}
		return BLESS_REPLY;
	}
}
