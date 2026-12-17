/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis.
 *
 * Licensed under the GNU General Public License v3 or later; see COPYING.
 */
package borealis.client.Clickgui.marlow;

import borealis.client.module.Module;
import net.lax1dude.eaglercraft.Keyboard;

public class BindButton extends Button {
	private static final int KEY_ESCAPE = 1, KEY_BACK = 14, KEY_DELETE = 211;

	private final Module module;
	public boolean isListening;

	public BindButton(Module module) {
		super("Bind");
		this.module = module;
		this.width = 15;
	}

	private String getDisplayString() {
		int bind = this.module.getKey();
		return "Bind §7" + (bind > 0 ? Keyboard.getKeyName(bind) : "NONE");
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int dark = 0x22000000;
		int hoverDark = 0x44222222;
		int fill = this.isHovering(mouseX, mouseY) ? hoverDark : dark;

		fill(this.x, this.y, this.x + this.width, this.y + this.height, fill);
		drawString(this.isListening ? "Listening..." : getDisplayString(), this.x + 2.3f, this.y - 1.7f + 6, -1);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		boolean wasListening = this.isListening;
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (wasListening) {
			this.isListening = false;
		} else if (this.isHovering(mouseX, mouseY)) {
			MarlowClickGui.playSound();
		}
	}

	@Override
	public void onKeyPressed(int key) {
		if (this.isListening) {
			int targetKey = key;
			if (key == KEY_DELETE || key == KEY_BACK || key == KEY_ESCAPE) {
				targetKey = 0;
			}
			this.module.setKey(targetKey);
			this.isListening = false;
		}
	}

	@Override
	public void toggle() {
		this.isListening = !this.isListening;
	}

	@Override
	public boolean getState() {
		return !this.isListening;
	}
}
