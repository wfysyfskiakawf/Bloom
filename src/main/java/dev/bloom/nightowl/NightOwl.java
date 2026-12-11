package dev.bloom.nightowl;

import dev.bloom.ModulesConfig;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.TitleScreen;

public final class NightOwl {
	private NightOwl() {}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (ModulesConfig.nightOwl && screen instanceof TitleScreen) {

				client.schedule(() -> client.setScreenAndShow(new NightTitleScreen()));
			}
		});
	}
}
