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

/** A hotkey setting: click it, then press a key or a mouse button (right-click clears it). */
public class SettingBindButton extends Button {
	private static final int KEY_ESCAPE = 1, KEY_BACK = 14, KEY_DELETE = 211;

	private final Setting setting;
	public boolean isListening;

	public SettingBindButton(Setting setting) {
		super(setting.getName());
		this.setting = setting;
		this.width = 15;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		int fill = this.isHovering(mouseX, mouseY) ? 0x44222222 : 0x22000000;
		fill(this.x, this.y, this.x + this.width, this.y + this.height, fill);
		String text = this.isListening ? this.setting.getName() + " §7Press a key..."
				: this.setting.getName() + " §7" + Setting.keyName(this.setting.getKey());
		drawString(text, this.x + 2.3f, this.y - 1.7f + 6, -1);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		if (this.isListening && mouseButton >= 2) { // middle / side button
			this.setting.setKey(Setting.mouseCode(mouseButton));
			this.isListening = false;
			return;
		}
		if (this.isHovering(mouseX, mouseY) && mouseButton == 1) {
			this.setting.setKey(0);
			this.isListening = false;
			return;
		}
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
		if (!this.isListening) return;
		if (key == KEY_DELETE || key == KEY_BACK) this.setting.setKey(0);
		else if (key != KEY_ESCAPE) this.setting.setKey(key);
		this.isListening = false;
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
