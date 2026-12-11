package dev.bloom.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

public abstract class VigilanceScreen extends Screen {

	public abstract static class Prop {
		final String name, desc, sub;
		Prop(String name, String desc, String sub) { this.name = name; this.desc = desc == null ? "" : desc; this.sub = sub == null ? "" : sub; }
	}

	public static final class Switch extends Prop {
		final BooleanSupplier get; final Consumer<Boolean> set; float anim = -1f;
		public Switch(String name, String desc, String sub, BooleanSupplier get, Consumer<Boolean> set) { super(name, desc, sub); this.get = get; this.set = set; }
	}

	public static final class Slider extends Prop {
		final int min, max; final IntSupplier get; final IntConsumer set; final IntFunction<String> fmt;
		public Slider(String name, String desc, String sub, int min, int max, IntSupplier get, IntConsumer set, IntFunction<String> fmt) {
			super(name, desc, sub); this.min = min; this.max = max; this.get = get; this.set = set; this.fmt = fmt;
		}
	}

	public static final class Selector extends Prop {
		final List<String> options; final IntSupplier get; final IntConsumer set;
		public Selector(String name, String desc, String sub, List<String> options, IntSupplier get, IntConsumer set) {
			super(name, desc, sub); this.options = options; this.get = get; this.set = set;
		}
	}

	public static final class Button extends Prop {
		final String label; final Runnable action;
		public Button(String name, String desc, String sub, String label, Runnable action) { super(name, desc, sub); this.label = label; this.action = action; }
	}

	public static final class Category {
		final String name; final List<String> description = new ArrayList<>(); final List<Prop> props = new ArrayList<>();
		public Category(String name) { this.name = name; }
		public Category describe(String... lines) { description.addAll(List.of(lines)); return this; }
		public Category add(Prop p) { props.add(p); return this; }
	}

	private static final int ROW_DESC = 0, ROW_SUB = 1, ROW_PROP = 2;
	private static final float SMALL = 0.7f;

	private record Row(int kind, int y, int h, Prop prop, String text, List<FormattedCharSequence> lines) {}
	private record Zone(int x0, int y0, int x1, int y1, Runnable click, DoubleConsumer drag, boolean clipped) {
		Zone(int x0, int y0, int x1, int y1, Runnable click, DoubleConsumer drag) { this(x0, y0, x1, y1, click, drag, false); }
		boolean hit(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
	}

	private static int selectedCategory = 0;

	private final Screen parent;
	private final String title;
	private final List<Zone> zones = new ArrayList<>();
	private List<Category> cats = List.of();
	private List<Row> rows = List.of();
	private int contentHeight;
	private float scroll;
	private EditBox search;
	private boolean searchOpen;
	private DoubleConsumer dragging;
	private Selector openSelector;

	private int wx, wy, ww, wh, sideW, listTop, listBottom, ix0, ix1;

	protected VigilanceScreen(String title, Screen parent) {
		super(Component.literal(title));
		this.title = title;
		this.parent = parent;
	}

	protected abstract List<Category> buildCategories();

	protected void saveAll() {}

	@Override
	protected void init() {
		cats = buildCategories();
		if (selectedCategory >= cats.size()) selectedCategory = 0;

		wx = Math.round(width * 0.075f);
		wy = Math.round(height * 0.125f);
		ww = width - wx * 2;
		wh = height - wy * 2;
		sideW = Math.round(ww * 0.2537f);
		listTop = wy + 20;
		listBottom = wy + wh - 2;
		ix0 = wx + sideW + 2 + 7;
		ix1 = wx + ww - 9;

		String keep = search == null ? "" : search.getValue();
		search = new EditBox(font, wx + sideW + 10, wy + 6, ww - sideW - 40, 10, Component.literal("Search"));
		search.setBordered(false);
		search.setMaxLength(40);
		search.setHint(Component.literal("Search..."));
		search.setValue(keep);
		search.setResponder(s -> { scroll = 0; relayout(); });
		search.setVisible(searchOpen);
		addRenderableWidget(search);
		if (searchOpen) setFocused(search);

		relayout();
	}

	private boolean searching() { return searchOpen && !search.getValue().isBlank(); }

	private void relayout() {
		List<Row> out = new ArrayList<>();
		int y = 8;
		int descW = Math.max(60, ix1 - ix0 - 70);
		if (!searching()) {
			Category c = cats.get(selectedCategory);
			for (String line : c.description) {
				int h = line.isEmpty() ? 6 : (line.startsWith("~") ? 12 : 6);
				out.add(new Row(ROW_DESC, y, h, null, line, null));
				y += h;
			}
			if (!c.description.isEmpty()) y += 12;
			y = addProps(out, y, c.props, descW, null);
		} else {
			String q = search.getValue().toLowerCase(Locale.ROOT).trim();
			for (Category c : cats) {
				List<Prop> hits = new ArrayList<>();
				for (Prop p : c.props) {
					if (p.name.toLowerCase(Locale.ROOT).contains(q) || p.desc.toLowerCase(Locale.ROOT).contains(q)
						|| p.sub.toLowerCase(Locale.ROOT).contains(q)) hits.add(p);
				}
				if (!hits.isEmpty()) y = addProps(out, y, hits, descW, c.name);
			}
		}
		rows = out;
		contentHeight = y + 8;
		clampScroll();
	}

	private int addProps(List<Row> out, int y, List<Prop> props, int descW, String heading) {
		String last = null;
		for (Prop p : props) {
			String sub = heading != null ? heading + (p.sub.isEmpty() ? "" : " / " + p.sub) : p.sub;
			if (!sub.isEmpty() && !sub.equals(last)) {
				if (last != null) y += 6;
				out.add(new Row(ROW_SUB, y, 9, null, sub, null));
				y += 13;
			} else if (last != null) {
				y += 4;
			}
			last = sub;
			List<FormattedCharSequence> lines = p.desc.isEmpty() ? List.of() : font.split(Component.literal(p.desc), Math.round(descW / SMALL));
			int h = Math.max(28, 27 + lines.size() * 7 - (lines.isEmpty() ? 7 : 0));
			out.add(new Row(ROW_PROP, y, h, p, null, lines));
			y += h;
		}
		return y;
	}

	private void clampScroll() {
		float max = Math.max(0, contentHeight - (listBottom - listTop));
		scroll = Math.max(0, Math.min(max, scroll));
	}

	private void text(GuiGraphicsExtractor g, String s, float x, float y, float scale, int colour) {
		if (scale == 1f) {
			g.text(font, Component.literal(s), Math.round(x), Math.round(y), colour, false);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.text(font, Component.literal(s), 0, 0, colour, false);
		g.pose().popMatrix();
	}

	private float width(String s, float scale) { return font.width(s) * scale; }

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, Vig.BG);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		zones.clear();

		g.fill(wx, wy, wx + ww, wy + wh, Vig.FRAME);
		g.fill(wx + 2, wy, wx + ww - 2, wy + wh - 2, Vig.BG);
		g.fill(wx, wy, wx + ww, listTop, Vig.TOPBAR);
		g.fill(wx + sideW, wy, wx + sideW + 2, wy + wh - 2, Vig.DIVIDER);

		int bx = Math.max(2, wx - 23), by = wy + 4;
		boolean backOver = mouseX >= bx && mouseX < bx + 11 && mouseY >= by && mouseY < by + 11;
		g.fill(bx, by, bx + 11, by + 11, backOver ? Vig.DIVIDER : Vig.TOPBAR);
		text(g, "<", bx + 4, by + 2, 1f, Vig.TEXT);
		zones.add(new Zone(bx, by, bx + 11, by + 11, this::onClose, null));

		text(g, title, wx + 8, wy + 6, 0.9f, Vig.TEXT);

		int sx = wx + ww - 9 - 11, sy = wy + 5;
		boolean searchOver = mouseX >= sx && mouseX < sx + 11 && mouseY >= sy && mouseY < sy + 11;
		g.fill(sx, sy, sx + 11, sy + 11, searchOver || searchOpen ? 0xFF343434 : 0xFF2B2B2B);
		g.fill(sx + 3, sy + 2, sx + 7, sy + 3, Vig.TEXT_SIDE);
		g.fill(sx + 3, sy + 6, sx + 7, sy + 7, Vig.TEXT_SIDE);
		g.fill(sx + 2, sy + 3, sx + 3, sy + 6, Vig.TEXT_SIDE);
		g.fill(sx + 7, sy + 3, sx + 8, sy + 6, Vig.TEXT_SIDE);
		g.fill(sx + 7, sy + 7, sx + 9, sy + 9, Vig.TEXT_SIDE);
		zones.add(new Zone(sx, sy, sx + 11, sy + 11, this::toggleSearch, null));

		int cy = wy + 29;
		for (int i = 0; i < cats.size(); i++) {
			final int idx = i;
			boolean sel = i == selectedCategory && !searching();
			boolean over = mouseX >= wx + 2 && mouseX < wx + sideW && mouseY >= cy - 3 && mouseY < cy + 12;
			text(g, cats.get(i).name, wx + 8, cy, 1f, sel ? Vig.BLUE : (over ? Vig.TEXT : Vig.TEXT_SIDE));
			zones.add(new Zone(wx + 2, cy - 3, wx + sideW, cy + 12, () -> selectCategory(idx), null));
			cy += 15;
		}

		g.enableScissor(wx + sideW + 2, listTop, wx + ww - 2, listBottom);
		int base = listTop - Math.round(scroll);
		for (Row r : rows) {
			int y = base + r.y();
			if (y + r.h() < listTop || y > listBottom) continue;
			switch (r.kind()) {
				case ROW_DESC -> drawDescription(g, r, y);
				case ROW_SUB -> drawSub(g, r, y);
				case ROW_PROP -> drawProp(g, r, y, mouseX, mouseY);
			}
		}
		g.disableScissor();

		int view = listBottom - listTop;
		if (contentHeight > view) {
			int barH = Math.max(12, Math.round(view * (view / (float) contentHeight)));
			int barY = listTop + Math.round((view - barH) * (scroll / (contentHeight - view)));
			g.fill(wx + ww - 2, barY, wx + ww, barY + barH, Vig.SCROLL);
		}

		if (openSelector != null) drawDropdown(g, mouseX, mouseY);

		super.extractRenderState(g, mouseX, mouseY, delta);
	}

	private void drawDescription(GuiGraphicsExtractor g, Row r, int y) {
		String line = r.text();
		if (line.isEmpty()) return;
		String s = line.startsWith("~") ? line.substring(1) : line;
		float mid = (ix0 + ix1) / 2f;
		text(g, s, mid - width(s, 1f) / 2f, y, 1f, Vig.TEXT);
	}

	private void drawSub(GuiGraphicsExtractor g, Row r, int y) {
		String s = r.text();
		float mid = (ix0 + ix1) / 2f;
		float w = width(s, 0.9f);
		text(g, s, mid - w / 2f, y, 0.9f, Vig.TEXT_SIDE);
		int ly = y + 4;
		g.fill(ix0, ly, Math.round(mid - w / 2f - 5), ly + 1, Vig.LINE);
		g.fill(Math.round(mid + w / 2f + 5), ly, ix1, ly + 1, Vig.LINE);
	}

	private void drawProp(GuiGraphicsExtractor g, Row r, int y, int mouseX, int mouseY) {
		Prop p = r.prop();
		Vig.border(g, ix0, y, ix1, y + r.h(), Vig.CARD, Vig.CARD_BORDER);

		text(g, p.name, ix0 + 9, y + 8, 1f, Vig.TEXT);
		float ly = y + 19;
		for (FormattedCharSequence line : r.lines()) {
			g.pose().pushMatrix();
			g.pose().translate(ix0 + 9, ly);
			g.pose().scale(SMALL, SMALL);
			g.text(font, line, 0, 0, Vig.TEXT_DIM, false);
			g.pose().popMatrix();
			ly += 7;
		}

		int mid = y + r.h() / 2;
		int right = ix1 - 16;
		boolean visibleY = mouseY >= listTop && mouseY < listBottom;

		if (p instanceof Switch s) {
			boolean on = s.get.getAsBoolean();
			if (s.anim < 0) s.anim = on ? 1f : 0f;
			s.anim += ((on ? 1f : 0f) - s.anim) * 0.35f;
			int x0 = right - 14, y0 = mid - 4;
			Vig.border(g, x0, y0, x0 + 14, y0 + 8, Vig.lerp(Vig.BOX, Vig.BLUE, s.anim), Vig.LINE);
			int kx = x0 + 1 + Math.round(6 * s.anim);
			g.fill(kx, y0 + 1, kx + 6, y0 + 7, Vig.KNOB);
			text(g, on ? "1" : "0", on ? x0 + 3 : x0 + 9, y0 + 1, 0.6f, on ? Vig.TEXT : Vig.TEXT_OFF);
			zones.add(new Zone(x0 - 2, y0 - 2, x0 + 16, y0 + 10, () -> s.set.accept(!s.get.getAsBoolean()), null, true));
		} else if (p instanceof Slider sl) {
			int x0 = right - 80, x1 = right;
			int v = Math.max(sl.min, Math.min(sl.max, sl.get.getAsInt()));
			float t = (v - sl.min) / (float) Math.max(1, sl.max - sl.min);
			int hx = x0 + Math.round((x1 - x0 - 3) * t);
			g.fill(x0, mid, x1, mid + 1, Vig.BOX_BORDER);
			g.fill(x0, mid, hx + 1, mid + 1, Vig.BLUE);
			g.fill(hx, mid - 3, hx + 3, mid + 4, Vig.KNOB);
			String label = sl.fmt.apply(v);
			text(g, label, x0 - 6 - width(label, 1f), mid - 4, 1f, Vig.TEXT);
			zones.add(new Zone(x0 - 3, mid - 6, x1 + 3, mid + 7, null, mx -> {
				double tt = Math.max(0, Math.min(1, (mx - x0 - 1) / (double) Math.max(1, x1 - x0 - 3)));
				sl.set.accept((int) Math.round(sl.min + tt * (sl.max - sl.min)));
			}, true));
		} else if (p instanceof Selector sel) {
			int x0 = right - 70;
			boolean open = openSelector == sel;
			boolean over = visibleY && mouseX >= x0 && mouseX < right && mouseY >= mid - 7 && mouseY < mid + 7;
			Vig.border(g, x0, mid - 7, right, mid + 7, Vig.BOX, open || over ? Vig.BLUE : Vig.BOX_BORDER);
			int i = Math.max(0, Math.min(sel.options.size() - 1, sel.get.getAsInt()));
			text(g, sel.options.get(i), x0 + 5, mid - 4, 1f, Vig.TEXT);
			text(g, open ? "^" : "v", right - 9, mid - 4, 1f, Vig.TEXT_DIM);
			if (open) { selX = x0; selY = mid + 7; selW = right - x0; }
			zones.add(new Zone(x0, mid - 7, right, mid + 7, () -> openSelector = open ? null : sel, null, true));
		} else if (p instanceof Button b) {
			int w = Math.max(40, font.width(b.label) + 14);
			int x0 = right - w;
			boolean over = visibleY && mouseX >= x0 && mouseX < right && mouseY >= mid - 7 && mouseY < mid + 7;
			Vig.border(g, x0, mid - 7, right, mid + 7, Vig.BOX, over ? Vig.BLUE : Vig.BOX_BORDER);
			text(g, b.label, x0 + (w - font.width(b.label)) / 2f, mid - 4, 1f, over ? Vig.BLUE : Vig.TEXT);
			zones.add(new Zone(x0, mid - 7, right, mid + 7, b.action, null, true));
		}
	}

	private int selX, selY, selW;

	private void drawDropdown(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		Selector sel = openSelector;
		int oh = sel.options.size() * 13 + 2;
		zones.add(new Zone(0, 0, width, height, () -> openSelector = null, null));
		Vig.border(g, selX, selY, selX + selW, selY + oh, Vig.BOX, Vig.BLUE);
		for (int i = 0; i < sel.options.size(); i++) {
			final int idx = i;
			int iy = selY + 1 + i * 13;
			boolean over = mouseX >= selX && mouseX < selX + selW && mouseY >= iy && mouseY < iy + 13;
			if (over) g.fill(selX + 1, iy, selX + selW - 1, iy + 13, Vig.TOPBAR);
			text(g, sel.options.get(i), selX + 5, iy + 3, 1f, i == sel.get.getAsInt() ? Vig.BLUE : Vig.TEXT);
			zones.add(new Zone(selX, iy, selX + selW, iy + 13, () -> { sel.set.accept(idx); openSelector = null; }, null));
		}
	}

	private void selectCategory(int i) {
		selectedCategory = i;
		if (searchOpen) toggleSearch();
		scroll = 0;
		relayout();
	}

	private void toggleSearch() {
		searchOpen = !searchOpen;
		search.setVisible(searchOpen);
		if (searchOpen) {
			setFocused(search);
			search.setFocused(true);
		} else {
			search.setValue("");
			setFocused(null);
		}
		scroll = 0;
		relayout();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			double mx = event.x(), my = event.y();
			for (int i = zones.size() - 1; i >= 0; i--) {
				Zone z = zones.get(i);
				if (!z.hit(mx, my)) continue;
				if (z.clipped() && (my < listTop || my >= listBottom)) continue;
				if (z.drag() != null) { dragging = z.drag(); z.drag().accept(mx); }
				else if (z.click() != null) z.click().run();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) { dragging.accept(event.x()); return true; }
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) { dragging = null; saveAll(); return true; }
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll -= (float) scrollY * 12f;
		clampScroll();
		return true;
	}

	@Override
	public void removed() { saveAll(); }

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
