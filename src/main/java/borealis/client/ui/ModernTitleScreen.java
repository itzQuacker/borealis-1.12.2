package borealis.client.ui;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * The 1.21 style title screen: the vanilla panorama and logo with Singleplayer,
 * Multiplayer, a wide Borealis Mods button, a row of icon buttons (profile,
 * language, accessibility, replays) and Options / Friends. ClickGUI's "Title screen" picks
 * this or the Borealis card menu.
 */
public class ModernTitleScreen extends GuiMainMenu {

	static final int ID_OPTIONS = 0, ID_SINGLEPLAYER = 1, ID_MULTIPLAYER = 2, ID_PROFILE = 4, ID_LANGUAGE = 5,
			ID_MODS = 50, ID_FRIENDS = 51, ID_ACCESSIBILITY = 52, ID_REPLAYS = 53;
	static final ResourceLocation LANGUAGE = new ResourceLocation("textures/gui/modern/icon_language.png");
	static final ResourceLocation ACCESSIBILITY = new ResourceLocation("textures/gui/modern/icon_accessibility.png");

	@Override
	public void initGui() {
		super.initGui(); // may redirect to first-run setup
		if (mc.currentScreen != this) return;
		buttonList.clear();
		int j = this.height / 4 + 48, x = this.width / 2 - 100;
		buttonList.add(new GuiButton(ID_SINGLEPLAYER, x, j, I18n.format("menu.singleplayer")));
		buttonList.add(new GuiButton(ID_MULTIPLAYER, x, j + 24, I18n.format("menu.multiplayer")));
		buttonList.add(new ModsButton(ID_MODS, x, j + 48));
		int ix = this.width / 2 - 46;
		buttonList.add(new IconButton(ID_PROFILE, ix, j + 72, 0, "Profile"));
		buttonList.add(new IconButton(ID_LANGUAGE, ix + 24, j + 72, 1, "Language"));
		buttonList.add(new IconButton(ID_ACCESSIBILITY, ix + 48, j + 72, 2, "Accessibility"));
		buttonList.add(new IconButton(ID_REPLAYS, ix + 72, j + 72, 3, "Replays"));
		buttonList.add(new GuiButton(ID_OPTIONS, x, j + 100, 98, 20, I18n.format("menu.options")));
		buttonList.add(new GuiButton(ID_FRIENDS, x + 102, j + 100, 98, 20, "Friends"));
	}

	@Override
	protected boolean bpModernLogo() {
		return true;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		super.drawScreen(mouseX, mouseY, partialTicks);
		for (GuiButton b : buttonList)
			if (b instanceof IconButton && b.isMouseOver()) drawHoveringText(java.util.Collections.singletonList(((IconButton) b).tip), mouseX, mouseY);
	}

	@Override
	protected void actionPerformed(GuiButton button) throws java.io.IOException {
		if (button.id == ID_FRIENDS) {
			mc.displayGuiScreen(new GuiFriends(this));
			return;
		}
		if (button.id == ID_ACCESSIBILITY) {
			mc.displayGuiScreen(net.minecraft.client.gui.GuiBPOptionsScreen.accessibility(this));
			return;
		}
		if (button.id == ID_REPLAYS) {
			mc.displayGuiScreen(new borealis.client.replay.GuiReplays(this));
			return;
		}
		if (button.id == ID_MODS) {
			borealis.client.module.render.ClickGUI gui = borealis.client.module.render.ClickGUI.INSTANCE;
			if (gui != null) gui.open();
			else mc.displayGuiScreen(new borealis.client.Clickgui.ClickGui());
			return;
		}
		super.actionPerformed(button);
	}

	/** Wide button with the Borealis logo at its right end, where Realms has its icon. */
	static final class ModsButton extends GuiButton {
		ModsButton(int id, int x, int y) {
			super(id, x, y, "Borealis Mods");
		}

		@Override
		public void func_191745_a(Minecraft mc, int mouseX, int mouseY, float pt) {
			super.func_191745_a(mc, mouseX, mouseY, pt);
			if (visible) Logo.draw(xPosition + width - 20, yPosition + 3, 14, 1.0F);
		}
	}

	/** A 20x20 button with an icon. */
	static final class IconButton extends GuiButton {
		final int icon;
		final String tip;

		IconButton(int id, int x, int y, int icon, String tip) {
			super(id, x, y, 20, 20, "");
			this.icon = icon;
			this.tip = tip;
		}

		@Override
		public void func_191745_a(Minecraft mc, int mouseX, int mouseY, float pt) {
			super.func_191745_a(mc, mouseX, mouseY, pt);
			if (!visible) return;
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.enableBlend();
			if (icon == 0) {
				Icons.person(xPosition + 10, yPosition + 10, 12, 0xFFFFFFFF);
			} else if (icon == 3) { // Replays: a play button
				Render2D.triangle(xPosition + 7, yPosition + 5, xPosition + 7, yPosition + 15, xPosition + 15, yPosition + 10, 0xFFFFFFFF);
			} else {
				mc.getTextureManager().bindTexture(icon == 1 ? LANGUAGE : ACCESSIBILITY);
				Gui.drawModalRectWithCustomSizedTexture(xPosition + 2, yPosition + 2, 0, 0, 15, 15, 15, 15);
			}
		}
	}
}
