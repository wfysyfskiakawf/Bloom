package dev.bloom.icantee;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Icantee {
    public static final String MOD_ID = "icantee";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile boolean openGui;

    private Icantee() {}

    private static boolean started;

    public static void init() {
        if (started) return;
        started = true;
        IcanteeConfig.get();

        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> Detector.onChat(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Detector.onChat(message);
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Detector.tick(mc);
            if (openGui) {
                openGui = false;
                mc.gui.setScreen(new IcanteeScreen(null));
            }
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
            Identifier.fromNamespaceAndPath(MOD_ID, "alert_overlay"),
            (graphics, delta) -> {
                LeapHighlight.drawHud(graphics);
                AlertOverlay.drawHud(graphics);
            });

        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) ->
            ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> {
                LeapHighlight.drawHudOverScreen(s, graphics);
                AlertOverlay.drawOverScreen(graphics);
                if (s instanceof AbstractContainerScreen<?> container) LeapHighlight.draw(container, graphics);
            }));

        ClientCommandRegistrationCallback.EVENT.register(Icantee::registerCommands);
        LOGGER.info("icantee loaded (part of bloom) - /icantee opens the settings");
    }

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext context) {
        for (String name : new String[] {"icantee", "atonealert", "atone"}) {
            LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal(name).executes(c -> {
                openGui = true;
                return 1;
            });

            LiteralArgumentBuilder<FabricClientCommandSource> test = ClientCommands.literal("test");
            LiteralArgumentBuilder<FabricClientCommandSource> track = ClientCommands.literal("track");
            for (AlertType type : AlertType.values()) {
                test.then(ClientCommands.literal(type.id).executes(c -> {
                    Detector.test(type);
                    return 1;
                }));
                track.then(ClientCommands.literal(type.id).then(
                    ClientCommands.argument("player", StringArgumentType.word()).executes(c -> {
                        String player = StringArgumentType.getString(c, "player");
                        Detector.track(type, player);
                        c.getSource().sendFeedback(Component.literal("[icantee] Highlighting " + player + " as " + type.label + " in the leap menu."));
                        return 1;
                    })));
            }
            root.then(test);
            root.then(track);
            root.then(ClientCommands.literal("reset").executes(c -> {
                IcanteeConfig.resetToDefaults();
                c.getSource().sendFeedback(Component.literal("[icantee] Settings reset to defaults."));
                return 1;
            }));
            root.then(ClientCommands.literal("debug").executes(c -> {
                for (String line : Detector.debugLines()) c.getSource().sendFeedback(Component.literal("[icantee] " + line));
                return 1;
            }));
            root.then(ClientCommands.literal("reload").executes(c -> {
                IcanteeConfig.load();
                c.getSource().sendFeedback(Component.literal("[icantee] Settings reloaded from disk."));
                return 1;
            }));
            dispatcher.register(root);
        }
    }
}
