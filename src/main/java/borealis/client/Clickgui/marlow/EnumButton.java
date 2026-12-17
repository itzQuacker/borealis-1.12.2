/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis.
 *
 * Licensed under the GNU General Public License v3 or later; see COPYING.
 */
package borealis.client.Clickgui.marlow;

import java.util.ArrayList;

import borealis.client.settings.Setting;

public class EnumButton extends Button {
	public Setting setting;

	public EnumButton(Setting setting) {
		super(setting.getName());
		this.setting = setting;
		this.width = 15;
	}

	private String getDisplayString() {
		return this.setting.getName() + " §7" + this.setting.getValString();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int dark = 0x22000000;
		int hoverDark = 0x44222222;
		int fill = this.isHovering(mouseX, mouseY) ? hoverDark : dark;

		fill(this.x, this.y, this.x + this.width, this.y + this.height, fill);
		drawString(getDisplayString(), this.x + 2.3f, this.y - 1.7f + 6, -1);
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
		ArrayList<String> options = this.setting.getOptions();
		int index = options.indexOf(this.setting.getValString());
		if (index + 1 >= options.size()) {
			this.setting.setValString(options.get(0));
		} else {
			this.setting.setValString(options.get(index + 1));
		}
	}

	@Override
	public boolean getState() {
		return true;
	}
}
