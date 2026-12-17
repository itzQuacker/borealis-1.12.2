/*
 * Ported from Marlow Client's legacy click GUI
 * (https://github.com/nxghtCry0/marlowwwclient)
 * Copyright (C) 2026 nxght
 * Modified 2026 for Eaglercraft 1.12.2 / Borealis: GuiScreen input model,
 * GL drawing via Render2D, wheel scrolling via Mouse.getEventDWheel, and the
 * panel layout scaled to fit this engine's smaller GUI resolution.
 *
 * Licensed under the GNU General Public License v3 or later; see COPYING.
 */
package borealis.client.Clickgui.marlow;

import java.io.IOException;
import java.util.ArrayList;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.ui.Render2D;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.SoundEvents;

/** Panel-per-category click GUI (Marlow Client "LegacyUI" layout). */
public class MarlowClickGui extends GuiScreen {

	/** Original default secondary colour (20, 20, 20). */
	public static final int SECONDARY = 0xFF141414;

	private static final int KEY_ESCAPE = 1, KEY_LSHIFT = 42, KEY_RSHIFT = 54;

	private static MarlowClickGui INSTANCE;

	private final ArrayList<Widget> widgets = new ArrayList<Widget>();

	public MarlowClickGui() {
		INSTANCE = this;
		load();
	}

	/** Reuses one instance so panel positions survive closing the menu. */
	public static MarlowClickGui getInstance() {
		if (INSTANCE == null) {
			INSTANCE = new MarlowClickGui();
		}
		return INSTANCE;
	}

	private void load() {
		int x = 20;
		for (Category category : Category.values()) {
			Widget panel = new Widget(category.getDisplayName().toUpperCase(), x, 20, true);
			java.util.List<borealis.client.module.Sections.Section> secs = borealis.client.module.Sections.of(category);
			if (secs == null) {
				for (Module m : Borealis.instance.moduleManager.getModulesInCategory(category)) {
					panel.addButton(new ModuleButton(m));
				}
			} else { // split into sections, each with a title you can click to fold it
				for (borealis.client.module.Sections.Section sc : secs) {
					SectionLabel label = new SectionLabel(sc.name, sc.icon);
					for (Module m : Borealis.instance.moduleManager.getModulesInCategory(category)) {
						if (sc.name.equals(borealis.client.module.Sections.sectionOf(m))) label.members.add(new ModuleButton(m));
					}
					if (label.members.isEmpty()) continue;
					panel.getItems().add(label);
					for (Item i : label.members) panel.getItems().add(i);
				}
			}
			this.widgets.add(panel);
			x += 120;
		}
	}

	/** Shrinks the whole layout when the screen is too small for every panel. */
	public float getScaleFactor() {
		float needW = 20 + Category.values().length * 120 + 10;
		float scale = 1.0f;
		if (this.width < needW) {
			scale = Math.min(scale, this.width / needW);
		}
		if (this.height < 300f) {
			scale = Math.min(scale, this.height / 300f);
		}
		return scale;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float delta) {
		if (mc.world == null) borealis.client.ui.Aurora.render(width, height); // opened from the home screen
		Render2D.rect(0, 0, this.width, this.height, 0x55000000);

		float scale = getScaleFactor();
		int scaledMouseX = (int) (mouseX / scale);
		int scaledMouseY = (int) (mouseY / scale);
		int virtualW = (int) (this.width / scale), virtualH = (int) (this.height / scale);

		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, 1.0F);

		for (Widget w : this.widgets) w.drawScreen(scaledMouseX, scaledMouseY, delta, virtualW, virtualH);

		// description tooltip for the hovered module
		for (Widget widget : this.widgets) {
			if (!widget.isOpen()) continue;
			for (Item item : widget.getItems()) {
				if (item instanceof ModuleButton) {
					ModuleButton mb = (ModuleButton) item;
					String desc = mb.getModule().getDescription();
					if (mb.isHovering(scaledMouseX, scaledMouseY) && desc != null && !desc.isEmpty()) {
						int textW = Render2D.width(desc);
						Item.fill(scaledMouseX + 5, scaledMouseY - 15, scaledMouseX + 9 + textW, scaledMouseY - 1, 0xAA000000);
						Render2D.text(desc, scaledMouseX + 7, scaledMouseY - 12, -1);
					}
				}
			}
		}

		GlStateManager.popMatrix();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		float scale = getScaleFactor();
		int mx = (int) (mouseX / scale), my = (int) (mouseY / scale);
		for (Widget w : this.widgets) w.mouseClicked(mx, my, button);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		float scale = getScaleFactor();
		int mx = (int) (mouseX / scale), my = (int) (mouseY / scale);
		for (Widget w : this.widgets) w.mouseReleased(mx, my, state);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0) return;

		boolean shiftDown = Keyboard.isKeyDown(KEY_LSHIFT) || Keyboard.isKeyDown(KEY_RSHIFT);
		float scale = getScaleFactor();
		int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
		int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
		double scaledMouseX = mouseX / scale, scaledMouseY = mouseY / scale;

		if (shiftDown) {
			for (Widget c : this.widgets) c.setX(c.getX() + (wheel < 0 ? -30 : 30));
		} else {
			for (Widget c : this.widgets) {
				float totalHeight = c.isOpen() ? c.getItems().size() * 15f + 20f : 0f;
				if (scaledMouseX >= c.getX() && scaledMouseX <= c.getX() + c.getWidth() && scaledMouseY >= c.getY()
						&& scaledMouseY <= c.getY() + c.getHeight() + totalHeight) {
					c.setY(c.getY() + (wheel < 0 ? -15 : 15));
				}
			}
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		boolean wasBinding = false;
		for (Widget widget : this.widgets) {
			for (Item item : widget.getItems()) {
				if (item instanceof ModuleButton) {
					for (Item subItem : ((ModuleButton) item).getItems()) {
						if (subItem instanceof BindButton && ((BindButton) subItem).isListening) {
							wasBinding = true;
						}
						if (subItem instanceof SettingBindButton && ((SettingBindButton) subItem).isListening) {
							wasBinding = true;
						}
					}
				}
			}
		}

		for (Widget w : this.widgets) {
			w.onKeyPressed(keyCode);
			w.onKeyTyped(typedChar, keyCode);
		}

		if (wasBinding) {
			return; // the key was consumed by a keybind button (Esc just clears it)
		}
		if (keyCode == borealis.client.Borealis.menuKey() || keyCode == KEY_ESCAPE) {
			this.mc.displayGuiScreen(null);
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	public final ArrayList<Widget> getComponents() {
		return this.widgets;
	}

	public static void playSound() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.getSoundHandler() != null) {
			borealis.client.ui.UiSound.click(mc.getSoundHandler());
		}
	}
}
