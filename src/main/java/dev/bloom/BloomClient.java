package dev.bloom;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BloomClient implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("Bloom");

	private static boolean openGuiNextTick = false;
	private static boolean openHudNextTick = false;
	private static boolean openZpewNextTick = false;
	private static boolean pauseOverridden = false;

	public static void applyKeepFocus(Minecraft mc) {
		if (mc.options == null) return;
		if (Settings.keepFocus) {
			if (mc.options.pauseOnLostFocus) {
				mc.options.pauseOnLostFocus = false;
				pauseOverridden = true;
			}
		} else if (pauseOverridden) {
			mc.options.pauseOnLostFocus = true;
			pauseOverridden = false;
		}
	}

	@Override
	public void onInitializeClient() {
		Settings.load();
		ModulesConfig.load();
		dev.bloom.nightowl.NightOwl.init();
		PartyReturn.init();
		Conjuring.init();
		DeathTick.init();
		MelonEsp.init();
		ChatHider.init();
		Mentalalalala.init();
		LeverSound.init();
		dev.bloom.autoterms.AutoTermsModule.init();
		dev.bloom.icantee.Icantee.init();
		new LeapOrderClient().onInitializeClient();

		ClientTickEvents.START_CLIENT_TICK.register(client -> AutoClicker.drainTickTasks());

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			applyKeepFocus(client);
			DeathTick.clientTick(client);
			LeverSound.clientTick(client);
			if (openHudNextTick) {
				openHudNextTick = false;
				client.gui.setScreen(new HudScreen(null));
			}
			if (openZpewNextTick) {
				openZpewNextTick = false;
				client.gui.setScreen(new com.hawkslol.zpbw.gui.ClickGuiScreen());
			}
			if (openGuiNextTick) {
				openGuiNextTick = false;
				client.gui.setScreen(new ConfigScreen());
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
			dispatcher.register(ClientCommands.literal("lcmac")
				.executes(ctx -> { openGuiNextTick = true; return 1; })
				.then(ClientCommands.literal("help").executes(BloomClient::help))
				.then(ClientCommands.literal("add").executes(BloomClient::add))
				.then(ClientCommands.literal("remove").executes(BloomClient::remove))
				.then(ClientCommands.literal("clear").executes(BloomClient::clear)));

			dispatcher.register(ClientCommands.literal("zpew").executes(ctx -> { openZpewNextTick = true; return 1; }));
			dispatcher.register(ClientCommands.literal("secrettick")
				.executes(ctx -> { openHudNextTick = true; return 1; })
				.then(ClientCommands.literal("debug").executes(ctx -> { DeathTick.debug(); return 1; })));
			dispatcher.register(ClientCommands.literal("leversound")
				.executes(ctx -> { LeverSound.openGui(); return 1; }));
			dispatcher.register(ClientCommands.literal("bloom")
				.executes(ctx -> { openGuiNextTick = true; return 1; }));
			dispatcher.register(ClientCommands.literal("bl")
				.executes(ctx -> { openGuiNextTick = true; return 1; }));
		});
	}

	private static void chat(String msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(Component.literal(msg));
	}

	private static int help(CommandContext<FabricClientCommandSource> ctx) {
		chat("\u00a77- LCM AC Help:");
		chat("\u00a77- /lcmac (or /bloom): Open settings menu");
		chat("\u00a77- /lcmac add: Add current item to item list");
		chat("\u00a77- /lcmac remove: Remove current item from item list");
		chat("\u00a77- /lcmac clear: Clear item list");
		return 1;
	}

	private static int add(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft mc = Minecraft.getInstance();
		ItemStack item = mc.player.getMainHandItem();
		if (item.isEmpty()) { chat("\u00a7cPlease hold an item to AutoClick with."); return 0; }
		String uuid = AutoClicker.getItemUUID(item);
		if (uuid == null) { chat("\u00a7cPlease hold an item with a UUID."); return 0; }
		if (Settings.items.contains(uuid)) { chat("\u00a7cThat item has already been added."); return 0; }
		Settings.items.add(uuid);
		Settings.saveData();
		mc.player.sendSystemMessage(Component.literal("\u00a7aYour \u00a7r")
			.append(item.getHoverName()).append(Component.literal("\u00a7a has been added.")));
		return 1;
	}

	private static int remove(CommandContext<FabricClientCommandSource> ctx) {
		Minecraft mc = Minecraft.getInstance();
		ItemStack item = mc.player.getMainHandItem();
		if (item.isEmpty()) { chat("\u00a7cPlease hold an item to AutoClick with."); return 0; }
		String uuid = AutoClicker.getItemUUID(item);
		if (uuid == null) { chat("\u00a7cPlease hold an item with a UUID."); return 0; }
		if (!Settings.items.remove(uuid)) { chat("\u00a7cThat item has not been added."); return 0; }
		Settings.saveData();
		mc.player.sendSystemMessage(Component.literal("\u00a7aYour \u00a7r")
			.append(item.getHoverName()).append(Component.literal("\u00a7a has been removed.")));
		return 1;
	}

	private static int clear(CommandContext<FabricClientCommandSource> ctx) {
		Settings.items.clear();
		Settings.saveData();
		chat("\u00a7aItem list has been cleared.");
		return 1;
	}
}
