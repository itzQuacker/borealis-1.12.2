package borealis.client.replay;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import borealis.client.module.misc.Friends;
import borealis.client.module.misc.Replays;
import borealis.client.ui.Aurora;
import borealis.client.ui.Icons;
import borealis.client.ui.Notifications;
import borealis.client.ui.Render2D;
import borealis.client.ui.TextField;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglerZLIB;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.gui.GuiBPOptionsScreen;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * The Replay Viewer: saved replays with their picture, name, world and date. Type to find
 * one, click to pick it, double click (or Load) to watch it; Rename, Delete, the Editor,
 * Export and Import, and the settings (gear).
 */
public class GuiReplays extends ReplayScreen {

	private static final byte[] MAGIC = { 'B', 'R', 'P', 'L' };

	private final GuiScreen parent;
	private final List<JSONObject> rows = new ArrayList<JSONObject>();
	private final List<JSONObject> shown = new ArrayList<JSONObject>();
	private int listVer = -1, thumbVer = -1;
	private boolean loaded;
	private float scroll;
	private double selected = -1, deleting = -1;
	private long lastClick;
	private final TextField search = new TextField(null, "", false);
	private final Map<Double, ResourceLocation> thumbs = new HashMap<Double, ResourceLocation>();
	private final Map<Double, Boolean> noThumb = new HashMap<Double, Boolean>();
	private static int texCount;
	private String status;
	private long statusAt;
	// export / import in progress
	private double exporting = -1;
	private int exportStep;
	private boolean importing;

	public GuiReplays(GuiScreen parent) {
		this.parent = parent instanceof GuiReplays ? ((GuiReplays) parent).parent : parent;
		search.placeholder = "Type to search...";
		search.maxLength = 40;
		search.focused = true;
	}

	public GuiScreen parent() {
		return parent;
	}

	@Override
	public void initGui() {
		listVer = -1;
	}

	@Override
	public void onGuiClosed() {
		for (ResourceLocation r : thumbs.values()) if (r != null) mc.getTextureManager().deleteTexture(r);
		thumbs.clear();
		noThumb.clear();
		PlatformRuntime.bcRmThumbForget();
	}

	private void say(String s) {
		status = s;
		statusAt = System.currentTimeMillis();
	}

	@Override
	public void updateScreen() {
		int v = PlatformRuntime.bcRmVersion();
		if (v != listVer || !loaded) {
			String js = PlatformRuntime.bcRmList();
			if (js != null) {
				rows.clear();
				try {
					JSONArray a = new JSONArray(js);
					for (int i = 0; i < a.length(); i++) rows.add(a.getJSONObject(i));
				} catch (RuntimeException e) {
				}
				loaded = true;
				listVer = v;
			}
		}
		int tv = PlatformRuntime.bcRmThumbVersion();
		if (tv != thumbVer) { // a picture changed: read them again
			thumbVer = tv;
			for (ResourceLocation r : thumbs.values()) if (r != null) mc.getTextureManager().deleteTexture(r);
			thumbs.clear();
			noThumb.clear();
			PlatformRuntime.bcRmThumbForget();
		}
		filter();
		// pictures for the rows (a few at a time)
		int asked = 0;
		for (JSONObject r : shown) {
			double id = r.optDouble("id");
			if (thumbs.containsKey(id) || noThumb.containsKey(id)) continue;
			int st = PlatformRuntime.bcRmThumbState(id);
			if (st == 2 && asked < 4) {
				PlatformRuntime.bcRmThumbLoad(id);
				asked++;
			} else if (st == 1) {
				byte[] b = PlatformRuntime.bcRmThumbTake(id);
				ImageData d = b == null ? null : ImageData.loadImageFile(b, "image/jpeg");
				if (d == null) noThumb.put(id, true);
				else thumbs.put(id, mc.getTextureManager().getDynamicTextureLocation("bcreplay" + (texCount++), new DynamicTexture(d)));
			} else if (st == -1 || st == 3) noThumb.put(id, true);
		}
		exportStep();
		importStep();
	}

	private void filter() {
		shown.clear();
		String q = search.text.trim().toLowerCase();
		for (JSONObject r : rows) {
			if (q.isEmpty() || r.optString("name", "").toLowerCase().contains(q) || r.optString("where", "").toLowerCase().contains(q)) shown.add(r);
		}
	}

	private JSONObject sel() {
		for (JSONObject r : rows) if (r.optDouble("id") == selected) return r;
		return null;
	}

	/** Can a replay be watched now? Not from inside a normal world. */
	private boolean canWatch() {
		return mc.world == null || ReplayController.active();
	}

	private boolean isRecordingNow(double id) {
		return ReplayRecorder.isRecording() && (long) id == ReplayRecorder.recordingId();
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		hots.clear();
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, mc.world == null ? 0x99000000 : 0xCC0B0D12);
		float pw = Math.min(470, width - 16), px = (width - pw) / 2, py = 8, ph = height - 16;
		Render2D.shadow(px, py, pw, ph, 10, 6);
		Render2D.roundedRect(px, py, pw, ph, 10, Theme.PANEL);
		Render2D.textScaled("Replay Viewer", px + 14, py + 11, 1.2F, Theme.TEXT);
		// settings gear and the recording switch
		boolean gh = inside(mx, my, px + pw - 26, py + 7, 18, 18);
		Render2D.roundedRect(px + pw - 26, py + 7, 18, 18, 5, gh ? 0xFF2F3240 : 0xFF23252F);
		Icons.gear(px + pw - 17, py + 16, 11, Theme.TEXT, gh ? 0xFF2F3240 : 0xFF23252F);
		hots.add(new Hot(px + pw - 26, py + 7, 18, 18, () -> mc.displayGuiScreen(GuiBPOptionsScreen.replays(this))));
		Replays mod = Replays.INSTANCE;
		boolean rec = mod != null && mod.isToggled();
		String rl = rec ? "Recording on" : "Recording off";
		Render2D.textScaled(rl, px + pw - 70 - Render2D.widthF(rl) * 0.72F, py + 12, 0.72F, rec ? Theme.TEXT : Theme.TEXT_DIM);
		toggleSwitch(rec, px + pw - 64, py + 9, mx, my, () -> {
			if (mod != null) mod.toggle();
		});
		// search
		search.setBounds(px + 12, py + 30, pw - 24);
		search.draw(mx, my);
		String sub = ReplayRecorder.isRecording() ? "Recording now: " + ReplayController.time(ReplayRecorder.seconds() * 1000.0)
				: !canWatch() ? "Leave this world to watch a replay" : shown.size() + (shown.size() == 1 ? " replay" : " replays");
		Render2D.textScaled(sub, px + 14, py + 50, 0.7F, ReplayRecorder.isRecording() ? 0xFFE5484D : Theme.TEXT_DIM);

		float ly = py + 60, lh = ph - 60 - 52;
		float rh = 46;
		if (!loaded) {
			Render2D.textScaled("Loading...", px + 14, ly + 6, 0.85F, Theme.TEXT_DIM);
		} else if (shown.isEmpty()) {
			String a = rows.isEmpty() ? "No replays yet." : "No replay matches \"" + search.text.trim() + "\"";
			String b = rows.isEmpty() ? rec ? "Join a world and it gets recorded; leave it to save the replay." : "Turn on recording, then join a world." : "";
			Render2D.text(a, px + pw / 2 - Render2D.widthF(a) / 2, ly + lh / 2 - 12, Theme.TEXT);
			Render2D.textScaled(b, px + pw / 2 - Render2D.widthF(b) * 0.4F, ly + lh / 2 + 2, 0.8F, Theme.TEXT_DIM);
		} else {
			float contentH = shown.size() * (rh + 4);
			scroll = Math.max(0, Math.min((float) Math.ceil(Math.max(0, contentH - lh) / (rh + 4)) * (rh + 4), scroll));
			for (int i = 0; i < shown.size(); i++) {
				float ry = ly + i * (rh + 4) - scroll;
				if (ry < ly - 0.5F || ry + rh > ly + lh + 0.5F) continue; // whole rows only
				row(shown.get(i), px + 10, ry, pw - 20, rh, mx, my);
			}
		}

		// buttons
		JSONObject s = sel();
		boolean has = s != null, recSel = has && isRecordingNow(selected);
		float by = py + ph - 46, bw = (pw - 20 - 5 * 4) / 6;
		if (deleting >= 0 && s != null) {
			String q = "Delete \"" + Render2D.trim(s.optString("name", "Replay"), pw - 220, 0.8F) + "\"? This can't be undone.";
			Render2D.textScaled(q, px + 12, by + 5, 0.8F, 0xFFF5C451);
			button("Keep", px + pw - 128, by, 56, 18, false, true, mx, my, () -> deleting = -1);
			button("Delete", px + pw - 68, by, 56, 18, true, true, mx, my, () -> {
				PlatformRuntime.bcRmDelete(deleting);
				deleting = -1;
				selected = -1;
				say("Deleted");
			});
		} else {
			button("Load", px + 10, by, bw, 18, true, has && canWatch() && !recSel, mx, my, this::load);
			button("Rename", px + 14 + bw, by, bw, 18, false, has, mx, my, this::rename);
			button("Delete", px + 18 + bw * 2, by, bw, 18, false, has && !recSel, mx, my, () -> deleting = selected);
			button("Editor", px + 22 + bw * 3, by, bw, 18, false, has && !recSel, mx, my,
					() -> mc.displayGuiScreen(new GuiReplayEditor(this, sel())));
			button("Export", px + 26 + bw * 4, by, bw, 18, false, has && !recSel && exporting < 0, mx, my, this::export);
			button("Import", px + 30 + bw * 5, by, bw, 18, false, !importing, mx, my, this::startImport);
		}
		button(parent instanceof GuiReplays ? "Back" : "Cancel", px + 10, py + ph - 24, 70, 18, false, true, mx, my, () -> mc.displayGuiScreen(parent));
		if (ReplayRecorder.isRecording()) button("Stop recording", px + pw - 110, py + ph - 24, 100, 18, false, true, mx, my, ReplayRecorder::finish);
		if (status != null && System.currentTimeMillis() - statusAt < 4000) {
			Render2D.textScaled(status, px + 88, py + ph - 18, 0.75F, Theme.TEXT_DIM);
		}
	}

	private void row(final JSONObject r, float x, float y, float w, float h, int mx, int my) {
		final double id = r.optDouble("id");
		boolean sel = id == selected, hov = inside(mx, my, x, y, w, h);
		if (sel) Render2D.roundedRect(x, y, w, h, 6, Render2D.alpha(Theme.accent(), 0.4F));
		else Render2D.roundedRect(x, y, w, h, 6, hov ? Theme.CARD_HOVER : Theme.CARD);
		// picture (16:9) with the length in the corner
		float tw = 72, th = 40.5F, tx = x + 3, ty = y + 2.75F;
		ResourceLocation tex = thumbs.get(id);
		if (tex != null) picture(tex, tx, ty, tw, th);
		else {
			Render2D.roundedRect(tx, ty, tw, th, 4, 0xFF101218);
			Icons.play(tx + tw / 2, ty + th / 2, 12, 0xFF3A3E4A);
		}
		String dur = ReplayController.time(r.optDouble("dur"));
		float dw = Render2D.widthF(dur) * 0.6F;
		Render2D.roundedRect(tx + tw - dw - 6, ty + th - 10, dw + 4, 8.5F, 2, 0xC0000000);
		Render2D.textScaled(dur, tx + tw - dw - 4, ty + th - 8.5F, 0.6F, 0xFFFFFFFF);
		boolean recNow = isRecordingNow(id);
		String name = r.optString("name", "Replay");
		float textX = tx + tw + 8, textW = w - tw - 20;
		Render2D.textScaled(Render2D.trim(name, textW / 0.9F, 1F), textX, y + 6, 0.9F, Theme.TEXT);
		String where = r.optString("where", "");
		int nm = r.optJSONArray("markers") == null ? 0 : r.optJSONArray("markers").length();
		String line2 = (where.isEmpty() || where.equals(name) ? (r.optBoolean("sp") ? "Singleplayer" : "Server") : where);
		Render2D.textScaled(Render2D.trim(line2, textW / 0.7F, 1F), textX, y + 19, 0.7F, Theme.TEXT_DIM);
		String date = new java.text.SimpleDateFormat("d MMM yyyy, HH:mm").format(new java.util.Date((long) id));
		String info = date + "  -  " + Friends.mb(r.optDouble("size")) + (nm > 0 ? "  -  " + nm + (nm == 1 ? " marker" : " markers") : "")
				+ (recNow ? "  -  recording" : "");
		Render2D.textScaled(Render2D.trim(info, textW / 0.65F, 1F), textX, y + 31, 0.65F, recNow ? 0xFFE5484D : Theme.TEXT_FAINT);
		hots.add(new Hot(x, y, w, h, () -> {
			long now = System.currentTimeMillis();
			if (id == selected && now - lastClick < 350) load();
			selected = id;
			deleting = -1;
			lastClick = now;
		}));
	}

	static void picture(ResourceLocation tex, float x, float y, float w, float h) {
		net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(tex);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, 1);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		b.pos(x, y + h, 0).tex(0, 1).endVertex();
		b.pos(x + w, y + h, 0).tex(1, 1).endVertex();
		b.pos(x + w, y, 0).tex(1, 0).endVertex();
		b.pos(x, y, 0).tex(0, 0).endVertex();
		tess.draw();
	}

	private void load() {
		JSONObject s = sel();
		if (s == null || !canWatch() || isRecordingNow(selected)) return;
		mc.displayGuiScreen(new GuiReplayLoading(this, s));
	}

	private void rename() {
		final JSONObject s = sel();
		if (s == null) return;
		final double id = selected;
		mc.displayGuiScreen(new GuiTextPrompt(this, "Rename replay", s.optString("name", "Replay"), n -> {
			n = n.trim();
			if (n.isEmpty()) return;
			s.put("name", n);
			PlatformRuntime.bcRmMeta(s.toString());
			if (isRecordingNow(id)) ReplayRecorder.rename(n);
		}));
	}

	// ------------------------------------------------------------------ export / import

	private void export() {
		if (sel() == null) return;
		exporting = selected;
		exportStep = 0;
		say("Exporting...");
	}

	private void exportStep() {
		if (exporting < 0) return;
		if (exportStep == 0) {
			PlatformRuntime.bcRmLoad(exporting);
			PlatformRuntime.bcRmThumbForget();
			PlatformRuntime.bcRmThumbLoad(exporting);
			exportStep = 1;
			return;
		}
		int ds = PlatformRuntime.bcRmLoadState(exporting), ts = PlatformRuntime.bcRmThumbState(exporting);
		if (ds == -1 || ds == 2) {
			exporting = -1;
			say("Couldn't read that replay");
			return;
		}
		if (ds != 1 || ts == 0) return;
		JSONObject meta = null;
		for (JSONObject r : rows) if (r.optDouble("id") == exporting) meta = r;
		byte[] data = PlatformRuntime.bcRmTake(exporting);
		byte[] thumb = ts == 1 ? PlatformRuntime.bcRmThumbTake(exporting) : null;
		exporting = -1;
		if (meta == null || data == null) {
			say("Couldn't read that replay");
			return;
		}
		try {
			byte[] file = pack(meta, data, thumb);
			String name = meta.optString("name", "replay").replaceAll("[^A-Za-z0-9 _-]", "").trim();
			if (name.isEmpty()) name = "replay";
			EagRuntime.downloadFileWithName(name + ".bcreplay", file);
			say("Exported " + Friends.mb(file.length) + " (" + name + ".bcreplay)");
		} catch (IOException e) {
			say("Couldn't export (" + e.getMessage() + ")");
		}
	}

	/** A replay file: magic, version, info, picture and packets, gzipped. */
	static byte[] pack(JSONObject meta, byte[] data, byte[] thumb) throws IOException {
		ByteArrayOutputStream bo = new ByteArrayOutputStream(data.length / 2 + 4096);
		OutputStream gz = EaglerZLIB.newGZIPOutputStream(bo);
		DataOutputStream o = new DataOutputStream(gz);
		o.write(MAGIC);
		o.writeByte(1);
		byte[] m = meta.toString().getBytes(StandardCharsets.UTF_8);
		o.writeInt(m.length);
		o.write(m);
		o.writeInt(thumb == null ? 0 : thumb.length);
		if (thumb != null) o.write(thumb);
		o.writeInt(data.length);
		o.write(data);
		o.close();
		return bo.toByteArray();
	}

	private void startImport() {
		importing = true;
		EagRuntime.displayFileChooser("application/octet-stream", "bcreplay");
	}

	private void importStep() {
		if (!importing || !EagRuntime.fileChooserHasResult()) return;
		importing = false;
		FileChooserResult r = EagRuntime.getFileChooserResult();
		EagRuntime.clearFileChooserResult();
		if (r == null || r.fileData == null) {
			say("No file chosen");
			return;
		}
		try {
			InputStream in = EaglerZLIB.newGZIPInputStream(new ByteArrayInputStream(r.fileData));
			DataInputStream d = new DataInputStream(in);
			byte[] mg = new byte[4];
			d.readFully(mg);
			if (mg[0] != MAGIC[0] || mg[1] != MAGIC[1] || mg[2] != MAGIC[2] || mg[3] != MAGIC[3] || d.readByte() != 1) throw new IOException("not a Borealis replay");
			byte[] m = new byte[d.readInt()];
			d.readFully(m);
			int tl = d.readInt();
			byte[] thumb = tl > 0 ? new byte[tl] : null;
			if (thumb != null) d.readFully(thumb);
			byte[] data = new byte[d.readInt()];
			d.readFully(data);
			JSONObject meta = new JSONObject(new String(m, StandardCharsets.UTF_8));
			long id = System.currentTimeMillis();
			for (JSONObject row : rows) if ((long) row.optDouble("id") == id) id++;
			meta.put("id", id);
			meta.put("size", data.length);
			meta.remove("th");
			PlatformRuntime.bcRmSaveNew(meta.toString(), data, thumb);
			selected = id;
			say("Imported " + meta.optString("name", "a replay"));
			Notifications.push("Replays", "Imported " + meta.optString("name", "a replay"), true);
		} catch (IOException | RuntimeException e) {
			say("That file isn't a Borealis replay");
		}
	}

	// ------------------------------------------------------------------ input

	@Override
	protected void keyTyped(char ch, int key) throws IOException {
		if (key == KeyboardConstants.KEY_ESCAPE) {
			if (deleting >= 0) deleting = -1;
			else mc.displayGuiScreen(parent);
			return;
		}
		if (key == KeyboardConstants.KEY_RETURN || key == KeyboardConstants.KEY_NUMPADENTER) {
			if (selected < 0 && shown.size() > 0) selected = shown.get(0).optDouble("id");
			load();
			return;
		}
		if (key == KeyboardConstants.KEY_DELETE && sel() != null && !isRecordingNow(selected)) {
			deleting = selected;
			return;
		}
		if (key == KeyboardConstants.KEY_UP || key == KeyboardConstants.KEY_DOWN) {
			int i = -1;
			for (int j = 0; j < shown.size(); j++) if (shown.get(j).optDouble("id") == selected) i = j;
			i = Math.max(0, Math.min(shown.size() - 1, i + (key == KeyboardConstants.KEY_UP ? -1 : 1)));
			if (i >= 0 && i < shown.size()) selected = shown.get(i).optDouble("id");
			return;
		}
		search.focused = true;
		if (search.keyTyped(ch, key)) scroll = 0;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scroll -= wheel > 0 ? 50 : -50; // one row
	}
}
