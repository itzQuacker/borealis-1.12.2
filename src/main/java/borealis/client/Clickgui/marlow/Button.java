/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis.
 *
 * Licensed under the GNU General Public License v3 or later; see COPYING.
 */
package borealis.client.Clickgui.marlow;

public class Button extends Item {
	private boolean state;

	public Button(String name) {
		super(name);
		this.height = 14;
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		if (mouseButton == 0 && this.isHovering(mouseX, mouseY)) {
			this.onMouseClick();
		}
	}

	public void onMouseClick() {
		this.state = !this.state;
		this.toggle();
	}

	public void toggle() {
	}

	public boolean getState() {
		return this.state;
	}
}
