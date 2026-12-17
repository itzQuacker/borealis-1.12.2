package borealis.client.Clickgui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Anim;
import borealis.client.ui.Icons;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ChatAllowedCharacters;

/**
 * Desktop-window style click GUI: a dark window with traffic-light buttons,
 * a scrolling list of module rows (icon, name, switch, "..." for settings)
 * and a dock along the bottom that switches category and magnifies on hover.
 *
 * Left-click a row to toggle it, click "..." or right-click for settings,
 * scroll to move, type to search, drag the title bar to move the window.
 * Red light / Esc / Right Shift closes; yellow goes back; green shows all.
 */
public class WindowClickGui extends GuiScreen {

	// ---- layout (virtual GUI pixels) ---------------------------------------
	private static final float W = 300, H = 212, TITLE = 16, DOCK = 38, ROW = 24, GAP = 3, PAD = 5;

	// ---- palette -------------------------------------------------------------
	private static final int BODY = 0xFF212121, TITLE_BG = 0xFF1C1C1C, TITLE_DRAG = 0xFF12507B;
	private static final int TILE = 0xFF171717, ROW_BG = 0xFF1A1A1A, ROW_HOVER = 0xFF242424;
	private static final int TEXT = 0xFFDCDCDA, TEXT_DIM = 0xFF8D8D8D, TEXT_FAINT = 0xFF5E5E5E;
	private static final int DOCK_BG = 0xF02B2B2B, FIELD = 0xFF151515, SWITCH_OFF = 0xFF3A3A3A;
	private static final int RED = 0xFFFC625D, YELLOW = 0xFFFDBC40, GREEN = 0xFF35CD4B;

	private static final int KEY_ESCAPE = 1, KEY_BACK = 14, KEY_RSHIFT = 54, KEY_DELETE = 211;

	// remembered between openings
	private static float winX = Float.NaN, winY;
	private static Category selected = Category.COMBAT; // null = all modules

	private final long openedAt = System.currentTimeMillis();
	private long closingAt = -1;

	private final Anim scroll = new Anim(0, 0.3F);
	private float scrollTarget, contentHeight;
	private final Map<Object, Anim> anims = new HashMap<Object, Anim>();

	private String search = "";
	private Module settingsFor;
	private boolean listeningForKey;
	/** A hotkey setting waiting for you to press a key or mouse button. */
	private Setting listeningBind, bindBeforeClick;
	private Setting draggingSlider;
	private float sliderX, sliderW;
	private boolean dragging;
	private float dragDX, dragDY;

	private float scale = 1, curH = H;
	private int vmx, vmy; // mouse in virtual coords

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		scale = Math.min(1.0F, Math.min((width - 8) / W, (height - 8) / H));
		float vw = width / scale, vh = height / scale;
		if (Float.isNaN(winX)) {
			winX = (vw - W) / 2;
			winY = (vh - H) / 2;
		}
		winX = Math.max(2, Math.min(vw - W - 2, winX));
		winY = Math.max(2, Math.min(vh - H - 2, winY));
	}

	// ==========================================================================
	// drawing
	// ==========================================================================

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (mc.world == null) borealis.client.ui.Aurora.render(width, height); // opened from the home screen
		long now = System.currentTimeMillis();
		float open = Anim.easeOut((now - openedAt) / 320.0F);
		if (closingAt >= 0) {
			float c = Anim.easeOut((now - closingAt) / 160.0F);
			open = Math.min(open, 1 - c);
			if (c >= 1) {
				mc.displayGuiScreen(null);
				return;
			}
		}
		vmx = (int) (mouseX / scale);
		vmy = (int) (mouseY / scale);

		if (dragging) {
			if (Mouse.isButtonDown(0)) {
				winX = vmx - dragDX;
				winY = vmy - dragDY;
			} else {
				dragging = false;
			}
		}
		updateSlider();

		Render2D.rect(0, 0, width, height, Render2D.alpha(0x66000000, open));

		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, 1);

		// the window "grows" open from its title bar
		curH = 56 + (H - 56) * open;
		float x = winX, y = winY;

		Render2D.shadow(x, y, W, curH, 8, (int) (110 * open));
		Render2D.roundedRect(x, y, W, curH, 8, BODY);

		if (open > 0.15F) {
			float top = y + TITLE + 3, bottom = y + curH - DOCK;
			if (settingsFor != null) drawSettings(x + PAD, top, W - PAD * 2, top, bottom);
			else drawRows(x + PAD, top, W - PAD * 2, top, bottom);

			// cover anything that scrolled under the dock (no scissor in this engine)
			Render2D.rect(x, bottom, W, 4, BODY);
			drawDock(x, y + curH - DOCK, open);
		}
		drawTitleBar(x, y);

		GlStateManager.popMatrix();
	}

	private void drawTitleBar(float x, float y) {
		Render2D.roundedRect(x, y, W, TITLE + 2, 8, BODY);
		Render2D.roundedRect(x, y, W, TITLE, 8, dragging ? TITLE_DRAG : TITLE_BG);
		Render2D.rect(x, y + TITLE - 8, W, 8, dragging ? TITLE_DRAG : TITLE_BG);

		int[] colors = { RED, YELLOW, GREEN };
		boolean overLights = inside(vmx, vmy, x + 4, y + 2, 34, 12);
		for (int i = 0; i < 3; i++) {
			float cx = x + 10 + i * 10, cy = y + TITLE / 2;
			Render2D.circle(cx, cy, 3.6F, colors[i]);
			if (overLights) { // show what each light does, like a real window
				int mark = 0xAA000000;
				if (i == 0) {
					Render2D.line(cx - 1.6F, cy - 1.6F, cx + 1.6F, cy + 1.6F, 0.9F, mark);
					Render2D.line(cx - 1.6F, cy + 1.6F, cx + 1.6F, cy - 1.6F, 0.9F, mark);
				} else if (i == 1) {
					Render2D.rect(cx - 1.8F, cy - 0.45F, 3.6F, 0.9F, mark);
				} else {
					Render2D.rect(cx - 1.8F, cy - 0.45F, 3.6F, 0.9F, mark);
					Render2D.rect(cx - 0.45F, cy - 1.8F, 0.9F, 3.6F, mark);
				}
			}
		}

		String title = Borealis.NAME + " §8| §7" + (settingsFor != null ? settingsFor.getName()
				: !search.isEmpty() ? "Search" : selected == null ? "All modules" : pretty(selected));
		Render2D.text(title, x + 44, y + 4.5F, 0xFFC4D2D2);

		if (!search.isEmpty()) {
			boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
			String s = Render2D.trim(search, 80, 1) + (caret ? "_" : "");
			float sw = Math.max(60, Render2D.width(s) + 18);
			Render2D.roundedRect(x + W - sw - 5, y + 3, sw, 10, 5, FIELD);
			Icons.search(x + W - sw + 1, y + 8, 7, TEXT_DIM, FIELD);
			Render2D.textScaled(s, x + W - sw + 7, y + 5.3F, 0.75F, TEXT);
		}
	}

	private void drawRows(float x, float y, float w, float clipTop, float clipBottom) {
		List<Module> mods = visibleModules();
		float ch = clipBottom - clipTop;
		float maxScroll = Math.max(0, contentHeight - ch);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		float off = scroll.update(scrollTarget);

		float ry = y - off;
		for (Object e : entries()) {
			float h = e instanceof Module ? ROW : SEC_ROW;
			if (ry + h >= clipTop && ry <= clipBottom) {
				if (e instanceof Module) drawRow((Module) e, x, ry, w, clipTop, clipBottom);
				else drawSection((borealis.client.module.Sections.Section) e, x, ry, w, clipTop, clipBottom);
			}
			ry += h + GAP;
		}
		if (mods.isEmpty()) {
			String s = search.isEmpty() ? "No modules here" : "Nothing matches \"" + search + "\"";
			Render2D.text(s, x + w / 2 - Render2D.width(s) / 2.0F, y + 30, TEXT_FAINT);
		}
		contentHeight = ry + off - y;
		drawScrollbar(x + w + 1.5F, clipTop, ch, off, maxScroll);
	}

	// ---- sections: Combat is split into groups you can fold away -------------------------------

	private static final float SEC_ROW = 14;
	private static final java.util.HashSet<String> folded = new java.util.HashSet<String>();

	/** The list: modules, with section titles in front of each group where the category has sections. */
	private List<Object> entries() {
		List<Object> out = new ArrayList<Object>();
		List<Module> mods = visibleModules();
		List<borealis.client.module.Sections.Section> secs = search.isEmpty() && selected != null
				? borealis.client.module.Sections.of(selected) : null;
		if (secs == null) {
			out.addAll(mods);
			return out;
		}
		for (borealis.client.module.Sections.Section sc : secs) {
			List<Module> in = new ArrayList<Module>();
			for (Module m : mods) if (sc.name.equals(borealis.client.module.Sections.sectionOf(m))) in.add(m);
			if (in.isEmpty()) continue;
			out.add(sc);
			if (!folded.contains(sc.name)) out.addAll(in);
		}
		return out;
	}

	private void drawSection(borealis.client.module.Sections.Section sc, float x, float y, float w, float clipTop, float clipBottom) {
		boolean hover = vmy >= clipTop && vmy <= clipBottom && inside(vmx, vmy, x, y, w, SEC_ROW);
		int n = 0, on = 0;
		for (Module m : visibleModules()) {
			if (!sc.name.equals(borealis.client.module.Sections.sectionOf(m))) continue;
			n++;
			if (m.isToggled()) on++;
		}
		int col = hover ? TEXT : TEXT_DIM;
		if (!borealis.client.ui.ImageIcons.drawIfExists(sc.icon, x + 6, y + SEC_ROW / 2, 11, Theme.accent())) {
			Render2D.circle(x + 6, y + SEC_ROW / 2, 2.2F, Theme.accent());
		}
		Render2D.textScaled(sc.name.toUpperCase(), x + 14, y + 4, 0.72F, col);
		float tw = Render2D.width(sc.name.toUpperCase()) * 0.72F;
		String c = on + "/" + n;
		Render2D.textScaled(c, x + 18 + tw, y + 4, 0.72F, TEXT_FAINT);
		float lx = x + 24 + tw + Render2D.width(c) * 0.72F;
		Render2D.rect(lx, y + SEC_ROW / 2, Math.max(0, w - (lx - x) - 12), 1, 0x30FFFFFF);
		Render2D.textScaled(folded.contains(sc.name) ? "+" : "-", x + w - 8, y + 3.5F, 0.85F, col);
	}

	private void drawRow(Module m, float x, float y, float w, float clipTop, float clipBottom) {
		boolean inView = vmy >= clipTop && vmy <= clipBottom;
		boolean hover = inView && inside(vmx, vmy, x, y, w, ROW);
		float on = anim(m, 0.22F).update(m.isToggled() ? 1 : 0);
		float hv = anim("h" + m.getName(), 0.3F).update(hover ? 1 : 0);
		int accent = Theme.accent();

		Render2D.roundedRect(x, y, ROW, ROW, 5, TILE);
		borealis.client.ui.ModuleIcons.draw(m, x + ROW / 2, y + ROW / 2, 14,
				Render2D.lerpColor(0xFFE8E8E8, accent, on), TILE);

		Render2D.roundedRect(x + ROW + 3, y, w - ROW - 3, ROW, 5, Render2D.lerpColor(ROW_BG, ROW_HOVER, hv));

		float tx = x + ROW + 9;
		int nameColor = Render2D.lerpColor(TEXT, accent, on);
		Render2D.textShadow(m.getName(), tx, y + 4.5F, nameColor);
		if (m.getKey() > 0) {
			String k = Keyboard.getKeyName(m.getKey());
			float kx = tx + Render2D.width(m.getName()) + 4;
			Render2D.roundedRect(kx, y + 4, Render2D.width(k) * 0.65F + 5, 8.5F, 2.5F, FIELD);
			Render2D.textScaled(k, kx + 2.5F, y + 6, 0.65F, TEXT_DIM);
		}
		Render2D.textScaled(Render2D.trim(m.getDescription(), w - ROW - 70, 0.68F), tx, y + 15, 0.68F, TEXT_DIM);

		drawSwitch(x + w - 44, y + ROW / 2 - 5.5F, on);
		boolean dotsHover = inView && inside(vmx, vmy, x + w - 18, y + 4, 16, ROW - 8);
		Icons.dots(x + w - 10, y + ROW / 2, 11, dotsHover ? accent : 0xFFBDBDBD);
	}

	private static void drawSwitch(float x, float y, float on) {
		Render2D.roundedRect(x, y, 22, 11, 5.5F, Render2D.lerpColor(SWITCH_OFF, Theme.accent(), on));
		Render2D.circle(x + 5.5F + 11 * on, y + 5.5F, 4.2F, 0xFFFFFFFF);
	}

	private void drawScrollbar(float x, float top, float h, float off, float maxScroll) {
		if (maxScroll <= 0) return;
		float barH = Math.max(16, h * h / (h + maxScroll));
		Render2D.roundedRect(x, top + (h - barH) * (off / maxScroll), 2, barH, 1, 0x60FFFFFF);
	}

	// ---- settings page ----------------------------------------------------------

	private void drawSettings(float x, float y, float w, float clipTop, float clipBottom) {
		Module m = settingsFor;
		float ch = clipBottom - clipTop;
		float maxScroll = Math.max(0, contentHeight - ch);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		float off = scroll.update(scrollTarget);
		boolean inView = vmy >= clipTop && vmy <= clipBottom;
		float ry = y - off, start = ry;

		// header: back button + name + description
		if (visible(ry, clipTop, clipBottom)) {
			boolean bh = inView && inside(vmx, vmy, x, ry, ROW, ROW);
			Render2D.roundedRect(x, ry, ROW, ROW, 5, bh ? ROW_HOVER : TILE);
			Icons.back(x + ROW / 2, ry + ROW / 2, 10, TEXT);
			Render2D.textShadow(m.getName(), x + ROW + 8, ry + 4.5F, Theme.accent());
			Render2D.textScaled(Render2D.trim(m.getDescription(), w - ROW - 12, 0.68F), x + ROW + 8, ry + 15, 0.68F, TEXT_DIM);
		}
		ry += ROW + GAP + 2;

		if (visible(ry, clipTop, clipBottom)) {
			rowBg(x, ry, w, inView);
			Render2D.text("Keybind", x + 8, ry + 7.5F, TEXT);
			String key = listeningForKey ? "Press a key..." : m.getKey() > 0 ? Keyboard.getKeyName(m.getKey()) : "None";
			float kw = Render2D.width(key) + 12;
			Render2D.roundedRect(x + w - kw - 6, ry + 5, kw, 14, 7, listeningForKey ? Theme.accent() : FIELD);
			Render2D.text(key, x + w - kw, ry + 8, listeningForKey ? 0xFFFFFFFF : TEXT_DIM);
		}
		ry += ROW + GAP;

		if (!m.getName().equals("ClickGUI") && !m.getName().equals("HUD")) {
			if (visible(ry, clipTop, clipBottom)) {
				rowBg(x, ry, w, inView);
				Render2D.text("Show in module list", x + 8, ry + 7.5F, TEXT);
				drawSwitch(x + w - 30, ry + 6.5F, anim("vis" + m.getName(), 0.22F).update(m.visible ? 1 : 0));
			}
			ry += ROW + GAP;
		}

		List<Setting> settings = Borealis.instance.settingsManager.getSettingsByMod(m);
		if (settings != null) {
			for (Setting s : settings) {
				if (visible(ry, clipTop, clipBottom)) {
					boolean hover = rowBg(x, ry, w, inView);
					Render2D.text(s.getName(), x + 8, ry + 7.5F, TEXT);
					if (s.isCheck()) {
						drawSwitch(x + w - 30, ry + 6.5F, anim(s, 0.22F).update(s.getValBoolean() ? 1 : 0));
					} else if (s.isSlider()) {
						drawSlider(s, x + w - 140, ry, 100);
					} else if (s.isBind()) {
						boolean wait = s == listeningBind;
						String k = wait ? "Press a key..." : Setting.keyName(s.getKey());
						float kw = Render2D.width(k) + 12;
						Render2D.roundedRect(x + w - kw - 6, ry + 5, kw, 14, 7, wait ? Theme.accent() : hover ? 0xFF2E2E2E : FIELD);
						Render2D.text(k, x + w - kw, ry + 8, wait ? 0xFFFFFFFF : Theme.accent());
					} else if (s.isColor()) {
						float sx = x + w - 30;
						Render2D.roundedRect(sx - 1, ry + 4, 24, 16, 6, hover ? 0xA0FFFFFF : 0x50FFFFFF);
						if (s.getAnim().equals("Gradient")) Render2D.roundedGradientH(sx, ry + 5, 22, 14, 5, s.color(0L), s.color(-1500L));
						else Render2D.roundedRect(sx, ry + 5, 22, 14, 5, s.color());
					} else if (s.isCombo()) {
						String v = s.getValString();
						float vw = Math.max(64, Render2D.width(v) + 24);
						float vx = x + w - vw - 6;
						Render2D.roundedRect(vx, ry + 5, vw, 14, 7, hover ? 0xFF2E2E2E : FIELD);
						Icons.back(vx + 6, ry + 12, 6, TEXT_FAINT);
						Render2D.text(v, vx + vw / 2 - Render2D.width(v) / 2.0F, ry + 8, Theme.accent());
						GlStateManager.pushMatrix(); // mirrored chevron for "next"
						GlStateManager.translate(vx + vw - 6, ry + 12, 0);
						GlStateManager.scale(-1, 1, 1);
						Icons.back(0, 0, 6, TEXT_FAINT);
						GlStateManager.popMatrix();
					}
				}
				ry += ROW + GAP;
			}
		}
		contentHeight = ry - start;
		drawScrollbar(x + w + 1.5F, clipTop, ch, off, maxScroll);
	}

	private boolean rowBg(float x, float y, float w, boolean inView) {
		boolean hover = inView && inside(vmx, vmy, x, y, w, ROW);
		Render2D.roundedRect(x, y, w, ROW, 5, hover ? ROW_HOVER : ROW_BG);
		return hover;
	}

	private static boolean visible(float y, float clipTop, float clipBottom) {
		return y + ROW >= clipTop && y <= clipBottom;
	}

	private void drawSlider(Setting s, float x, float y, float w) {
		double min = s.getMin(), max = s.getMax(), v = s.getValDouble();
		float shown = anim(s, 0.35F).update((float) ((v - min) / (max - min)));
		float ty = y + ROW / 2 - 1.5F;
		Render2D.roundedRect(x, ty, w, 3, 1.5F, SWITCH_OFF);
		Render2D.roundedRect(x, ty, w * shown, 3, 1.5F, Theme.accent());
		Render2D.circle(x + w * shown, ty + 1.5F, 4.0F, 0xFFFFFFFF);
		String val = s.onlyInt() ? String.valueOf((int) v) : String.valueOf(Math.round(v * 100) / 100.0D);
		Render2D.text(val, x + w + 9, y + 8, TEXT_DIM);
	}

	private void updateSlider() {
		if (draggingSlider == null) return;
		if (!Mouse.isButtonDown(0)) {
			draggingSlider = null;
			return;
		}
		Setting s = draggingSlider;
		double t = Math.max(0, Math.min(1, (vmx - sliderX) / sliderW));
		double v = s.getMin() + (s.getMax() - s.getMin()) * t;
		s.setValDouble(s.onlyInt() ? Math.round(v) : Math.round(v * 100) / 100.0D);
	}

	// ---- dock -----------------------------------------------------------------

	/** Dock entries: null = all, categories, then "SETTINGS" for UI options. */
	private static final Object SETTINGS = "SETTINGS";

	private List<Object> dockItems() {
		List<Object> items = new ArrayList<Object>();
		items.add(null);
		for (Category c : Category.values()) items.add(c);
		items.add(SETTINGS);
		return items;
	}

	private float[] dockLayout(float x, float dockY) {
		// returns tile sizes, magnified around the mouse like a desktop dock
		List<Object> items = dockItems();
		float[] sizes = new float[items.size()];
		float base = 22, gap = 6;
		boolean mouseNear = vmy >= dockY - 8 && vmy <= dockY + DOCK && vmx >= x && vmx <= x + W;
		float total = items.size() * base + (items.size() - 1) * gap;
		float startX = x + (W - total) / 2;
		for (int i = 0; i < items.size(); i++) {
			float cx = startX + i * (base + gap) + base / 2;
			float d = Math.abs(vmx - cx);
			float target = mouseNear ? 1 + 0.32F * Math.max(0, 1 - d / 42) : 1;
			sizes[i] = base * anim("dock" + i, 0.3F).update(target);
		}
		return sizes;
	}

	private void drawDock(float x, float dockY, float open) {
		List<Object> items = dockItems();
		float barY = dockY + 6, barH = DOCK - 10;
		Render2D.roundedRect(x + PAD, barY, W - PAD * 2, barH, 8, DOCK_BG);
		Render2D.roundedRect(x + PAD + 8, barY, W - PAD * 2 - 16, 0.6F, 0.3F, 0x22FFFFFF);

		float[] sizes = dockLayout(x, dockY);
		float total = 0, gap = 6;
		for (float s : sizes) total += s;
		total += gap * (sizes.length - 1);
		float tx = x + (W - total) / 2;
		String tooltip = null;
		float tipX = 0, tipY = 0;

		for (int i = 0; i < items.size(); i++) {
			Object item = items.get(i);
			float s = sizes[i];
			float ty = barY + barH - 3 - s; // tiles grow upward
			boolean hover = inside(vmx, vmy, tx, ty, s, s);
			drawTile(item, tx, ty, s);

			boolean active = settingsFor == null && search.isEmpty() && (item == selected && item != SETTINGS);
			if (item == SETTINGS) active = settingsFor != null && settingsFor.getName().equals("ClickGUI");
			if (active) Render2D.circle(tx + s / 2, barY + barH - 1, 1.1F, 0xFFE0E0E0);
			if (hover) {
				tooltip = item == null ? "All modules" : item == SETTINGS ? "Menu settings" : pretty((Category) item);
				tipX = tx + s / 2;
				tipY = ty - 13;
			}
			tx += s + gap;
		}

		if (tooltip != null) {
			float tw = Render2D.width(tooltip) * 0.8F + 10;
			Render2D.roundedRect(tipX - tw / 2, tipY, tw, 10, 4, 0xEE3A3A3A);
			Render2D.textScaled(tooltip, tipX - tw / 2 + 5, tipY + 2, 0.8F, 0xFFFFFFFF);
		}
	}

	private void drawTile(Object item, float x, float y, float s) {
		int top, bottom;
		if (item instanceof Category) {
			int[] c = Icons.tileColors((Category) item);
			top = c[0];
			bottom = c[1];
		} else {
			top = 0xFF9E9E9E;
			bottom = 0xFF5F5F5F;
		}
		float r = s * 0.24F;
		Render2D.roundedRect(x, y, s, s, r, bottom);
		Render2D.roundedRect(x, y, s, s * 0.62F, r, top);
		Render2D.roundedRect(x, y + s * 0.3F, s, s * 0.45F, s * 0.1F, Render2D.lerpColor(top, bottom, 0.5F));
		Render2D.roundedRect(x + 1, y + 1, s - 2, s * 0.42F, r, 0x22FFFFFF); // gloss
		int bg = Render2D.lerpColor(top, bottom, 0.5F);
		float icon = s * 0.6F;
		if (item instanceof Category) Icons.category((Category) item, x + s / 2, y + s / 2, icon, 0xFFFFFFFF, bg);
		else if (item == SETTINGS) Icons.gear(x + s / 2, y + s / 2, icon, 0xFFFFFFFF, bg);
		else Icons.grid(x + s / 2, y + s / 2, icon * 0.9F, 0xFFFFFFFF);
	}

	// ==========================================================================
	// input
	// ==========================================================================

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		if (closingAt >= 0) return;
		if (listeningBind != null && button >= 2) { // middle / side mouse button: that's the hotkey
			listeningBind.setKey(Setting.mouseCode(button));
			listeningBind = null;
			return;
		}
		bindBeforeClick = listeningBind;
		listeningBind = null;
		int mx = (int) (mouseX / scale), my = (int) (mouseY / scale);
		float x = winX, y = winY;

		// traffic lights
		for (int i = 0; i < 3; i++) {
			if (inside(mx, my, x + 10 + i * 10 - 4.5F, y + TITLE / 2 - 4.5F, 9, 9)) {
				click();
				if (i == 0) close();
				else if (i == 1) goBack();
				else showAll();
				return;
			}
		}
		// title bar drag
		if (button == 0 && inside(mx, my, x, y, W, TITLE)) {
			dragging = true;
			dragDX = mx - x;
			dragDY = my - y;
			return;
		}

		// dock
		float dockY = y + H - DOCK;
		if (my >= dockY) {
			float[] sizes = dockLayout(x, dockY);
			float total = 0, gap = 6;
			for (float s : sizes) total += s;
			total += gap * (sizes.length - 1);
			float tx = x + (W - total) / 2, barY = dockY + 6, barH = DOCK - 10;
			List<Object> items = dockItems();
			for (int i = 0; i < items.size(); i++) {
				float s = sizes[i];
				if (inside(mx, my, tx, barY + barH - 3 - s, s, s)) {
					click();
					Object item = items.get(i);
					if (item == SETTINGS) {
						openSettings(Borealis.instance.moduleManager.getModule("ClickGUI"));
					} else {
						selected = (Category) item;
						settingsFor = null;
						search = "";
						resetScroll();
					}
					return;
				}
				tx += s + gap;
			}
			return;
		}

		float top = y + TITLE + 3, bottom = y + H - DOCK;
		if (my < top || my > bottom || mx < x || mx > x + W) return;
		float w = W - PAD * 2, rx = x + PAD;
		float ry = top - scroll.get();

		if (settingsFor != null) {
			clickSettings(rx, ry, w, mx, my, button);
			return;
		}
		for (Object e : entries()) {
			if (!(e instanceof Module)) {
				if (inside(mx, my, rx, ry, w, SEC_ROW)) { // fold or unfold the section
					String n = ((borealis.client.module.Sections.Section) e).name;
					if (!folded.remove(n)) folded.add(n);
					click();
					return;
				}
				ry += SEC_ROW + GAP;
				continue;
			}
			Module m = (Module) e;
			if (inside(mx, my, rx, ry, w, ROW)) {
				boolean dots = inside(mx, my, rx + w - 18, ry + 4, 16, ROW - 8);
				click();
				if (dots || button == 1) openSettings(m);
				else if (button == 0) m.toggle();
				return;
			}
			ry += ROW + GAP;
		}
	}

	private void clickSettings(float x, float y, float w, int mx, int my, int button) {
		Module m = settingsFor;
		if (inside(mx, my, x, y, ROW, ROW)) {
			click();
			goBack();
			return;
		}
		y += ROW + GAP + 2;
		if (inside(mx, my, x, y, w, ROW)) {
			listeningForKey = !listeningForKey;
			click();
			return;
		}
		y += ROW + GAP;
		if (!m.getName().equals("ClickGUI") && !m.getName().equals("HUD")) {
			if (inside(mx, my, x, y, w, ROW)) {
				m.visible = !m.visible;
				click();
				return;
			}
			y += ROW + GAP;
		}
		List<Setting> settings = Borealis.instance.settingsManager.getSettingsByMod(m);
		if (settings == null) return;
		for (Setting s : settings) {
			if (inside(mx, my, x, y, w, ROW)) {
				if (s.isColor()) {
					click();
					mc.displayGuiScreen(new borealis.client.ui.GuiColorPicker(this, s));
				} else if (s.isCheck()) {
					s.setValBoolean(!s.getValBoolean());
					click();
				} else if (s.isSlider()) {
					sliderX = x + w - 140;
					sliderW = 100;
					draggingSlider = s;
					updateSlider();
				} else if (s.isBind()) {
					if (button == 1) s.setKey(0); // right-click clears it
					else if (bindBeforeClick != s) listeningBind = s;
					click();
				} else if (s.isCombo()) {
					List<String> opts = s.getOptions();
					int idx = opts.indexOf(s.getValString());
					idx = button == 1 ? (idx - 1 + opts.size()) % opts.size() : (idx + 1) % opts.size();
					s.setValString(opts.get(idx));
					click();
				}
				return;
			}
			y += ROW + GAP;
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		dragging = false;
		draggingSlider = null;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scrollTarget += wheel > 0 ? -(ROW + GAP) : (ROW + GAP);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (listeningBind != null) {
			if (key == KEY_BACK || key == KEY_DELETE) listeningBind.setKey(0);
			else if (key != KEY_ESCAPE && key > 0) listeningBind.setKey(key);
			listeningBind = null;
			return;
		}
		if (listeningForKey && settingsFor != null) {
			if (key == KEY_BACK || key == KEY_DELETE) settingsFor.setKey(0);
			else if (key != KEY_ESCAPE) settingsFor.setKey(key);
			listeningForKey = false;
			return;
		}
		if (key == KEY_ESCAPE) {
			if (settingsFor != null) goBack();
			else if (!search.isEmpty()) search = "";
			else close();
			return;
		}
		if (key == borealis.client.Borealis.menuKey()) {
			close();
			return;
		}
		if (key == KEY_BACK) {
			if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
			return;
		}
		if (ChatAllowedCharacters.isAllowedCharacter(c) && search.length() < 20 && (c != ' ' || !search.isEmpty())) {
			search += c;
			settingsFor = null;
			resetScroll();
		}
	}

	// ==========================================================================
	// helpers
	// ==========================================================================

	private void close() {
		if (closingAt < 0) closingAt = System.currentTimeMillis();
	}

	private void goBack() {
		if (settingsFor != null) {
			settingsFor = null;
			listeningForKey = false;
			resetScroll();
		} else if (!search.isEmpty()) {
			search = "";
		}
	}

	private void showAll() {
		selected = null;
		settingsFor = null;
		search = "";
		resetScroll();
	}

	private void openSettings(Module m) {
		if (m == null) return;
		settingsFor = m;
		listeningForKey = false;
		resetScroll();
	}

	private void resetScroll() {
		scrollTarget = 0;
		scroll.set(0);
	}

	private List<Module> visibleModules() {
		List<Module> out = new ArrayList<Module>();
		String q = search.toLowerCase();
		for (Module m : Borealis.instance.moduleManager.getMenuModules()) {
			if (m.getName().equals("ClickGUI")) continue; // reached through the dock gear
			boolean match = !q.isEmpty() ? m.getName().toLowerCase().contains(q) || m.getDescription().toLowerCase().contains(q)
					: selected == null || m.getCategory() == selected;
			if (match) out.add(m);
		}
		return out;
	}

	private Anim anim(Object key, float speed) {
		Anim a = anims.get(key);
		if (a == null) {
			a = new Anim(key instanceof String && ((String) key).startsWith("dock") ? 1 : 0, speed);
			anims.put(key, a);
		}
		return a;
	}

	private void click() {
		borealis.client.ui.UiSound.click(mc.getSoundHandler());
	}

	private static boolean inside(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	private static String pretty(Category c) {
		return c.getDisplayName();
	}
}
