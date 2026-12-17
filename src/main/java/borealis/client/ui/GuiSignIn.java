package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import borealis.client.util.Accounts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.gui.GuiScreen;

/**
 * Shown every time the game starts: sign in to a Borealis account or make one. Your name,
 * friends and chats belong to the account.
 */
public class GuiSignIn extends GuiScreen {

	private final GuiScreen next;
	/** "in", "new" or "remove". */
	private String mode;
	private final TextField name = new TextField("Username", "", false);
	private final TextField pass = new TextField("Password", "", false);
	private final TextField again = new TextField("Password again", "", false);
	private String error = "";
	private final List<float[]> chipBoxes = new ArrayList<float[]>();
	private final List<String> chipNames = new ArrayList<String>();
	private float[] primary, tabIn, tabNew, removeLink, backLink;

	public GuiSignIn(GuiScreen next) {
		this.next = next;
		System.out.println("[Borealis] Sign in screen");
		name.maxLength = 16;
		name.placeholder = "Your name";
		pass.maxLength = 64;
		pass.password = true;
		pass.placeholder = "Password";
		again.maxLength = 64;
		again.password = true;
		again.placeholder = "Type it again";
		List<String> known = Accounts.names();
		mode = known.isEmpty() ? "new" : "in";
		if (!known.isEmpty()) name.text = known.get(0);
		focusFirst();
	}

	private void focusFirst() {
		name.focused = name.text.isEmpty();
		pass.focused = !name.focused;
		again.focused = false;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private void setMode(String m) {
		mode = m;
		error = "";
		pass.text = "";
		again.text = "";
		if (m.equals("new")) name.text = "";
		focusFirst();
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x66000000);
		boolean create = mode.equals("new"), remove = mode.equals("remove");
		float w = 230, h = create ? 214 : 184, x = width / 2F - w / 2, y = Math.max(8, height / 2F - h / 2 - 10);
		Render2D.shadow(x, y, w, h, 10, 110);
		Render2D.roundedRect(x, y, w, h, 10, Theme.PANEL);
		Logo.draw(x + 12, y + 10, 15, 1);
		Render2D.textBig("Borealis", x + 30, y + 10, 1.15F, Theme.TEXT);
		String sub = remove ? "Remove an account from this browser" : create ? "Make an account to play" : "Sign in to play";
		Render2D.textScaled(sub, x + 31, y + 24, 0.72F, Theme.TEXT_DIM);
		String ver = borealis.client.Borealis.VERSION;
		Render2D.textScaled(ver, x + w - 12 - Render2D.widthF(ver) * 0.6F, y + 13, 0.6F, Theme.TEXT_FAINT);

		float ty = y + 38;
		if (!remove) { // tabs
			float tw = (w - 28) / 2;
			tabIn = tab("Sign in", x + 12, ty, tw, !create, mx, my);
			tabNew = tab("Create account", x + 16 + tw, ty, tw, create, mx, my);
		} else {
			tabIn = tabNew = null;
		}
		float fy = ty + 32;
		name.setBounds(x + 14, fy, w - 28);
		name.draw(mx, my);
		fy += 30;
		pass.setBounds(x + 14, fy, w - 28);
		pass.draw(mx, my);
		if (create) {
			fy += 30;
			again.setBounds(x + 14, fy, w - 28);
			again.draw(mx, my);
		}
		fy += 24;
		if (!error.isEmpty()) Render2D.textScaled(Render2D.trim(error, w - 28, 0.72F), x + 15, fy - 3, 0.72F, 0xFFEF6B6B);
		String label = remove ? "Remove account" : create ? "Create account" : "Sign in";
		primary = button(label, x + 14, fy + 8, w - 28, 20, mx, my, remove ? 0xFFB03A3A : Theme.accent());

		// small links under the button
		float ly = fy + 34;
		removeLink = backLink = null;
		if (remove) {
			backLink = link("Back to sign in", x + 14, ly, mx, my);
		} else if (!Accounts.names().isEmpty()) {
			removeLink = link("Remove an account", x + w - 14 - Render2D.widthF("Remove an account") * 0.66F, ly, mx, my);
		}
		if (!remove) Render2D.textScaled(create ? "Your name in game is your account name" : "Accounts are kept in this browser", x + 14, ly, 0.66F,
				Theme.TEXT_FAINT);

		// accounts on this browser
		chipBoxes.clear();
		chipNames.clear();
		List<String> known = Accounts.names();
		if (!create && !known.isEmpty()) {
			float cy = y + h + 10;
			Render2D.textScaled("ON THIS BROWSER", width / 2F - Render2D.widthF("ON THIS BROWSER") * 0.3F, cy, 0.6F, 0xCCFFFFFF);
			float total = 0;
			int n = Math.min(6, known.size());
			for (int i = 0; i < n; i++) total += Render2D.widthF(known.get(i)) * 0.75F + 24;
			float cx = width / 2F - total / 2;
			for (int i = 0; i < n; i++) {
				String k = known.get(i);
				float cw = Render2D.widthF(k) * 0.75F + 20;
				boolean hv = mx >= cx && mx <= cx + cw && my >= cy + 10 && my <= cy + 24;
				boolean sel = k.equalsIgnoreCase(name.text);
				Render2D.roundedRect(cx, cy + 10, cw, 14, 7, sel ? Theme.accent() : hv ? Theme.CARD_HOVER : 0xC0181B24);
				Render2D.circle(cx + 7, cy + 17, 3, sel ? 0xFFFFFFFF : Theme.accent());
				Render2D.textScaled(k, cx + 13, cy + 13.4F, 0.75F, 0xFFFFFFFF);
				chipBoxes.add(new float[] { cx, cy + 10, cw, 14 });
				chipNames.add(k);
				cx += cw + 4;
			}
		}
	}

	private float[] tab(String label, float x, float y, float w, boolean on, int mx, int my) {
		boolean hv = mx >= x && mx <= x + w && my >= y && my <= y + 16;
		Render2D.roundedRect(x, y, w, 16, 5, on ? Theme.CARD_ON : hv ? Theme.CARD_HOVER : Theme.CARD);
		if (on) Render2D.roundedRect(x + w / 2 - 12, y + 14, 24, 2, 1, Theme.accent());
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * 0.4F, y + 4.4F, 0.8F, on ? Theme.TEXT : Theme.TEXT_DIM);
		return new float[] { x, y, w, 16 };
	}

	private float[] button(String label, float x, float y, float w, float h, int mx, int my, int color) {
		boolean hv = mx >= x && mx <= x + w && my >= y && my <= y + h;
		Render2D.roundedRect(x, y, w, h, 6, hv ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.15F) : color);
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * 0.45F, y + h / 2 - 4, 0.9F, 0xFFFFFFFF);
		return new float[] { x, y, w, h };
	}

	private float[] link(String label, float x, float y, int mx, int my) {
		float w = Render2D.widthF(label) * 0.66F;
		boolean hv = mx >= x && mx <= x + w && my >= y - 1 && my <= y + 8;
		Render2D.textScaled(label, x, y, 0.66F, hv ? Theme.accent() : Theme.TEXT_DIM);
		return new float[] { x, y - 1, w, 9 };
	}

	private static boolean in(float[] r, int mx, int my) {
		return r != null && mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
	}

	private void submit() {
		String err;
		if (mode.equals("new")) err = Accounts.create(name.text, pass.text, again.text);
		else if (mode.equals("remove")) err = Accounts.delete(name.text, pass.text);
		else err = Accounts.signIn(name.text, pass.text);
		if (err != null) {
			error = err;
			UiSound.click();
			return;
		}
		if (mode.equals("remove")) {
			Notifications.push("Accounts", "Removed " + name.text.trim(), true);
			setMode(Accounts.names().isEmpty() ? "new" : "in");
			if (!Accounts.names().isEmpty()) name.text = Accounts.names().get(0);
			focusFirst();
			return;
		}
		Notifications.push("Borealis", "Signed in as " + Accounts.name(), true);
		mc.displayGuiScreen(next);
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		name.focused = name.inside(mx, my);
		pass.focused = pass.inside(mx, my);
		again.focused = mode.equals("new") && again.inside(mx, my);
		if (in(primary, mx, my)) submit();
		else if (in(tabIn, mx, my) && !mode.equals("in")) setMode("in");
		else if (in(tabNew, mx, my) && !mode.equals("new")) setMode("new");
		else if (in(removeLink, mx, my)) setMode("remove");
		else if (in(backLink, mx, my)) setMode("in");
		for (int i = 0; i < chipBoxes.size(); i++) {
			if (in(chipBoxes.get(i), mx, my)) {
				name.text = chipNames.get(i);
				pass.text = "";
				pass.focused = true;
				name.focused = false;
				error = "";
			}
		}
	}

	@Override
	protected void keyTyped(char ch, int key) {
		if (key == 28 || key == 156) { // enter
			submit();
			return;
		}
		if (key == 15) { // tab: next field
			List<TextField> order = new ArrayList<TextField>();
			order.add(name);
			order.add(pass);
			if (mode.equals("new")) order.add(again);
			int at = 0;
			for (int i = 0; i < order.size(); i++) if (order.get(i).focused) at = i + 1;
			for (TextField f : order) f.focused = false;
			order.get(at % order.size()).focused = true;
			return;
		}
		TextField f = name.focused ? name : pass.focused ? pass : again.focused ? again : null;
		if (f != null && GuiScreen.isKeyComboCtrlV(key)) {
			String clip = EagRuntime.getClipboard();
			if (clip != null) f.insert(clip.trim());
			return;
		}
		if (f != null && f.keyTyped(ch, key)) error = "";
	}
}
