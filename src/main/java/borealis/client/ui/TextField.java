package borealis.client.ui;

import net.minecraft.util.ChatAllowedCharacters;

/** Single-line text input drawn with the client's UI style and smooth font. */
public class TextField {

	private static final int KEY_BACK = 14;

	public float x, y, w, h = 16;
	public String text = "";
	public String placeholder = "";
	public boolean focused;
	public boolean numeric;
	public boolean password; // shows dots instead of the letters
	public int maxLength = 32;
	public String label;
	/** Ctrl+A was pressed: the next key replaces (or Backspace clears) all the text. */
	public boolean allSelected;

	public TextField(String label, String text, boolean numeric) {
		this.label = label;
		this.text = text;
		this.numeric = numeric;
	}

	public void setBounds(float x, float y, float w) {
		this.x = x;
		this.y = y;
		this.w = w;
	}

	public void draw(int mx, int my) {
		boolean hover = inside(mx, my);
		if (label != null) Render2D.textScaled(label, x + 1, y - 9, 0.72F, Theme.TEXT_DIM);
		int border = focused ? Theme.accent() : hover ? 0xFF3A3E4A : Theme.BORDER;
		Render2D.roundedRect(x, y, w, h, 5, border);
		Render2D.roundedRect(x + 1, y + 1, w - 2, h - 2, 4, Theme.FIELD);
		String shown = password ? dots(text.length()) : text;
		float max = w - 12;
		while (shown.length() > 0 && Emoji.width(shown, 1) > max) // keep the end visible
			shown = shown.substring(Character.charCount(shown.codePointAt(0)));
		if (text.isEmpty() && !focused) {
			Render2D.text(placeholder, x + 6, y + h / 2 - 4.5F, Theme.TEXT_FAINT);
		} else {
			if (allSelected && focused && !shown.isEmpty()) Render2D.rect(x + 5, y + 3, Emoji.width(shown, 1) + 2, h - 6, (Theme.accent() & 0x00FFFFFF) | 0x66000000);
			Emoji.draw(shown, x + 6, y + h / 2 - 4.5F, 1, Theme.TEXT);
			if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
				float cx = x + 6 + Emoji.width(shown, 1) + 0.5F;
				Render2D.rect(cx, y + 4, 0.8F, h - 8, Theme.accent());
			}
		}
	}

	private static String dots(int n) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < n; i++) sb.append('*');
		return sb.toString();
	}

	public boolean inside(float mx, float my) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	/** Ctrl (or Cmd) as of the key event being handled, so a quick Ctrl+A still counts. */
	private static boolean ctrlDown;

	/** Ctrl or Cmd is down, as of the key event being handled. */
	public static boolean ctrlHeld() {
		if (!ctrlDown) return false;
		boolean live = net.lax1dude.eaglercraft.Keyboard.isKeyDown(29) || net.lax1dude.eaglercraft.Keyboard.isKeyDown(157)
				|| net.lax1dude.eaglercraft.Keyboard.isKeyDown(219) || net.lax1dude.eaglercraft.Keyboard.isKeyDown(220);
		if (!live && System.currentTimeMillis() - ctrlAt > 1000) ctrlDown = false; // its key-up was missed (the tab lost focus)
		return ctrlDown;
	}

	private static long ctrlAt;

	/** Every keyboard event, in order (Minecraft.runTickKeyboard). */
	public static void trackKey(int key, boolean down) {
		if (key == 29 || key == 157 || key == 219 || key == 220) {
			ctrlDown = down;
			ctrlAt = System.currentTimeMillis();
		}
	}

	/** @return true if the key was used */
	public boolean keyTyped(char c, int key) {
		if (!focused) {
			allSelected = false;
			return false;
		}
		boolean ctrl = ctrlHeld() || net.lax1dude.eaglercraft.Keyboard.isKeyDown(29) || net.lax1dude.eaglercraft.Keyboard.isKeyDown(157)
				|| net.lax1dude.eaglercraft.Keyboard.isKeyDown(219) || net.lax1dude.eaglercraft.Keyboard.isKeyDown(220);
		if (ctrl && key == 30) { // Ctrl+A: select all
			allSelected = !text.isEmpty();
			return true;
		}
		if (allSelected) {
			allSelected = false;
			if (key == KEY_BACK || key == 211) {
				text = "";
				return true;
			}
			if (numeric ? (c >= '0' && c <= '9') || c == '-' : ChatAllowedCharacters.isAllowedCharacter(c) && c != '|') text = "";
		}
		if (key == KEY_BACK && ctrl) {
			text = "";
			return true;
		}
		if (key == KEY_BACK) {
			if (!text.isEmpty()) {
				int cut = text.length();
				while (cut > 0 && text.charAt(cut - 1) == '\uFE0F') cut--;
				if (cut > 0) cut--;
				if (cut > 0 && Character.isLowSurrogate(text.charAt(cut)) && Character.isHighSurrogate(text.charAt(cut - 1))) cut--;
				text = text.substring(0, cut);
			}
			return true;
		}
		if (text.length() >= maxLength) return true;
		if (numeric) {
			if ((c >= '0' && c <= '9') || (c == '-' && text.isEmpty())) text += c;
			return true;
		}
		if (ChatAllowedCharacters.isAllowedCharacter(c) && c != '|') {
			text += c;
			return true;
		}
		return false;
	}

	/** Adds text at the end (e.g. an emoji from the picker), if it fits. */
	public void insert(String s) {
		if (text.length() + s.length() <= maxLength) text += s;
	}

	/** Parses a numeric field, or returns {@code fallback} if it is empty/invalid. */
	public int intValue(int fallback) {
		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
