/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis (rendering, input and
 * settings adapted to this engine).
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See the COPYING file in the project root.
 */
package borealis.client.Clickgui.marlow;

import borealis.client.ui.Render2D;
import net.minecraft.client.Minecraft;

public class Item {
	protected final Minecraft mc = Minecraft.getMinecraft();
	private final String name;
	protected float x;
	protected float y;
	protected int width;
	protected int height;
	private boolean hidden;

	public Item(String name) {
		this.name = name;
	}

	public String getName() {
		return this.name;
	}

	public void setLocation(float x, float y) {
		this.x = x;
		this.y = y;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
	}

	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
	}

	public void mouseReleased(int mouseX, int mouseY, int releaseButton) {
	}

	public void update() {
	}

	public void onKeyTyped(char typedChar, int keyCode) {
	}

	public void onKeyPressed(int key) {
	}

	public float getX() {
		return this.x;
	}

	public float getY() {
		return this.y;
	}

	public int getWidth() {
		return this.width;
	}

	public void setWidth(int width) {
		this.width = width;
	}

	public int getHeight() {
		return this.height;
	}

	public void setHeight(int height) {
		this.height = height;
	}

	public boolean isHidden() {
		return this.hidden;
	}

	public boolean setHidden(boolean hidden) {
		this.hidden = hidden;
		return this.hidden;
	}

	protected void drawString(String text, double x, double y, int color) {
		Render2D.text(text, (int) x, (int) y, color);
	}

	/** context.fill(x1, y1, x2, y2, color) from the original, on this engine. */
	protected static void fill(float x1, float y1, float x2, float y2, int color) {
		Render2D.rect(x1, y1, x2 - x1, y2 - y1, color);
	}

	public boolean isHovering(int mouseX, int mouseY) {
		return mouseX >= this.getX() && mouseX <= this.getX() + this.getWidth() && mouseY >= this.getY()
				&& mouseY <= this.getY() + this.getHeight();
	}
}
