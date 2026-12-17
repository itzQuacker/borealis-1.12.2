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

public class Slider extends Button {
	private final Setting setting;
	private boolean isDragging;

	public Slider(Setting setting) {
		super(setting.getName());
		this.setting = setting;
		this.width = 15;
	}

	private String getDisplayString() {
		double currentVal = this.setting.getValDouble();
		String valStr = this.setting.onlyInt() ? String.valueOf((int) currentVal) : String.valueOf(currentVal);
		return this.getName() + " §7" + valStr;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.isDragging) {
			this.setSettingFromX(mouseX);
		}

		int dark = 0x22000000;
		int hoverDark = 0x44222222;
		int fill = this.isHovering(mouseX, mouseY) ? hoverDark : dark;

		fill(this.x, this.y, this.x + this.width, this.y + this.height, fill);

		float length = this.x + ((float) this.width) * this.partialMultiplier();
		if (length > this.x) {
			int accent = (Theme.accent() & 0x00FFFFFF) | (120 << 24);
			fill(this.x, this.y, length, this.y + this.height, accent);
		}

		drawString(getDisplayString(), this.x + 2.3f, this.y - 1.7f + 6, -1);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (this.isHovering(mouseX, mouseY) && mouseButton == 0) {
			this.isDragging = true;
			this.setSettingFromX(mouseX);
		}
	}

	@Override
	public void mouseReleased(int mouseX, int mouseY, int releaseButton) {
		if (releaseButton == 0) {
			this.isDragging = false;
		}
	}

	@Override
	public boolean isHovering(int mouseX, int mouseY) {
		for (Widget widget : MarlowClickGui.getInstance().getComponents()) {
			if (widget.drag) return false;
		}
		return (float) mouseX >= this.getX() && (float) mouseX <= this.getX() + (float) this.getWidth()
				&& (float) mouseY >= this.getY() && (float) mouseY < this.getY() + (float) this.height;
	}

	private void setSettingFromX(int mouseX) {
		float percent = ((float) mouseX - this.x) / ((float) this.width);
		percent = Math.max(0.0f, Math.min(1.0f, percent));
		double range = this.setting.getMax() - this.setting.getMin();
		double result = this.setting.getMin() + (range * percent);
		if (this.setting.onlyInt()) {
			this.setting.setValDouble(Math.round(result));
		} else {
			this.setting.setValDouble(Math.round(10.0 * result) / 10.0);
		}
	}

	private float partialMultiplier() {
		float mult = (float) ((this.setting.getValDouble() - this.setting.getMin())
				/ (this.setting.getMax() - this.setting.getMin()));
		return Math.max(0.0f, Math.min(1.0f, mult));
	}
}
