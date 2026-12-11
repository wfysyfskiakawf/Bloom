package dev.bloom.autoterms;

import dev.bloom.autoterms.gui.AutoTermsScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class AutoTermsModule {

    private static AutoTermsModule instance;

    private final AutoTermsConfig config;
    private final PingClock clock;
    private final AutoTerms autoTerms;
    private final NoGui noGui;

    private boolean openSettings;

    private AutoTermsModule() {
        config = AutoTermsConfig.load();
        clock = new PingClock();
        autoTerms = new AutoTerms(config, clock);
        noGui = new NoGui(config, autoTerms);
    }

    public static void init() {
        AutoTermsModule module = new AutoTermsModule();
        instance = module;

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
                dispatcher.register(ClientCommands.literal("claude").executes(command -> {
                    module.openSettings = true;
                    return 1;
                })));

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (module.config.enabled()) {
                module.noGui.tickHead(client);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(module::onTick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bloom", "autoterms_no_gui"), module.noGui::draw);
        ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> {
            module.noGui.release();
            module.autoTerms.reset();
            module.clock.reset();
        });
    }

    private void onTick(Minecraft minecraft) {
        if (openSettings && minecraft.gui.screen() == null) {
            openSettings = false;
            minecraft.gui.setScreen(new AutoTermsScreen(null, this));
        }
        if (config.enabled()) {
            autoTerms.tick(minecraft);
        }
    }

    public void setEnabled(boolean on) {
        config.enabled(on);
        if (!on) {
            noGui.leave();
            autoTerms.reset();
        }
    }

    public static AutoTermsModule active() {
        AutoTermsModule module = instance;
        return module != null && module.config.enabled() ? module : null;
    }

    public static AutoTermsModule instance() {
        return instance;
    }

    public AutoTerms autoTerms() {
        return autoTerms;
    }

    public NoGui noGui() {
        return noGui;
    }

    public PingClock clock() {
        return clock;
    }

    public AutoTermsConfig config() {
        return config;
    }
}
