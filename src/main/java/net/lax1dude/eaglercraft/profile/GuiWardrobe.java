package net.lax1dude.eaglercraft.profile;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import borealis.client.Borealis;
import borealis.client.ui.Aurora;
import borealis.client.ui.Icons;
import borealis.client.ui.Logo;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.ui.UiSound;
import borealis.client.util.Accounts;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

/**
 * The Wardrobe: your characters (a skin and a cape each) side by side. Flip through them with
 * the arrows, wear one, edit it in the full skin and cape editor, or delete it. Featured capes
 * and skins along the bottom go straight onto the character in the middle. Characters are
 * saved per account.
 */
public class GuiWardrobe extends GuiScreen {

	private static final int MAX = 8;
	private static final int GREEN = 0xFF3E9B4F;

	private final GuiScreen parent;
	/** {preset skin, custom skin, preset cape, custom cape} each. */
	private final List<int[]> chars = new ArrayList<int[]>();
	private int current; // the one you're wearing
	private int view; // the one in the middle (chars.size() = a new one)
	private float viewAnim;
	private boolean info;
	private float yaw = 25;
	private boolean dragging;
	private int lastDragX;
	private int stripScroll;
	private final CustomCape[] extraPreview = new CustomCape[BorealisExtraCapes.count()];
	private final List<float[]> boxes = new ArrayList<float[]>();
	private final List<String> ids = new ArrayList<String>();
	private String tip;
	private static ModelPlayer wideModel, slimModel;

	public GuiWardrobe(GuiScreen parent) {
		this.parent = parent;
		load();
		this.view = this.current;
		this.viewAnim = this.view;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---- saving ----------------------------------------------------------------------------

	private static String key() {
		return Accounts.prefix() + "wardrobe";
	}

	private static int[] fromProfile() {
		return new int[] { EaglerProfile.presetSkinId, EaglerProfile.customSkinId, EaglerProfile.presetCapeId, EaglerProfile.customCapeId };
	}

	private void load() {
		this.chars.clear();
		String s = Borealis.instance != null ? Borealis.instance.extra.get(key()) : null;
		try {
			if (s != null && !s.isEmpty()) {
				JSONObject o = new JSONObject(s);
				JSONArray a = o.getJSONArray("c");
				for (int i = 0; i < a.length() && i < MAX; i++) {
					JSONArray c = a.getJSONArray(i);
					this.chars.add(new int[] { c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3) });
				}
				this.current = MathHelper.clamp(o.optInt("cur"), 0, Math.max(0, this.chars.size() - 1));
			}
		} catch (RuntimeException e) {
			this.chars.clear();
		}
		if (this.chars.isEmpty()) {
			this.chars.add(fromProfile());
			this.current = 0;
		}
	}

	private void save() {
		if (Borealis.instance == null) return;
		JSONArray a = new JSONArray();
		for (int[] c : this.chars) a.put(new JSONArray().put(c[0]).put(c[1]).put(c[2]).put(c[3]));
		Borealis.instance.extra.put(key(), new JSONObject().put("cur", this.current).put("c", a).toString());
		Borealis.instance.config.saveIfChanged();
	}

	/** Puts a character on (and saves it as your profile's skin and cape). */
	private void wear(int i) {
		this.current = i;
		int[] c = this.chars.get(i);
		fix(c);
		EaglerProfile.presetSkinId = c[0];
		EaglerProfile.customSkinId = c[1];
		EaglerProfile.presetCapeId = c[2];
		EaglerProfile.customCapeId = c[3];
		EaglerProfile.save();
		save();
	}

	/** Uploads removed since: back to a preset. */
	private static void fix(int[] c) {
		if (c[0] < 0 && (c[1] < 0 || c[1] >= EaglerProfile.customSkins.size())) {
			c[0] = 0;
			c[1] = -1;
		}
		if (c[2] < 0 && (c[3] < 0 || c[3] >= EaglerProfile.customCapes.size())) {
			c[2] = 0;
			c[3] = -1;
		}
	}

	@Override
	public void initGui() {
		// back from the editor: what you're wearing now is the current character
		if (this.current < this.chars.size()) {
			int[] p = fromProfile();
			if (!java.util.Arrays.equals(p, this.chars.get(this.current))) {
				this.chars.set(this.current, p);
				save();
			}
		}
	}

	@Override
	public void onGuiClosed() {
		for (int i = 0; i < this.extraPreview.length; i++) {
			if (this.extraPreview[i] != null) this.extraPreview[i].delete();
			this.extraPreview[i] = null;
		}
	}

	// ---- what a character looks like --------------------------------------------------------

	private static SkinModel model(int[] c) {
		if (c[0] < 0 && c[1] >= 0 && c[1] < EaglerProfile.customSkins.size()) return EaglerProfile.customSkins.get(c[1]).model;
		return DefaultSkins.getSkinFromId(Math.max(0, c[0])).model;
	}

	private static ResourceLocation skin(int[] c) {
		if (c[0] < 0 && c[1] >= 0 && c[1] < EaglerProfile.customSkins.size()) return EaglerProfile.customSkins.get(c[1]).getResource();
		return DefaultSkins.getSkinFromId(Math.max(0, c[0])).location;
	}

	private static ResourceLocation cape(int[] c) {
		if (c[2] < 0 && c[3] >= 0 && c[3] < EaglerProfile.customCapes.size()) return EaglerProfile.customCapes.get(c[3]).getResource();
		return DefaultCapes.getCapeFromId(Math.max(0, c[2])).location;
	}

	private static String skinName(int[] c) {
		if (c[0] < 0 && c[1] >= 0 && c[1] < EaglerProfile.customSkins.size()) return EaglerProfile.customSkins.get(c[1]).name;
		return DefaultSkins.getSkinFromId(Math.max(0, c[0])).name;
	}

	private static String capeName(int[] c) {
		if (c[2] < 0 && c[3] >= 0 && c[3] < EaglerProfile.customCapes.size()) {
			String n = EaglerProfile.customCapes.get(c[3]).name;
			for (int i = 0; i < BorealisExtraCapes.count(); i++) if (BorealisExtraCapes.storedName(i).equalsIgnoreCase(n)) return BorealisExtraCapes.NAMES[i];
			return n;
		}
		return DefaultCapes.getCapeFromId(Math.max(0, c[2])).name;
	}

	private static ModelPlayer modelPlayer(boolean slim) {
		if (slim) {
			if (slimModel == null) {
				slimModel = new ModelPlayer(0.0F, true);
				slimModel.isChild = false;
			}
			return slimModel;
		}
		if (wideModel == null) {
			wideModel = new ModelPlayer(0.0F, false);
			wideModel.isChild = false;
		}
		return wideModel;
	}

	/** A character standing with its feet at (x, feet). Faded ones are drawn darker. */
	private void drawCharacter(int[] c, float x, float feet, float scale, float turn, boolean faded, boolean lookAtMouse, int mx, int my) {
		SkinModel sm = model(c);
		if (sm.highPoly != null && this.mc.gameSettings.enableFNAWSkins) {
			SkinPreviewRenderer.renderPreview((int) x, (int) feet, mx, my, false, sm, skin(c), null);
			return;
		}
		ModelPlayer m = modelPlayer(sm == SkinModel.ALEX);
		float t = (System.currentTimeMillis() % 100000L) / 1000.0F;
		float headYaw = lookAtMouse && !this.dragging ? MathHelper.clamp((mx - x) / 80.0F, -1, 1) * 35.0F : 0;
		float headPitch = lookAtMouse && !this.dragging ? MathHelper.clamp((my - (feet - scale * 1.6F)) / 80.0F, -1, 1) * 25.0F : 0;
		float shade = faded ? 0.38F : 1.0F;
		GlStateManager.enableTexture2D();
		GlStateManager.enableDepth();
		GlStateManager.disableBlend();
		GlStateManager.disableCull();
		GlStateManager.color(shade, shade, shade * 1.08F, 1);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, feet - 1.5F * scale, 100.0F);
		GlStateManager.scale(scale, scale, scale);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.scale(1.0F, -1.0F, 1.0F);
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.color(shade, shade, shade * 1.08F, 1);
		GlStateManager.rotate(-turn, 0.0F, 1.0F, 0.0F);
		ResourceLocation sk = skin(c);
		if (sk != null) this.mc.getTextureManager().bindTexture(sk);
		float idle = MathHelper.sin(t * 1.6F) * 0.05F; // breathing
		m.render(null, 0, idle, t * 20.0F, headYaw, headPitch, 0.0625F);
		ResourceLocation cp = cape(c);
		if (cp != null) {
			this.mc.getTextureManager().bindTexture(cp);
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 0.125F);
			GlStateManager.rotate(6.0F + MathHelper.sin(t * 1.6F) * 1.5F, 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
			m.renderCape(0.0625F);
			GlStateManager.popMatrix();
		}
		GlStateManager.popMatrix();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.enableCull();
		GlStateManager.color(1, 1, 1, 1);
	}

	// ---- drawing -----------------------------------------------------------------------------

	private void hit(String id, float x, float y, float w, float h) {
		this.boxes.add(new float[] { x, y, w, h });
		this.ids.add(id);
	}

	private String hitAt(int mx, int my) {
		for (int i = this.boxes.size() - 1; i >= 0; i--) {
			float[] b = this.boxes.get(i);
			if (mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3]) return this.ids.get(i);
		}
		return null;
	}

	private static boolean in(int mx, int my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}

	@Override
	public void drawScreen(int mx, int my, float pt) {
		try {
			drawScreen0(mx, my, pt);
		} catch (RuntimeException e) {
			if (!this.reported) e.printStackTrace();
			this.reported = true;
		}
	}

	private boolean reported;

	private void drawScreen0(int mx, int my, float pt) {
		this.boxes.clear();
		this.ids.clear();
		this.tip = null;
		if (this.mc.world == null) {
			Aurora.render(this.width, this.height);
			Render2D.rect(0, 0, this.width, this.height, 0x55000000);
		} else {
			this.drawDefaultBackground();
		}
		this.viewAnim += (this.view - this.viewAnim) * 0.22F;
		if (Math.abs(this.view - this.viewAnim) < 0.002F) this.viewAnim = this.view;
		if (this.dragging) {
			if (Mouse.isButtonDown(0)) {
				this.yaw += (mx - this.lastDragX) * 1.6F;
				this.lastDragX = mx;
			} else {
				this.dragging = false;
			}
		}

		drawSidebar(mx, my);
		float left = 58, right = this.width - 8;
		Logo.draw(left, 9, 13, 1);
		Render2D.textBig("Wardrobe", left + 17, 9, 1.0F, 0xFFFFFFFF);
		String who = Accounts.signedIn() ? "Signed in as " + EaglerProfile.getName() : "Playing as " + EaglerProfile.getName();
		Render2D.textScaled(who, right - Render2D.widthF(who) * 0.7F, 12, 0.7F, 0xFFB8BCC8);

		float stripH = 64, stripY = this.height - 8 - stripH;
		drawCarousel(mx, my, left, right, 30, stripY - 8);
		drawFeatured(mx, my, left, stripY, right - left, stripH);

		if (this.tip != null) {
			float w = Render2D.widthF(this.tip) * 0.75F + 10;
			float tx = Math.min(mx + 8, this.width - w - 2), ty = my - 14;
			Render2D.roundedRect(tx, ty, w, 12, 4, 0xF0101218);
			Render2D.textScaled(this.tip, tx + 5, ty + 2.6F, 0.75F, 0xFFFFFFFF);
		}
	}

	private static final String[] SIDE = { "Characters", "Skins", "Capes", "Back" };

	private void drawSidebar(int mx, int my) {
		float x = 8, y = 8, w = 42, h = this.height - 16;
		Render2D.shadow(x, y, w, h, 9, 70);
		Render2D.roundedRect(x, y, w, h, 9, 0xD80E0F14);
		for (int i = 0; i < SIDE.length; i++) {
			float cy = i == SIDE.length - 1 ? y + h - 40 : y + 6 + i * 42;
			boolean on = i == 0, hv = in(mx, my, x + 3, cy, w - 6, 36);
			if (on) Render2D.roundedRect(x + 3, cy, w - 6, 36, 7, Render2D.alpha(Theme.accent(), 0.28F));
			else if (hv) Render2D.roundedRect(x + 3, cy, w - 6, 36, 7, 0x30FFFFFF);
			if (on) Render2D.roundedRect(x, cy + 8, 2.5F, 20, 1.2F, Theme.accent());
			int col = on ? 0xFFFFFFFF : hv ? 0xFFE4E6EC : 0xFF9AA0AE;
			float ix = x + w / 2, iy = cy + 13;
			if (i == 0) Icons.person(ix, iy, 13, col);
			else if (i == 1) drawShirt(ix, iy, 13, col);
			else if (i == 2) drawCapeIcon(ix, iy, 13, col);
			else Icons.back(ix, iy, 12, col);
			Render2D.textScaled(SIDE[i], ix - Render2D.widthF(SIDE[i]) * 0.275F, cy + 25, 0.55F, col);
			hit("side" + i, x + 3, cy, w - 6, 36);
		}
	}

	private static void drawShirt(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.roundedRect(cx - s * 0.5F, cy - s * 0.6F, s, s * 1.3F, s * 0.12F, color);
		Render2D.quad(cx - s * 0.5F, cy - s * 0.6F, cx - s * 0.95F, cy - s * 0.15F, cx - s * 0.7F, cy + s * 0.1F, cx - s * 0.5F, cy - s * 0.1F, color);
		Render2D.quad(cx + s * 0.5F, cy - s * 0.6F, cx + s * 0.5F, cy - s * 0.1F, cx + s * 0.7F, cy + s * 0.1F, cx + s * 0.95F, cy - s * 0.15F, color);
	}

	private static void drawCapeIcon(float cx, float cy, float size, int color) {
		float s = size / 2;
		Render2D.rect(cx - s * 0.55F, cy - s * 0.75F, s * 1.1F, s * 0.22F, color);
		Render2D.quad(cx - s * 0.45F, cy - s * 0.55F, cx - s * 0.75F, cy + s * 0.8F, cx + s * 0.75F, cy + s * 0.8F, cx + s * 0.45F, cy - s * 0.55F, color);
	}

	private void drawCarousel(int mx, int my, float left, float right, float top, float bottom) {
		float cx = (left + right) / 2;
		float feet = bottom - 52;
		float scale = MathHelper.clamp((feet - top - 8) / 2.15F, 22, 70);
		float spacing = Math.min((right - left) * 0.27F, scale * 2.6F);
		int base = Math.round(this.viewAnim);
		// back to front: the far ones first so the middle one is on top
		int[] order = { -2, 2, -1, 1, 0 };
		for (int k : order) {
			int i = base + k;
			float off = i - this.viewAnim;
			if (Math.abs(off) > 2.2F) continue;
			float sx = cx + off * spacing;
			float near = 1 - Math.min(1, Math.abs(off));
			float s = scale * (0.62F + 0.38F * near);
			if (sx - s * 0.65F < left || sx + s * 0.65F > right) continue; // no room on screen
			float f = feet - (1 - near) * scale * 0.18F;
			boolean middle = i == this.view;
			if (i >= 0 && i < this.chars.size()) {
				Render2D.roundedRect(sx - s * 0.75F, f - 2, s * 1.5F, 5, 2.5F, middle ? 0x66000000 : 0x40000000); // shadow on the floor
				try {
					drawCharacter(this.chars.get(i), sx, f, s, middle ? this.yaw : 25 - off * 12, !middle, middle, mx, my);
				} catch (RuntimeException e) {
					// a texture that isn't ready yet
				}
				if (i == this.current && !middle) {
					Render2D.roundedRect(sx - 18, f + 6, 36, 10, 5, Render2D.alpha(GREEN, 0.85F));
					Render2D.textScaled("Wearing", sx - Render2D.widthF("Wearing") * 0.3F, f + 8.2F, 0.6F, 0xFFFFFFFF);
				}
				if (!middle) hit("slot" + i, sx - s * 0.6F, f - s * 2.05F, s * 1.2F, s * 2.1F);
			} else {
				// an empty spot: make a new character here
				float pw = s * 1.15F, ph = s * 1.9F, px = sx - pw / 2, py = f - ph;
				boolean hv = !middle && in(mx, my, px, py, pw, ph);
				int a = middle ? 0x50 : hv ? 0x48 : 0x26;
				Render2D.roundedOutline(px, py, pw, ph, 8, 1.5F, (a << 24) | 0xFFFFFF, (a / 3 << 24) | 0xFFFFFF);
				float ps = Math.min(16, s * 0.35F);
				int pc = ((middle ? 0xC0 : hv ? 0xA0 : 0x60) << 24) | 0xFFFFFF;
				Render2D.rect(sx - ps / 2, py + ph / 2 - 1, ps, 2, pc);
				Render2D.rect(sx - 1, py + ph / 2 - ps / 2, 2, ps, pc);
				if (this.chars.size() < MAX && (i == this.chars.size() || !middle)) hit(middle ? "new" : "slot" + Math.min(i < 0 ? -1 : i, this.chars.size()), px, py, pw, ph);
			}
		}

		// turning the middle one
		boolean real = this.view < this.chars.size();
		if (real) hit("drag", cx - scale * 0.7F, feet - scale * 2.1F, scale * 1.4F, scale * 2.1F);

		// arrows beside the middle one
		float ay = feet - scale * 1.05F, ax = scale * 1.05F + 16;
		arrow(cx - ax, ay, true, this.view > 0, mx, my);
		arrow(cx + ax, ay, false, this.view < Math.min(this.chars.size(), MAX - 1), mx, my);

		// the label and buttons under it
		String label = !real ? (this.chars.size() >= MAX ? "You have the most characters you can" : "Make a new character")
				: this.view == this.current ? "This is your current character" : "Character " + (this.view + 1) + " of " + this.chars.size();
		Render2D.textScaled(label, cx - Render2D.widthF(label) * 0.425F, feet + 8, 0.85F, 0xFFE8EAF0);
		float bw = 148, bh = 22, by = feet + 22, bx = cx - (bw + 52) / 2;
		String main = !real ? "Make character" : this.view == this.current ? "Edit character" : "Wear character";
		boolean can = real || this.chars.size() < MAX;
		boolean hv = can && in(mx, my, bx, by, bw, bh);
		Render2D.shadow(bx, by, bw, bh, 6, 50);
		Render2D.roundedRect(bx, by, bw, bh, 6, !can ? 0xFF2A2D38 : hv ? Render2D.lerpColor(GREEN, 0xFFFFFFFF, 0.14F) : GREEN);
		Render2D.roundedRect(bx, by + bh - 3, bw, 3, 1.5F, 0x30000000); // a little depth, like a pressable button
		Render2D.textScaled(main, bx + bw / 2 - Render2D.widthF(main) * 0.475F, by + 6.8F, 0.95F, can ? 0xFFFFFFFF : 0xFF6A6F7C);
		if (can) hit("main", bx, by, bw, bh);
		// delete
		float tx = bx + bw + 6;
		boolean canDel = real && this.chars.size() > 1;
		boolean th = canDel && in(mx, my, tx, by, 22, bh);
		Render2D.roundedRect(tx, by, 22, bh, 6, th ? 0xFFB03A3A : 0xFF1B1D25);
		drawBin(tx + 11, by + 11, canDel ? 0xFFFFFFFF : 0xFF50545F);
		if (canDel) hit("delete", tx, by, 22, bh);
		if (th) this.tip = "Delete this character";
		// info
		float ix = tx + 28;
		boolean ih = real && in(mx, my, ix, by, 22, bh);
		Render2D.roundedRect(ix, by, 22, bh, 6, this.info ? Theme.accent() : ih ? 0xFF2A2D3A : 0xFF1B1D25);
		Render2D.circle(ix + 11, by + 6.5F, 1.3F, real ? 0xFFFFFFFF : 0xFF50545F);
		Render2D.rect(ix + 10.1F, by + 9.2F, 1.8F, 7, real ? 0xFFFFFFFF : 0xFF50545F);
		if (real) hit("info", ix, by, 22, bh);

		if (this.info && real) {
			int[] c = this.chars.get(this.view);
			float iw = 120, ih2 = 58, ipx = Math.min(right - iw, cx + scale * 0.9F + 34), ipy = feet - scale * 2.0F;
			Render2D.shadow(ipx, ipy, iw, ih2, 8, 60);
			Render2D.roundedRect(ipx, ipy, iw, ih2, 8, 0xE60E0F14);
			Render2D.textScaled("Character " + (this.view + 1), ipx + 8, ipy + 7, 0.8F, 0xFFFFFFFF);
			Render2D.textScaled("Skin", ipx + 8, ipy + 21, 0.65F, 0xFF6A6F7C);
			Render2D.textScaled(Render2D.trim(skinName(c), iw - 40, 0.7F), ipx + 32, ipy + 20.5F, 0.7F, 0xFFD7DAE2);
			Render2D.textScaled("Cape", ipx + 8, ipy + 33, 0.65F, 0xFF6A6F7C);
			Render2D.textScaled(Render2D.trim(capeName(c), iw - 40, 0.7F), ipx + 32, ipy + 32.5F, 0.7F, 0xFFD7DAE2);
			Render2D.textScaled(this.view == this.current ? "Wearing it now" : "Not wearing it", ipx + 8, ipy + 45, 0.62F,
					this.view == this.current ? 0xFF6FD08A : 0xFF9AA0AE);
		}
	}

	private void arrow(float x, float y, boolean leftSide, boolean enabled, int mx, int my) {
		boolean hv = enabled && in(mx, my, x - 11, y - 11, 22, 22);
		Render2D.circle(x, y, 11, enabled ? (hv ? 0xF02A2D3A : 0xD01B1D25) : 0x601B1D25);
		int col = enabled ? 0xFFFFFFFF : 0xFF50545F;
		if (leftSide) Icons.back(x - 0.5F, y, 11, col);
		else {
			float s = 5.5F, t = 11 * 0.16F;
			Render2D.line(x - s * 0.25F + 0.5F, y - s * 0.55F, x + s * 0.3F + 0.5F, y, t, col);
			Render2D.line(x + s * 0.3F + 0.5F, y, x - s * 0.25F + 0.5F, y + s * 0.55F, t, col);
		}
		if (enabled) hit(leftSide ? "prev" : "next", x - 11, y - 11, 22, 22);
	}

	private static void drawBin(float cx, float cy, int color) {
		Render2D.rect(cx - 4.5F, cy - 4.5F, 9, 1.4F, color);
		Render2D.rect(cx - 1.5F, cy - 6, 3, 1.4F, color);
		Render2D.roundedRect(cx - 3.5F, cy - 2.5F, 7, 8, 1.2F, color);
		Render2D.rect(cx - 1.6F, cy - 1, 0.9F, 5, 0xFF1B1D25);
		Render2D.rect(cx + 0.7F, cy - 1, 0.9F, 5, 0xFF1B1D25);
	}

	// ---- featured items ------------------------------------------------------------------------

	/** Borealis capes first, then every other cape, then the skins. {kind, index}: 0 extra cape, 1 cape, 2 skin. */
	private static List<int[]> featured() {
		List<int[]> out = new ArrayList<int[]>();
		for (int i = 0; i < BorealisExtraCapes.count(); i++) out.add(new int[] { 0, i });
		for (DefaultCapes c : DefaultCapes.defaultCapesMap) if (c != null && c != DefaultCapes.NO_CAPE) out.add(new int[] { 1, c.id });
		DefaultSkins[] arr = DefaultSkins.defaultSkinsMap;
		int n = arr.length;
		if (!net.lax1dude.eaglercraft.EagRuntime.getConfiguration().isAllowFNAWSkins()) n -= 5;
		for (int i = 0; i < n; i++) if (arr[i] != null && arr[i].model.highPoly == null) out.add(new int[] { 2, arr[i].id });
		return out;
	}

	private ResourceLocation extraTexture(int i) {
		if (this.extraPreview[i] == null) {
			this.extraPreview[i] = new CustomCape(BorealisExtraCapes.storedName(i), BorealisExtraCapes.data(i));
			this.extraPreview[i].load();
		}
		return this.extraPreview[i].getResource();
	}

	private static final int TILE = 36;

	private void drawFeatured(int mx, int my, float x, float y, float w, float h) {
		Render2D.shadow(x, y, w, h, 9, 60);
		Render2D.roundedRect(x, y, w, h, 9, 0xD80E0F14);
		Render2D.textScaled("FEATURED ITEMS", x + 10, y + 7, 0.65F, 0xFFB8BCC8);
		boolean real = this.view < this.chars.size();
		String hint = real ? "Click one to put it on " + (this.view == this.current ? "your character" : "character " + (this.view + 1)) : "";
		Render2D.textScaled(hint, x + w - 10 - Render2D.widthF(hint) * 0.6F, y + 7.5F, 0.6F, 0xFF6A6F7C);
		List<int[]> items = featured();
		float tx0 = x + 24, tw = w - 48;
		int fit = Math.max(1, (int) ((tw + 4) / (TILE + 4)));
		this.stripScroll = MathHelper.clamp(this.stripScroll, 0, Math.max(0, items.size() - fit));
		float ty = y + 20;
		int[] worn = real ? this.chars.get(this.view) : null;
		for (int k = 0; k < fit && this.stripScroll + k < items.size(); k++) {
			int[] it = items.get(this.stripScroll + k);
			float tx = tx0 + k * (TILE + 4);
			boolean hv = in(mx, my, tx, ty, TILE, TILE);
			boolean on = worn != null && isOn(worn, it);
			if (on) Render2D.roundedRect(tx - 1.5F, ty - 1.5F, TILE + 3, TILE + 3, 7, GREEN);
			Render2D.roundedRect(tx, ty, TILE, TILE, 6, hv ? 0xFF2A2D3A : 0xFF1B1D25);
			drawItem(it, tx, ty);
			if (it[0] == 0) Render2D.roundedRect(tx + TILE - 9, ty + 2, 7, 7, 3.5F, Theme.accent()); // a Borealis cape
			hit("feat" + (this.stripScroll + k), tx, ty, TILE, TILE);
			if (hv) this.tip = itemName(it) + (it[0] == 2 ? " (skin)" : " (cape)");
		}
		// scroll arrows at the ends
		boolean canL = this.stripScroll > 0, canR = this.stripScroll + fit < items.size();
		stripArrow(x + 12, ty + TILE / 2F, true, canL, mx, my);
		stripArrow(x + w - 12, ty + TILE / 2F, false, canR, mx, my);
	}

	private void stripArrow(float x, float y, boolean leftSide, boolean enabled, int mx, int my) {
		boolean hv = enabled && in(mx, my, x - 8, y - 12, 16, 24);
		int col = enabled ? (hv ? 0xFFFFFFFF : 0xFFB8BCC8) : 0xFF3A3D48;
		if (leftSide) Icons.back(x, y, 10, col);
		else {
			float s = 5, t = 1.6F;
			Render2D.line(x - s * 0.25F, y - s * 0.55F, x + s * 0.3F, y, t, col);
			Render2D.line(x + s * 0.3F, y, x - s * 0.25F, y + s * 0.55F, t, col);
		}
		if (enabled) hit(leftSide ? "stripL" : "stripR", x - 8, y - 12, 16, 24);
	}

	private boolean isOn(int[] c, int[] it) {
		if (it[0] == 2) return c[0] == it[1];
		if (it[0] == 1) return c[2] == it[1];
		return c[2] < 0 && c[3] >= 0 && c[3] < EaglerProfile.customCapes.size()
				&& EaglerProfile.customCapes.get(c[3]).name.equalsIgnoreCase(BorealisExtraCapes.storedName(it[1]));
	}

	private static String itemName(int[] it) {
		if (it[0] == 0) return BorealisExtraCapes.NAMES[it[1]];
		if (it[0] == 1) return DefaultCapes.getCapeFromId(it[1]).name;
		return DefaultSkins.getSkinFromId(it[1]).name;
	}

	private void drawItem(int[] it, float x, float y) {
		ResourceLocation tex = it[0] == 0 ? extraTexture(it[1]) : it[0] == 1 ? DefaultCapes.getCapeFromId(it[1]).location : DefaultSkins.getSkinFromId(it[1]).location;
		if (tex == null) return;
		int ix = (int) x, iy = (int) y;
		this.mc.getTextureManager().bindTexture(tex);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
		if (it[0] == 2) { // face and hat
			Gui.drawScaledCustomSizeModalRect(ix + 6, iy + 6, 8, 8, 8, 8, 24, 24, 64, 64);
			Gui.drawScaledCustomSizeModalRect(ix + 5, iy + 5, 40, 8, 8, 8, 26, 26, 64, 64);
		} else { // the cape's outside
			Gui.drawScaledCustomSizeModalRect(ix + 10, iy + 4, 1, 1, 10, 16, 16, 27, 32, 32);
		}
		GlStateManager.disableBlend();
	}

	/** Puts a featured item on the character in the middle. */
	private void putOn(int[] it) {
		if (this.view >= this.chars.size()) return;
		int[] c = this.chars.get(this.view);
		if (it[0] == 2) {
			c[0] = it[1];
			c[1] = -1;
		} else if (it[0] == 1) {
			c[2] = it[1];
			c[3] = -1;
		} else {
			String stored = BorealisExtraCapes.storedName(it[1]);
			int idx = -1;
			for (int i = 0; i < EaglerProfile.customCapes.size(); i++) if (EaglerProfile.customCapes.get(i).name.equalsIgnoreCase(stored)) idx = i;
			if (idx < 0) idx = EaglerProfile.addCustomCape(stored, BorealisExtraCapes.data(it[1]));
			c[2] = -1;
			c[3] = idx;
		}
		if (this.view == this.current) wear(this.current);
		else save();
	}

	// ---- input -------------------------------------------------------------------------------

	private void newCharacter() {
		if (this.chars.size() >= MAX) return;
		this.chars.add(fromProfile().clone()); // starts as what you're wearing, then you change it
		this.view = this.chars.size() - 1;
		wear(this.view);
		this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
	}

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		if (button != 0) return;
		String id = hitAt(mx, my);
		if (id == null) return;
		UiSound.click();
		if (id.equals("side0")) {
			// here already
		} else if (id.equals("side1")) {
			wearViewedIfReal();
			this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
		} else if (id.equals("side2")) {
			wearViewedIfReal();
			this.mc.displayGuiScreen(new GuiScreenEditProfile(this).capes());
		} else if (id.equals("side3")) {
			this.mc.displayGuiScreen(this.parent);
		} else if (id.equals("prev")) {
			this.view = Math.max(0, this.view - 1);
		} else if (id.equals("next")) {
			this.view = Math.min(Math.min(this.chars.size(), MAX - 1), this.view + 1);
		} else if (id.startsWith("slot")) {
			int i = Integer.parseInt(id.substring(4));
			this.view = MathHelper.clamp(i, 0, Math.min(this.chars.size(), MAX - 1));
		} else if (id.equals("new")) {
			newCharacter();
		} else if (id.equals("main")) {
			if (this.view >= this.chars.size()) newCharacter();
			else if (this.view == this.current) this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
			else wear(this.view);
		} else if (id.equals("delete")) {
			if (this.chars.size() > 1 && this.view < this.chars.size()) {
				boolean wasWorn = this.view == this.current;
				this.chars.remove(this.view);
				if (this.current > this.view) this.current--;
				this.view = Math.min(this.view, this.chars.size() - 1);
				if (wasWorn) wear(Math.min(this.view, this.chars.size() - 1));
				else save();
			}
		} else if (id.equals("info")) {
			this.info = !this.info;
		} else if (id.equals("drag")) {
			this.dragging = true;
			this.lastDragX = mx;
		} else if (id.equals("stripL")) {
			this.stripScroll -= 4;
		} else if (id.equals("stripR")) {
			this.stripScroll += 4;
		} else if (id.startsWith("feat")) {
			List<int[]> items = featured();
			int i = Integer.parseInt(id.substring(4));
			if (i >= 0 && i < items.size()) putOn(items.get(i));
		}
	}

	/** The editor changes what you wear: wear the character in the middle first. */
	private void wearViewedIfReal() {
		if (this.view < this.chars.size() && this.view != this.current) wear(this.view);
		else if (this.view >= this.chars.size()) this.view = this.current;
	}

	@Override
	public void handleMouseInput() throws java.io.IOException {
		super.handleMouseInput();
		int d = Mouse.getEventDWheel();
		if (d == 0) return;
		int my = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
		if (my > this.height - 72) this.stripScroll += d < 0 ? 2 : -2; // the featured row
		else this.view = MathHelper.clamp(this.view + (d < 0 ? 1 : -1), 0, Math.min(this.chars.size(), MAX - 1));
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			this.mc.displayGuiScreen(this.parent);
		} else if (key == 203) { // left
			this.view = Math.max(0, this.view - 1);
		} else if (key == 205) { // right
			this.view = Math.min(Math.min(this.chars.size(), MAX - 1), this.view + 1);
		} else if (key == 28 || key == 156) {
			if (this.view < this.chars.size() && this.view != this.current) wear(this.view);
		}
	}
}
