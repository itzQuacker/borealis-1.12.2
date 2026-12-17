package borealis.client.replay;

import java.io.IOException;

import net.lax1dude.eaglercraft.KeyboardConstants;

/**
 * Open while a replay renders: it draws nothing (so nothing ends up in the video) but frees
 * the mouse for the page's progress box and its Cancel button. Esc cancels too.
 */
public class GuiRenderProgress extends ReplayScreen {

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		if (!ReplayRender.active()) mc.displayGuiScreen(null);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE || key == KeyboardConstants.KEY_P) ReplayRender.cancel();
	}
}
