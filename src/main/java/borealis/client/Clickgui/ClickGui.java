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
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;

/**
 * Modern single-panel click GUI: category sidebar, searchable grid of
 * module cards with animated switches, and a per-module settings page.
 *
 * Controls: left-click a card to toggle, right-click (or the dots) for
 * settings, scroll to move, type to search, drag the sidebar header to
 * move the window. Esc / Right Shift closes.
 */
public class ClickGui extends GuiScreen {

	// ---- layout constants (scaled GUI pixels) --------------------------------
	private static final float PANEL_W = 520, PANEL_H = 310, SIDEBAR_W = 120, TOPBAR_H = 34;
	private static final float CARD_H = 42, GAP = 6, PAD = 10, ROW_H = 26, RADIUS = 7;

	private static final int KEY_ESCAPE = 1, KEY_BACK = 14, KEY_RSHIFT = 54, KEY_DELETE = 211;

	// remembered between openings
	private static Category selected = Category.COMBAT;
	private static float offsetX, offsetY;

	private final long openedAt = System.currentTimeMillis();
	private final Anim scroll = new Anim(0, 0.3F);
	private float scrollTarget;
	private final Map<Object, Anim> anims = new HashMap<Object, Anim>();

	private String search = "";
	private Module settingsFor; // non-null = settings page is open
	/** A GENERAL page: "menu", "theme", "configs", or null for modules. */
	private String page;
	/** The quick config switcher (top right) is open. */
	private boolean qcOpen;
	// configs page
	private boolean nameFocus;
	private String newName = "";
	/** Config waiting for you to press its hotkey. */
	private String keyFor;
	private String deleteArmed;
	private long deleteArmedAt;
	private List<String> configList = new ArrayList<String>();
	private long configListAt;

	/** Opens with this module's settings page showing. */
	public void showSettings(Module m) {
		settingsFor = m;
		page = null;
	}
	private boolean listeningForKey;
	/** A hotkey setting waiting for you to press a key or mouse button. */
	private Setting listeningBind, bindBeforeClick;
	private Setting draggingSlider;
	/** Slider whose value is being typed (click the number); "1k", "2.5m", "0.5"... */
	private Setting typing;
	private String typed = "";
	private float sliderX, sliderW;
	private boolean draggingPanel;
	private float dragDX, dragDY;
	private float contentHeight;

	private float px, py; // panel top-left this frame
	private static final float HUD_BTN_W = 62;
	// the whole menu is drawn in a virtual space scaled down to fit small screens
	private float fit = 1, vw, vh;

	private void computeFit() {
		fit = Math.min(1, Math.min((width - 12) / PANEL_W, (height - 12) / PANEL_H));
		vw = width / fit;
		vh = height / fit;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ==========================================================================
	// drawing
	// ==========================================================================

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float open = Anim.easeOut((System.currentTimeMillis() - openedAt) / 220.0F);
		computeFit();
		String imported = Borealis.instance.config.pollImport();
		if (imported != null) {
			borealis.client.ui.Notifications.push("Configs", imported, imported.startsWith("Added"));
			configListAt = 0;
		}
		if (mc.world == null) borealis.client.ui.Aurora.render(width, height); // opened from the home screen
		Render2D.rect(0, 0, width, height, Render2D.alpha(Theme.BACKDROP, open));
		mouseX = (int) (mouseX / fit);
		mouseY = (int) (mouseY / fit);
		GlStateManager.pushMatrix();
		GlStateManager.scale(fit, fit, 1);

		if (draggingPanel) {
			if (Mouse.isButtonDown(0)) {
				offsetX = mouseX - dragDX - (vw - PANEL_W) / 2.0F;
				offsetY = mouseY - dragDY - (vh - PANEL_H) / 2.0F;
			} else {
				draggingPanel = false;
			}
		}
		px = (vw - PANEL_W) / 2.0F + offsetX;
		py = (vh - PANEL_H) / 2.0F + offsetY;
		px = Math.max(4, Math.min(vw - PANEL_W - 4, px));
		py = Math.max(4, Math.min(vh - PANEL_H - 4, py));

		GlStateManager.pushMatrix();
		float scale = 0.92F + 0.08F * open;
		float cx = px + PANEL_W / 2, cy = py + PANEL_H / 2;
		GlStateManager.translate(cx, cy, 0);
		GlStateManager.scale(scale, scale, 1);
		GlStateManager.translate(-cx, -cy, 0);

		Render2D.shadow(px, py, PANEL_W, PANEL_H, RADIUS, 90);
		Render2D.roundedRect(px, py, PANEL_W, PANEL_H, RADIUS, Theme.PANEL);

		updateSlider(mouseX);
		updateWheel(mouseX, mouseY);
		hoverSetting = null;
		drawContent(mouseX, mouseY);
		drawTopBar(mouseX, mouseY);
		drawSidebar(mouseX, mouseY);
		drawComboList(mouseX, mouseY);
		drawQuickConfigList(mouseX, mouseY);

		GlStateManager.popMatrix();
		drawTooltip(mouseX, mouseY);
		GlStateManager.popMatrix();
	}

	// ---- setting tooltips ----------------------------------------------------------------------

	private Setting hoverSetting, tipSetting;
	private long tipSince;

	/** After hovering a setting for a moment: what it does and how to change it. */
	private void drawTooltip(int mx, int my) {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		if (g != null && !g.tooltips.getValBoolean()) return;
		if (openCombo != null) return; // never over an open list
		if (hoverSetting != tipSetting) {
			tipSetting = hoverSetting;
			tipSince = System.currentTimeMillis();
		}
		if (tipSetting == null || listeningBind != null || Mouse.isButtonDown(0)) return;
		long age = System.currentTimeMillis() - tipSince;
		if (age < 450) return;
		float a = Math.min(1, (age - 450) / 150F);
		String about = borealis.client.settings.SettingHelp.about(tipSetting);
		String how = borealis.client.settings.SettingHelp.howTo(tipSetting);
		float sc = 0.75F, maxW = 190;
		java.util.List<String> lines = new java.util.ArrayList<String>();
		if (about != null) lines.addAll(wrapTip(about, maxW, sc));
		int aboutLines = lines.size();
		if (!how.isEmpty()) lines.addAll(wrapTip(how, maxW, sc));
		if (lines.isEmpty()) return;
		float w = 0;
		for (String l : lines) w = Math.max(w, Render2D.widthF(l) * sc);
		w += 12;
		float h = lines.size() * 8.5F + 8 + (aboutLines > 0 && aboutLines < lines.size() ? 3 : 0);
		float x = mx + 10, y = my + 12;
		if (x + w > vw - 4) x = mx - w - 6;
		if (y + h > vh - 4) y = my - h - 6;
		Render2D.shadow(x, y, w, h, 5, (int) (60 * a));
		Render2D.roundedRect(x, y, w, h, 5, Render2D.alpha(0xFF15171F, 0.97F * a));
		Render2D.roundedRect(x, y, 2, h, 1, Render2D.alpha(Theme.accent(), a));
		float ly = y + 4;
		for (int i = 0; i < lines.size(); i++) {
			if (i == aboutLines && aboutLines > 0) ly += 3;
			Render2D.textScaled(lines.get(i), x + 7, ly, sc, Render2D.alpha(i < aboutLines ? Theme.TEXT : Theme.TEXT_DIM, a));
			ly += 8.5F;
		}
	}

	private static java.util.List<String> wrapTip(String text, float max, float sc) {
		java.util.List<String> out = new java.util.ArrayList<String>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String test = line.length() == 0 ? word : line + " " + word;
			if (Render2D.widthF(test) * sc > max && line.length() > 0) {
				out.add(line.toString());
				line.setLength(0);
				line.append(word);
			} else {
				line.setLength(0);
				line.append(test);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}

	// sidebar rows: MODULES (the categories) then GENERAL (the menu's own pages)
	private static final String[] GENERAL = { "Menu", "Theme", "Configs", "Socials", "Keybinds" };
	private static final float SIDE_ROW_H = 19, SIDE_STEP = 21;

	private float catY(int i) {
		return py + 54 + i * SIDE_STEP;
	}

	private float generalY(int i) {
		return catY(Category.values().length) + 16 + i * SIDE_STEP;
	}

	private void drawSidebar(int mx, int my) {
		// sidebar background with a rounded left edge
		Render2D.roundedRect(px, py, SIDEBAR_W, PANEL_H, RADIUS, Theme.SIDEBAR);
		Render2D.rect(px + SIDEBAR_W - RADIUS, py, RADIUS, PANEL_H, Theme.SIDEBAR);
		Render2D.rect(px + SIDEBAR_W, py, 1, PANEL_H, Theme.BORDER);

		// logo
		float lx = px + PAD, ly = py + PAD;
		borealis.client.ui.Logo.draw(lx, ly, 20, 1F);
		Render2D.text(Borealis.NAME, lx + 26, ly + 2, Theme.TEXT);
		Render2D.textScaled(Borealis.VERSION, lx + 26, ly + 12.5F, 0.75F, Theme.TEXT_DIM);

		Render2D.textScaled("MODULES", px + PAD + 2, py + 44, 0.7F, Theme.TEXT_FAINT);
		Category[] cats = Category.values();
		for (int i = 0; i < cats.length; i++) {
			Category c = cats[i];
			float y = catY(i);
			boolean sel = page == null && (settingsFor == null && search.isEmpty() && c == selected
					|| settingsFor != null && settingsFor != guiModule() && settingsFor.getCategory() == c);
			float t = sideRow(c, y, sel, mx, my);
			float bx = px + 13, by = y + 2;
			int tile = Render2D.lerpColor(Theme.CARD, borealis.client.ui.Icons.tileColors(c)[0], t * 0.95F);
			Render2D.roundedRect(bx, by, 15, 15, 4.5F, tile);
			borealis.client.ui.Icons.category(c, bx + 7.5F, by + 7.5F, 9.5F,
					Render2D.lerpColor(Theme.TEXT_DIM, 0xFFFFFFFF, t), tile);
			Render2D.text(pretty(c), px + 34, y + 6, Render2D.lerpColor(Theme.TEXT_DIM, Theme.TEXT, t));
			String count = String.valueOf(moduleCount(c));
			Render2D.textScaled(count, px + SIDEBAR_W - 14 - Render2D.width(count) * 0.75F, y + 7, 0.75F, Theme.TEXT_FAINT);
		}

		Render2D.textScaled("GENERAL", px + PAD + 2, generalY(0) - 9, 0.7F, Theme.TEXT_FAINT);
		for (int i = 0; i < GENERAL.length; i++) {
			String g = GENERAL[i];
			float y = generalY(i);
			float t = sideRow("g" + g, y, g.toLowerCase().equals(page), mx, my);
			int col = Render2D.lerpColor(Theme.TEXT_DIM, Theme.TEXT, t);
			generalIcon(i, px + 20.5F, y + 9.5F, Render2D.lerpColor(Theme.TEXT_FAINT, Theme.accent(), Math.max(t, 0.35F)));
			Render2D.text(g, px + 34, y + 6, col);
			if (i == 2) { // Configs: how many you have
				refreshConfigs();
				String n = String.valueOf(configList.size());
				Render2D.textScaled(n, px + SIDEBAR_W - 14 - Render2D.width(n) * 0.75F, y + 7, 0.75F, Theme.TEXT_FAINT);
			}
		}
	}

	/** Highlight + accent bar for a sidebar row; returns how highlighted it is (0-1). */
	private float sideRow(Object key, float y, boolean sel, int mx, int my) {
		boolean hover = inside(mx, my, px + 6, y, SIDEBAR_W - 12, SIDE_ROW_H);
		float t = anim(key, 0.25F).update(sel ? 1 : hover ? 0.4F : 0);
		if (t > 0.01F) {
			Render2D.roundedRect(px + 6, y, SIDEBAR_W - 12, SIDE_ROW_H, 5, Render2D.alpha(Theme.accent(), 0.16F * t));
			Render2D.roundedRect(px + 6, y + 5, 2.5F, 9 * t, 1.25F, Theme.accent());
		}
		return t;
	}

	private static void generalIcon(int i, float cx, float cy, int col) {
		switch (i) {
		case 0: // Menu: sliders
			for (int k = 0; k < 3; k++) {
				Render2D.rect(cx - 4.5F, cy - 3.5F + k * 3.5F, 9, 1, col);
				Render2D.circle(cx - 2.5F + ((k * 5) % 6), cy - 3 + k * 3.5F, 1.4F, col);
			}
			break;
		case 1: // Theme: a split colour drop
			Render2D.circle(cx, cy, 4.5F, col);
			Render2D.circle(cx + 1.2F, cy - 1.2F, 2.2F, Theme.SIDEBAR);
			break;
		case 2: // Configs: stacked sheets
			Render2D.roundedRect(cx - 3, cy - 5, 7, 8, 1.5F, Render2D.alpha(col, 0.5F));
			Render2D.roundedRect(cx - 4.5F, cy - 3, 7, 8, 1.5F, col);
			break;
		case 3: // Socials: two people
			borealis.client.ui.Icons.person(cx + 2, cy, 8, Render2D.alpha(col, 0.5F));
			borealis.client.ui.Icons.person(cx - 1.5F, cy + 0.5F, 9, col);
			break;
		default: // Keybinds: a keyboard
			Render2D.roundedRect(cx - 5.5F, cy - 3.5F, 11, 7, 1.5F, col);
			Render2D.roundedRect(cx - 4.5F, cy - 2.5F, 9, 5, 1, Theme.SIDEBAR);
			for (int k = 0; k < 3; k++) Render2D.rect(cx - 3.5F + k * 3, cy - 1.5F, 1.2F, 1.2F, col);
			Render2D.rect(cx - 2.5F, cy + 0.8F, 5, 1, col);
		}
	}

	private static int moduleCount(Category c) {
		int n = 0;
		for (Module m : Borealis.instance.moduleManager.getMenuModules()) if (m.getCategory() == c) n++;
		return n;
	}

	private void refreshConfigs() {
		long now = System.currentTimeMillis();
		if (now - configListAt < 2000) return;
		configListAt = now;
		try {
			configList = Borealis.instance.config.profiles();
			java.util.Collections.sort(configList);
		} catch (RuntimeException e) {
			configList = new ArrayList<String>();
		}
	}

	// top bar, right to left: quick config switcher, search, Edit HUD
	private static final float QC_W = 88, SEARCH_W = 104;

	private float qcX() {
		return px + PANEL_W - PAD - QC_W;
	}

	private float searchX() {
		return qcX() - 6 - SEARCH_W;
	}

	private float hudX() {
		return searchX() - 6 - HUD_BTN_W;
	}

	private void drawTopBar(int mx, int my) {
		float x = px + SIDEBAR_W + 1, w = PANEL_W - SIDEBAR_W - 1;
		// repaint the header strip (down to where content starts) so scrolled
		// cards never show through it - the engine has no scissor clipping
		float cover = TOPBAR_H + PAD - 1;
		Render2D.rect(x, py, w - RADIUS, cover, Theme.PANEL);
		Render2D.roundedRect(x + w - RADIUS * 2, py, RADIUS * 2, cover, RADIUS, Theme.PANEL);
		Render2D.rect(x + w - RADIUS * 2, py + RADIUS, RADIUS * 2, cover - RADIUS, Theme.PANEL);
		Render2D.rect(x, py + TOPBAR_H - 1, w, 1, Theme.BORDER);
		// repaint the bottom margin too
		Render2D.rect(x, py + PANEL_H - 6, w - RADIUS, 6, Theme.PANEL);

		float titleW = hudX() - 8 - (x + PAD);
		if (page != null) {
			String t = page.equals("menu") ? "Menu" : page.equals("theme") ? "Theme" : "Configs";
			String d = page.equals("menu") ? "How the menu, chat and screens behave"
					: page.equals("theme") ? "Colours, background and font"
					: configList.size() + " configs  |  current: " + (current().isEmpty() ? "none" : current());
			Render2D.text(t, x + PAD, py + 9, Theme.TEXT);
			Render2D.textScaled(Render2D.trim(d, titleW, 0.75F), x + PAD, py + 20, 0.75F, Theme.TEXT_DIM);
		} else if (!search.isEmpty() && settingsFor == null) {
			Render2D.text("Search", x + PAD, py + 9, Theme.TEXT);
			Render2D.textScaled(visibleModules().size() + " results", x + PAD, py + 20, 0.75F, Theme.TEXT_DIM);
		} else {
			// "Combat Modules", the category in the accent colour
			Category shownCat = settingsFor != null ? settingsFor.getCategory() : selected;
			String cat = pretty(shownCat);
			Render2D.text(cat, x + PAD, py + 9, Theme.accent());
			String rest = settingsFor == null && sectionsHere() != null && !section.equals("All") ? " / " + section : " Modules";
			Render2D.text(Render2D.trim(rest, titleW - Render2D.width(cat), 1), x + PAD + Render2D.width(cat), py + 9, Theme.TEXT);
			List<Module> mods = new ArrayList<Module>();
			for (Module m : Borealis.instance.moduleManager.getMenuModules()) if (m.getCategory() == shownCat) mods.add(m);
			if (settingsFor == null) mods = visibleModules();
			int on = 0;
			for (Module m : mods) if (m.isToggled()) on++;
			String a = mods.size() + " modules";
			Render2D.textScaled(a, x + PAD, py + 20, 0.75F, Theme.TEXT_DIM);
			float dx = x + PAD + Render2D.width(a) * 0.75F + 4;
			Render2D.circle(dx, py + 23, 1, Theme.TEXT_FAINT);
			Render2D.textScaled(on + " enabled", dx + 4, py + 20, 0.75F, on > 0 ? Theme.accent() : Theme.TEXT_DIM);
		}

		float sy = py + 9;
		// "Edit HUD" shortcut
		float hbx = hudX();
		boolean hh = inside(mx, my, hbx, sy, HUD_BTN_W, 16);
		if (hh) Render2D.accentRect(hbx, sy, HUD_BTN_W, 16, 8);
		else Render2D.roundedRect(hbx, sy, HUD_BTN_W, 16, 8, Theme.FIELD);
		borealis.client.ui.Icons.grid(hbx + 10, sy + 8, 8, hh ? 0xFFFFFFFF : Theme.TEXT_DIM);
		Render2D.textScaled("Edit HUD", hbx + 18, sy + 4.5F, 0.8F, hh ? 0xFFFFFFFF : Theme.TEXT);

		// search box
		float sx = searchX(), sw = SEARCH_W;
		boolean active = !search.isEmpty();
		Render2D.roundedRect(sx, sy, sw, 16, 8, active ? Theme.accent() : Theme.BORDER);
		Render2D.roundedRect(sx + 1, sy + 1, sw - 2, 14, 7, Theme.FIELD);
		Render2D.circle(sx + 10, sy + 7.5F, 3.0F, Theme.TEXT_FAINT);
		Render2D.circle(sx + 10, sy + 7.5F, 2.0F, Theme.FIELD);
		Render2D.rect(sx + 12, sy + 9.5F, 2.0F, 1.2F, Theme.TEXT_FAINT);
		boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
		String shown = search.isEmpty() ? "Search..." : Render2D.trim(search, sw - 30, 1) + (caret ? "_" : "");
		Render2D.text(shown, sx + 18, sy + 4, search.isEmpty() ? Theme.TEXT_FAINT : Theme.TEXT);

		// quick config switcher
		float qx = qcX();
		boolean qh = inside(mx, my, qx, sy, QC_W, 16);
		Render2D.roundedRect(qx, sy, QC_W, 16, 8, qcOpen || qh ? Theme.accent() : Theme.BORDER);
		Render2D.roundedRect(qx + 1, sy + 1, QC_W - 2, 14, 7, qh && !qcOpen ? Theme.CARD_HOVER : Theme.FIELD);
		generalIcon(2, qx + 10, sy + 8.5F, Theme.accent());
		String cur = current().isEmpty() ? "Config" : current();
		Render2D.textScaled(Render2D.trim(cur, QC_W - 34, 0.8F), qx + 18, sy + 4.5F, 0.8F, current().isEmpty() ? Theme.TEXT_DIM : Theme.TEXT);
		chevron(qx + QC_W - 10, sy + 7, qcOpen, Theme.TEXT_DIM);
	}

	private static void chevronLeft(float cx, float cy, int col) {
		for (int i = 0; i < 3; i++) Render2D.rect(cx + 1 - i, cy - 3 + i, 1, 7 - i * 2, col);
	}

	private static void chevron(float cx, float cy, boolean up, int col) {
		for (int i = 0; i < 3; i++) {
			float yy = up ? cy + 2 - i : cy + i;
			Render2D.rect(cx - 3 + i, yy, 7 - i * 2, 1, col);
		}
	}

	private String current() {
		return Borealis.instance.config.current();
	}

	// ---- quick config list (drops down from the top-right corner) -------------------------------------

	private static final float QC_ROW = 16, QC_LIST_W = 132;

	private float qcListX() {
		return qcX() + QC_W - QC_LIST_W;
	}

	private void drawQuickConfigList(int mx, int my) {
		if (!qcOpen) return;
		refreshConfigs();
		float x = qcListX(), y = py + 28;
		int rows = Math.max(1, configList.size()) + 2;
		float h = rows * QC_ROW + 10;
		Render2D.shadow(x, y, QC_LIST_W, h, 6, 60);
		Render2D.roundedRect(x, y, QC_LIST_W, h, 6, Theme.BORDER);
		Render2D.roundedRect(x + 1, y + 1, QC_LIST_W - 2, h - 2, 5, Theme.SIDEBAR);
		float ry = y + 4;
		if (configList.isEmpty()) {
			Render2D.textScaled("No configs yet", x + 10, ry + 4.5F, 0.8F, Theme.TEXT_FAINT);
			ry += QC_ROW;
		}
		for (String n : configList) {
			boolean cur = n.equalsIgnoreCase(current());
			boolean hov = inside(mx, my, x + 3, ry, QC_LIST_W - 6, QC_ROW);
			if (hov) Render2D.roundedRect(x + 3, ry, QC_LIST_W - 6, QC_ROW, 4, Theme.CARD_HOVER);
			if (cur) Render2D.circle(x + 9, ry + 8, 2, Theme.accent());
			Render2D.textScaled(Render2D.trim(n, QC_LIST_W - 60, 0.8F), x + 15, ry + 4.5F, 0.8F, cur ? Theme.TEXT : Theme.TEXT_DIM);
			int k = Borealis.instance.config.hotkey(n);
			if (k != 0) {
				String kn = Setting.keyName(k);
				Render2D.textScaled(kn, x + QC_LIST_W - 9 - Render2D.width(kn) * 0.7F, ry + 5, 0.7F, Theme.TEXT_FAINT);
			}
			ry += QC_ROW;
		}
		Render2D.rect(x + 8, ry + 2, QC_LIST_W - 16, 1, Theme.BORDER);
		ry += 4;
		String[] acts = { "+  Save current as new", "Manage configs..." };
		for (String a : acts) {
			boolean hov = inside(mx, my, x + 3, ry, QC_LIST_W - 6, QC_ROW);
			if (hov) Render2D.roundedRect(x + 3, ry, QC_LIST_W - 6, QC_ROW, 4, Theme.CARD_HOVER);
			Render2D.textScaled(a, x + 10, ry + 4.5F, 0.8F, hov ? Theme.accent() : Theme.TEXT_DIM);
			ry += QC_ROW;
		}
	}

	/** True if the click was used by the quick config switcher. */
	private boolean clickQuickConfig(int mx, int my) {
		float sy = py + 9;
		if (inside(mx, my, qcX(), sy, QC_W, 16)) {
			qcOpen = !qcOpen;
			configListAt = 0;
			return true;
		}
		if (!qcOpen) return false;
		qcOpen = false;
		float x = qcListX(), ry = py + 28 + 4;
		if (mx < x || mx > x + QC_LIST_W) return my >= py + 28 && my <= py + 28 + (Math.max(1, configList.size()) + 2) * QC_ROW + 10 && mx >= x;
		if (configList.isEmpty()) ry += QC_ROW;
		for (String n : configList) {
			if (my >= ry && my < ry + QC_ROW) {
				loadConfig(n);
				return true;
			}
			ry += QC_ROW;
		}
		ry += 4;
		if (my >= ry && my < ry + QC_ROW) { // save current as new
			openPage("configs");
			nameFocus = true;
			return true;
		}
		ry += QC_ROW;
		if (my >= ry && my < ry + QC_ROW) {
			openPage("configs");
			return true;
		}
		return false; // a click outside just closes it
	}

	private void loadConfig(String n) {
		boolean ok = Borealis.instance.config.loadProfile(n);
		layouts.clear();
		borealis.client.ui.Notifications.push("Config", ok ? "Loaded " + n : "Couldn't load " + n, ok);
	}

	private void openPage(String p) {
		page = p;
		settingsFor = p.equals("menu") || p.equals("theme") ? guiModule() : null;
		search = "";
		listeningForKey = false;
		nameFocus = false;
		keyFor = null;
		scrollTarget = 0;
		scroll.set(0);
		configListAt = 0;
	}

	// ---- Configs page ------------------------------------------------------------------------------

	private static final float CFG_BTN_H = 14;

	/** x and width of a config row's buttons: Load, Save, Key, Share, Delete. */
	private float[][] cfgButtons(float x, float w, String n) {
		float[] ws = { 34, 34, 58, 38, n.equals(deleteArmed) && System.currentTimeMillis() - deleteArmedAt < 3000 ? 36 : 18 };
		float[][] out = new float[5][];
		float rx = x + w - 6;
		for (int i = 4; i >= 0; i--) {
			rx -= ws[i];
			out[i] = new float[] { rx, ws[i] };
			rx -= 4;
		}
		return out;
	}

	private void button(float x, float y, float w, String label, boolean hover, boolean on, int col) {
		if (on) Render2D.accentRect(x, y, w, CFG_BTN_H, CFG_BTN_H / 2);
		else Render2D.roundedRect(x, y, w, CFG_BTN_H, CFG_BTN_H / 2, hover ? Theme.CARD_HOVER : Theme.FIELD);
		float tw = Render2D.width(label) * 0.8F;
		Render2D.textScaled(label, x + (w - tw) / 2, y + 3.5F, 0.8F, on ? 0xFFFFFFFF : col);
	}

	private float drawConfigs(float x, float y, float w, int mx, int my, float clipTop, float clipBottom) {
		refreshConfigs();
		float startY = y;
		boolean in = my >= clipTop && my <= clipBottom;
		// new config: name + save
		if (rowVisible(y, clipTop, clipBottom)) {
			float fw = w - 96;
			Render2D.roundedRect(x, y, fw, 20, 6, nameFocus ? Theme.accent() : Theme.BORDER);
			Render2D.roundedRect(x + 1, y + 1, fw - 2, 18, 5, Theme.FIELD);
			boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
			String shown = newName.isEmpty() && !nameFocus ? "Name a new config (pvp, bridging...)" : newName + (nameFocus && caret ? "_" : "");
			Render2D.text(Render2D.trim(shown, fw - 16, 1), x + 8, y + 6, newName.isEmpty() && !nameFocus ? Theme.TEXT_FAINT : Theme.TEXT);
			boolean sh = in && inside(mx, my, x + w - 90, y + 2, 90, 16);
			Render2D.accentRect(x + w - 90, y + 2, 90, 16, 8);
			if (sh) Render2D.roundedRect(x + w - 90, y + 2, 90, 16, 8, 0x22FFFFFF);
			Render2D.textScaled("Save as new", x + w - 90 + (90 - Render2D.width("Save as new") * 0.85F) / 2, y + 6, 0.85F, 0xFFFFFFFF);
		}
		y += 26;
		// import / backups
		if (rowVisible(y, clipTop, clipBottom)) {
			String[] b = { "Import config", "Backup everything", "Load backup" };
			float bx = x;
			for (String l : b) {
				float bw = Render2D.width(l) * 0.8F + 16;
				button(bx, y + 2, bw, l, in && inside(mx, my, bx, y + 2, bw, CFG_BTN_H), false, Theme.TEXT_DIM);
				bx += bw + 5;
			}
		}
		y += 22;
		if (y + HEAD_H >= clipTop && y <= clipBottom) {
			Render2D.textScaled("YOUR CONFIGS  (" + configList.size() + ")", x + 2, y + 6, 0.7F, Theme.TEXT_FAINT);
		}
		y += HEAD_H;
		if (configList.isEmpty()) {
			if (rowVisible(y, clipTop, clipBottom)) {
				row(x, y, w, false);
				Render2D.textScaled("No configs yet: name one above and press Save as new.", x + 9, y + 7.5F, 0.8F, Theme.TEXT_DIM);
			}
			y += ROW_H;
		}
		for (String n : configList) {
			if (rowVisible(y, clipTop, clipBottom)) {
				boolean cur = n.equalsIgnoreCase(current());
				row(x, y, w, in && inside(mx, my, x, y, w, ROW_H - 4));
				if (cur) Render2D.roundedRect(x, y + 5, 2.5F, ROW_H - 14, 1.25F, Theme.accent());
				Render2D.text(Render2D.trim(n, w - 230, 1), x + 9, y + 7, cur ? Theme.TEXT : Theme.TEXT_DIM);
				if (cur) {
					float tx = x + 9 + Render2D.width(Render2D.trim(n, w - 230, 1)) + 5;
					Render2D.roundedRect(tx, y + 6, 32, 10, 5, Render2D.alpha(Theme.accent(), 0.25F));
					Render2D.textScaled("ACTIVE", tx + 4.5F, y + 8.5F, 0.6F, Theme.accent());
				}
				float[][] bs = cfgButtons(x, w, n);
				float by = y + 4;
				int k = Borealis.instance.config.hotkey(n);
				boolean armed = bs[4][1] > 20;
				String[] labels = { "Load", "Save", keyFor != null && keyFor.equals(n) ? "Press key" : k == 0 ? "Key: none" : Setting.keyName(k), "Share", armed ? "Sure?" : "x" };
				for (int i = 0; i < 5; i++) {
					boolean h = in && inside(mx, my, bs[i][0], by, bs[i][1], CFG_BTN_H);
					boolean on = i == 2 && keyFor != null && keyFor.equals(n);
					int col = i == 4 ? (h || armed ? 0xFFFF6B6B : Theme.TEXT_FAINT) : i == 0 && !cur ? Theme.TEXT : i == 2 && k != 0 ? Theme.accent() : Theme.TEXT_DIM;
					button(bs[i][0], by, bs[i][1], labels[i], h, on, col);
				}
			}
			y += ROW_H;
		}
		y += 4;
		if (rowVisible(y, clipTop, clipBottom)) {
			Render2D.textScaled("Key: click it, then press a key (or mouse button) to load that config in game.", x + 2, y, 0.7F, Theme.TEXT_FAINT);
			Render2D.textScaled("Backspace clears it. Share downloads it; or send it to a friend: Friends panel (Y) > Config.", x + 2, y + 9, 0.7F, Theme.TEXT_FAINT);
		}
		y += 22;
		return y - startY;
	}

	private void clickConfigs(float x, float y, float w, int mx, int my, int button) {
		nameFocus = false;
		if (inside(mx, my, x, y, w - 96, 20)) {
			nameFocus = true;
			return;
		}
		if (inside(mx, my, x + w - 90, y + 2, 90, 16)) {
			saveNewConfig();
			return;
		}
		y += 26;
		String[] b = { "Import config", "Backup everything", "Load backup" };
		float bx = x;
		for (int i = 0; i < b.length; i++) {
			float bw = Render2D.width(b[i]) * 0.8F + 16;
			if (inside(mx, my, bx, y + 2, bw, CFG_BTN_H)) {
				if (i == 0) Borealis.instance.config.startImport();
				else if (i == 1) {
					Borealis.instance.config.downloadBackup();
					borealis.client.ui.Notifications.push("Configs", "Backup downloaded", true);
				} else Borealis.instance.config.startUpload();
				return;
			}
			bx += bw + 5;
		}
		y += 22 + HEAD_H;
		if (configList.isEmpty()) y += ROW_H;
		for (String n : new ArrayList<String>(configList)) {
			float[][] bs = cfgButtons(x, w, n);
			float by = y + 4;
			for (int i = 0; i < 5; i++) {
				if (!inside(mx, my, bs[i][0], by, bs[i][1], CFG_BTN_H)) continue;
				switch (i) {
				case 0:
					loadConfig(n);
					break;
				case 1:
					Borealis.instance.config.saveProfile(n);
					Borealis.instance.config.saveNow();
					borealis.client.ui.Notifications.push("Configs", "Saved your settings to " + n, true);
					break;
				case 2:
					if (button == 1) Borealis.instance.config.setHotkey(n, 0); // right-click clears it
					else keyFor = n.equals(keyFor) ? null : n;
					return;
				case 3:
					Borealis.instance.config.exportProfile(n);
					break;
				default:
					if (n.equals(deleteArmed) && System.currentTimeMillis() - deleteArmedAt < 3000) {
						Borealis.instance.config.deleteProfile(n);
						deleteArmed = null;
						configListAt = 0;
						refreshConfigs();
						borealis.client.ui.Notifications.push("Configs", "Deleted " + n, false);
					} else {
						deleteArmed = n;
						deleteArmedAt = System.currentTimeMillis();
					}
				}
				keyFor = null;
				return;
			}
			if (inside(mx, my, x, y, w, ROW_H - 4) && button == 0 && mx < bs[0][0] - 4) { // the name: load it
				loadConfig(n);
				return;
			}
			y += ROW_H;
		}
		keyFor = null;
	}

	private void saveNewConfig() {
		String n = newName.trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
		if (n.isEmpty()) {
			nameFocus = true;
			borealis.client.ui.Notifications.push("Configs", "Type a name first (letters, numbers, - and _)", false);
			return;
		}
		boolean existed = configList.contains(n);
		Borealis.instance.config.saveProfile(n);
		Borealis.instance.config.saveNow();
		newName = "";
		nameFocus = false;
		configListAt = 0;
		refreshConfigs();
		borealis.client.ui.Notifications.push("Configs", (existed ? "Overwrote " : "Saved new config ") + n, true);
	}

	private void drawContent(int mx, int my) {
		float cxs = px + SIDEBAR_W + 1 + PAD, cys = py + TOPBAR_H + PAD;
		float cw = PANEL_W - SIDEBAR_W - 1 - PAD * 2, ch = PANEL_H - TOPBAR_H - PAD - 6;
		float maxScroll = Math.max(0, contentHeight - ch);
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		float off = scroll.update(scrollTarget);

		if ("configs".equals(page)) {
			contentHeight = drawConfigs(cxs, cys - off, cw, mx, my, cys, cys + ch);
		} else if (settingsFor != null) {
			contentHeight = drawSettings(settingsFor, cxs, cys - off, cw, mx, my, cys, cys + ch);
		} else {
			contentHeight = drawGrid(cxs, cys - off, cw, mx, my, cys, cys + ch);
		}

		// scrollbar
		if (maxScroll > 0) {
			float barH = Math.max(20, ch * ch / contentHeight);
			float barY = cys + (ch - barH) * (off / maxScroll);
			Render2D.roundedRect(px + PANEL_W - 5, barY, 2.5F, barH, 1.25F, Render2D.alpha(Theme.accent(), 0.6F));
		}
	}

	// ---- sections (Combat is split into groups) ------------------------------------------------

	/** Remembered between openings: "All" or one section's name. */
	private static String section = "All";
	private static final float CHIP_H = 18, SEC_H = 20;

	/** One thing in the module grid: a section tab, a section title or a module card. */
	private static final class Slot {
		Module m;
		String tab, header, icon;
		int count;
		float x, y, w, h;
	}

	private List<borealis.client.module.Sections.Section> sectionsHere() {
		return search.isEmpty() ? borealis.client.module.Sections.of(selected) : null;
	}

	/** Where everything in the grid goes, used by both drawing and clicking. */
	private List<Slot> gridSlots(float x, float y, float w) {
		List<Slot> out = new ArrayList<Slot>();
		List<Module> mods = visibleModules();
		float cardW = (w - GAP) / 2;
		List<borealis.client.module.Sections.Section> secs = sectionsHere();
		if (secs == null) {
			for (int i = 0; i < mods.size(); i++) {
				Slot sl = new Slot();
				sl.m = mods.get(i);
				sl.x = x + (i % 2) * (cardW + GAP);
				sl.y = y + (i / 2) * (CARD_H + GAP);
				sl.w = cardW;
				sl.h = CARD_H;
				out.add(sl);
			}
			return out;
		}
		boolean known = section.equals("All");
		for (borealis.client.module.Sections.Section sc : secs) if (sc.name.equals(section)) known = true;
		if (!known) section = "All";
		// tabs: All + each section, wrapping onto more lines if needed
		float tx = x, ty = y;
		List<String> names = new ArrayList<String>();
		List<String> icons = new ArrayList<String>();
		names.add("All");
		icons.add("grid");
		for (borealis.client.module.Sections.Section sc : secs) {
			names.add(sc.name);
			icons.add(sc.icon);
		}
		for (int i = 0; i < names.size(); i++) {
			Slot sl = new Slot();
			sl.tab = names.get(i);
			sl.icon = icons.get(i);
			sl.w = Render2D.width(sl.tab) * 0.8F + 26;
			if (tx + sl.w > x + w && tx > x) {
				tx = x;
				ty += CHIP_H + 4;
			}
			sl.x = tx;
			sl.y = ty;
			sl.h = CHIP_H;
			tx += sl.w + 4;
			out.add(sl);
		}
		float cy = ty + CHIP_H + 8;
		for (borealis.client.module.Sections.Section sc : secs) {
			if (!section.equals("All") && !section.equals(sc.name)) continue;
			List<Module> in = new ArrayList<Module>();
			for (Module m : mods) if (sc.name.equals(borealis.client.module.Sections.sectionOf(m))) in.add(m);
			if (in.isEmpty()) continue;
			Slot h = new Slot();
			h.header = sc.name;
			h.icon = sc.icon;
			h.count = in.size();
			h.x = x;
			h.y = cy;
			h.w = w;
			h.h = SEC_H;
			out.add(h);
			cy += SEC_H + 2;
			for (int i = 0; i < in.size(); i++) {
				Slot sl = new Slot();
				sl.m = in.get(i);
				sl.x = x + (i % 2) * (cardW + GAP);
				sl.y = cy + (i / 2) * (CARD_H + GAP);
				sl.w = cardW;
				sl.h = CARD_H;
				out.add(sl);
			}
			cy += ((in.size() + 1) / 2) * (CARD_H + GAP) + 4;
		}
		return out;
	}

	private float drawGrid(float x, float y, float w, int mx, int my, float clipTop, float clipBottom) {
		List<Module> mods = visibleModules();
		boolean mouseInView = my >= clipTop && my <= clipBottom;
		float bottom = y;
		for (Slot sl : gridSlots(x, y, w)) {
			bottom = Math.max(bottom, sl.y + sl.h + (sl.m != null ? GAP : 4));
			// partly above the view is fine (the header repaint covers it);
			// below the view we wait until the whole thing fits
			if (sl.y + sl.h < clipTop || sl.y + sl.h > clipBottom + 1) continue;
			boolean hover = mouseInView && inside(mx, my, sl.x, sl.y, sl.w, sl.h);
			if (sl.m != null) drawCard(sl.m, sl.x, sl.y, sl.w, hover, mx, my);
			else if (sl.tab != null) drawTab(sl, hover);
			else drawSectionHeader(sl);
		}
		if (mods.isEmpty()) {
			String s = "No modules match \"" + search + "\"";
			Render2D.text(s, x + w / 2 - Render2D.width(s) / 2.0F, y + 30, Theme.TEXT_FAINT);
		}
		return bottom - y;
	}

	private void drawTab(Slot sl, boolean hover) {
		boolean sel = section.equals(sl.tab);
		float t = anim("tab" + sl.tab, 0.25F).update(sel ? 1 : hover ? 0.35F : 0);
		Render2D.roundedRect(sl.x, sl.y, sl.w, sl.h, sl.h / 2, Render2D.lerpColor(Theme.FIELD, Theme.CARD_HOVER, Math.min(1, t * 2)));
		if (t > 0.01F) Render2D.roundedRect(sl.x, sl.y, sl.w, sl.h, sl.h / 2, Render2D.alpha(Theme.accent(), 0.85F * (sel ? t : 0)));
		int fg = Render2D.lerpColor(Theme.TEXT_DIM, 0xFFFFFFFF, sel ? t : t * 0.5F);
		float icx = sl.x + 10, icy = sl.y + sl.h / 2;
		if (!borealis.client.ui.ImageIcons.drawIfExists(sl.icon, icx, icy, 13, fg)) {
			if (sl.tab.equals("All")) borealis.client.ui.Icons.grid(icx, icy, 7, fg);
			else Render2D.circle(icx, icy, 2.2F, fg);
		}
		Render2D.textScaled(sl.tab, sl.x + 19, sl.y + sl.h / 2 - 3.2F, 0.8F, fg);
	}

	private void drawSectionHeader(Slot sl) {
		int on = 0;
		for (Module m : visibleModules()) {
			if (m.isToggled() && sl.header.equals(borealis.client.module.Sections.sectionOf(m))) on++;
		}
		float icx = sl.x + 8, icy = sl.y + 9;
		Render2D.roundedRect(sl.x, sl.y + 1, 16, 16, 4.5F, Theme.FIELD);
		if (!borealis.client.ui.ImageIcons.drawIfExists(sl.icon, icx, icy, 13, Theme.accent())) {
			Render2D.circle(icx, icy, 2.5F, Theme.accent());
		}
		Render2D.text(sl.header, sl.x + 22, sl.y + 5, Theme.TEXT);
		String c = on + " / " + sl.count + " on";
		float tw = Render2D.width(sl.header);
		Render2D.textScaled(c, sl.x + 28 + tw, sl.y + 6.5F, 0.72F, Theme.TEXT_FAINT);
		Render2D.rect(sl.x + 36 + tw + Render2D.width(c) * 0.72F, sl.y + 9, sl.w - (36 + tw + Render2D.width(c) * 0.72F), 1, Theme.BORDER);
	}

	private void drawCard(Module m, float x, float y, float w, boolean hover, int mx, int my) {
		float h = anim("hover" + m.getName(), 0.3F).update(hover ? 1 : 0);
		float on = anim(m, 0.22F).update(m.isToggled() ? 1 : 0);

		int bg = Render2D.lerpColor(Theme.CARD, Theme.CARD_HOVER, h);
		if (on > 0.01F) bg = Render2D.lerpColor(bg, Theme.CARD_ON, on);
		Render2D.roundedGradientH(x, y, w, CARD_H, 6, Render2D.lerpColor(Theme.BORDER, Theme.gradientStart(), on * 0.8F),
				Render2D.lerpColor(Theme.BORDER, Theme.gradientEnd(), on * 0.8F));
		Render2D.roundedRect(x + 1, y + 1, w - 2, CARD_H - 2, 5, bg);
		if (on > 0.01F) {
			Render2D.gradientH(x + 1, y + 1, (w - 2) * 0.6F, CARD_H - 2, Render2D.alpha(Theme.accent(), 0.10F * on), 0x00000000);
		}

		// icon tile, lit with the accent when the module is on
		int tile = Render2D.lerpColor(0xFF20232C, Theme.accent(), on * 0.9F);
		Render2D.roundedRect(x + 7, y + 8, 26, 26, 6, tile);
		borealis.client.ui.ModuleIcons.draw(m, x + 20, y + 21, 15,
				Render2D.lerpColor(0xFFB8BCC8, 0xFFFFFFFF, on), tile);

		Render2D.text(Render2D.trim(m.getName(), w - 80, 1), x + 39, y + 9, Theme.TEXT);
		if (m.getKey() > 0) {
			String k = Keyboard.getKeyName(m.getKey());
			float kx = x + 42 + Render2D.width(m.getName());
			float kw = Render2D.width(k) * 0.7F + 6;
			Render2D.roundedRect(kx, y + 8.5F, kw, 9, 3, Theme.FIELD);
			Render2D.textScaled(k, kx + 3, y + 10.5F, 0.7F, Theme.TEXT_DIM);
		}
		Render2D.textScaled(Render2D.trim(m.getDescription(), w - 82, 0.72F), x + 39, y + 23, 0.72F, Theme.TEXT_DIM);

		drawSwitch(x + w - 32, y + 9, on);

		if (hasSettings(m)) {
			boolean dh = inside(mx, my, x + w - 28, y + 25, 18, 10);
			int dc = dh ? Theme.accent() : Theme.TEXT_FAINT;
			for (int d = 0; d < 3; d++) Render2D.circle(x + w - 24 + d * 5, y + 30, 1.3F, dc);
		}
	}

	private static void drawSwitch(float x, float y, float on) {
		Render2D.roundedGradientH(x, y, 22, 12, 6, Render2D.lerpColor(Theme.SWITCH_OFF, Theme.gradientStart(), on),
				Render2D.lerpColor(Theme.SWITCH_OFF, Theme.gradientEnd(), on));
		Render2D.circle(x + 6 + 10 * on, y + 6, 4.5F, 0xFFFFFFFF);
	}

	private static final float BACK_H = 16, MOD_CARD_H = 40;

	private float drawSettings(Module m, float x, float y, float w, int mx, int my, float clipTop, float clipBottom) {
		float startY = y;
		boolean mouseInView = my >= clipTop && my <= clipBottom;

		if (page == null) {
			// "< Back" pill, then a card with the module, what it does and its switch
			if (y + BACK_H >= clipTop && y <= clipBottom) {
				boolean bh = mouseInView && inside(mx, my, x, y, 52, BACK_H);
				Render2D.roundedRect(x, y, 52, BACK_H, BACK_H / 2, bh ? Theme.CARD_HOVER : Theme.FIELD);
				chevronLeft(x + 13, y + 8, bh ? Theme.TEXT : Theme.TEXT_DIM);
				Render2D.textScaled("Back", x + 21, y + 4.5F, 0.8F, bh ? Theme.TEXT : Theme.TEXT_DIM);
			}
			y += BACK_H + 6;
			if (y + MOD_CARD_H >= clipTop && y <= clipBottom) {
				boolean ch = mouseInView && inside(mx, my, x, y, w, MOD_CARD_H);
				Render2D.roundedRect(x, y, w, MOD_CARD_H, 7, Theme.BORDER);
				Render2D.roundedRect(x + 1, y + 1, w - 2, MOD_CARD_H - 2, 6, ch ? Theme.CARD_HOVER : Theme.CARD);
				Render2D.textBig(m.getName(), x + 11, y + 8, 1.15F, Theme.TEXT);
				Render2D.textScaled(Render2D.trim(m.getDescription(), w - 70, 0.75F), x + 11, y + 25, 0.75F, Theme.TEXT_DIM);
				drawSwitch(x + w - 34, y + 14, anim("on" + m.getName(), 0.22F).update(m.isToggled() ? 1 : 0));
			}
			y += MOD_CARD_H + 8;
		}

		final float RH = rowH();
		final float off = (RH - ROW_H) / 2; // controls sit in the middle of a taller row
		// all the settings sit on one card
		float total = settingsHeight(m);
		float top = Math.max(y - 4, clipTop - 14), bottom = Math.min(y + total, clipBottom + 4);
		if (bottom > top) {
			Render2D.roundedRect(x - 2, top, w + 4, bottom - top, 7, Theme.BORDER);
			Render2D.roundedRect(x - 1, top + 1, w + 2, bottom - top - 2, 6, Theme.CARD);
		}

		// keybind row (the menu key lives on the Menu page)
		boolean keyRow = m != guiModule() || !"theme".equals(page);
		if (keyRow && rowVisible(y, RH, clipTop, clipBottom)) {
			row(x, y, w, RH, mouseInView && inside(mx, my, x, y, w, RH - 4));
			rowLabel("Keybind", m == guiModule() ? "Opens and closes this menu" : "Key that turns " + m.getName() + " on and off", x, y, w - 90);
			y += off;
			int bound = m == guiModule() ? Borealis.menuKey() : m.getKey(); // ClickGUI's key is the menu key
			String key = listeningForKey ? "Press a key..." : bound > 0 ? Keyboard.getKeyName(bound) : "None";
			float kw = Render2D.width(key) + 14;
			Render2D.roundedRect(x + w - kw - 8, y + 4, kw, 14, 7, listeningForKey ? Theme.accent() : Theme.FIELD);
			Render2D.text(key, x + w - kw - 1, y + 7, listeningForKey ? 0xFFFFFFFF : Theme.TEXT_DIM);
			y -= off;
		}
		if (keyRow) y += RH;

		// Theme: pick colours on a colour wheel
		if (m == guiModule() && !"menu".equals(page)) {
			// parts above the content area are hidden under the header, which is repainted later;
			// nothing may go past the panel's own edges
			if (y + WHEEL_H >= clipTop && y <= clipBottom) drawWheelRow(x, y, w, mx, my, mouseInView, clipTop - TOPBAR_H - PAD + 1, clipBottom + 6);
			y += WHEEL_H;
		}

		// show-in-HUD row
		if (!m.getName().equals("ClickGUI") && !m.getName().equals("HUD")) {
			if (rowVisible(y, RH, clipTop, clipBottom)) {
				row(x, y, w, RH, mouseInView && inside(mx, my, x, y, w, RH - 4));
				rowLabel("Show in module list", "Lists " + m.getName() + " on your HUD while it's on", x, y, w - 60);
				drawSwitch(x + w - 30, y + 5 + off, anim("vis" + m.getName(), 0.22F).update(m.visible ? 1 : 0));
			}
			y += RH;
		}

		for (Object entry : layout(m)) {
			if (entry instanceof String) { // section header
				if (y + HEAD_H >= clipTop && y + HEAD_H <= clipBottom + 1) {
					String h = ((String) entry).toUpperCase();
					Render2D.textScaled(h, x + 4, y + 7, 0.68F, Theme.TEXT_FAINT);
					float hw = Render2D.widthF(h) * 0.68F;
					Render2D.rect(x + 10 + hw, y + 10, w - 14 - hw, 1, Theme.BORDER);
				}
				y += HEAD_H;
				continue;
			}
			Setting s = (Setting) entry;
			{
				if (!rowVisible(y, RH, clipTop, clipBottom)) {
					y += RH;
					continue;
				}
				boolean hover = mouseInView && inside(mx, my, x, y, w, RH - 4);
				if (hover) hoverSetting = s;
				row(x, y, w, RH, hover);
				rowLabel(label(s), describe(s), x, y, w - (s.isSlider() ? 170 : s.isCombo() ? 120 : 90));
				final float rowY = y;
				y += off;
				String btn = buttonLabel(s);
				if (btn != null) { // a one-shot action, shown as a button
					float bw = Render2D.width(btn) + 18, bx = x + w - bw - 8;
					boolean bh = hover && mx >= bx;
					if (bh) Render2D.accentRect(bx, y + 4, bw, 14, 7);
					else Render2D.roundedRect(bx, y + 4, bw, 14, 7, Theme.FIELD);
					Render2D.text(btn, bx + 9, y + 7, bh ? 0xFFFFFFFF : Theme.TEXT);
				} else if (s.isCheck()) {
					drawSwitch(x + w - 30, y + 5, anim(s, 0.22F).update(s.getValBoolean() ? 1 : 0));
				} else if (s.isSlider()) {
					drawSlider(s, x + w - 150, y, 110);
				} else if (s.isBind()) {
					boolean wait = s == listeningBind;
					String k = wait ? "Press a key..." : Setting.keyName(s.getKey());
					float kw = Render2D.width(k) + 14;
					Render2D.roundedRect(x + w - kw - 8, y + 4, kw, 14, 7, wait ? Theme.accent() : hover ? Theme.CARD_HOVER : Theme.FIELD);
					Render2D.text(k, x + w - kw - 1, y + 7, wait ? 0xFFFFFFFF : Theme.accent());
				} else if (s.isColor()) { // swatch (animated live) + its animation; click opens the colour wheel
					String an = s.getAnim();
					float sx = x + w - 30;
					Render2D.roundedRect(sx - 1, y + 3, 24, 16, 6, hover ? 0xA0FFFFFF : 0x50FFFFFF);
					if (an.equals("Gradient")) Render2D.roundedGradientH(sx, y + 4, 22, 14, 5, s.color(0L), s.color(-1500L));
					else Render2D.roundedRect(sx, y + 4, 22, 14, 5, s.color());
					if (!an.equals("Static")) Render2D.textScaled(an, sx - Render2D.widthF(an) * 0.7F - 6, y + 8, 0.7F, Theme.TEXT_DIM);
				} else if (s.isCombo()) {
					String v = s.getValString();
					float vw = comboW(s);
					float vx = x + w - vw - 8;
					boolean open = openCombo == s;
					Render2D.roundedRect(vx, y + 3, vw, 16, 5, open ? Theme.accent() : Theme.BORDER);
					Render2D.roundedRect(vx + 1, y + 4, vw - 2, 14, 4, hover ? Theme.CARD_HOVER : Theme.FIELD);
					Render2D.textScaled(Render2D.trim(v, vw - 24, 0.85F), vx + 8, y + 7.5F, 0.85F, Theme.TEXT);
					chevron(vx + vw - 10, y + 10, open, Theme.TEXT_DIM);
					if (open) {
						comboX = vx;
						comboY = y + 20;
						comboW = vw;
					}
				}
				y = rowY + RH;
			}
		}
		return y - startY;
	}

	// ---- settings grouped into sections ------------------------------------------------------

	private static final float HEAD_H = 18;
	private static final java.util.Set<String> GENERIC_WORDS = new java.util.HashSet<String>(java.util.Arrays.asList(
			"only", "show", "skip", "use", "don't", "dont", "no", "stop", "keep", "open", "walk", "pick", "select", "new",
			"players", "weapon", "hit", "count", "tell", "alert", "auto", "min", "smooth", "custom-", "edit", "reset"));
	private final Map<Object, List<Object>> layouts = new HashMap<Object, List<Object>>();

	/** Settings on the Theme page (the rest of ClickGUI's are on the Menu page). */
	private static boolean themeSetting(Setting s) {
		borealis.client.module.render.ClickGUI g = gui();
		return g != null && (s == g.menuTheme || s == g.background || s == g.matchTheme || s == g.smoothFont
				|| s == g.titleScreen || s == g.gradientSpeed);
	}

	/** Buttons that have their own GENERAL page now (Configs, Keybinds). */
	private static boolean pageOwned(Setting s) {
		borealis.client.module.render.ClickGUI g = gui();
		return g != null && (s == g.keybinds || s == g.profilesButton || s == g.downloadBackup || s == g.loadBackup);
	}

	private static String firstWord(String name) {
		int sp = name.indexOf(' ');
		return (sp < 0 ? name : name.substring(0, sp)).toLowerCase();
	}

	/** Which section a setting goes in: "Gentle: speed" -> Gentle, "Minimap size" -> Minimap, else by type. */
	private static String groupOf(Setting s, Map<String, Integer> words) {
		String n = s.getName();
		int colon = n.indexOf(':');
		if (colon > 0) return n.substring(0, colon).trim();
		String fw = firstWord(n);
		Integer c = words.get(fw);
		if (c != null && c >= 2 && !GENERIC_WORDS.contains(fw)) return Character.toUpperCase(fw.charAt(0)) + fw.substring(1);
		return s.isCombo() || s.isBind() || s.isColor() ? "\u0000Options" : s.isCheck() ? "\u0001Toggles" : "\u0002Values";
	}

	/** Settings label inside its section ("Gentle: speed" shows as "Speed" under GENTLE). */
	private static String label(Setting s) {
		String n = s.getName();
		int colon = n.indexOf(':');
		if (colon > 0 && colon < n.length() - 1) {
			String rest = n.substring(colon + 1).trim();
			return rest.isEmpty() ? n : Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
		}
		return n;
	}

	/** Section headers (String) and settings (Setting) in display order for a module. */
	private List<Object> layout(Module m) {
		Object cacheKey = m == guiModule() ? (Object) ("gui:" + page) : m;
		List<Object> cached = layouts.get(cacheKey);
		if (cached != null) return cached;
		List<Setting> settings = Borealis.instance.settingsManager.getSettingsByMod(m);
		if (settings != null && m == guiModule()) { // the colour wheel sets these
			settings = new ArrayList<Setting>(settings);
			settings.removeIf(ClickGui::wheelOwned);
			if ("theme".equals(page)) settings.removeIf(st -> !themeSetting(st));
			else if ("menu".equals(page)) settings.removeIf(st -> themeSetting(st) || pageOwned(st));
		}
		List<Object> rows = new ArrayList<Object>();
		if (settings == null || settings.isEmpty()) {
			layouts.put(cacheKey, rows);
			return rows;
		}
		Map<String, Integer> words = new HashMap<String, Integer>();
		for (Setting s : settings) {
			if (s.getName().indexOf(':') > 0) continue;
			String fw = firstWord(s.getName());
			Integer c = words.get(fw);
			words.put(fw, c == null ? 1 : c + 1);
		}
		// type groups first (Options, Toggles, Values), then named groups in the order they appear
		java.util.LinkedHashMap<String, List<Setting>> groups = new java.util.LinkedHashMap<String, List<Setting>>();
		for (String t : new String[] { "\u0000Options", "\u0001Toggles", "\u0002Values" }) groups.put(t, new ArrayList<Setting>());
		for (Setting s : settings) {
			String g = groupOf(s, words);
			List<Setting> l = groups.get(g);
			if (l == null) {
				l = new ArrayList<Setting>();
				groups.put(g, l);
			}
			l.add(s);
		}
		int nonEmpty = 0;
		for (List<Setting> l : groups.values()) if (!l.isEmpty()) nonEmpty++;
		for (Map.Entry<String, List<Setting>> e : groups.entrySet()) {
			if (e.getValue().isEmpty()) continue;
			if (nonEmpty > 1) {
				String name = e.getKey();
				rows.add(name.charAt(0) < 3 ? name.substring(1) : name);
			}
			rows.addAll(e.getValue());
		}
		layouts.put(cacheKey, rows);
		return rows;
	}

	private static boolean rowVisible(float y, float clipTop, float clipBottom) {
		return y + ROW_H - 4 >= clipTop && y + ROW_H - 4 <= clipBottom + 1;
	}

	private void row(float x, float y, float w, boolean hover) {
		Render2D.roundedRect(x, y, w, ROW_H - 4, 5, hover ? Theme.CARD_HOVER : Theme.CARD);
	}

	/** A settings row on the settings card: only a soft highlight under the mouse. */
	private void row(float x, float y, float w, float h, boolean hover) {
		if (hover) Render2D.roundedRect(x + 2, y, w - 4, h - 4, 5, Render2D.alpha(Theme.CARD_HOVER, 0.9F));
	}

	private static boolean rowVisible(float y, float h, float clipTop, float clipBottom) {
		return y + h - 4 >= clipTop && y + h - 4 <= clipBottom + 1;
	}

	private static boolean descriptions() {
		return gui() == null || gui().settingDescriptions.getValBoolean();
	}

	/** Settings rows are taller with a description line under the name. */
	private static float rowH() {
		return descriptions() ? 34 : ROW_H;
	}

	/** Name, and (with Setting descriptions on) what it does underneath. */
	private static void rowLabel(String name, String desc, float x, float y, float maxW) {
		if (!descriptions() || desc == null || desc.isEmpty()) {
			Render2D.text(Render2D.trim(name, maxW, 1), x + 9, y + 7, Theme.TEXT);
			return;
		}
		Render2D.text(Render2D.trim(name, maxW, 1), x + 9, y + 4, Theme.TEXT);
		Render2D.textScaled(Render2D.trim(desc, maxW, 0.68F), x + 9, y + 16.5F, 0.68F, Theme.TEXT_FAINT);
	}

	/** What a setting does: its help text, or a line made from the setting itself. */
	private static String describe(Setting s) {
		String about = borealis.client.settings.SettingHelp.about(s);
		if (about != null) return about;
		String l = label(s);
		String lc = l.isEmpty() ? l : Character.toLowerCase(l.charAt(0)) + l.substring(1);
		if (s.isBind()) return "Key for " + lc;
		if (s.isColor()) return "Click to pick the colour (static, gradient, pulse or rainbow)";
		if (s.isCheck()) return "When on: " + lc;
		if (s.isSlider()) return "Anywhere from " + num(s.getMin()) + " to " + num(s.getMax());
		if (s.isCombo()) {
			StringBuilder sb = new StringBuilder("Pick one: ");
			List<String> o = s.getOptions();
			for (int i = 0; i < o.size(); i++) sb.append(i > 0 ? ", " : "").append(o.get(i));
			return sb.toString();
		}
		return "";
	}

	private static String num(double v) {
		if (v == Math.rint(v)) return String.valueOf((long) v);
		return net.lax1dude.eaglercraft.HString.format("%.2f", v);
	}

	/** Height of everything on a module's settings card (matches drawSettings). */
	private float settingsHeight(Module m) {
		float RH = rowH(), h = 0;
		if (m != guiModule() || !"theme".equals(page)) h += RH;
		if (m == guiModule() && !"menu".equals(page)) h += WHEEL_H;
		if (!m.getName().equals("ClickGUI") && !m.getName().equals("HUD")) h += RH;
		for (Object e : layout(m)) h += e instanceof String ? HEAD_H : RH;
		return h;
	}

	// ---- dropdowns (mode settings) ---------------------------------------------------------------

	private Setting openCombo;
	private float comboX, comboY, comboW;
	private static final float COMBO_ROW = 14;

	private static float comboW(Setting s) {
		float m = 60;
		for (String o : s.getOptions()) m = Math.max(m, Render2D.width(o) * 0.85F + 28);
		return Math.min(130, m);
	}

	/** Where the open list goes: below the box, or above it if it would leave the panel. */
	private float comboTop() {
		float h = openCombo.getOptions().size() * COMBO_ROW + 6;
		return comboY + h > py + PANEL_H - 6 ? comboY - 23 - h : comboY;
	}

	private void drawComboList(int mx, int my) {
		if (openCombo == null || settingsFor == null) return;
		List<String> o = openCombo.getOptions();
		float h = o.size() * COMBO_ROW + 6, ty = comboTop();
		Render2D.shadow(comboX, ty, comboW, h, 5, 60);
		Render2D.roundedRect(comboX, ty, comboW, h, 5, Theme.BORDER);
		Render2D.roundedRect(comboX + 1, ty + 1, comboW - 2, h - 2, 4, Theme.SIDEBAR);
		float ry = ty + 3;
		for (String v : o) {
			boolean cur = v.equals(openCombo.getValString());
			boolean hov = inside(mx, my, comboX + 2, ry, comboW - 4, COMBO_ROW);
			if (hov) Render2D.roundedRect(comboX + 2, ry, comboW - 4, COMBO_ROW, 3, Theme.CARD_HOVER);
			Render2D.textScaled(Render2D.trim(v, comboW - 14, 0.8F), comboX + 7, ry + 3.5F, 0.8F, cur ? Theme.accent() : hov ? Theme.TEXT : Theme.TEXT_DIM);
			ry += COMBO_ROW;
		}
	}

	/** True if the click was on the open list (or closed it by landing on its own box). */
	private boolean clickComboList(int mx, int my) {
		if (openCombo == null) return false;
		Setting s = openCombo;
		List<String> o = s.getOptions();
		float h = o.size() * COMBO_ROW + 6, ty = comboTop();
		if (inside(mx, my, comboX, ty, comboW, h)) {
			int i = (int) ((my - ty - 3) / COMBO_ROW);
			if (i >= 0 && i < o.size()) s.setValString(o.get(i));
			openCombo = null;
			layouts.clear();
			return true;
		}
		openCombo = null;
		return inside(mx, my, comboX, comboY - 17, comboW, 16); // its own box: just close
	}

	/** Slider position 0..1 for a value (money sliders use a log scale so 1k and 100m are both easy to hit). */
	private static double sliderT(Setting s, double v) {
		double min = s.getMin(), max = s.getMax();
		if (s.isMoney()) return Math.log10(1 + Math.max(0, v - min)) / Math.log10(1 + max - min);
		return (v - min) / (max - min);
	}

	private static double sliderV(Setting s, double t) {
		double min = s.getMin(), max = s.getMax();
		if (s.isMoney()) {
			double v = min + Math.pow(10, t * Math.log10(1 + max - min)) - 1;
			double mag = Math.pow(10, Math.max(0, Math.floor(Math.log10(Math.max(1, v))) - 1)); // round to 2 digits
			return Math.round(v / mag) * mag;
		}
		return min + (max - min) * t;
	}

	private static String valueText(Setting s) {
		double v = s.getValDouble();
		if (s.isMoney()) return v <= 0 ? "none" : borealis.client.util.GuiUtil.formatAmount(v);
		return s.onlyInt() ? String.valueOf((int) v) : String.valueOf(Math.round(v * 100) / 100.0D);
	}

	private void drawSlider(Setting s, float x, float y, float w) {
		float t = (float) sliderT(s, s.getValDouble());
		float shown = anim(s, 0.35F).update(t);
		float ty = y + 10;
		Render2D.roundedRect(x, ty, w, 3, 1.5F, Theme.SWITCH_OFF);
		Render2D.roundedGradientH(x, ty, w * shown, 3, 1.5F, Theme.gradientStart(), Theme.gradientEnd());
		Render2D.circle(x + w * shown, ty + 1.5F, 4.0F, 0xFFFFFFFF);
		// the value is a little box you can click and type into
		float bx = x + w + 6, bw = 34;
		boolean editing = typing == s;
		Render2D.roundedRect(bx, y + 4, bw, 14, 4, editing ? Theme.accent() : Theme.BORDER);
		Render2D.roundedRect(bx + 1, y + 5, bw - 2, 12, 3, Theme.FIELD);
		String val;
		int col;
		if (editing) {
			boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
			val = typed + (caret ? "_" : "");
			col = Theme.TEXT;
		} else {
			val = valueText(s);
			col = Theme.TEXT_DIM;
		}
		float sc = Math.min(0.8F, (bw - 6) / Math.max(1, Render2D.widthF(val)));
		Render2D.textScaled(val, bx + bw / 2 - Render2D.widthF(val) * sc / 2, y + 7.5F, sc, col);
	}

	/** Applies what was typed into a slider box (1k, 2.5m, 0.5 ...). */
	private void commitTyping() {
		if (typing == null) return;
		String t = typed.trim().replace(",", "").replace("$", "");
		if (!t.isEmpty()) {
			try {
				double v = borealis.client.util.GuiUtil.parseAmount(t);
				v = Math.max(typing.getMin(), Math.min(typing.getMax(), v));
				typing.setValDouble(typing.onlyInt() ? Math.round(v) : Math.round(v * 100) / 100.0D);
			} catch (RuntimeException ignored) {
				// not a number: keep the old value
			}
		}
		typing = null;
		typed = "";
	}

	private void updateSlider(int mx) {
		if (draggingSlider == null) return;
		if (!Mouse.isButtonDown(0)) {
			draggingSlider = null;
			return;
		}
		Setting s = draggingSlider;
		double t = Math.max(0, Math.min(1, (mx - sliderX) / sliderW));
		double v = sliderV(s, t);
		v = s.onlyInt() ? Math.round(v) : Math.round(v * 100) / 100.0D;
		s.setValDouble(Math.max(s.getMin(), Math.min(s.getMax(), v)));
	}

	// ==========================================================================
	// input
	// ==========================================================================

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		// the click that opened the menu (e.g. "Client Mods" on the home screen) must not
		// also land on the module card under the cursor
		if (System.currentTimeMillis() - openedAt < 200) return;
		computeFit();
		mx = (int) (mx / fit);
		my = (int) (my / fit);
		commitTyping(); // clicking anywhere applies a typed value
		if (listeningBind != null && button >= 2) { // middle / side mouse button: that's the hotkey
			listeningBind.setKey(Setting.mouseCode(button));
			listeningBind = null;
			return;
		}
		bindBeforeClick = listeningBind;
		listeningBind = null; // any other click stops listening (clicking the same row again too)
		if (keyFor != null && button >= 2) { // a mouse button as a config hotkey
			Borealis.instance.config.setHotkey(keyFor, Setting.mouseCode(button));
			keyFor = null;
			return;
		}
		if (clickComboList(mx, my)) return;
		if (button == 0 && clickQuickConfig(mx, my)) return;
		{ // "Edit HUD" button
			if (button == 0 && inside(mx, my, hudX(), py + 9, HUD_BTN_W, 16)) {
				if (mc.world != null) mc.displayGuiScreen(new borealis.client.ui.GuiHudEditor());
				return; // the HUD editor needs a world to show the HUD in
			}
		}
		// sidebar header drag
		if (button == 0 && inside(mx, my, px, py, SIDEBAR_W, 40)) {
			draggingPanel = true;
			dragDX = mx - px;
			dragDY = my - py;
			return;
		}

		// categories
		Category[] cats = Category.values();
		for (int i = 0; i < cats.length; i++) {
			if (inside(mx, my, px + 6, catY(i), SIDEBAR_W - 12, SIDE_ROW_H)) {
				selected = cats[i];
				settingsFor = null;
				page = null;
				search = "";
				listeningForKey = false;
				scrollTarget = 0;
				return;
			}
		}
		// GENERAL
		for (int i = 0; i < GENERAL.length; i++) {
			if (!inside(mx, my, px + 6, generalY(i), SIDEBAR_W - 12, SIDE_ROW_H)) continue;
			if (i == 3) mc.displayGuiScreen(new borealis.client.ui.GuiFriends(this));
			else if (i == 4) mc.displayGuiScreen(new borealis.client.ui.GuiKeybinds(this));
			else if (i == 2 || guiModule() != null) openPage(GENERAL[i].toLowerCase());
			return;
		}


		float cx = px + SIDEBAR_W + 1 + PAD, cyTop = py + TOPBAR_H + PAD;
		float cw = PANEL_W - SIDEBAR_W - 1 - PAD * 2;
		float clipBottom = py + PANEL_H - 6;

		if (my < cyTop || my > clipBottom || mx < cx || mx > cx + cw) return;

		float yy = cyTop - scroll.get();
		if ("configs".equals(page)) {
			clickConfigs(cx, yy, cw, mx, my, button);
		} else if (settingsFor != null) {
			clickSettings(settingsFor, cx, yy, cw, mx, my, button);
		} else {
			clickGrid(cx, yy, cw, mx, my, button);
		}
	}

	private void clickGrid(float x, float y, float w, int mx, int my, int button) {
		for (Slot sl : gridSlots(x, y, w)) {
			if (!inside(mx, my, sl.x, sl.y, sl.w, sl.h)) continue;
			if (sl.tab != null) {
				section = sl.tab;
				scrollTarget = 0;
				return;
			}
			if (sl.m == null) return; // a section title
			Module m = sl.m;
			boolean dots = hasSettings(m) && inside(mx, my, sl.x + sl.w - 28, sl.y + 25, 18, 10);
			if (button == 1 || button == 2 || dots) {
				settingsFor = m;
				page = null;
				scrollTarget = 0;
				scroll.set(0);
			} else if (button == 0) {
				m.toggle();
			}
			return;
		}
	}

	private void clickSettings(Module m, float x, float y, float w, int mx, int my, int button) {
		if (page == null) {
			if (inside(mx, my, x, y, 52, BACK_H)) {
				closeSettings();
				return;
			}
			y += BACK_H + 6;
			if (inside(mx, my, x, y, w, MOD_CARD_H)) {
				if (button == 0) m.toggle();
				return;
			}
			y += MOD_CARD_H + 8;
		}
		final float RH = rowH();
		boolean keyRow = m != guiModule() || !"theme".equals(page);
		if (keyRow && inside(mx, my, x, y, w, RH - 4)) {
			listeningForKey = !listeningForKey;
			return;
		}
		if (keyRow) y += RH;
		if (m == guiModule() && !"menu".equals(page)) { // colour wheel
			if (clickWheelRow(x, y, w, mx, my)) return;
			y += WHEEL_H;
		}
		if (!m.getName().equals("ClickGUI") && !m.getName().equals("HUD")) {
			if (inside(mx, my, x, y, w, RH - 4)) {
				m.visible = !m.visible;
				return;
			}
			y += RH;
		}
		for (Object entry : layout(m)) {
			if (entry instanceof String) {
				y += HEAD_H;
				continue;
			}
			Setting s = (Setting) entry;
			if (inside(mx, my, x, y, w, RH - 4)) {
				if (guiModule() != null && s == gui().keybinds) { // open the keybind editor right here
					mc.displayGuiScreen(new borealis.client.ui.GuiKeybinds(this));
				} else if (s.isColor()) {
					mc.displayGuiScreen(new borealis.client.ui.GuiColorPicker(this, s));
				} else if (buttonLabel(s) != null) {
					s.setValBoolean(true); // Borealis runs it on the next tick
				} else if (s.isCheck()) {
					s.setValBoolean(!s.getValBoolean());
				} else if (s.isSlider() && mx >= x + w - 150 + 110 + 4) { // the value box: type a value
					typing = s;
					typed = "";
				} else if (s.isSlider()) {
					sliderX = x + w - 150;
					sliderW = 110;
					draggingSlider = s;
					updateSlider(mx);
				} else if (s.isBind()) {
					if (button == 1) s.setKey(0); // right-click clears it
					else if (bindBeforeClick != s) listeningBind = s;
				} else if (s.isCombo()) {
					if (button == 1) { // right-click: back one
						List<String> opts = s.getOptions();
						int idx = opts.indexOf(s.getValString());
						s.setValString(opts.get((idx - 1 + opts.size()) % opts.size()));
					} else {
						openCombo = openCombo == s ? null : s; // open its list
					}
				}
				return;
			}
			y += RH;
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		draggingSlider = null;
		wheelDrag = 0;
		draggingPanel = false;
		super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			scrollTarget += wheel > 0 ? -30 : 30;
			openCombo = null;
		}
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (keyFor != null) { // a config's hotkey
			if (key == KEY_BACK || key == KEY_DELETE) Borealis.instance.config.setHotkey(keyFor, 0);
			else if (key != KEY_ESCAPE && key > 0) Borealis.instance.config.setHotkey(keyFor, key);
			keyFor = null;
			return;
		}
		if (nameFocus) { // naming a new config
			if (key == KEY_ESCAPE) nameFocus = false;
			else if (key == 28 || key == 156) saveNewConfig();
			else if (key == KEY_BACK) {
				if (!newName.isEmpty()) newName = newName.substring(0, newName.length() - 1);
			} else if (newName.length() < 20 && (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == ' ')) {
				newName += c == ' ' ? '-' : Character.toLowerCase(c);
			}
			return;
		}
		if (openCombo != null && key == KEY_ESCAPE) {
			openCombo = null;
			return;
		}
		if (qcOpen && key == KEY_ESCAPE) {
			qcOpen = false;
			return;
		}
		if (typing != null) {
			if (key == KEY_ESCAPE) {
				typing = null;
				typed = "";
			} else if (key == 28 || key == 156) { // Enter
				commitTyping();
			} else if (key == KEY_BACK) {
				if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
			} else if (typed.length() < 12 && (Character.isDigit(c) || ".,kKmMbBtT$".indexOf(c) >= 0)) {
				typed += c;
			}
			return;
		}
		if (listeningBind != null) {
			if (key == KEY_BACK || key == KEY_DELETE) listeningBind.setKey(0);
			else if (key != KEY_ESCAPE && key > 0) listeningBind.setKey(key);
			listeningBind = null;
			return;
		}
		if (listeningForKey && settingsFor != null) {
			if (settingsFor == guiModule()) { // the menu key
				if (key != KEY_ESCAPE && key != KEY_BACK && key != KEY_DELETE) Borealis.setClientKey("menu", key);
			} else if (key == KEY_BACK || key == KEY_DELETE) settingsFor.setKey(0);
			else if (key != KEY_ESCAPE) settingsFor.setKey(key);
			listeningForKey = false;
			return;
		}
		if (key == KEY_ESCAPE) {
			if (settingsFor != null || page != null) {
				closeSettings();
			} else if (!search.isEmpty()) {
				search = "";
			} else {
				mc.displayGuiScreen(null);
			}
			return;
		}
		if (key == Borealis.menuKey()) {
			mc.displayGuiScreen(null);
			return;
		}
		if (key == KEY_BACK) {
			if (!search.isEmpty()) search = search.substring(0, search.length() - 1);
			return;
		}
		if (ChatAllowedCharacters.isAllowedCharacter(c) && search.length() < 24 && (c != ' ' || !search.isEmpty())) {
			search += c;
			settingsFor = null;
			page = null;
			scrollTarget = 0;
		}
	}

	// ==========================================================================
	// helpers
	// ==========================================================================

	private void closeSettings() {
		openCombo = null;
		settingsFor = null;
		page = null;
		listeningForKey = false;
		scrollTarget = 0;
		scroll.set(0);
	}

	private List<Module> visibleModules() {
		List<Module> out = new ArrayList<Module>();
		String q = search.toLowerCase();
		for (Module m : Borealis.instance.moduleManager.getMenuModules()) {
			if (q.isEmpty() ? m.getCategory() == selected
					: m.getName().toLowerCase().contains(q) || m.getDescription().toLowerCase().contains(q)) {
				out.add(m);
			}
		}
		return out;
	}

	private static boolean hasSettings(Module m) {
		return true; // every module has at least a keybind page
	}

	private static int enabledCount(Category c) {
		int n = 0;
		for (Module m : Borealis.instance.moduleManager.getModulesInCategory(c)) {
			if (m.isToggled()) n++;
		}
		return n;
	}

	private Anim anim(Object key, float speed) {
		Anim a = anims.get(key);
		if (a == null) {
			a = new Anim(0, speed);
			anims.put(key, a);
		}
		return a;
	}

	private static boolean inside(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	private static String pretty(Category c) {
		return c.getDisplayName();
	}

	private static String categoryLetter(Category c) {
		switch (c) {
		case COMBAT: return "C";
		case MOVEMENT: return "M";
		case PLAYER: return "P";
		case RENDER: return "R";
		case BAGEL: return "B";
		default: return "X";
		}
	}

	// ---- colour wheel (Client settings) ----------------------------------------------

	private static final float WHEEL_H = 104, WHEEL_R = 40;
	/** Which colour the wheel edits: false = accent, true = the gradient's second colour. */
	private boolean wheelGradient;
	/** 0 = not dragging, 1 = the wheel, 2 = the brightness bar. */
	private int wheelDrag;
	private float wheelCX, wheelCY, barX, barY, barH;
	/** Hue / saturation / brightness being edited (kept so hue survives grey and black). */
	private float wh, ws, wv = 1;
	private int lastWheelColor = 0;

	private static borealis.client.module.render.ClickGUI gui() {
		return borealis.client.module.render.ClickGUI.INSTANCE;
	}

	private static boolean wheelOwned(Setting s) {
		borealis.client.module.render.ClickGUI g = gui();
		return g != null && (s == g.accent || s == g.gradientColour || s == g.accentGradient || s == g.gradientAnimated
				|| (s == g.gradientSpeed && !(g.accentGradient.getValBoolean() && g.gradientAnimated.getValBoolean()))
				|| s == g.customRed || s == g.customGreen
				|| s == g.customBlue || s == g.gradRed || s == g.gradGreen || s == g.gradBlue);
	}

	/** Label for settings that are really buttons, or null. */
	private static String buttonLabel(Setting s) {
		borealis.client.module.render.ClickGUI g = gui();
		if (g == null) return null;
		if (s == g.keybinds) return "Edit";
		if (s == g.profilesButton) return "Open";
		if (s == g.downloadBackup) return "Download";
		if (s == g.loadBackup) return "Load";
		return null;
	}

	private boolean editingGradient() {
		return wheelGradient && gui() != null && gui().accentGradient.getValBoolean();
	}

	private Setting wheelMode() {
		return editingGradient() ? gui().gradientColour : gui().accent;
	}

	/** The colour the wheel is editing, as it looks now. */
	private int wheelColor() {
		if (editingGradient()) return Theme.accent2();
		String n = gui().accent.getValString();
		return n.equals("Rainbow") ? borealis.client.util.RenderUtil.rainbow(0L) : Theme.colorOf(n);
	}

	private boolean wheelRainbow() {
		return wheelMode().getValString().equals("Rainbow");
	}

	private void setWheelColor(int c) {
		borealis.client.module.render.ClickGUI g = gui();
		wheelMode().setValString("Custom");
		int r = (c >> 16) & 255, gr = (c >> 8) & 255, b = c & 255;
		if (editingGradient()) {
			g.gradRed.setValDouble(r);
			g.gradGreen.setValDouble(gr);
			g.gradBlue.setValDouble(b);
		} else {
			g.customRed.setValDouble(r);
			g.customGreen.setValDouble(gr);
			g.customBlue.setValDouble(b);
		}
		lastWheelColor = c;
	}

	private void drawWheelRow(float x, float y, float w, int mx, int my, boolean mouseInView, float lo, float hi) {
		if (gui() == null) return;
		wLo = lo;
		wHi = hi;
		float cTop = Math.max(y, lo), cBot = Math.min(y + WHEEL_H - 4, hi);
		if (cBot > cTop) Render2D.roundedRect(x, cTop, w, cBot - cTop, cTop > y || cBot < y + WHEEL_H - 4 ? 0 : 5, Theme.CARD);
		boolean grad = gui().accentGradient.getValBoolean();
		if (!grad) wheelGradient = false;
		int cur = wheelColor();
		if (wheelDrag == 0 && cur != lastWheelColor) { // changed elsewhere: follow it
			float[] hsv = borealis.client.ui.ColorWheel.toHsv(cur);
			if (hsv[1] > 0.01F && hsv[2] > 0.01F) wh = hsv[0];
			if (hsv[2] > 0.01F) ws = hsv[1];
			wv = hsv[2];
			lastWheelColor = cur;
		}

		if (fits(y + 6, y + 18)) Render2D.text("Colour", x + 9, y + 8, Theme.TEXT);
		boolean anim = gui().gradientAnimated.getValBoolean();
		float cy = y + 26;
		// gradient on/off and animated on/off
		if (fits(cy, cy + 15)) {
			chip(x + 9, cy, "Gradient", grad, mx, my, mouseInView);
			if (grad) chip(x + 9 + chipW("Gradient") + 4, cy, "Animated", anim, mx, my, mouseInView);
		}
		// which colour the wheel edits
		if (fits(cy + 20, cy + 35)) {
			String a = grad ? "Colour 1" : "Accent";
			chip(x + 9, cy + 20, a, !editingGradient(), mx, my, mouseInView);
			float nx = x + 9 + chipW(a) + 4;
			if (grad) {
				chip(nx, cy + 20, "Colour 2", editingGradient(), mx, my, mouseInView);
				nx += chipW("Colour 2") + 4;
			}
			chip(nx, cy + 20, "Rainbow", wheelRainbow(), mx, my, mouseInView);
		}
		// preview: the whole gradient (moving if animated), or the colour
		if (fits(cy + 44, cy + 62)) {
			if (grad) {
				Render2D.roundedGradientH(x + 9, cy + 44, 96, 18, 5, Theme.gradientStart(), Theme.gradientEnd());
				Render2D.text(net.lax1dude.eaglercraft.HString.format("#%06X", cur & 0xFFFFFF), x + 111, cy + 49, Theme.TEXT_DIM);
			} else {
				Render2D.roundedRect(x + 9, cy + 44, 26, 18, 5, cur);
				Render2D.text(net.lax1dude.eaglercraft.HString.format("#%06X", cur & 0xFFFFFF), x + 41, cy + 49, Theme.TEXT_DIM);
			}
		}
		String hint = !grad ? "Turn on Gradient to blend two colours" : anim ? "Speed: Gradient speed, further down" : "Still: colour 1 on the left, 2 on the right";
		if (fits(cy + 66, cy + 74)) Render2D.textScaled(hint, x + 9, cy + 68, 0.68F, Theme.TEXT_FAINT);

		// the wheel and the brightness bar
		wheelCX = x + w - 34 - WHEEL_R - 6;
		wheelCY = y + (WHEEL_H - 4) / 2;
		if (!fits(wheelCY - WHEEL_R - 2, wheelCY + WHEEL_R + 2)) return; // the wheel only shows whole
		borealis.client.ui.ColorWheel.draw(wheelCX, wheelCY, WHEEL_R, wv);
		float mxk = borealis.client.ui.ColorWheel.markerX(wheelCX, WHEEL_R, wh, ws);
		float myk = borealis.client.ui.ColorWheel.markerY(wheelCY, WHEEL_R, wh, ws);
		Render2D.circle(mxk, myk, 4.2F, 0xFF000000);
		Render2D.circle(mxk, myk, 3.4F, 0xFFFFFFFF);
		Render2D.circle(mxk, myk, 2.4F, cur);
		barX = x + w - 22;
		barY = wheelCY - WHEEL_R;
		barH = WHEEL_R * 2;
		int top = borealis.client.ui.ColorWheel.hsv(wh, ws, 1);
		Render2D.roundedRect(barX - 1, barY - 1, 10, barH + 2, 4, 0x50FFFFFF);
		Render2D.gradient(barX, barY, 8, barH, top, 0xFF000000);
		float ky = barY + (1 - wv) * barH;
		Render2D.roundedRect(barX - 2, ky - 2, 12, 4, 2, 0xFFFFFFFF);
	}

	private float wLo, wHi;

	private boolean fits(float top, float bottom) {
		return top >= wLo && bottom <= wHi;
	}

	private static float chipW(String s) {
		return Render2D.width(s) + 14;
	}

	private void chip(float x, float y, String s, boolean on, int mx, int my, boolean mouseInView) {
		float w = chipW(s);
		boolean h = mouseInView && inside(mx, my, x, y, w, 15);
		if (on) Render2D.accentRect(x, y, w, 15, 7.5F);
		else Render2D.roundedRect(x, y, w, 15, 7.5F, h ? Theme.CARD_HOVER : Theme.FIELD);
		Render2D.text(s, x + 7, y + 4, on ? 0xFFFFFFFF : Theme.TEXT_DIM);
	}

	private boolean clickWheelRow(float x, float y, float w, int mx, int my) {
		if (gui() == null || !inside(mx, my, x, y, w, WHEEL_H - 4)) return false;
		float cy = y + 26;
		boolean grad = gui().accentGradient.getValBoolean();
		if (inside(mx, my, x + 9, cy, chipW("Gradient"), 15)) {
			gui().accentGradient.setValBoolean(!grad);
			layouts.clear(); // "Gradient speed" shows only while animated
			if (grad) wheelGradient = false;
			lastWheelColor = 0;
			return true;
		}
		if (grad && inside(mx, my, x + 9 + chipW("Gradient") + 4, cy, chipW("Animated"), 15)) {
			gui().gradientAnimated.setValBoolean(!gui().gradientAnimated.getValBoolean());
			layouts.clear(); // "Gradient speed" shows only while animated
			return true;
		}
		String a = grad ? "Colour 1" : "Accent";
		float nx = x + 9 + chipW(a) + 4;
		if (inside(mx, my, x + 9, cy + 20, chipW(a), 15)) {
			wheelGradient = false;
			lastWheelColor = 0; // re-read the colour
			return true;
		}
		if (grad) {
			if (inside(mx, my, nx, cy + 20, chipW("Colour 2"), 15)) {
				wheelGradient = true;
				lastWheelColor = 0;
				return true;
			}
			nx += chipW("Colour 2") + 4;
		}
		if (inside(mx, my, nx, cy + 20, chipW("Rainbow"), 15)) {
			if (wheelRainbow()) setWheelColor(borealis.client.ui.ColorWheel.hsv(wh, ws, wv));
			else wheelMode().setValString("Rainbow");
			return true;
		}
		float dx = mx - wheelCX, dy = my - wheelCY;
		if (dx * dx + dy * dy <= (WHEEL_R + 3) * (WHEEL_R + 3)) {
			wheelDrag = 1;
			applyWheel(mx, my); // a quick click picks too (the button may already be up)
			return true;
		}
		if (inside(mx, my, barX - 3, barY - 3, 14, barH + 6)) {
			wheelDrag = 2;
			applyWheel(mx, my);
			return true;
		}
		return true; // a click anywhere else on the card does nothing
	}

	private void updateWheel(int mx, int my) {
		if (wheelDrag == 0) return;
		if (!Mouse.isButtonDown(0)) {
			wheelDrag = 0;
			return;
		}
		applyWheel(mx, my);
	}

	private void applyWheel(int mx, int my) {
		if (wheelDrag == 1) {
			float[] hs = borealis.client.ui.ColorWheel.pick(wheelCX, wheelCY, WHEEL_R, mx, my);
			wh = hs[0];
			ws = hs[1];
			if (wv < 0.05F) wv = 1; // picking a colour from a black wheel: make it visible
		} else {
			wv = Math.max(0, Math.min(1, 1 - (my - barY) / barH));
		}
		setWheelColor(borealis.client.ui.ColorWheel.hsv(wh, ws, wv));
	}

	/** Centre x of accent swatch i on the Client settings page (right-aligned). */
	private static float swatchX(float x, float w, int i) {
		int n = Theme.ACCENT_NAMES.length;
		return x + w - 14 - (n - 1 - i) * 15;
	}

	private static Module guiModule() {
		return Borealis.instance.moduleManager.getModule("ClickGUI");
	}

	private static Setting accentSetting() {
		Module gui = Borealis.instance.moduleManager.getModule("ClickGUI");
		for (Setting s : Borealis.instance.settingsManager.getSettings()) {
			if (s.getParentMod() == gui && s.getName().equals("Accent")) return s;
		}
		throw new IllegalStateException("ClickGUI Accent setting missing");
	}

	private static int accentPreview(int i) {
		int[] colors = { 0xFF8B5CF6, 0xFF3B82F6, 0xFF06B6D4, 0xFF22C55E, 0xFFEC4899, 0xFFEF4444, 0xFFF97316 };
		return i < colors.length ? colors[i] : colors[0];
	}
}
