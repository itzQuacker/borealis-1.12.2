package borealis.client.replay;

import java.io.IOException;
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;

/** Keyframe presets (X): camera paths saved with this replay, to load again later. */
public class GuiKeyframePresets extends ReplayScreen {

	private final GuiScreen parent;
	private String selected;
	private String confirm;
	private Runnable confirmAction;
	private int scroll;

	public GuiKeyframePresets(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Render2D.rect(0, 0, width, height, 0x88000000);
		List<String> names = ReplayController.presetNames();
		if (selected != null && !names.contains(selected)) selected = null;
		float pw = Math.min(300, width - 20), ph = Math.min(240, height - 20), px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.text("Keyframe presets", px + 12, py + 10, Theme.TEXT);
		PathModel path = ReplayController.path;
		String cur = path.pos.size() + " position, " + path.time.size() + " time keyframes now";
		Render2D.textScaled(cur, px + pw - 12 - Render2D.widthF(cur) * 0.65F, py + 12, 0.65F, Theme.TEXT_DIM);
		float ly = py + 28, lh = ph - 28 - 56;
		Render2D.roundedRect(px + 12, ly, pw - 24, lh, 6, Theme.CARD);
		int rows = (int) ((lh - 4) / 16);
		scroll = Math.max(0, Math.min(Math.max(0, names.size() - rows), scroll));
		if (names.isEmpty()) {
			String s = "No presets yet. Save the camera path to use it again.";
			Render2D.textScaled(s, px + pw / 2 - Render2D.widthF(s) * 0.35F, ly + lh / 2 - 3, 0.7F, Theme.TEXT_DIM);
		}
		for (int i = 0; i < rows && i + scroll < names.size(); i++) {
			final String n = names.get(i + scroll);
			float ry = ly + 2 + i * 16;
			boolean sel = n.equals(selected), hov = inside(mx, my, px + 14, ry, pw - 28, 15);
			if (sel) Render2D.roundedRect(px + 14, ry, pw - 28, 15, 4, Render2D.alpha(Theme.accent(), 0.45F));
			else if (hov) Render2D.roundedRect(px + 14, ry, pw - 28, 15, 4, Theme.CARD_HOVER);
			Render2D.textScaled(Render2D.trim(n, pw - 40, 0.8F), px + 20, ry + 4, 0.8F, Theme.TEXT);
			hots.add(new Hot(px + 14, ry, pw - 28, 15, () -> {
				if (n.equals(selected) && System.currentTimeMillis() - lastClick < 350) load();
				selected = n;
				lastClick = System.currentTimeMillis();
			}));
		}
		float by = py + ph - 50;
		if (confirm != null) {
			Render2D.textScaled(confirm, px + 12, by + 5, 0.75F, 0xFFF5C451);
			button("No", px + pw - 112, by, 48, 18, false, true, mx, my, () -> confirm = null);
			button("Yes", px + pw - 60, by, 48, 18, true, true, mx, my, () -> {
				confirm = null;
				confirmAction.run();
			});
		} else {
			float bw = (pw - 24 - 12) / 4;
			button("Save as...", px + 12, by, bw, 18, false, !path.isEmpty(), mx, my, this::saveAs);
			button("Rename", px + 16 + bw, by, bw, 18, false, selected != null, mx, my, this::rename);
			button("Load", px + 20 + bw * 2, by, bw, 18, true, selected != null, mx, my, this::load);
			button("Remove", px + 24 + bw * 3, by, bw, 18, false, selected != null, mx, my, () -> ask("Remove \"" + selected + "\"?", () -> {
				ReplayController.removePreset(selected);
				selected = null;
			}));
		}
		button("Done", px + pw / 2 - 40, py + ph - 26, 80, 18, false, true, mx, my, () -> mc.displayGuiScreen(parent));
	}

	private long lastClick;

	private void ask(String q, Runnable r) {
		confirm = q;
		confirmAction = r;
	}

	private void saveAs() {
		mc.displayGuiScreen(new GuiTextPrompt(this, "Save the camera path as", selected != null ? selected : "Path " + (ReplayController.presetNames().size() + 1), s -> {
			final String n = s.trim();
			if (n.isEmpty()) return;
			if (ReplayController.hasPreset(n)) ask("Replace \"" + n + "\"?", () -> {
				ReplayController.savePreset(n);
				selected = n;
			});
			else {
				ReplayController.savePreset(n);
				selected = n;
				ReplayController.toast("Saved preset " + n);
			}
		}));
	}

	private void rename() {
		final String from = selected;
		mc.displayGuiScreen(new GuiTextPrompt(this, "Rename preset", from, s -> {
			String n = s.trim();
			if (n.isEmpty() || n.equals(from)) return;
			if (ReplayController.hasPreset(n)) {
				ReplayController.toast("There is already a preset called " + n);
				return;
			}
			ReplayController.renamePreset(from, n);
			selected = n;
		}));
	}

	private void load() {
		if (selected == null) return;
		final String n = selected;
		Runnable go = () -> {
			ReplayController.loadPreset(n);
			ReplayController.toast("Loaded preset " + n + " (Ctrl+Z to undo)");
			mc.displayGuiScreen(parent);
		};
		if (!ReplayController.path.isEmpty()) ask("Replace the current keyframes?", go);
		else go.run();
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int w = Mouse.getEventDWheel();
		if (w != 0) scroll += w > 0 ? -1 : 1;
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE || key == KeyboardConstants.KEY_X) mc.displayGuiScreen(parent);
	}
}
