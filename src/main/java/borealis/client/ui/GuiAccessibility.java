package borealis.client.ui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionButton;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;

/** Accessibility settings (like 1.21's): subtitles, auto jump, chat text and debug info options in one place. */
public class GuiAccessibility extends GuiScreen {

	private static final GameSettings.Options[] OPTIONS = { GameSettings.Options.SHOW_SUBTITLES, GameSettings.Options.AUTO_JUMP,
			GameSettings.Options.CHAT_OPACITY, GameSettings.Options.CHAT_SCALE, GameSettings.Options.CHAT_WIDTH,
			GameSettings.Options.CHAT_HEIGHT_FOCUSED, GameSettings.Options.GAMMA, GameSettings.Options.REDUCED_DEBUG_INFO,
			GameSettings.Options.SENSITIVITY, GameSettings.Options.FOV };
	private final GuiScreen parent;

	public GuiAccessibility(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		int i = 0;
		for (GameSettings.Options o : OPTIONS) {
			int x = this.width / 2 - 155 + i % 2 * 160, y = this.height / 6 + 24 * (i >> 1);
			if (o.getEnumFloat()) buttonList.add(new GuiOptionSlider(o.returnEnumOrdinal(), x, y, o));
			else buttonList.add(new GuiOptionButton(o.returnEnumOrdinal(), x, y, o, mc.gameSettings.getKeyBinding(o)));
			i++;
		}
		buttonList.add(new GuiButton(200, this.width / 2 - 100, this.height / 6 + 24 * ((i + 1) >> 1) + 12, I18n.format("gui.done")));
	}

	@Override
	protected void actionPerformed(GuiButton b) {
		if (!b.enabled) return;
		if (b.id < 100 && b instanceof GuiOptionButton) {
			GameSettings.Options o = ((GuiOptionButton) b).returnEnumOptions();
			mc.gameSettings.setOptionValue(o, 1);
			b.displayString = mc.gameSettings.getKeyBinding(o);
		}
		if (b.id == 200) {
			mc.gameSettings.saveOptions();
			mc.displayGuiScreen(parent);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float pt) {
		drawDefaultBackground();
		drawCenteredString(fontRendererObj, "Accessibility Settings", this.width / 2, 15, 0xFFFFFF);
		super.drawScreen(mouseX, mouseY, pt);
	}
}
