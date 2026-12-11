package dev.bloom;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Mentalalalala {
	private static final Pattern VALID_NAME = Pattern.compile("\\w{1,16}");

	private static MentalalalalaConfig config;

	private static volatile List<Pattern> patterns = List.of();
	private static boolean openGuiNextTick = false;

	private Mentalalalala() {}

	public static MentalalalalaConfig config() { return config; }

	public static void init() {
		config = MentalalalalaConfig.load();
		rebuild();

		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) ->
			overlay || !isMuted(message.getString()));

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signed, sender, params, timestamp) -> {
			try {
				return !isMuted(params.decorate(message).getString());
			} catch (Throwable t) {
				return !isMuted(message.getString());
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (openGuiNextTick) {
				openGuiNextTick = false;
				client.gui.setScreen(new MentalalalalaScreen(null));
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(ClientCommands.literal("mute")
				.executes(ctx -> { openGuiNextTick = true; return 1; })
				.then(ClientCommands.argument("username", StringArgumentType.word()).executes(ctx -> {
					String name = StringArgumentType.getString(ctx, "username");
					if (!isValid(name)) { say("\u00a7cThat is not a valid ign."); return 0; }
					if (!add(name)) { say("\u00a7c" + name + " is already muted."); return 0; }
					say("\u00a7aMuted " + name + ".");
					return 1;
				})));
			dispatcher.register(ClientCommands.literal("unmute")
				.then(ClientCommands.argument("username", StringArgumentType.word()).executes(ctx -> {
					String name = StringArgumentType.getString(ctx, "username");
					if (!remove(name)) { say("\u00a7c" + name + " is not muted."); return 0; }
					say("\u00a7aUnmuted " + name + ".");
					return 1;
				})));
		});
	}

	public static boolean isValid(String name) { return name != null && VALID_NAME.matcher(name).matches(); }

	public static boolean add(String name) {
		if (!isValid(name)) return false;
		String key = name.toLowerCase(Locale.ROOT);
		if (config.names.contains(key)) return false;
		config.names.add(key);
		changed();
		return true;
	}

	public static boolean remove(String name) {
		if (name == null || !config.names.remove(name.toLowerCase(Locale.ROOT))) return false;
		changed();
		return true;
	}

	private static boolean isMuted(String raw) {
		if (config == null || !config.enabled) return false;
		List<Pattern> list = patterns;
		if (list.isEmpty()) return false;
		String line = ChatHider.clean(raw);
		for (Pattern p : list) {
			if (p.matcher(line).find()) return true;
		}
		return false;
	}

	private static void changed() {
		rebuild();
		config.save();
	}

	private static void rebuild() {
		List<Pattern> list = new ArrayList<>();
		for (String name : config.names) {
			list.add(Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE));
		}
		patterns = list;
	}

	private static void say(String msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(Component.literal(msg));
	}
}
