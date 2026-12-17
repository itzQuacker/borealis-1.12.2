package borealis.client.replay;

import java.io.IOException;

import borealis.client.module.misc.Replays;
import borealis.client.ui.Render2D;
import borealis.client.ui.TextField;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.minecraft.client.gui.GuiScreen;

/**
 * Render settings, like the Java Replay Mod's: an encoding preset, the video's size, frame
 * rate and bitrate, name tags, a chroma key sky and downloading. The choices are remembered.
 */
public class GuiRenderSettings extends ReplayScreen {

	static final String[] PRESETS = { "MP4 Default", "MP4 High Quality", "MP4 Potato", "MP4 Custom Bitrate", "WebM Custom Bitrate" };
	private static final String[] CHROMA = { "Off", "Green", "Blue", "Magenta" };
	private static final int[] CHROMA_RGB = { 0, 0x00FF00, 0x0000FF, 0xFF00FF };

	private final GuiScreen parent;
	private final TextField wField, hField, fpsField, mbpsField;
	private final TextField[] fields;
	private int preset;
	private boolean nametags, download;
	private int chroma;
	private String error;

	public GuiRenderSettings(GuiScreen parent) {
		this.parent = parent;
		Replays r = Replays.INSTANCE;
		preset = 0;
		int w = 1920, h = 1080, fps = 60, mbps = 12;
		nametags = true;
		download = true;
		if (r != null) {
			for (int i = 0; i < PRESETS.length; i++) if (PRESETS[i].equals(r.renderPreset.getValString())) preset = i;
			w = (int) r.renderW.getValDouble();
			h = (int) r.renderH.getValDouble();
			fps = (int) r.renderFps.getValDouble();
			mbps = (int) r.renderMbps.getValDouble();
			nametags = r.renderNametags.getValBoolean();
			download = r.renderDownload.getValBoolean();
			for (int i = 0; i < CHROMA.length; i++) if (CHROMA[i].equals(r.renderChroma.getValString())) chroma = i;
		}
		wField = new TextField("Width", "" + w, true);
		hField = new TextField("Height", "" + h, true);
		fpsField = new TextField("Frame rate", "" + fps, true);
		mbpsField = new TextField("Bitrate (Mbps)", "" + mbps, true);
		fields = new TextField[] { wField, hField, fpsField, mbpsField };
		for (TextField f : fields) f.maxLength = 5;
	}

	private boolean customBitrate() {
		return preset >= 3;
	}

	/** Bits per pixel per frame of the fixed presets. */
	private static double quality(int preset) {
		return preset == 1 ? 0.25 : preset == 2 ? 0.03 : 0.1;
	}

	private double mbps(int w, int h, int fps) {
		if (customBitrate()) return Math.max(0.5, Math.min(200, mbpsField.intValue(12)));
		return Math.max(1, Math.min(200, w * (double) h * fps * quality(preset) / 1000000.0));
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		Render2D.rect(0, 0, width, height, 0x88000000);
		float pw = Math.min(360, width - 20), ph = Math.min(262, height - 16), px = (width - pw) / 2, py = (height - ph) / 2;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.text("Render camera path", px + 12, py + 10, Theme.TEXT);
		PathModel path = ReplayController.path;
		int w = wField.intValue(1920), h = hField.intValue(1080), fps = fpsField.intValue(60);
		String len = ReplayController.timeTenths(path.length()) + "  -  " + (int) Math.ceil(path.length() * Math.max(1, fps) / 1000.0 + 1) + " frames";
		Render2D.textScaled(len, px + pw - 12 - Render2D.widthF(len) * 0.7F, py + 12, 0.7F, Theme.TEXT_DIM);

		// preset
		float y = py + 30;
		Render2D.textScaled("Encoding preset", px + 12, y, 0.72F, Theme.TEXT_DIM);
		y += 10;
		float pwid = (pw - 24 - 4 * 4) / 5;
		String[] shortN = { "MP4", "MP4 High", "MP4 Potato", "MP4 Custom", "WebM Custom" };
		for (int i = 0; i < PRESETS.length; i++) {
			final int k = i;
			pill(shortN[i], preset == i, px + 12 + i * (pwid + 4), y, pwid, mx, my, () -> preset = k);
		}
		y += 30;
		// size
		float fw = (pw - 24 - 12) / 4;
		wField.setBounds(px + 12, y, fw);
		hField.setBounds(px + 16 + fw, y, fw);
		fpsField.setBounds(px + 20 + fw * 2, y, fw);
		mbpsField.setBounds(px + 24 + fw * 3, y, fw);
		if (!customBitrate()) mbpsField.text = "" + Math.round(mbps(w, h, Math.max(1, fps)));
		for (TextField f : fields) f.draw(mx, my);
		y += 20;
		String[][] sizes = { { "720p", "1280", "720" }, { "1080p", "1920", "1080" }, { "1440p", "2560", "1440" }, { "4K", "3840", "2160" } };
		for (int i = 0; i < sizes.length; i++) {
			final String[] sz = sizes[i];
			pill(sz[0], wField.text.equals(sz[1]) && hField.text.equals(sz[2]), px + 12 + i * 38, y, 35, mx, my, () -> {
				wField.text = sz[1];
				hField.text = sz[2];
			});
		}
		int[] rates = { 24, 30, 60 };
		for (int i = 0; i < rates.length; i++) {
			final int r = rates[i];
			pill(r + "", fpsField.text.equals("" + r), px + 20 + fw * 2 + i * 26, y, 23, mx, my, () -> fpsField.text = "" + r);
		}
		y += 24;
		// options
		Render2D.textScaled("Render name tags", px + 12, y + 4, 0.8F, Theme.TEXT);
		toggleSwitch(nametags, px + pw / 2 - 40, y, mx, my, () -> nametags = !nametags);
		Render2D.textScaled("Download when done", px + pw / 2 + 4, y + 4, 0.8F, Theme.TEXT);
		toggleSwitch(download, px + pw - 42, y, mx, my, () -> download = !download);
		y += 22;
		Render2D.textScaled("Chroma key sky", px + 12, y + 4, 0.8F, Theme.TEXT);
		for (int i = 0; i < CHROMA.length; i++) {
			final int k = i;
			pill(CHROMA[i], chroma == i, px + pw - 12 - (4 - i) * 52 + 4, y, 48, mx, my, () -> chroma = k);
		}
		y += 24;
		String codec = preset == 4 ? "VP9 in WebM" : "H.264 in MP4 (VP9 WebM if the browser can't)";
		Render2D.textScaled(codec + ", " + HString.format("%.1f", mbps(w, h, Math.max(1, fps))) + " Mbps, video only (no sound)", px + 12, y, 0.65F, Theme.TEXT_DIM);
		y += 10;
		Render2D.textScaled("The game draws every frame at this size, so it never skips. Esc or Cancel stops it.", px + 12, y, 0.65F, Theme.TEXT_DIM);
		y += 10;
		Render2D.textScaled("Saved in .clips" + (download ? " and downloaded." : "."), px + 12, y, 0.65F, Theme.TEXT_DIM);

		String why = error;
		if (why == null) why = path.problem();
		if (why == null && path.pos.size() < 2 && !path.drivesTime()) why = "Add at least 2 keyframes first (I on the overlay)";
		if (why == null && !PlatformRuntime.bcRenderSupported()) why = "This browser can't encode video (no WebCodecs)";
		if (why != null) Render2D.textScaled(why, px + 12, py + ph - 38, 0.7F, 0xFFE5484D);
		float by = py + ph - 26;
		button("Cancel", px + pw - 152, by, 66, 18, false, true, mx, my, () -> mc.displayGuiScreen(parent));
		button("Render", px + pw - 80, by, 68, 18, true, why == null || why == error, mx, my, this::render);
	}

	private void remember(int w, int h, int fps, double mbps) {
		Replays r = Replays.INSTANCE;
		if (r == null) return;
		r.renderPreset.setValString(PRESETS[preset]);
		r.renderW.setValDouble(w);
		r.renderH.setValDouble(h);
		r.renderFps.setValDouble(fps);
		if (customBitrate()) r.renderMbps.setValDouble(Math.round(mbps));
		r.renderNametags.setValBoolean(nametags);
		r.renderDownload.setValBoolean(download);
		r.renderChroma.setValString(CHROMA[chroma]);
	}

	private void render() {
		int w = wField.intValue(-1), h = hField.intValue(-1), fps = fpsField.intValue(-1);
		if (w < 16 || h < 16 || w > 7680 || h > 4320) {
			error = "The size must be from 16x16 up to 7680x4320";
			return;
		}
		if (fps < 1 || fps > 240) {
			error = "The frame rate must be 1 to 240";
			return;
		}
		double mb = mbps(w, h, fps);
		remember(w, h, fps, mb);
		ReplayRender.Job j = new ReplayRender.Job();
		j.w = w;
		j.h = h;
		j.fps = fps;
		j.mbps = mb;
		j.codec = preset == 4 ? "vp9" : "avc";
		j.nametags = nametags;
		j.download = download;
		j.chroma = CHROMA_RGB[chroma];
		j.presetName = PRESETS[preset];
		mc.displayGuiScreen(null);
		ReplayRender.start(j);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) {
			mc.displayGuiScreen(parent);
			return;
		}
		if (key == KeyboardConstants.KEY_RETURN) {
			render();
			return;
		}
		if (key == KeyboardConstants.KEY_TAB) {
			int i = -1;
			for (int j = 0; j < fields.length; j++) if (fields[j].focused) i = j;
			for (TextField f : fields) f.focused = false;
			fields[(i + 1) % fields.length].focused = true;
			return;
		}
		for (TextField f : fields) if (f.keyTyped(c, key)) {
			error = null;
			return;
		}
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		for (TextField f : fields) f.focused = f.inside(mx, my) && (f != mbpsField || customBitrate());
		error = null;
		super.mouseClicked(mx, my, button);
	}
}
