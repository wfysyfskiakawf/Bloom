package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class HudScreen extends Screen {
	private static final int W = 220;
	private static final int H = 20;
	private static final int STEP = 24;

	private final Screen parent;

	public HudScreen(Screen parent) {
		super(Component.literal("Death tick timer"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int x = this.width / 2 - W / 2;
		int y = Math.max(8, this.height - STEP * 5 - 12);

		this.addRenderableWidget(Button.builder(label(), b -> {
			Settings.deathTickEnabled = !Settings.deathTickEnabled;
			b.setMessage(label());
		}).bounds(x, y, W, H).build());
		this.addRenderableWidget(new SettingSlider(x, y + STEP, W, H, "X", 0, Math.max(1, this.width),
			Settings.deathTickX, v -> Settings.deathTickX = v, v -> v + " px"));
		this.addRenderableWidget(new SettingSlider(x, y + STEP * 2, W, H, "Y", 0, Math.max(1, this.height),
			Settings.deathTickY, v -> Settings.deathTickY = v, v -> v + " px"));
		this.addRenderableWidget(new SettingSlider(x, y + STEP * 3, W, H, "Scale", 50, 300,
			Settings.deathTickScale, v -> Settings.deathTickScale = v, v -> v + "%"));
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
			.bounds(x, y + STEP * 4, W, H).build());
	}

	private static Component label() {
		return Component.literal("Death tick timer: " + (Settings.deathTickEnabled ? "\u00a7aON" : "\u00a7cOFF"));
	}

	@Override
	public void removed() {
		Settings.saveConfig();
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}
}
