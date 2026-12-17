package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;

/**
 * Config profiles: save your modules and settings as "PvP", "Building"... and
 * switch between them with one click. Friends and waypoints stay the same.
 */
public class GuiProfiles extends GuiScreen {

	private final GuiScreen parent;
	private final TextField name = new TextField(null, "", false);
	private final List<String> profiles = new ArrayList<String>();
	private final List<Object[]> rects = new ArrayList<Object[]>();
	private String confirmDelete, status = "";
	private long statusAt;
	private float scroll;

	public GuiProfiles(GuiScreen parent) {
		this.parent = parent;
		name.placeholder = "Name, like PvP or Building";
		name.maxLength = 24;
		name.focused = true;
		refresh();
	}

	private void refresh() {
		profiles.clear();
		profiles.addAll(Borealis.instance.config.profiles());
		java.util.Collections.sort(profiles, String.CASE_INSENSITIVE_ORDER);
	}

	private void say(String s) {
		status = s;
		statusAt = System.currentTimeMillis();
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		rects.clear();
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x88000000);
		float w = Math.min(320, width - 30), h = Math.min(260, height - 30), x = width / 2F - w / 2, y = height / 2F - h / 2;
		Render2D.shadow(x, y, w, h, 8, 90);
		Render2D.roundedRect(x, y, w, h, 8, Theme.PANEL);
		Render2D.textBig("Config profiles", x + 12, y + 10, 1.1F, Theme.TEXT);
		Render2D.textScaled("Saves which modules are on and all their settings. Friends and waypoints aren't touched.", x + 12, y + 24, 0.62F,
				Theme.TEXT_FAINT);
		button("close", x + w - 52, y + 9, 40, 14, "Done", mx, my, Theme.CARD, null);

		name.setBounds(x + 12, y + 38, w - 104);
		name.h = 16;
		name.draw(mx, my);
		button("save", x + w - 88, y + 38, 76, 16, "Save current", mx, my, Theme.accent(), null);

		float top = y + 62, bottom = y + h - 10;
		Render2D.rect(x + 12, top - 3, w - 24, 1, Theme.BORDER);
		if (profiles.isEmpty()) {
			String a = "No profiles yet. Type a name and press Save current.";
			Render2D.textScaled(a, x + w / 2 - Render2D.widthF(a) * 0.375F, top + 30, 0.75F, Theme.TEXT_DIM);
		}
		float ry = top + 2 - scroll;
		for (String p : profiles) {
			if (ry + 20 > top && ry < bottom - 4) {
				boolean hov = mx >= x + 12 && mx <= x + w - 12 && my >= ry && my <= ry + 20;
				Render2D.roundedRect(x + 12, ry, w - 24, 20, 5, hov ? Theme.CARD_HOVER : Theme.CARD);
				Render2D.text(Render2D.trim(p, w - 190, 1), x + 20, ry + 6, Theme.TEXT);
				float bx = x + w - 16;
				String del = p.equals(confirmDelete) ? "Sure?" : "Delete";
				float dw = Render2D.widthF(del) * 0.75F + 10;
				bx -= dw;
				button("delete", bx, ry + 3, dw, 14, del, mx, my, p.equals(confirmDelete) ? 0xFFB03A3A : Theme.FIELD, p);
				bx -= 40;
				button("overwrite", bx, ry + 3, 36, 14, "Update", mx, my, Theme.FIELD, p);
				bx -= 40;
				button("load", bx, ry + 3, 36, 14, "Load", mx, my, Theme.accent(), p);
			}
			ry += 23;
		}
		if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 3000) {
			float sw = Render2D.widthF(status) * 0.8F + 14;
			Render2D.roundedRect(width / 2F - sw / 2, y + h + 6, sw, 13, 5, 0xE0202430);
			Render2D.textScaled(status, width / 2F - sw / 2 + 7, y + h + 9, 0.8F, Theme.TEXT);
		}
	}

	private void button(String id, float x, float y, float w, float h, String label, int mx, int my, int color, String data) {
		boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
		Render2D.roundedRect(x, y, w, h, 4, hov ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.15F) : color);
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * 0.375F, y + h / 2 - 3.4F, 0.75F, 0xFFFFFFFF);
		rects.add(new Object[] { id, x, y, w, h, data });
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		name.focused = name.inside(mx, my) || name.focused;
		for (int i = rects.size() - 1; i >= 0; i--) {
			Object[] r = rects.get(i);
			float x = (Float) r[1], y = (Float) r[2], w = (Float) r[3], h = (Float) r[4];
			if (mx < x || mx > x + w || my < y || my > y + h) continue;
			String id = (String) r[0], p = (String) r[5];
			if (!id.equals("delete")) confirmDelete = null;
			if (id.equals("close")) mc.displayGuiScreen(parent);
			else if (id.equals("save")) save(name.text);
			else if (id.equals("load")) {
				Borealis.instance.config.loadProfile(p);
				say("Loaded " + p);
				Notifications.push("Profiles", "Switched to " + p, true);
			} else if (id.equals("overwrite")) {
				Borealis.instance.config.saveProfile(p);
				say("Updated " + p + " with your current setup");
			} else if (id.equals("delete")) {
				if (p.equals(confirmDelete)) {
					Borealis.instance.config.deleteProfile(p);
					confirmDelete = null;
					refresh();
					say("Deleted " + p);
				} else {
					confirmDelete = p;
				}
			}
			return;
		}
		confirmDelete = null;
	}

	private void save(String n) {
		n = n.trim();
		if (n.isEmpty()) {
			say("Type a name first");
			return;
		}
		if (!Borealis.instance.config.saveProfile(n)) {
			say("Use letters and numbers for the name");
			return;
		}
		name.text = "";
		refresh();
		say("Saved " + n);
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			mc.displayGuiScreen(parent);
			return;
		}
		if (key == 28 || key == 156) {
			save(name.text);
			return;
		}
		name.keyTyped(c, key);
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scroll = Math.max(0, Math.min(Math.max(0, profiles.size() * 23 - 150), scroll - (wheel > 0 ? 23 : -23)));
	}
}
