package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import borealis.client.module.world.CommandShortcuts;
import net.minecraft.client.gui.GuiScreen;

/**
 * The CommandShortcuts menu: a grid of buttons, one per server command. The
 * Edit switch lets you add, rename and remove buttons right here. Number keys
 * 1-9 press the first nine buttons.
 */
public class GuiShortcuts extends GuiScreen {

	private final List<Object[]> rects = new ArrayList<Object[]>();
	private final TextField label = new TextField(null, "", false), command = new TextField(null, "", false);
	private boolean editing;
	private int editIndex = -1; // -1 = adding a new one
	private final long openedAt = System.currentTimeMillis();

	public GuiShortcuts() {
		label.placeholder = "Button name, like Home";
		label.maxLength = 16;
		command.placeholder = "Command, like /home base";
		command.maxLength = 100;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		rects.clear();
		float open = Anim.easeOut((System.currentTimeMillis() - openedAt) / 180.0F);
		Render2D.rect(0, 0, width, height, Render2D.alpha(0x88000000, open));
		List<String[]> l = CommandShortcuts.list();
		int cols = 4, rows = Math.max(1, (l.size() + cols - 1) / cols);
		float bw = 74, bh = 34, gap = 6;
		float w = cols * bw + (cols - 1) * gap + 24;
		float h = 40 + rows * (bh + gap) + (editing ? 64 : 10);
		float x = width / 2F - w / 2, y = height / 2F - h / 2;
		Render2D.shadow(x, y, w, h, 8, (int) (90 * open));
		Render2D.roundedRect(x, y, w, h, 8, Theme.PANEL);
		if (!ImageIcons.drawIfExists("sec/money", x + 18, y + 16, 14, Theme.accent())) Render2D.circle(x + 18, y + 16, 3, Theme.accent());
		Render2D.textBig("Commands", x + 28, y + 10, 1.05F, Theme.TEXT);
		button("edit", x + w - 92, y + 9, 40, 14, editing ? "Done" : "Edit", mx, my, editing ? Theme.accent() : Theme.CARD, -1);
		button("close", x + w - 48, y + 9, 36, 14, "Close", mx, my, Theme.CARD, -1);

		float gy = y + 32;
		for (int i = 0; i < l.size(); i++) {
			float bx = x + 12 + (i % cols) * (bw + gap), by = gy + (i / cols) * (bh + gap);
			boolean hov = mx >= bx && mx <= bx + bw && my >= by && my <= by + bh;
			boolean sel = editing && i == editIndex;
			int bg = sel ? Theme.accent() : hov ? Theme.CARD_HOVER : Theme.CARD;
			Render2D.roundedRect(bx, by, bw, bh, 6, bg);
			String name = Render2D.trim(l.get(i)[0], bw - 10, 1);
			Render2D.text(name, bx + bw / 2 - Render2D.widthF(name) / 2, by + 7, Theme.TEXT);
			String cmd = Render2D.trim(l.get(i)[1], (bw - 10) / 0.65F, 1);
			Render2D.textScaled(cmd, bx + bw / 2 - Render2D.widthF(cmd) * 0.325F, by + 20, 0.65F, sel ? 0xFFFFFFFF : Theme.TEXT_DIM);
			if (i < 9) Render2D.textScaled(String.valueOf(i + 1), bx + 4, by + 3, 0.6F, Theme.TEXT_FAINT);
			rects.add(new Object[] { editing ? "pick" : "run", bx, by, bw, bh, i });
		}
		if (l.isEmpty()) Render2D.textScaled("No buttons yet. Press Edit to add one.", x + 14, gy + 10, 0.8F, Theme.TEXT_DIM);

		if (editing) {
			float ey = y + h - 58;
			Render2D.rect(x + 12, ey - 4, w - 24, 1, Theme.BORDER);
			Render2D.textScaled(editIndex < 0 ? "New button" : "Editing button " + (editIndex + 1) + " (click another to switch)", x + 12, ey,
					0.65F, Theme.TEXT_FAINT);
			label.setBounds(x + 12, ey + 9, 100);
			label.h = 16;
			label.draw(mx, my);
			command.setBounds(x + 118, ey + 9, w - 130);
			command.h = 16;
			command.draw(mx, my);
			float by = ey + 30;
			button("save", x + 12, by, 60, 14, editIndex < 0 ? "Add" : "Save", mx, my, Theme.accent(), -1);
			if (editIndex >= 0) {
				button("new", x + 76, by, 60, 14, "New", mx, my, Theme.CARD, -1);
				button("delete", x + 140, by, 60, 14, "Delete", mx, my, 0xFFB03A3A, -1);
				button("left", x + w - 76, by, 30, 14, "<", mx, my, Theme.CARD, -1);
				button("right", x + w - 42, by, 30, 14, ">", mx, my, Theme.CARD, -1);
			}
		} else {
			Render2D.textScaled("Click a button or press 1-9", x + 12, y + h - 12, 0.62F, Theme.TEXT_FAINT);
		}
	}

	private void button(String id, float x, float y, float w, float h, String text, int mx, int my, int color, int data) {
		boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
		Render2D.roundedRect(x, y, w, h, 4, hov ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.15F) : color);
		Render2D.textScaled(text, x + w / 2 - Render2D.widthF(text) * 0.375F, y + h / 2 - 3.4F, 0.75F, 0xFFFFFFFF);
		rects.add(new Object[] { id, x, y, w, h, data });
	}

	private void select(int i) {
		List<String[]> l = CommandShortcuts.list();
		editIndex = i;
		if (i >= 0 && i < l.size()) {
			label.text = l.get(i)[0];
			command.text = l.get(i)[1];
		} else {
			editIndex = -1;
			label.text = "";
			command.text = "";
		}
		label.focused = true;
		command.focused = false;
	}

	private void run(int i) {
		List<String[]> l = CommandShortcuts.list();
		if (i < 0 || i >= l.size()) return;
		boolean close = CommandShortcuts.INSTANCE == null || CommandShortcuts.INSTANCE.closeAfter.getValBoolean();
		if (close) mc.displayGuiScreen(null);
		CommandShortcuts.run(l.get(i)[1]);
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		if (editing) {
			if (label.inside(mx, my)) {
				label.focused = true;
				command.focused = false;
			} else if (command.inside(mx, my)) {
				command.focused = true;
				label.focused = false;
			}
		}
		for (int k = rects.size() - 1; k >= 0; k--) {
			Object[] r = rects.get(k);
			float x = (Float) r[1], y = (Float) r[2], w = (Float) r[3], h = (Float) r[4];
			if (mx < x || mx > x + w || my < y || my > y + h) continue;
			String id = (String) r[0];
			int i = (Integer) r[5];
			List<String[]> l = CommandShortcuts.list();
			if (id.equals("close")) mc.displayGuiScreen(null);
			else if (id.equals("edit")) {
				editing = !editing;
				select(-1);
			} else if (id.equals("run")) run(i);
			else if (id.equals("pick")) select(i);
			else if (id.equals("new")) select(-1);
			else if (id.equals("save")) save();
			else if (id.equals("delete") && editIndex >= 0 && editIndex < l.size()) {
				l.remove(editIndex);
				CommandShortcuts.save(l);
				select(-1);
			} else if ((id.equals("left") || id.equals("right")) && editIndex >= 0) {
				int to = editIndex + (id.equals("left") ? -1 : 1);
				if (to >= 0 && to < l.size()) {
					String[] t = l.get(to);
					l.set(to, l.get(editIndex));
					l.set(editIndex, t);
					CommandShortcuts.save(l);
					editIndex = to;
				}
			}
			return;
		}
	}

	private void save() {
		String n = label.text.trim(), c = command.text.trim();
		if (n.isEmpty() || c.isEmpty()) return;
		List<String[]> l = CommandShortcuts.list();
		if (editIndex >= 0 && editIndex < l.size()) l.set(editIndex, new String[] { n, c });
		else l.add(new String[] { n, c });
		CommandShortcuts.save(l);
		select(-1);
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			mc.displayGuiScreen(null);
			return;
		}
		if (editing) {
			if (key == 15) { // tab between the fields
				boolean l = label.focused;
				label.focused = !l;
				command.focused = l;
				return;
			}
			if (key == 28 || key == 156) {
				save();
				return;
			}
			if (label.focused) label.keyTyped(c, key);
			else if (command.focused) command.keyTyped(c, key);
			return;
		}
		if (c >= '1' && c <= '9') run(c - '1');
	}
}
