package borealis.client.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Module;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatAllowedCharacters;

/**
 * Every key in one place, and all of them can be changed: the client's own
 * keys (menu, waypoints, zoom, free look), every module and every game
 * control. Click a row and press a key to bind it; Backspace or Delete
 * unbinds it, Esc cancels. Keys used twice are shown in red. Type to search.
 */
public class GuiKeybinds extends GuiScreen {

	private static final float W = 380, ROW = 15, HEAD = 14;
	private static final int KEY_ESCAPE = 1, KEY_BACK = 14, KEY_DELETE = 211;

	private static final int CLIENT = 0, MODULE = 1, GAME = 2;
	private static final String[] SECTION = { "Client keys", "Modules", "Game controls" };

	private static final class Entry {
		int type, key;
		String what, clientId;
		Module module;
		KeyBinding binding;
	}

	private final List<Entry> all = new ArrayList<Entry>();
	private final List<Object> rows = new ArrayList<Object>(); // Entry or Integer (section header)
	private final Map<Integer, Integer> uses = new HashMap<Integer, Integer>();
	private final GuiScreen parent;
	private float scroll, scrollTarget, px, py, ph;
	private Entry listening;
	private String search = "";

	public GuiKeybinds(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		rebuild();
	}

	private void rebuild() {
		all.clear();
		client("menu", "Open the client menu", Borealis.menuKey());
		client("waypoints", "Waypoint menu", Borealis.waypointKey());
		client("search", "Quick module search", Borealis.clientKey("search", Borealis.SEARCH_KEY));
		if (borealis.client.module.render.Zoom.INSTANCE != null) {
			client("zoom", "Zoom (hold)", borealis.client.module.render.Zoom.INSTANCE.keyCode());
		}
		if (borealis.client.module.render.FreeLook.INSTANCE != null) {
			client("freelook", "Free look (hold)", borealis.client.module.render.FreeLook.INSTANCE.keyCode());
		}
		List<Module> mods = new ArrayList<Module>(Borealis.instance.moduleManager.getMenuModules());
		Collections.sort(mods, new Comparator<Module>() {
			public int compare(Module a, Module b) {
				return a.getName().compareToIgnoreCase(b.getName());
			}
		});
		for (Module m : mods) {
			if (m.getName().equals("ClickGUI")) continue; // that's the "menu" key above
			Entry e = new Entry();
			e.type = MODULE;
			e.key = m.getKey();
			e.what = m.getName();
			e.module = m;
			all.add(e);
		}
		for (KeyBinding kb : mc.gameSettings.keyBindings) {
			Entry e = new Entry();
			e.type = GAME;
			e.key = kb.getKeyCode();
			e.what = I18n.format(kb.getKeyDescription());
			e.binding = kb;
			all.add(e);
		}
		uses.clear();
		for (Entry e : all) {
			if (e.key <= 0) continue;
			Integer n = uses.get(e.key);
			uses.put(e.key, n == null ? 1 : n + 1);
		}
		filter();
	}

	private void client(String id, String what, int key) {
		Entry e = new Entry();
		e.type = CLIENT;
		e.clientId = id;
		e.what = what;
		e.key = key;
		all.add(e);
	}

	private void filter() {
		rows.clear();
		String q = search.toLowerCase();
		for (int sec = 0; sec < 3; sec++) {
			boolean header = false;
			for (Entry e : all) {
				if (e.type != sec) continue;
				if (!q.isEmpty() && !e.what.toLowerCase().contains(q) && !keyName(e.key).toLowerCase().contains(q)) continue;
				if (!header) {
					rows.add(Integer.valueOf(sec));
					header = true;
				}
				rows.add(e);
			}
		}
	}

	private boolean clash(Entry e) {
		Integer n = uses.get(e.key);
		return e.key > 0 && n != null && n > 1;
	}

	private static String keyName(int key) {
		if (key < 0) return borealis.client.settings.Setting.keyName(key); // a mouse button (zoom / free look)
		if (key == 0) return "None";
		String n = Keyboard.getKeyName(key);
		return n == null ? "#" + key : n;
	}

	private void bind(Entry e, int key) {
		if (e.type == MODULE) {
			e.module.setKey(key);
		} else if (e.type == GAME) {
			mc.gameSettings.setOptionKeyBinding(e.binding, key);
			KeyBinding.resetKeyBindingArrayAndHash();
			mc.gameSettings.saveOptions();
		} else {
			if (e.clientId.equals("menu") && key <= 0) key = Borealis.CLICKGUI_KEY; // the menu always needs a key
			Borealis.setClientKey(e.clientId, key);
		}
		Borealis.instance.config.saveIfChanged();
		rebuild();
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private float rowHeight(Object r) {
		return r instanceof Integer ? HEAD + 2 : ROW;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x88000000);
		ph = height - 20;
		px = width / 2.0F - W / 2;
		py = 10;
		Render2D.shadow(px, py, W, ph, 9, 80);
		Render2D.roundedRect(px, py, W, ph, 9, Theme.PANEL);

		int clashes = 0;
		for (Entry e : all) if (clash(e)) clashes++;
		Render2D.text("Keybinds", px + 12, py + 9, Theme.TEXT);
		String sub = listening != null ? "§ePress a key for " + listening.what + "§7 (Backspace = none, Esc = cancel)"
				: (clashes > 0 ? "§c" + clashes + " keys used twice§7 | " : "") + "Click any row, then press a key";
		Render2D.textScaled(sub, px + 12, py + 21, 0.7F, Theme.TEXT_DIM);

		// search box
		float sw = 120, sx = px + W - sw - 12, sy = py + 9;
		Render2D.roundedRect(sx, sy, sw, 16, 8, search.isEmpty() ? Theme.BORDER : Theme.accent());
		Render2D.roundedRect(sx + 1, sy + 1, sw - 2, 14, 7, Theme.FIELD);
		boolean caret = (System.currentTimeMillis() / 500) % 2 == 0 && listening == null;
		String shown = search.isEmpty() ? "Type to search..." : Render2D.trim(search, sw - 16, 0.8F) + (caret ? "_" : "");
		Render2D.textScaled(shown, sx + 8, sy + 4.5F, 0.8F, search.isEmpty() ? Theme.TEXT_FAINT : Theme.TEXT);

		float top = py + 36, bottom = py + ph - 8;
		float content = 0;
		for (Object r : rows) content += rowHeight(r);
		scrollTarget = Math.max(0, Math.min(Math.max(0, content - (bottom - top)), scrollTarget));
		scroll += (scrollTarget - scroll) * 0.3F;
		float y = top - scroll;
		for (Object r : rows) {
			float rh = rowHeight(r);
			if (y < top - 0.5F || y > bottom - rh + 1) { // whole rows only: nothing slides over the title
				y += rh;
				continue;
			}
			if (r instanceof Integer) {
				Render2D.textScaled(SECTION[(Integer) r].toUpperCase(), px + 14, y + 6, 0.7F, Theme.TEXT_FAINT);
				y += rh;
				continue;
			}
			Entry e = (Entry) r;
			boolean hover = mouseX >= px + 8 && mouseX <= px + W - 8 && mouseY >= y && mouseY < y + ROW - 1;
			boolean isListening = e == listening;
			boolean bad = clash(e);
			if (hover || isListening) Render2D.roundedRect(px + 8, y, W - 16, ROW - 1, 4, isListening ? Render2D.alpha(Theme.accent(), 0.25F) : Theme.CARD_HOVER);
			Render2D.textScaled(Render2D.trim(e.what, W - 140, 0.8F), px + 14, y + 4, 0.8F, Theme.TEXT);
			String k = isListening ? "press a key..." : keyName(e.key);
			float kw = Math.max(44, Render2D.widthF(k) * 0.8F + 12);
			float kx = px + W - 14 - kw;
			int chip = isListening ? Theme.accent() : bad ? 0xFF7F1D1D : e.key > 0 ? Theme.FIELD : Theme.CARD;
			Render2D.roundedRect(kx, y + 2, kw, ROW - 5, 4, chip);
			int kc = isListening ? 0xFFFFFFFF : bad ? 0xFFFCA5A5 : e.key > 0 ? Theme.TEXT : Theme.TEXT_FAINT;
			Render2D.textScaled(k, kx + kw / 2 - Render2D.widthF(k) * 0.4F, y + 4, 0.8F, kc);
			y += rh;
		}
		if (rows.isEmpty()) Render2D.text("Nothing matches \"" + search + "\"", px + 14, top + 4, Theme.TEXT_DIM);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		float top = py + 36, bottom = py + ph - 8;
		if (mouseY < top || mouseY > bottom) return;
		float y = top - scroll;
		for (Object r : rows) {
			float rh = rowHeight(r);
			if (r instanceof Entry && mouseX >= px + 8 && mouseX <= px + W - 8 && mouseY >= y && mouseY < y + ROW - 1) {
				listening = (Entry) r;
				return;
			}
			y += rh;
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scrollTarget += wheel > 0 ? -ROW * 3 : ROW * 3;
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (listening != null) {
			Entry e = listening;
			listening = null;
			if (key == KEY_ESCAPE) return;
			bind(e, key == KEY_BACK || key == KEY_DELETE ? 0 : key);
			return;
		}
		if (key == KEY_ESCAPE) {
			if (!search.isEmpty()) {
				search = "";
				filter();
			} else {
				mc.displayGuiScreen(parent);
			}
			return;
		}
		if (key == KEY_BACK) {
			if (!search.isEmpty()) {
				search = search.substring(0, search.length() - 1);
				filter();
			}
			return;
		}
		if (ChatAllowedCharacters.isAllowedCharacter(c) && search.length() < 20) {
			search += c;
			scrollTarget = 0;
			filter();
		}
	}
}
