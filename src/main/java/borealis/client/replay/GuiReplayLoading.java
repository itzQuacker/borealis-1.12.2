package borealis.client.replay;

import java.io.IOException;

import org.json.JSONObject;

import borealis.client.ui.Aurora;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;

/** Loads a replay from the browser's storage, then starts it. */
public class GuiReplayLoading extends ReplayScreen {

	private final GuiReplays list;
	private final JSONObject info;
	private final double id;
	private String error;
	private int ticks;
	private boolean asked, started;

	public GuiReplayLoading(GuiReplays list, JSONObject info) {
		this.list = list;
		this.info = info;
		this.id = info.optDouble("id");
	}

	@Override
	public void updateScreen() {
		ticks++;
		if (error != null || started) return;
		if (!asked) {
			asked = true;
			PlatformRuntime.bcRmLoad(id);
			return;
		}
		int st = PlatformRuntime.bcRmLoadState(id);
		if (st == -1 || st == 2) {
			error = "Couldn't read this replay";
		} else if (st == 1 && ticks > 2) { // let "Loading" show for a moment
			byte[] data = PlatformRuntime.bcRmTake(id);
			if (data == null || data.length == 0) {
				error = "This replay is empty";
				return;
			}
			started = true;
			try {
				if (!ReplayController.start(data, info, list)) {
					error = "This replay has no world in it";
					if (ReplayController.active()) ReplayController.exit();
					started = false;
				}
			} catch (RuntimeException e) {
				e.printStackTrace();
				error = "Couldn't play this replay (" + e.getClass().getSimpleName() + ")";
				started = false;
			}
		}
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x99000000);
		float pw = 220, ph = error != null ? 76 : 56, px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		String t = info.optString("name", "Replay");
		Render2D.text(Render2D.trim(t, pw - 24, 1F), px + pw / 2 - Math.min(pw - 24, Render2D.widthF(t)) / 2, py + 12, Theme.TEXT);
		if (error != null) {
			Render2D.textScaled(error, px + pw / 2 - Render2D.widthF(error) * 0.4F, py + 30, 0.8F, 0xFFE5484D);
			button("Back", px + pw / 2 - 35, py + 48, 70, 18, false, true, mx, my, () -> mc.displayGuiScreen(list));
		} else {
			String s = "Loading" + "...".substring(0, 1 + (ticks / 5) % 3);
			Render2D.textScaled(s, px + pw / 2 - Render2D.widthF("Loading...") * 0.4F, py + 32, 0.8F, Theme.TEXT_DIM);
		}
	}

	@Override
	protected void keyTyped(char ch, int key) throws IOException {
		if (key == 1 && (error != null || !started)) mc.displayGuiScreen(list);
	}
}
