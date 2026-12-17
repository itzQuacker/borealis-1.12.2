package borealis.client.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import borealis.client.module.misc.Friends;
import borealis.client.module.misc.Friends.Chat;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/** The screenshot gallery: thumbnails, a big view, download, delete and send to a friend. */
public class GuiScreenshots extends GuiScreen {

	private static final class Shot {
		double id;
		int w, h;
		double dur, size; // clips
		ResourceLocation thumb;
		int thumbState; // 0 none, 1 loading, 2 ready, 3 failed
	}

	private final GuiScreen parent;
	private final List<Shot> shots = new ArrayList<Shot>();
	private int version = -1;
	private boolean loaded;
	private float scroll, contentH;
	private Shot viewing;
	private ResourceLocation full;
	private byte[] fullBytes;
	private int fullState; // 0 none, 1 loading, 2 ready, 3 failed
	private boolean confirmDelete, sendOpen;
	private String status = "";
	private long statusAt;
	private static int texCount;
	private final List<ResourceLocation> made = new ArrayList<ResourceLocation>();
	private final Map<String, float[]> buttons = new HashMap<String, float[]>();
	private final List<Object[]> chatRows = new ArrayList<Object[]>();
	private final List<Object[]> tiles = new ArrayList<Object[]>();

	public GuiScreenshots(GuiScreen parent) {
		this.parent = parent;
	}

	// clips tab
	private boolean clipTab;
	private final List<Shot> clipShots = new ArrayList<Shot>();
	private int clipVersion = -1;
	private boolean clipsLoaded;

	/** Opens on the Clips tab. */
	public GuiScreenshots clips() {
		clipTab = true;
		return this;
	}

	private List<Shot> items() {
		return clipTab ? clipShots : shots;
	}

	private void updateClips() {
		int v = PlatformRuntime.bcClipVersion();
		if (v != clipVersion) {
			String list = PlatformRuntime.bcClipList();
			if (list != null) {
				clipVersion = v;
				clipsLoaded = true;
				Map<Double, Shot> old = new HashMap<Double, Shot>();
				for (Shot s : clipShots) old.put(s.id, s);
				clipShots.clear();
				JSONArray a = new JSONArray(list);
				for (int i = 0; i < a.length(); i++) {
					JSONObject o = a.getJSONObject(i);
					Shot s = old.get(o.getDouble("id"));
					if (s == null) {
						s = new Shot();
						s.id = o.getDouble("id");
						s.w = Math.max(1, o.optInt("w", 16));
						s.h = Math.max(1, o.optInt("h", 9));
						s.dur = o.optDouble("dur", 0);
						s.size = o.optDouble("size", 0);
					}
					clipShots.add(s);
				}
			}
		}
		int busy = 0;
		for (Shot s : clipShots) {
			if (s.thumbState != 1) continue;
			int st = PlatformRuntime.bcClipThumbState(s.id);
			if (st == 1) {
				s.thumb = texture(PlatformRuntime.bcClipThumbTake(s.id));
				s.thumbState = s.thumb != null ? 2 : 3;
			} else if (st == -1) {
				s.thumbState = 3;
			} else {
				busy++;
			}
		}
		for (Shot s : clipShots) {
			if (busy >= 3) break;
			if (s.thumbState == 0) {
				PlatformRuntime.bcClipThumbLoad(s.id);
				s.thumbState = 1;
				busy++;
			}
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void onGuiClosed() {
		for (ResourceLocation r : made) mc.getTextureManager().deleteTexture(r);
		made.clear();
	}

	private void say(String s) {
		status = s;
		statusAt = System.currentTimeMillis();
	}

	private ResourceLocation texture(byte[] data) {
		ImageData d = data == null ? null : ImageData.loadImageFile(data, "image/jpeg");
		if (d == null) return null;
		ResourceLocation r = mc.getTextureManager().getDynamicTextureLocation("bcshot" + (texCount++), new DynamicTexture(d));
		made.add(r);
		return r;
	}

	@Override
	public void updateScreen() {
		updateClips();
		int v = PlatformRuntime.bcShotVersion();
		if (v != version) {
			String list = PlatformRuntime.bcShotList();
			if (list != null) {
				version = v;
				loaded = true;
				Map<Double, Shot> old = new HashMap<Double, Shot>();
				for (Shot s : shots) old.put(s.id, s);
				shots.clear();
				JSONArray a = new JSONArray(list);
				for (int i = 0; i < a.length(); i++) {
					JSONObject o = a.getJSONObject(i);
					Shot s = old.get(o.getDouble("id"));
					if (s == null) {
						s = new Shot();
						s.id = o.getDouble("id");
						s.w = o.optInt("w", 16);
						s.h = o.optInt("h", 9);
					}
					shots.add(s);
				}
			}
		}
		// thumbnails, three at a time
		int busy = 0;
		for (Shot s : shots) {
			if (s.thumbState == 1) {
				int st = PlatformRuntime.bcShotState(s.id, true);
				if (st == 1) {
					s.thumb = texture(PlatformRuntime.bcShotTake(s.id, true));
					s.thumbState = s.thumb != null ? 2 : 3;
				} else if (st == -1) {
					s.thumbState = 3;
				} else {
					busy++;
				}
			}
		}
		for (Shot s : shots) {
			if (busy >= 3) break;
			if (s.thumbState == 0) {
				PlatformRuntime.bcShotLoad(s.id, true);
				s.thumbState = 1;
				busy++;
			}
		}
		if (viewing != null && fullState == 1) {
			int st = PlatformRuntime.bcShotState(viewing.id, false);
			if (st == 1) {
				fullBytes = PlatformRuntime.bcShotTake(viewing.id, false);
				full = texture(fullBytes);
				fullState = full != null ? 2 : 3;
			} else if (st == -1) {
				fullState = 3;
			}
		}
	}

	private void open(Shot s) {
		viewing = s;
		full = null;
		fullBytes = null;
		fullState = clipTab ? 0 : 1;
		confirmDelete = false;
		sendOpen = false;
		if (!clipTab) PlatformRuntime.bcShotLoad(s.id, false);
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		buttons.clear();
		if (mc.world == null) Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, mc.world == null ? 0x99000000 : 0xCC0B0D12);
		if (viewing != null) {
			drawViewer(mx, my);
		} else {
			drawGrid(mx, my);
		}
		if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 3000) {
			float sw = Render2D.widthF(status) * 0.85F + 14;
			Render2D.roundedRect(width / 2F - sw / 2, height - 44, sw, 14, 5, 0xE0202430);
			Render2D.textScaled(status, width / 2F - sw / 2 + 7, height - 40.5F, 0.85F, Theme.TEXT);
		}
	}

	private void button(String id, float x, float y, float w, float h, String label, int mx, int my, int color) {
		boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
		Render2D.roundedRect(x, y, w, h, 5, hov ? Render2D.lerpColor(color, 0xFFFFFFFF, 0.15F) : color);
		Render2D.textScaled(label, x + w / 2 - Render2D.widthF(label) * 0.425F, y + h / 2 - 3.8F, 0.85F, 0xFFFFFFFF);
		buttons.put(id, new float[] { x, y, w, h });
	}

	private void tab(String id, String label, float x, boolean on, int mx, int my) {
		float w = Render2D.widthF(label) * 0.8F + 14;
		boolean hov = mx >= x && mx <= x + w && my >= 14 && my <= 30;
		Render2D.roundedRect(x, 14, w, 16, 5, on ? Theme.accent() : hov ? Theme.CARD_HOVER : Theme.CARD);
		Render2D.textScaled(label, x + 7, 18.5F, 0.8F, on ? 0xFFFFFFFF : Theme.TEXT_DIM);
		buttons.put(id, new float[] { x, 14, w, 16 });
	}

	private void drawGrid(int mx, int my) {
		Render2D.textBig("Gallery", 20, 14, 1.4F, Theme.TEXT);
		float tx = 20 + Render2D.widthF("Gallery") * 1.4F + 14;
		String pl = "Pictures" + (loaded ? "  " + shots.size() : "");
		tab("tabpics", pl, tx, !clipTab, mx, my);
		tab("tabclips", "Clips" + (clipsLoaded ? "  " + clipShots.size() : ""), tx + Render2D.widthF(pl) * 0.8F + 18, clipTab, mx, my);
		List<Shot> list = items();
		boolean ready = clipTab ? clipsLoaded : loaded;
		String sub;
		if (clipTab) {
			String k = borealis.client.module.misc.Clips.INSTANCE != null
					? borealis.client.module.misc.Clips.INSTANCE.keyName() : "F8";
			sub = !ready ? "Loading..." : "Press " + k + " in game to start recording, and again to stop. Click a clip to watch, send or post it";
		} else {
			sub = !ready ? "Loading..." : "Press " + net.lax1dude.eaglercraft.Keyboard.getKeyName(mc.gameSettings.keyBindScreenshot.getKeyCode())
					+ " in game to take one. Click a picture to view, send or post it";
		}
		Render2D.textScaled(Render2D.trim(sub, width - 100, 0.75F), 21, 34, 0.75F, Theme.TEXT_DIM);
		button("back", width - 70, 14, 54, 16, "Back", mx, my, Theme.CARD);
		tiles.clear();
		if (ready && list.isEmpty()) {
			String a = clipTab ? "No clips yet" : "No screenshots yet";
			Render2D.textBig(a, width / 2F - Render2D.widthF(a) * 0.55F, height / 2F - 12, 1.1F, Theme.TEXT_DIM);
			return;
		}
		int cols = Math.max(2, (width - 40) / 150);
		float gap = 8, tw = (width - 40 - (cols - 1) * gap) / cols, th = tw * 9 / 16;
		float top = 48;
		for (int i = 0; i < list.size(); i++) {
			Shot s = list.get(i);
			float x = 20 + (i % cols) * (tw + gap), y = top + (i / cols) * (th + gap) - scroll;
			if (y + th < top || y > height) continue;
			boolean hov = mx >= x && mx <= x + tw && my >= y && my <= y + th && my > top;
			Render2D.roundedRect(x - (hov ? 1.5F : 0), y - (hov ? 1.5F : 0), tw + (hov ? 3 : 0), th + (hov ? 3 : 0), 5, hov ? Theme.accent() : Theme.CARD);
			float sc = Math.min((tw - 4) / s.w, (th - 4) / s.h);
			float iw = s.w * sc, ih = s.h * sc;
			if (s.thumbState == 2) {
				picture(s.thumb, x + tw / 2 - iw / 2, y + th / 2 - ih / 2, iw, ih);
			} else if (!clipTab) {
				String l = s.thumbState == 3 ? "Can't load" : "...";
				Render2D.textScaled(l, x + tw / 2 - Render2D.widthF(l) * 0.35F, y + th / 2 - 3, 0.7F, Theme.TEXT_FAINT);
			}
			if (clipTab) GuiFriends.playBadge(x + tw / 2 - iw / 2, y + th / 2 - ih / 2, iw, ih, s.dur, hov);
			tiles.add(new Object[] { s, x, y, tw, th });
		}
		contentH = ((list.size() + cols - 1) / cols) * (th + gap);
	}

	private void drawViewer(int mx, int my) {
		Shot s = viewing;
		List<Shot> list = items();
		float bottomBar = 30;
		float maxW = width - 40, maxH = height - 40 - bottomBar;
		float sc = Math.min(maxW / s.w, maxH / s.h);
		float iw = s.w * sc, ih = s.h * sc, ix = width / 2F - iw / 2, iy = 16 + maxH / 2 - ih / 2 + 4;
		Render2D.shadow(ix, iy, iw, ih, 4, 80);
		if (fullState == 2) picture(full, ix, iy, iw, ih);
		else if (s.thumbState == 2) picture(s.thumb, ix, iy, iw, ih); // blurry until the full one loads
		else Render2D.roundedRect(ix, iy, iw, ih, 4, Theme.CARD);
		if (fullState == 3) Render2D.textScaled("Couldn't load this picture", ix + 8, iy + 8, 0.8F, 0xFFEF4444);
		if (clipTab) {
			boolean hov = mx >= ix && mx <= ix + iw && my >= iy && my <= iy + ih;
			Render2D.rect(ix, iy, iw, ih, hov ? 0x30000000 : 0x50000000);
			float r = 22;
			Render2D.circle(width / 2F, iy + ih / 2, r, hov ? 0xF0000000 : 0xB0000000);
			Render2D.triangle(width / 2F - r * 0.35F, iy + ih / 2 - r * 0.5F, width / 2F - r * 0.35F, iy + ih / 2 + r * 0.5F, width / 2F + r * 0.55F, iy + ih / 2, 0xFFFFFFFF);
			buttons.put("play", new float[] { ix, iy, iw, ih });
		}

		int idx = list.indexOf(s);
		String date = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date((long) s.id));
		String info = clipTab
				? date + "   " + borealis.client.module.misc.Clips.time(s.dur) + "   " + Friends.mb(s.size) + "   " + (idx + 1) + "/" + list.size()
				: date + "   " + s.w + "x" + s.h + "   " + (idx + 1) + "/" + list.size();
		Render2D.textScaled(info, 20, height - 23, 0.75F, Theme.TEXT_DIM);
		float bx = width - 20;
		String del = confirmDelete ? "Click again to delete" : "Delete";
		float dw = Render2D.widthF(del) * 0.85F + 14;
		bx -= dw;
		button("delete", bx, height - 28, dw, 18, del, mx, my, confirmDelete ? 0xFFB03A3A : Theme.CARD);
		bx -= 56;
		button("post", bx, height - 28, 50, 18, "Post", mx, my, Theme.accent());
		bx -= 56;
		button("send", bx, height - 28, 50, 18, "Send", mx, my, Theme.accent());
		bx -= 76;
		button("download", bx, height - 28, 70, 18, "Download", mx, my, Theme.CARD);
		bx -= 52;
		button("close", bx, height - 28, 46, 18, "Back", mx, my, Theme.CARD);
		if (idx > 0) button("prev", 4, height / 2F - 14, 14, 28, "<", mx, my, Theme.CARD);
		if (idx < list.size() - 1) button("next", width - 18, height / 2F - 14, 14, 28, ">", mx, my, Theme.CARD);
		if (sendOpen) drawSend(mx, my);
	}

	private void drawSend(int mx, int my) {
		chatRows.clear();
		Friends f = Friends.INSTANCE;
		List<Chat> chats = new ArrayList<Chat>();
		if (f != null && f.isToggled()) {
			chats.addAll(f.groups.values());
			chats.addAll(f.friends.values());
		}
		float w = 170, rows = Math.min(10, Math.max(1, chats.size()));
		float h = 26 + rows * 15, x = width - 20 - w, y = height - 34 - h;
		Render2D.shadow(x, y, w, h, 6, 70);
		Render2D.roundedRect(x, y, w, h, 6, Theme.PANEL);
		buttons.put("sendbox", new float[] { x, y, w, h });
		Render2D.textScaled("Send to...", x + 8, y + 7, 0.8F, Theme.TEXT);
		if (chats.isEmpty()) {
			Render2D.textScaled("Add friends first (Friends panel)", x + 8, y + 20, 0.7F, Theme.TEXT_FAINT);
			return;
		}
		float yy = y + 20;
		for (int i = 0; i < rows; i++) {
			Chat c = chats.get(i);
			boolean hov = mx >= x + 4 && mx <= x + w - 4 && my >= yy && my <= yy + 14;
			Render2D.roundedRect(x + 4, yy, w - 8, 14, 4, hov ? Theme.CARD_HOVER : Theme.CARD);
			Emoji.draw(Render2D.trim((c.isGroup() ? "[Group] " : "") + c.name, w - 20, 0.75F), x + 9, yy + 3.5F, 0.75F, Theme.TEXT);
			chatRows.add(new Object[] { c, yy });
			yy += 15;
		}
	}

	private static void picture(ResourceLocation tex, float x, float y, float w, float h) {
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

	private boolean hit(String id, int mx, int my) {
		float[] r = buttons.get(id);
		return r != null && mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		if (viewing == null) {
			if (hit("back", mx, my)) {
				mc.displayGuiScreen(parent);
				return;
			}
			if (hit("tabpics", mx, my) || hit("tabclips", mx, my)) {
				clipTab = hit("tabclips", mx, my);
				scroll = 0;
				return;
			}
			if (my < 48) return;
			for (Object[] t : tiles) {
				float x = (Float) t[1], y = (Float) t[2], w = (Float) t[3], h = (Float) t[4];
				if (mx >= x && mx <= x + w && my >= y && my <= y + h) {
					open((Shot) t[0]);
					return;
				}
			}
			return;
		}
		if (sendOpen) {
			for (Object[] r : chatRows) {
				float y = (Float) r[1];
				float[] box = buttons.get("sendbox");
				if (box != null && mx >= box[0] + 4 && mx <= box[0] + box[2] - 4 && my >= y && my <= y + 14) {
					send((Chat) r[0]);
					return;
				}
			}
			sendOpen = hit("sendbox", mx, my);
			if (sendOpen) return;
		}
		if (!hit("delete", mx, my)) confirmDelete = false;
		if (hit("close", mx, my)) {
			viewing = null;
		} else if (clipTab && hit("play", mx, my)) {
			PlatformRuntime.bcVideoPlay("", "Clip from " + new java.text.SimpleDateFormat("d MMM HH:mm").format(new java.util.Date((long) viewing.id)), viewing.id);
		} else if (hit("post", mx, my)) {
			post();
		} else if (clipTab && hit("download", mx, my)) {
			PlatformRuntime.bcClipDownload(viewing.id, "borealis_clip_" + new java.text.SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new java.util.Date((long) viewing.id)) + ".webm");
			say("Downloading...");
		} else if (hit("download", mx, my)) {
			PlatformRuntime.bcShotDownload(viewing.id, "borealis_" + new java.text.SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new java.util.Date((long) viewing.id)) + ".jpg");
			say("Downloading...");
		} else if (hit("send", mx, my)) {
			sendOpen = true;
		} else if (hit("delete", mx, my)) {
			if (!confirmDelete) {
				confirmDelete = true;
				return;
			}
			List<Shot> list = items();
			int idx = list.indexOf(viewing);
			if (clipTab) PlatformRuntime.bcClipDelete(viewing.id);
			else PlatformRuntime.bcShotDelete(viewing.id);
			list.remove(viewing);
			viewing = null;
			if (!list.isEmpty()) open(list.get(Math.min(idx, list.size() - 1)));
			say("Deleted");
		} else if (hit("prev", mx, my)) {
			step(-1);
		} else if (hit("next", mx, my)) {
			step(1);
		}
	}

	private void step(int d) {
		List<Shot> list = items();
		int idx = list.indexOf(viewing) + d;
		if (idx >= 0 && idx < list.size()) open(list.get(idx));
	}

	/** Opens the Friends feed with this picture or clip ready to post. */
	private void post() {
		Friends f = Friends.INSTANCE;
		if (f == null || !f.isToggled()) {
			say("Turn on Friends (Misc) to post");
			return;
		}
		if (clipTab) {
			mc.displayGuiScreen(new GuiFriends(this).postWith(null, new double[] { viewing.id, viewing.dur, viewing.size }));
		} else if (fullBytes == null) {
			say("Still loading the picture, try again in a second");
		} else {
			mc.displayGuiScreen(new GuiFriends(this).postWith(fullBytes, null));
		}
	}

	private void send(Chat c) {
		Friends f = Friends.INSTANCE;
		sendOpen = false;
		if (f == null) return;
		if (clipTab) {
			String err = f.sendClip(c, viewing.id, viewing.dur, viewing.size);
			say(err == null ? "Sending clip to " + c.name + "..." : err);
			return;
		}
		if (fullBytes == null) {
			say("Still loading the picture, try again in a second");
			return;
		}
		String err = f.sendPicture(c, fullBytes);
		say(err == null ? "Sending to " + c.name + "..." : err);
	}

	@Override
	protected void keyTyped(char ch, int key) {
		if (key == 1) {
			if (sendOpen) sendOpen = false;
			else if (viewing != null) viewing = null;
			else mc.displayGuiScreen(parent);
		} else if (viewing != null && key == 203) {
			step(-1);
		} else if (viewing != null && key == 205) {
			step(1);
		}
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || viewing != null) return;
		scroll = Math.max(0, Math.min(Math.max(0, contentH - (height - 60)), scroll - (wheel > 0 ? 30 : -30)));
	}
}
