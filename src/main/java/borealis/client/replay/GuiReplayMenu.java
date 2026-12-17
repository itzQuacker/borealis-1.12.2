package borealis.client.replay;

import java.io.IOException;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.minecraft.client.gui.GuiBPOptionsScreen;

/** The Esc menu while watching a replay. The timelines are on the overlay (T for the mouse). */
public class GuiReplayMenu extends ReplayScreen {

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		if (!ReplayController.active()) {
			mc.displayGuiScreen(null);
			return;
		}
		Render2D.rect(0, 0, width, height, 0x66000000);
		float pw = 200, ph = 196, px = (width - pw) / 2, py = Math.max(56, (height - ph) / 2 + 10);
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		String name = ReplayController.meta() != null ? ReplayController.meta().optString("name", "Replay") : "Replay";
		Render2D.text(Render2D.trim(name, pw - 24, 1F), px + 12, py + 10, Theme.TEXT);
		String tm = ReplayController.time(ReplayController.clockNow()) + " / " + ReplayController.time(ReplayController.durationMs())
				+ (ReplayController.paused() ? "  paused" : "  " + ReplayController.speedText(ReplayController.speed()));
		Render2D.textScaled(tm, px + 12, py + 22, 0.7F, Theme.TEXT_DIM);
		float bx = px + 12, bw = pw - 24, by = py + 38;
		button("Back to replay", bx, by, bw, 18, true, true, mx, my, () -> mc.displayGuiScreen(null));
		by += 22;
		button("Mouse mode (T)", bx, by, bw, 18, false, true, mx, my, () -> mc.displayGuiScreen(new GuiReplayOverlay()));
		by += 22;
		button("Render camera path...", bx, by, bw, 18, false, true, mx, my, () -> mc.displayGuiScreen(new GuiRenderSettings(this)));
		by += 22;
		button("Keyframe presets... (X)", bx, by, bw, 18, false, true, mx, my, () -> mc.displayGuiScreen(new GuiKeyframePresets(this)));
		by += 22;
		button("Player Overview... (B)", bx, by, bw, 18, false, true, mx, my, () -> mc.displayGuiScreen(new GuiPlayerOverview(this)));
		by += 22;
		button("Replay settings...", bx, by, bw, 18, false, true, mx, my, () -> mc.displayGuiScreen(GuiBPOptionsScreen.replays(this)));
		by += 26;
		button("Exit replay", bx, by, bw, 18, false, true, mx, my, ReplayController::exit);
	}

	@Override
	protected void keyTyped(char ch, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) mc.displayGuiScreen(null);
		else if (key == mc.gameSettings.keyBindChat.getKeyCode()) mc.displayGuiScreen(new GuiReplayOverlay());
		else ReplayController.onKey(key);
	}
}
