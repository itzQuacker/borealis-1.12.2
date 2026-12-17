package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Module;
import borealis.client.module.render.ClickGUI;
import net.minecraft.client.gui.GuiScreen;

/**
 * Quick search (J): type part of a module's name, Enter switches it on/off,
 * Tab opens its settings. Arrow keys move through the results.
 */
public class GuiQuickSearch extends GuiScreen {

	private final TextField field = new TextField(null, "", false);
	private final List<Module> results = new ArrayList<Module>();
	private final Anim open = new Anim(0, 0.25F);
	private int sel;
	private String lastQuery = null;
	private float bx, by, bw;

	public GuiQuickSearch() {
		field.placeholder = "Search modules...";
		field.maxLength = 30;
		field.focused = true;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private void search() {
		String q = field.text.trim().toLowerCase();
		if (q.equals(lastQuery)) return;
		lastQuery = q;
		results.clear();
		List<Module> starts = new ArrayList<Module>(), contains = new ArrayList<Module>(), desc = new ArrayList<Module>();
		for (Module m : Borealis.instance.moduleManager.getMenuModules()) {
			String n = m.getName().toLowerCase();
			if (q.isEmpty() || n.startsWith(q)) starts.add(m);
			else if (n.contains(q)) contains.add(m);
			else if (m.getDescription().toLowerCase().contains(q)) desc.add(m);
		}
		results.addAll(starts);
		results.addAll(contains);
		results.addAll(desc);
		sel = 0;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		search();
		float t = Anim.easeOut(open.update(1));
		Render2D.rect(0, 0, width, height, Render2D.alpha(0xFF000000, 0.35F * t));
		bw = Math.min(300, width - 30);
		bx = width / 2F - bw / 2;
		by = height * 0.18F - (1 - t) * 10;
		int shown = Math.min(8, results.size());
		float h = 30 + Math.max(1, shown) * 22 + 16;
		Render2D.shadow(bx, by, bw, h, 8, (int) (90 * t));
		Render2D.roundedRect(bx, by, bw, h, 8, Render2D.alpha(Theme.PANEL, t));
		field.setBounds(bx + 8, by + 8, bw - 16);
		field.h = 17;
		field.draw(mx, my);
		float y = by + 31;
		if (results.isEmpty()) Render2D.textScaled("Nothing matches \"" + field.text + "\"", bx + 12, y + 6, 0.8F, Theme.TEXT_DIM);
		int start = Math.max(0, Math.min(sel - 7, results.size() - 8));
		for (int i = start; i < start + shown; i++) {
			Module m = results.get(i);
			boolean on = i == sel, hov = mx >= bx + 6 && mx <= bx + bw - 6 && my >= y && my <= y + 20;
			if (hov && Math.abs(mx - lastMx) + Math.abs(my - lastMy) > 0) sel = i;
			Render2D.roundedRect(bx + 6, y, bw - 12, 20, 5, on ? Theme.CARD_ON : hov ? Theme.CARD_HOVER : 0);
			if (on) Render2D.roundedRect(bx + 6, y + 4, 2, 12, 1, Theme.accent());
			ModuleIcons.draw(m, bx + 17, y + 10, 11, m.isToggled() ? Theme.accent() : Theme.TEXT_DIM, Theme.CARD);
			Render2D.text(m.getName(), bx + 28, y + 2.5F, Theme.TEXT);
			Render2D.textScaled(Render2D.trim(m.getDescription(), bw - 100, 0.62F), bx + 28, y + 12, 0.62F, Theme.TEXT_FAINT);
			String st = m.isToggled() ? "ON" : "OFF";
			float sw = Render2D.widthF(st) * 0.7F + 10;
			Render2D.roundedRect(bx + bw - 12 - sw, y + 5, sw, 10, 5, m.isToggled() ? Theme.accent() : Theme.FIELD);
			Render2D.textScaled(st, bx + bw - 7 - sw, y + 7.2F, 0.7F, 0xFFFFFFFF);
			y += 22;
		}
		Render2D.textScaled("Enter: on / off    Tab: settings    Esc: close", bx + 10, by + h - 12, 0.62F, Theme.TEXT_FAINT);
		lastMx = mx;
		lastMy = my;
	}

	private int lastMx, lastMy;

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		float y = by + 31;
		int start = Math.max(0, Math.min(sel - 7, results.size() - 8));
		for (int i = start; i < start + Math.min(8, results.size()); i++) {
			if (mx >= bx + 6 && mx <= bx + bw - 6 && my >= y && my <= y + 20) {
				sel = i;
				if (button == 1) settings();
				else results.get(i).toggle();
				return;
			}
			y += 22;
		}
		if (mx < bx || mx > bx + bw) mc.displayGuiScreen(null);
	}

	private void settings() {
		if (sel >= results.size()) return;
		Module m = results.get(sel);
		if (ClickGUI.INSTANCE != null) ClickGUI.INSTANCE.openSettings(m);
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			mc.displayGuiScreen(null);
		} else if (key == 200) { // up
			sel = Math.max(0, sel - 1);
		} else if (key == 208) { // down
			sel = Math.min(Math.max(0, results.size() - 1), sel + 1);
		} else if (key == 28 || key == 156) {
			if (sel < results.size()) {
				Module m = results.get(sel);
				m.toggle();
				if (!net.minecraft.client.gui.GuiScreen.isShiftKeyDown()) mc.displayGuiScreen(null);
			}
		} else if (key == 15) { // tab
			settings();
		} else {
			field.keyTyped(c, key);
		}
	}
}
