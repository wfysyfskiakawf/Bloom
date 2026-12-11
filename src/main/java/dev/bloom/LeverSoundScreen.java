package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LeverSoundScreen extends Screen {
	private static final int W = 250, H = 20, STEP = 23;
	private static final String[] SOUNDS = {
		"minecraft:entity.experience_orb.pickup",
		"minecraft:entity.arrow.hit_player",
		"minecraft:block.note_block.pling",
		"minecraft:block.note_block.bell",
		"minecraft:entity.player.levelup",
		"minecraft:block.amethyst_block.chime",
		"minecraft:entity.item.pickup",
		"minecraft:ui.button.click"
	};

	private final Screen parent;
	private Button soundBtn, volBtn, pitchBtn, cdBtn;

	public LeverSoundScreen(Screen parent) {
		super(Component.literal("Lever Sound"));
		this.parent = parent;
	}

	private LeverSoundConfig cfg() { return LeverSound.config(); }

	@Override
	protected void init() {
		int x = width / 2 - W / 2;
		int y = Math.max(4, height / 2 - (9 * STEP) / 2);

		addRenderableWidget(Button.builder(ConfigScreen.onOff("Lever Sound (left-click a lever)", cfg().enabled), b -> {
			cfg().enabled = !cfg().enabled;
			b.setMessage(ConfigScreen.onOff("Lever Sound (left-click a lever)", cfg().enabled));
		}).bounds(x, y, W, H).build());

		soundBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
			int i = 0;
			for (int k = 0; k < SOUNDS.length; k++) if (SOUNDS[k].equals(cfg().sound)) i = k;
			cfg().sound = SOUNDS[(i + 1) % SOUNDS.length];
			refresh();
			LeverSound.playSound();
		}).bounds(x, y += STEP, W, H).build());

		volBtn = stepRow(x, y += STEP, true);
		pitchBtn = stepRow(x, y += STEP, false);

		addRenderableWidget(Button.builder(Component.literal("-"), b -> {
			cfg().cooldownMs = Math.max(0, cfg().cooldownMs - 50);
			refresh();
		}).bounds(x, y += STEP, 20, H).build());
		cdBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {}).bounds(x + 22, y, W - 44, H).build());
		cdBtn.active = false;
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			cfg().cooldownMs = Math.min(5000, cfg().cooldownMs + 50);
			refresh();
		}).bounds(x + W - 20, y, 20, H).build());

		addRenderableWidget(Button.builder(ConfigScreen.onOff("Debug message", cfg().debug), b -> {
			cfg().debug = !cfg().debug;
			b.setMessage(ConfigScreen.onOff("Debug message", cfg().debug));
		}).bounds(x, y += STEP, W, H).build());

		addRenderableWidget(Button.builder(Component.literal("Test sound"), b -> LeverSound.playSound())
			.bounds(x, y += STEP, W, H).build());
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(x, y += STEP, W, H).build());

		refresh();
	}

	private Button stepRow(int x, int y, boolean volume) {
		addRenderableWidget(Button.builder(Component.literal("-"), b -> { adjust(volume, -0.1f); refresh(); })
			.bounds(x, y, 20, H).build());
		Button label = addRenderableWidget(Button.builder(Component.empty(), b -> {}).bounds(x + 22, y, W - 44, H).build());
		label.active = false;
		addRenderableWidget(Button.builder(Component.literal("+"), b -> { adjust(volume, 0.1f); refresh(); })
			.bounds(x + W - 20, y, 20, H).build());
		return label;
	}

	private void adjust(boolean volume, float delta) {
		if (volume) cfg().volume = clamp(cfg().volume + delta, 0f, 1f);
		else cfg().pitch = clamp(cfg().pitch + delta, 0.5f, 2f);
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.round(Math.max(lo, Math.min(hi, v)) * 10f) / 10f;
	}

	private void refresh() {
		LeverSoundConfig c = cfg();
		soundBtn.setMessage(Component.literal("Sound: " + c.sound.replace("minecraft:", "")));
		volBtn.setMessage(Component.literal("Volume: " + c.volume));
		pitchBtn.setMessage(Component.literal("Pitch: " + c.pitch));
		cdBtn.setMessage(Component.literal("Cooldown: " + c.cooldownMs + " ms"));
	}

	@Override public void removed() { cfg().save(); }

	@Override
	public void onClose() {
		if (parent != null) minecraft.gui.setScreen(parent);
		else minecraft.gui.setScreen(null);
	}
}
