package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class MentalalalalaScreen extends Screen {
	private static final int W = 250, H = 20, STEP = 23, PER_PAGE = 6;
	private final Screen parent;
	private EditBox box;
	private String typed = "";
	private int page = 0;

	public MentalalalalaScreen(Screen parent) {
		super(Component.literal("mentalalalala"));
		this.parent = parent;
	}

	private MentalalalalaConfig cfg() { return Mentalalalala.config(); }

	@Override
	protected void init() {
		int x = width / 2 - W / 2;
		int y = Math.max(4, height / 2 - (11 * STEP) / 2);

		addRenderableWidget(Button.builder(ConfigScreen.onOff("mentalalalala", cfg().enabled), b -> {
			cfg().enabled = !cfg().enabled;
			b.setMessage(ConfigScreen.onOff("mentalalalala", cfg().enabled));
			cfg().save();
		}).bounds(x, y, W, H).build());

		box = new EditBox(font, x, y += STEP, W - 54, H, Component.literal("ign to mute"));
		box.setMaxLength(16);
		box.setHint(Component.literal("ign to hide"));
		box.setValue(typed);
		box.setResponder(s -> typed = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("Add"), b -> {
			if (Mentalalalala.add(box.getValue().trim())) {
				typed = "";
				rebuildWidgets();
			}
		}).bounds(x + W - 50, y, 50, H).build());

		List<String> names = cfg().names;
		int pages = Math.max(1, (names.size() + PER_PAGE - 1) / PER_PAGE);
		page = Math.max(0, Math.min(page, pages - 1));
		for (int i = 0; i < PER_PAGE; i++) {
			int idx = page * PER_PAGE + i;
			y += STEP;
			if (idx >= names.size()) {
				if (i == 0) {
					addRenderableWidget(Button.builder(Component.literal("No one muted yet"), b -> {})
						.bounds(x, y, W, H).build()).active = false;
				}
				continue;
			}
			String name = names.get(idx);
			addRenderableWidget(Button.builder(Component.literal(name + "  \u00a7c(click to remove)"), b -> {
				Mentalalalala.remove(name);
				rebuildWidgets();
			}).bounds(x, y, W, H).build());
		}

		y = Math.max(y, 0) + STEP;
		if (pages > 1) {
			addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); })
				.bounds(x, y, 20, H).build()).active = page > 0;
			addRenderableWidget(Button.builder(Component.literal("Page " + (page + 1) + "/" + pages), b -> {})
				.bounds(x + 22, y, W - 44, H).build()).active = false;
			addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); })
				.bounds(x + W - 20, y, 20, H).build()).active = page < pages - 1;
			y += STEP;
		}

		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(x, y, W, H).build());
	}

	@Override public void removed() { cfg().save(); }

	@Override
	public void onClose() {
		if (parent != null) minecraft.gui.setScreen(parent);
		else minecraft.gui.setScreen(null);
	}
}
