package borealis.client.Clickgui.marlow;

import borealis.client.settings.Setting;
import net.minecraft.client.Minecraft;

/** A colour setting: its name and a live swatch; click to open the colour wheel. */
public class ColorButton extends Button {
	private final Setting setting;

	public ColorButton(Setting setting) {
		super(setting.getName());
		this.setting = setting;
		this.width = 15;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		fill(this.x, this.y, this.x + this.width, this.y + this.height, this.isHovering(mouseX, mouseY) ? 0x44222222 : 0x22000000);
		drawString(this.getName(), this.x + 2.3f, this.y - 1.7f + 6, 0xFFAAAAAA);
		int sx = (int) (this.x + this.width - 16);
		fill(sx - 1, this.y + 2, sx + 13, this.y + this.height - 2, 0xFF000000);
		fill(sx, this.y + 3, sx + 12, this.y + this.height - 3, this.setting.color());
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		if (mouseButton == 0 && this.isHovering(mouseX, mouseY)) {
			MarlowClickGui.playSound();
			Minecraft mc = Minecraft.getMinecraft();
			mc.displayGuiScreen(new borealis.client.ui.GuiColorPicker(mc.currentScreen, this.setting));
		}
	}

	@Override
	public void toggle() {
	}

	@Override
	public boolean getState() {
		return false;
	}
}
