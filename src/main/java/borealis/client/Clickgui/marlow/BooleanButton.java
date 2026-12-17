/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis.
 *
 * Licensed under the GNU General Public License v3 or later; see COPYING.
 */
package borealis.client.Clickgui.marlow;

import borealis.client.settings.Setting;
import borealis.client.ui.Theme;

public class BooleanButton extends Button {
	private final Setting setting;

	public BooleanButton(Setting setting) {
		super(setting.getName());
		this.setting = setting;
		this.width = 15;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int accent = (Theme.accent() & 0x00FFFFFF) | (120 << 24);
		int dark = 0x22000000;
		int hoverDark = 0x44222222;

		boolean active = getState();
		int fill = active ? accent : (this.isHovering(mouseX, mouseY) ? hoverDark : dark);

		fill(this.x, this.y, this.x + this.width, this.y + this.height, fill);
		drawString(this.getName(), this.x + 2.3f, this.y - 1.7f + 6, active ? -1 : 0xFFAAAAAA);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (this.isHovering(mouseX, mouseY)) {
			MarlowClickGui.playSound();
		}
	}

	@Override
	public void toggle() {
		this.setting.setValBoolean(!this.setting.getValBoolean());
	}

	@Override
	public boolean getState() {
		return this.setting.getValBoolean();
	}
}
