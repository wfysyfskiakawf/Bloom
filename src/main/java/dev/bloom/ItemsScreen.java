package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class ItemsScreen extends Screen {
	private static final int PER_PAGE = 5;
	private static final int ROW = 22;

	private final Screen parent;
	private final boolean rightClick;
	private int page;

	public ItemsScreen(Screen parent, int page) { this(parent, page, false); }
	public ItemsScreen(Screen parent, int page, boolean rightClick) {
		super(Component.literal(rightClick ? "RCMAC items" : "LCMAC items")); this.parent=parent; this.page=page; this.rightClick=rightClick;
	}

	@Override
	protected void init() {
		int w = 220;
		int x = this.width / 2 - w / 2;
		int y = Math.max(8, this.height / 2 - 105);

		List<String> source = rightClick ? Settings.rightItems : Settings.items;
		List<String> items = new ArrayList<>(source);
		int pages = Math.max(1, (items.size() + PER_PAGE - 1) / PER_PAGE);
		if (page >= pages) page = pages - 1;

		String held = null;
		if (this.minecraft != null && this.minecraft.player != null) {
			held = AutoClicker.getItemUUID(this.minecraft.player.getMainHandItem());
		}

		int start = page * PER_PAGE;
		for (int i = 0; i < PER_PAGE; i++) {
			int idx = start + i;
			if (idx >= items.size()) break;
			String uuid = items.get(idx);
			int ry = y + i * ROW;

			String shortId = uuid.length() > 14
				? uuid.substring(0, 8) + "..." + uuid.substring(uuid.length() - 4)
				: uuid;
			boolean isHeld = uuid.equals(held);
			Button label = Button.builder(
				Component.literal((isHeld ? "\u00a7a(held) \u00a7r" : "") + shortId), b -> {})
				.bounds(x, ry, w - 64, 20).build();
			label.setTooltip(Tooltip.create(Component.literal(uuid)));
			this.addRenderableWidget(label);

			this.addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
				(rightClick ? Settings.rightItems : Settings.items).remove(uuid);
				Settings.saveData();
				this.minecraft.gui.setScreen(new ItemsScreen(parent, page, rightClick));
			}).bounds(x + w - 60, ry, 60, 20).build());
		}

		int ny = y + PER_PAGE * ROW + 2;
		this.addRenderableWidget(Button.builder(Component.literal("<"), b ->
			this.minecraft.gui.setScreen(new ItemsScreen(parent, page - 1, rightClick)))
			.bounds(x, ny, 30, 20).build()).active = page > 0;
		this.addRenderableWidget(Button.builder(
			Component.literal("Page " + (page + 1) + " / " + pages + "  (" + items.size() + " items)"), b -> {})
			.bounds(x + 32, ny, w - 64, 20).build()).active = false;
		this.addRenderableWidget(Button.builder(Component.literal(">"), b ->
			this.minecraft.gui.setScreen(new ItemsScreen(parent, page + 1, rightClick)))
			.bounds(x + w - 30, ny, 30, 20).build()).active = page < pages - 1;

		int by = ny + ROW + 4;
		this.addRenderableWidget(Button.builder(Component.literal("Add held item"), b -> addHeld())
			.bounds(x, by, w / 2 - 2, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Clear all"), b -> {
			(rightClick ? Settings.rightItems : Settings.items).clear();
			Settings.saveData();
			this.minecraft.gui.setScreen(new ItemsScreen(parent, 0, rightClick));
		}).bounds(x + w / 2 + 2, by, w / 2 - 2, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Back"), b -> this.onClose())
			.bounds(x, by + ROW, w, 20).build());
	}

	private void addHeld() {
		if (this.minecraft == null || this.minecraft.player == null) return;
		var player = this.minecraft.player;
		var stack = player.getMainHandItem();
		if (stack.isEmpty()) { player.sendSystemMessage(Component.literal("\u00a7cPlease hold an item to AutoClick with.")); return; }
		String uuid = AutoClicker.getItemUUID(stack);
		if (uuid == null) { player.sendSystemMessage(Component.literal("\u00a7cPlease hold an item with a UUID.")); return; }
		List<String> target = rightClick ? Settings.rightItems : Settings.items;
		if (target.contains(uuid)) { player.sendSystemMessage(Component.literal("\u00a7cThat item has already been added.")); return; }
		target.add(uuid); Settings.saveData();
		this.minecraft.gui.setScreen(new ItemsScreen(parent, (target.size() - 1) / PER_PAGE, rightClick));
	}

	@Override
	public void onClose() {

		this.minecraft.gui.setScreen(new ConfigScreen());
	}
}
