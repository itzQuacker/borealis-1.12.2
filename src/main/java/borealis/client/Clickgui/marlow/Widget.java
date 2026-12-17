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
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.minecraft.client.Minecraft;

/** One draggable category panel. */
public class Widget {
	protected final Minecraft mc = Minecraft.getMinecraft();
	private final List<Item> items = new ArrayList<Item>();

	private final String name;
	public boolean drag;
	private int x;
	private int y;
	private int x2;
	private int y2;
	private int width;
	private int height;
	private boolean open;

	public Widget(String name, int x, int y, boolean open) {
		this.name = name;
		this.x = x;
		this.y = y;
		this.width = 110;
		this.height = 18;
		this.open = open;
	}

	private void drag(int mouseX, int mouseY, int screenW, int screenH) {
		if (!this.drag) {
			return;
		}
		this.x = this.x2 + mouseX;
		this.y = this.y2 + mouseY;

		if (this.x < 0) this.x = 0;
		if (this.y < 0) this.y = 0;
		if (this.x + this.width > screenW) this.x = screenW - this.width;
		if (this.y + this.height > screenH) this.y = screenH - this.height;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks, int screenW, int screenH) {
		this.drag(mouseX, mouseY, screenW, screenH);

		int color = Theme.accent();
		int secondaryRGB = MarlowClickGui.SECONDARY;
		int darkBg = (secondaryRGB & 0x00FFFFFF) | (238 << 24);

		Item.fill(this.x, this.y, this.x + this.width, this.y + this.height, darkBg);
		Render2D.text(this.name, this.x + 4, this.y + 5, color);
		Item.fill(this.x, this.y + this.height - 1, this.x + this.width, this.y + this.height, color);

		if (this.open) {
			float totalItemHeight = this.getTotalItemHeight();
			int itemsBg = (secondaryRGB & 0x00FFFFFF) | (153 << 24);
			Item.fill(this.x, this.y + this.height, this.x + this.width, this.y + this.height + totalItemHeight, itemsBg);

			float currentY = this.y + this.height;
			for (Item item : this.getItems()) {
				if (item.isHidden()) continue;
				item.setLocation((float) this.x, currentY);
				item.setWidth(this.width);
				item.drawScreen(mouseX, mouseY, partialTicks);
				currentY += (float) item.getHeight() + 1f;
			}

			Item.fill(this.x, currentY, this.x + this.width, currentY + 2, color);
		}
	}

	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		if (mouseButton == 0 && this.isHovering(mouseX, mouseY)) {
			this.x2 = this.x - mouseX;
			this.y2 = this.y - mouseY;
			for (Widget component : MarlowClickGui.getInstance().getComponents()) {
				component.drag = false;
			}
			this.drag = true;
			return;
		}
		if (mouseButton == 1 && this.isHovering(mouseX, mouseY)) {
			this.open = !this.open;
			MarlowClickGui.playSound();
			return;
		}
		if (!this.open) {
			return;
		}
		for (Item item : this.getItems()) if (!item.isHidden()) item.mouseClicked(mouseX, mouseY, mouseButton);
	}

	public void mouseReleased(int mouseX, int mouseY, int releaseButton) {
		if (releaseButton == 0) {
			this.drag = false;
		}
		if (!this.open) {
			return;
		}
		for (Item item : this.getItems()) item.mouseReleased(mouseX, mouseY, releaseButton);
	}

	public void onKeyTyped(char typedChar, int keyCode) {
		if (!this.open) return;
		for (Item item : this.getItems()) item.onKeyTyped(typedChar, keyCode);
	}

	public void onKeyPressed(int key) {
		if (!open) return;
		for (Item item : this.getItems()) item.onKeyPressed(key);
	}

	public void addButton(Button button) {
		this.items.add(button);
	}

	public int getX() { return this.x; }
	public void setX(int x) { this.x = x; }
	public int getY() { return this.y; }
	public void setY(int y) { this.y = y; }
	public int getWidth() { return this.width; }
	public void setWidth(int width) { this.width = width; }
	public int getHeight() { return this.height; }
	public void setHeight(int height) { this.height = height; }
	public boolean isOpen() { return this.open; }
	public final List<Item> getItems() { return this.items; }

	public boolean isHovering(int mouseX, int mouseY) {
		return mouseX >= this.getX() && mouseX <= this.getX() + this.getWidth() && mouseY >= this.getY()
				&& mouseY <= this.getY() + this.getHeight();
	}

	private float getTotalItemHeight() {
		float height = 0.0f;
		for (Item item : this.getItems()) {
			if (item.isHidden()) continue; // folded away
			height += (float) item.getHeight() + 1;
		}
		return height;
	}
}
