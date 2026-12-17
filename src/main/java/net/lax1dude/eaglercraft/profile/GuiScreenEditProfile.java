package net.lax1dude.eaglercraft.profile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

/**
 * Borealis profile editor: your name, your skin and your cape.
 *
 * <p>Left: a live 3D preview (drag or scroll to turn it, it walks or stands) wearing what
 * you've picked, with the name box under it. Right: Skins and Capes tabs, each a grid of
 * every preset (skin faces / cape fronts), the skins and capes you've uploaded, and "Upload"
 * to add your own PNG: a 64x64 or old 64x32 skin (Classic or Slim arms) or a 64x32 / 32x32
 * cape. Uploaded skins and capes are sent to Eaglercraft servers, so other players see
 * them. Right-click one you uploaded to remove it. The pick is saved on Done; Cancel or
 * Escape leaves it as it was (uploads are kept either way).</p>
 *
 * <p>The extra Borealis capes aren't Eaglercraft preset ids, so picking one stores it as one
 * of your custom capes (see {@link BorealisExtraCapes}), which every player sees too.</p>
 */
public class GuiScreenEditProfile extends GuiScreen {

	private static final int TILE = 30;
	private static final int GAP = 4;
	private static final int TAB_SKINS = 0, TAB_CAPES = 1;

	private final GuiScreen parent;
	private final String originalName;

	// what's picked (applied on Done): a preset id, or an index into your uploads
	private int pendingPresetSkin, pendingCustomSkin;
	private int pendingPresetCape, pendingCustomCape, pendingExtraCape = -1;
	private String pendingName;

	private GuiTextField nameBox;
	private int tab = TAB_SKINS;
	private int scrollRow;
	private float previewYaw = 25.0F;
	private boolean walking = true;
	private boolean dragging;
	private int lastDragX;
	private int uploading = -1; // TAB_SKINS / TAB_CAPES while the file picker is open
	private String message;
	private boolean messageBad;
	private long messageAt;
	private int mouseX, mouseY;

	// textures for the extra capes, made when first shown
	private final CustomCape[] extraPreview = new CustomCape[BorealisExtraCapes.count()];

	private static ModelPlayer wideModel, slimModel;

	// layout (recomputed in initGui)
	private int leftX, leftW, previewY, previewH, rightX, rightW, gridY, gridH, cols, rowsVisible, bottomY;

	/** Signed in to a Borealis account: your name is the account's. */
	private final boolean nameLocked = false; // your in-game name can always change
	private final String accountName = borealis.client.util.Accounts.name(); // this one can't

	/** Opens on the Capes tab. */
	public GuiScreenEditProfile capes() {
		this.tab = TAB_CAPES;
		return this;
	}

	public GuiScreenEditProfile(GuiScreen parent) {
		this.parent = parent;
		this.originalName = EaglerProfile.getName();
		this.pendingName = this.originalName;
		this.pendingPresetSkin = EaglerProfile.presetSkinId;
		this.pendingCustomSkin = EaglerProfile.customSkinId;
		this.pendingPresetCape = EaglerProfile.presetCapeId;
		this.pendingCustomCape = EaglerProfile.customCapeId;
		if (this.pendingPresetSkin < 0 && (this.pendingCustomSkin < 0 || this.pendingCustomSkin >= EaglerProfile.customSkins.size())) {
			this.pendingPresetSkin = 0;
			this.pendingCustomSkin = -1;
		}
		if (this.pendingPresetCape < 0) {
			if (this.pendingCustomCape < 0 || this.pendingCustomCape >= EaglerProfile.customCapes.size()) {
				this.pendingPresetCape = 0;
				this.pendingCustomCape = -1;
			} else {
				// a Borealis extra cape saved as a custom one: show it as that extra
				this.pendingExtraCape = extraIndexOf(EaglerProfile.customCapes.get(this.pendingCustomCape).name);
				if (this.pendingExtraCape >= 0) this.pendingCustomCape = -1;
			}
		}
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.buttonList.clear();
		int pad = 8;
		this.bottomY = this.height - 26;
		this.leftW = MathHelper.clamp(this.width / 3, 120, 170);
		this.leftX = pad;
		this.previewY = 26;
		int belowPreview = 58; // name label, box, hint, arms toggle
		this.previewH = Math.max(70, this.bottomY - 6 - this.previewY - belowPreview);
		this.rightX = this.leftX + this.leftW + 10;
		this.rightW = this.width - this.rightX - pad;
		this.gridY = this.previewY + 22;
		this.gridH = this.bottomY - 6 - this.gridY;
		this.cols = Math.max(1, (this.rightW - 8 + GAP) / (TILE + GAP));
		this.rowsVisible = Math.max(1, (this.gridH - 8 + GAP) / (TILE + GAP));

		int fieldY = this.previewY + this.previewH + 14;
		this.nameBox = new GuiTextField(0, this.fontRendererObj, this.leftX + 1, fieldY, this.leftW - 2 - 22, 16);
		this.nameBox.setMaxStringLength(16);
		this.nameBox.setText(this.pendingName);
		this.nameBox.setFocused(false);
		this.nameBox.setEnabled(!this.nameLocked);
		clampScroll();
	}

	// ------------------------------------------------------------------
	// Drawing
	// ------------------------------------------------------------------

	@Override
	public void drawScreen(int mx, int my, float partialTicks) {
		this.mouseX = mx;
		this.mouseY = my;
		if (this.mc.world == null) {
			borealis.client.ui.Aurora.render(this.width, this.height);
			Render2D.rect(0, 0, this.width, this.height, 0x66000000);
		} else {
			this.drawDefaultBackground();
		}
		Render2D.textShadow("Edit Profile", this.leftX, 9, 0xFFFFFFFF);
		String who = "Playing as " + EaglerProfile.getName();
		Render2D.textScaled(who, this.width - 8 - Render2D.widthF(who) * 0.7F, 11, 0.7F, 0xFF9AA0AE);

		drawPreviewCard(mx, my);
		drawNameArea(mx, my);
		drawRightPanel(mx, my);
		drawBottomBar(mx, my);
		drawMessage();
		GlStateManager.color(1, 1, 1, 1);
		this.nameBox.drawTextBox();
		String tip = hoveredTileName(mx, my);
		if (tip != null) {
			this.drawHoveringText(java.util.Arrays.asList(tip), mx, my);
			GlStateManager.disableLighting();
		}
	}

	private void drawPreviewCard(int mx, int my) {
		Render2D.shadow(this.leftX, this.previewY, this.leftW, this.previewH, 8, 60);
		Render2D.roundedRect(this.leftX, this.previewY, this.leftW, this.previewH, 8, 0xD00E0F14);
		try {
			drawModel(this.leftX + this.leftW / 2.0F, this.previewY + this.previewH - 14, mx, my);
		} catch (RuntimeException e) {
			// textures not ready yet: just the card
		}
		GlStateManager.color(1, 1, 1, 1);
		String w = this.walking ? "Walking" : "Standing";
		float bw = Render2D.widthF(w) * 0.7F + 12, bx = this.leftX + 6, by = this.previewY + 6;
		boolean hov = inside(mx, my, bx, by, bw, 12);
		Render2D.roundedRect(bx, by, bw, 12, 6, hov ? 0xFF2A2D3A : 0xFF1B1D25);
		Render2D.textScaled(w, bx + 6, by + 3, 0.7F, 0xFFD7DAE2);
		Render2D.textScaled("Drag to turn", this.leftX + this.leftW - 6 - Render2D.widthF("Drag to turn") * 0.6F, by + 3.5F, 0.6F, 0xFF6A6F7C);
		String look = trim(skinName() + " | " + capeName(), this.leftW - 12, 0.7F);
		Render2D.textScaled(look, this.leftX + this.leftW / 2.0F - Render2D.widthF(look) * 0.35F, this.previewY + this.previewH - 10, 0.7F, 0xFFB8BCC8);
	}

	private void drawNameArea(int mx, int my) {
		float y = this.previewY + this.previewH + 4;
		Render2D.textScaled("Username", this.leftX + 1, y, 0.7F, 0xFF9AA0AE);
		float rx = this.leftX + this.leftW - 20, ry = y + 10;
		boolean hov = inside(mx, my, rx, ry, 20, 16);
		if (!this.nameLocked) {
			Render2D.roundedRect(rx, ry, 20, 16, 4, hov ? Theme.accent() : 0xFF1B1D25);
			Render2D.textScaled("?", rx + 7.5F, ry + 4, 1.0F, 0xFFFFFFFF);
		}
		String hint;
		int col;
		String n = this.pendingName.trim();
		if (this.nameLocked) {
			hint = "Your account's name (sign out to play as someone else)";
			col = 0xFF6A6F7C;
		} else if (validName(n)) {
			hint = !n.equals(this.originalName) ? "New name, saved on Done"
					: this.accountName != null ? "Account: " + this.accountName + " (stays the same)" : "3-16 letters, numbers or _";
			col = 0xFF6A6F7C;
		} else {
			hint = n.length() < 3 ? "At least 3 characters" : "Letters, numbers and _ only";
			col = 0xFFE5484D;
		}
		Render2D.textScaled(hint, this.leftX + 1, y + 29, 0.65F, col);
		if (showArmsToggle()) {
			float ay = y + 38;
			boolean slim = EaglerProfile.customSkins.get(this.pendingCustomSkin).model == SkinModel.ALEX;
			Render2D.textScaled("Arms", this.leftX + 1, ay + 3, 0.7F, 0xFF9AA0AE);
			drawPill("Classic", this.leftX + 28, ay, !slim, mx, my);
			drawPill("Slim", this.leftX + 28 + pillW("Classic") + 4, ay, slim, mx, my);
		}
	}

	private boolean showArmsToggle() {
		return this.pendingPresetSkin < 0 && this.pendingCustomSkin >= 0 && this.pendingCustomSkin < EaglerProfile.customSkins.size();
	}

	private static float pillW(String s) {
		return Render2D.widthF(s) * 0.7F + 12;
	}

	private void drawPill(String s, float x, float y, boolean on, int mx, int my) {
		float w = pillW(s);
		boolean hov = inside(mx, my, x, y, w, 12);
		if (on) Render2D.accentRect(x, y, w, 12, 6);
		else Render2D.roundedRect(x, y, w, 12, 6, hov ? 0xFF2A2D3A : 0xFF1B1D25);
		Render2D.textScaled(s, x + 6, y + 3, 0.7F, 0xFFFFFFFF);
	}

	private void drawRightPanel(int mx, int my) {
		int top = this.previewY;
		Render2D.shadow(this.rightX, top, this.rightW, this.bottomY - 6 - top, 8, 60);
		Render2D.roundedRect(this.rightX, top, this.rightW, this.bottomY - 6 - top, 8, 0xD00E0F14);
		String[] tabs = { "Skins", "Capes" };
		float tx = this.rightX + 8;
		for (int i = 0; i < tabs.length; i++) {
			float w = Render2D.widthF(tabs[i]) + 16;
			boolean on = this.tab == i, hov = inside(mx, my, tx, top + 5, w, 14);
			if (on) Render2D.accentRect(tx, top + 5, w, 14, 7);
			else Render2D.roundedRect(tx, top + 5, w, 14, 7, hov ? 0xFF2A2D3A : 0xFF1B1D25);
			Render2D.text(tabs[i], tx + 8, top + 8, 0xFFFFFFFF);
			tx += w + 4;
		}
		String count = this.tab == TAB_SKINS ? (presetSkins().size() + " skins") : ((presetCapeCount() + BorealisExtraCapes.count()) + " capes");
		Render2D.textScaled(count, this.rightX + this.rightW - 8 - Render2D.widthF(count) * 0.7F, top + 9, 0.7F, 0xFF6A6F7C);

		List<Tile> tiles = tiles();
		for (int i = 0; i < tiles.size(); i++) {
			float[] r = tileRect(i);
			if (r == null) continue; // scrolled out (this engine has no clipping, so rows show whole or not at all)
			drawTile(tiles.get(i), r[0], r[1], mx, my);
		}
		int rows = totalRows();
		if (rows > this.rowsVisible) {
			float bar = Math.max(16, this.gridH * (float) this.rowsVisible / rows);
			float by = this.gridY + (this.gridH - bar) * (this.scrollRow / (float) (rows - this.rowsVisible));
			Render2D.roundedRect(this.rightX + this.rightW - 5, by, 2.5F, bar, 1.2F, 0x60FFFFFF);
		}
	}

	private void drawTile(Tile t, float x, float y, int mx, int my) {
		boolean hov = inside(mx, my, x, y, TILE, TILE);
		if (isSelected(t)) Render2D.accentRect(x - 1.5F, y - 1.5F, TILE + 3, TILE + 3, 6);
		Render2D.roundedRect(x, y, TILE, TILE, 5, hov ? 0xFF2A2D3A : 0xFF1B1D25);
		if (t.kind == Tile.UPLOAD) {
			Render2D.rect(x + TILE / 2.0F - 0.75F, y + 7, 1.5F, 11, 0xFFD7DAE2);
			Render2D.rect(x + TILE / 2.0F - 5.5F, y + 11.75F, 11, 1.5F, 0xFFD7DAE2);
			Render2D.textScaled("Upload", x + TILE / 2.0F - Render2D.widthF("Upload") * 0.275F, y + 21, 0.55F, 0xFF9AA0AE);
			return;
		}
		if (t.kind == Tile.NONE) {
			Render2D.textScaled("None", x + TILE / 2.0F - Render2D.widthF("None") * 0.35F, y + 12, 0.7F, 0xFF9AA0AE);
			return;
		}
		ResourceLocation tex = texture(t);
		if (tex == null) return;
		int ix = (int) x, iy = (int) y;
		this.mc.getTextureManager().bindTexture(tex);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
		if (t.skin) {
			if (t.highPoly) {
				Render2D.textScaled("3D", x + TILE / 2.0F - Render2D.widthF("3D") * 0.4F, y + 11, 0.8F, 0xFFD7DAE2);
			} else {
				// face and the hat layer over it
				Gui.drawScaledCustomSizeModalRect(ix + 5, iy + 5, 8, 8, 8, 8, 20, 20, 64, 64);
				Gui.drawScaledCustomSizeModalRect(ix + 4, iy + 4, 40, 8, 8, 8, 22, 22, 64, 64);
			}
		} else {
			// the cape's outside (what people behind you see), 10x16 in the 32x32 cape texture
			Gui.drawScaledCustomSizeModalRect(ix + 8, iy + 3, 1, 1, 10, 16, 14, 23, 32, 32);
		}
		GlStateManager.disableBlend();
		if (t.kind == Tile.CUSTOM) Render2D.roundedRect(x + TILE - 9, y + 2, 7, 7, 3.5F, Theme.accent());
	}

	private void drawBottomBar(int mx, int my) {
		boolean valid = validName(this.pendingName.trim());
		float w = 80, h = 18, y = this.bottomY;
		float cx = this.width - 8 - w, dx = cx - 6 - w;
		boolean hd = valid && inside(mx, my, dx, y, w, h), hc = inside(mx, my, cx, y, w, h);
		if (!valid) Render2D.roundedRect(dx, y, w, h, 6, 0xFF2A2D38);
		else if (hd) Render2D.accentRect(dx, y, w, h, 6);
		else Render2D.roundedRect(dx, y, w, h, 6, Render2D.lerpColor(0xFF1B1D25, Theme.accent(), 0.6F));
		Render2D.text("Done", dx + w / 2 - Render2D.widthF("Done") / 2, y + 5, valid ? 0xFFFFFFFF : 0xFF6A6F7C);
		Render2D.roundedRect(cx, y, w, h, 6, hc ? 0xFF2A2D3A : 0xFF1B1D25);
		Render2D.text("Cancel", cx + w / 2 - Render2D.widthF("Cancel") / 2, y + 5, 0xFFFFFFFF);
		String note = this.tab == TAB_SKINS || EaglerProfile.customCapes.isEmpty() ? "Other players on Eaglercraft servers see your skin and cape"
				: "Right-click an upload to remove it";
		Render2D.textScaled(trim(note, dx - this.leftX - 8, 0.65F), this.leftX, y + 6, 0.65F, 0xFF6A6F7C);
	}

	private void drawMessage() {
		if (this.message == null) return;
		long age = System.currentTimeMillis() - this.messageAt;
		if (age > 5000) {
			this.message = null;
			return;
		}
		float a = age > 4500 ? (5000 - age) / 500.0F : 1.0F;
		float w = Render2D.widthF(this.message) * 0.8F + 16, x = this.rightX + this.rightW / 2.0F - w / 2, y = this.bottomY - 24;
		Render2D.roundedRect(x, y, w, 14, 7, Render2D.alpha(this.messageBad ? 0xFF5A1D22 : 0xFF1D3A2A, a));
		Render2D.textScaled(this.message, x + 8, y + 3.5F, 0.8F, Render2D.alpha(0xFFFFFFFF, a));
	}

	private void say(String s, boolean bad) {
		this.message = s;
		this.messageBad = bad;
		this.messageAt = System.currentTimeMillis();
	}

	// ------------------------------------------------------------------
	// What's picked
	// ------------------------------------------------------------------

	private boolean customSkinPicked() {
		return showArmsToggle();
	}

	private String skinName() {
		if (customSkinPicked()) return EaglerProfile.customSkins.get(this.pendingCustomSkin).name;
		return DefaultSkins.getSkinFromId(this.pendingPresetSkin).name;
	}

	private String capeName() {
		if (this.pendingExtraCape >= 0) return BorealisExtraCapes.NAMES[this.pendingExtraCape];
		if (this.pendingPresetCape < 0 && this.pendingCustomCape >= 0 && this.pendingCustomCape < EaglerProfile.customCapes.size()) {
			return EaglerProfile.customCapes.get(this.pendingCustomCape).name;
		}
		return DefaultCapes.getCapeFromId(Math.max(0, this.pendingPresetCape)).name;
	}

	private SkinModel previewModel() {
		if (customSkinPicked()) return EaglerProfile.customSkins.get(this.pendingCustomSkin).model;
		return DefaultSkins.getSkinFromId(this.pendingPresetSkin).model;
	}

	private ResourceLocation previewSkin() {
		if (customSkinPicked()) return EaglerProfile.customSkins.get(this.pendingCustomSkin).getResource();
		return DefaultSkins.getSkinFromId(this.pendingPresetSkin).location;
	}

	private ResourceLocation previewCape() {
		if (this.pendingExtraCape >= 0) return extraTexture(this.pendingExtraCape);
		if (this.pendingPresetCape < 0 && this.pendingCustomCape >= 0 && this.pendingCustomCape < EaglerProfile.customCapes.size()) {
			return EaglerProfile.customCapes.get(this.pendingCustomCape).getResource();
		}
		return DefaultCapes.getCapeFromId(Math.max(0, this.pendingPresetCape)).location;
	}

	private ResourceLocation extraTexture(int i) {
		if (this.extraPreview[i] == null) {
			this.extraPreview[i] = new CustomCape(BorealisExtraCapes.storedName(i), BorealisExtraCapes.data(i));
			this.extraPreview[i].load();
		}
		return this.extraPreview[i].getResource();
	}

	private static int extraIndexOf(String customCapeName) {
		for (int i = 0; i < BorealisExtraCapes.count(); i++) {
			if (BorealisExtraCapes.storedName(i).equalsIgnoreCase(customCapeName)) return i;
		}
		return -1;
	}

	// ------------------------------------------------------------------
	// The 3D preview
	// ------------------------------------------------------------------

	private static ModelPlayer model(boolean slim) {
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

	private void drawModel(float x, float y, int mx, int my) {
		SkinModel sm = previewModel();
		if (sm.highPoly != null && this.mc.gameSettings.enableFNAWSkins) {
			// the 3D Five Nights skins have their own renderer
			SkinPreviewRenderer.renderPreview((int) x, (int) y, mx, my, false, sm, previewSkin(), null);
			return;
		}
		ModelPlayer m = model(sm == SkinModel.ALEX);
		float scale = Math.min(this.previewH * 0.40F, this.leftW * 0.42F);
		float t = (System.currentTimeMillis() % 100000L) / 1000.0F;
		float headYaw = this.dragging ? 0 : MathHelper.clamp((mx - x) / 80.0F, -1, 1) * 35.0F;
		float headPitch = this.dragging ? 0 : MathHelper.clamp((my - (y - scale * 1.6F)) / 80.0F, -1, 1) * 25.0F;
		if (!this.dragging && this.walking) this.previewYaw += 0.15F; // a slow turn while walking

		GlStateManager.enableTexture2D();
		GlStateManager.enableDepth();
		GlStateManager.disableBlend();
		GlStateManager.disableCull();
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.pushMatrix();
		// model space is y-down like the screen, origin at the neck, feet 1.5 below
		GlStateManager.translate(x, y - 1.5F * scale, 100.0F);
		GlStateManager.scale(scale, scale, scale);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.scale(1.0F, -1.0F, 1.0F);
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.rotate(-this.previewYaw, 0.0F, 1.0F, 0.0F);
		ResourceLocation skin = previewSkin();
		if (skin != null) this.mc.getTextureManager().bindTexture(skin);
		float limb = this.walking ? t * 9.0F : 0.0F, amount = this.walking ? 0.7F : 0.0F;
		m.render(null, limb, amount, t * 20.0F, headYaw, headPitch, 0.0625F);
		ResourceLocation cape = previewCape();
		if (cape != null) {
			this.mc.getTextureManager().bindTexture(cape);
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 0.125F);
			GlStateManager.rotate(6.0F + (this.walking ? 8.0F + MathHelper.sin(t * 6.0F) * 3.0F : 0.0F), 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
			m.renderCape(0.0625F);
			GlStateManager.popMatrix();
		}
		GlStateManager.popMatrix();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.enableCull();
	}

	// ------------------------------------------------------------------
	// Tiles
	// ------------------------------------------------------------------

	private static final class Tile {
		static final int PRESET = 0, CUSTOM = 1, UPLOAD = 2, NONE = 3, EXTRA = 4;
		final int kind;
		final boolean skin;
		final int id; // preset id, upload index or extra-cape index
		final String name;
		final boolean highPoly;

		Tile(int kind, boolean skin, int id, String name, boolean highPoly) {
			this.kind = kind;
			this.skin = skin;
			this.id = id;
			this.name = name;
			this.highPoly = highPoly;
		}
	}

	private List<DefaultSkins> presetSkins() {
		List<DefaultSkins> out = new ArrayList<DefaultSkins>();
		DefaultSkins[] arr = DefaultSkins.defaultSkinsMap;
		int n = arr.length;
		if (!EagRuntime.getConfiguration().isAllowFNAWSkins()) n -= 5; // the last 5 are the Five Nights skins
		for (int i = 0; i < n; i++) {
			if (arr[i] != null) out.add(arr[i]);
		}
		return out;
	}

	private static int presetCapeCount() {
		int n = 0;
		for (DefaultCapes c : DefaultCapes.defaultCapesMap) {
			if (c != null && c != DefaultCapes.NO_CAPE) n++;
		}
		return n;
	}

	private List<Tile> tiles() {
		List<Tile> out = new ArrayList<Tile>();
		if (this.tab == TAB_SKINS) {
			for (int i = 0; i < EaglerProfile.customSkins.size(); i++) {
				out.add(new Tile(Tile.CUSTOM, true, i, EaglerProfile.customSkins.get(i).name + " (yours)", false));
			}
			for (DefaultSkins s : presetSkins()) {
				out.add(new Tile(Tile.PRESET, true, s.id, s.name, s.model.highPoly != null));
			}
			out.add(new Tile(Tile.UPLOAD, true, -1, "Upload your own skin (PNG)", false));
		} else {
			out.add(new Tile(Tile.NONE, false, 0, "No cape", false));
			for (int i = 0; i < EaglerProfile.customCapes.size(); i++) {
				String n = EaglerProfile.customCapes.get(i).name;
				if (extraIndexOf(n) < 0) out.add(new Tile(Tile.CUSTOM, false, i, n + " (yours)", false));
			}
			for (DefaultCapes c : DefaultCapes.defaultCapesMap) {
				if (c != null && c != DefaultCapes.NO_CAPE) out.add(new Tile(Tile.PRESET, false, c.id, c.name, false));
			}
			for (int i = 0; i < BorealisExtraCapes.count(); i++) {
				out.add(new Tile(Tile.EXTRA, false, i, BorealisExtraCapes.NAMES[i], false));
			}
			out.add(new Tile(Tile.UPLOAD, false, -1, "Upload your own cape (PNG)", false));
		}
		return out;
	}

	private ResourceLocation texture(Tile t) {
		if (t.skin) {
			if (t.kind == Tile.CUSTOM) return EaglerProfile.customSkins.get(t.id).getResource();
			return DefaultSkins.getSkinFromId(t.id).location;
		}
		if (t.kind == Tile.CUSTOM) return EaglerProfile.customCapes.get(t.id).getResource();
		if (t.kind == Tile.EXTRA) return extraTexture(t.id);
		return DefaultCapes.getCapeFromId(t.id).location;
	}

	private boolean isSelected(Tile t) {
		if (t.skin) {
			if (t.kind == Tile.CUSTOM) return this.pendingPresetSkin < 0 && this.pendingCustomSkin == t.id;
			return t.kind == Tile.PRESET && this.pendingPresetSkin == t.id;
		}
		if (t.kind == Tile.EXTRA) return this.pendingExtraCape == t.id;
		if (this.pendingExtraCape >= 0) return false;
		if (t.kind == Tile.CUSTOM) return this.pendingPresetCape < 0 && this.pendingCustomCape == t.id;
		if (t.kind == Tile.NONE) return this.pendingPresetCape == 0;
		return t.kind == Tile.PRESET && this.pendingPresetCape == t.id;
	}

	private int totalRows() {
		return (tiles().size() + this.cols - 1) / this.cols;
	}

	/** Where tile i is drawn, or null if its row is scrolled out of the panel. */
	private float[] tileRect(int i) {
		int col = i % this.cols, row = i / this.cols - this.scrollRow;
		if (row < 0 || row >= this.rowsVisible) return null;
		int gridW = this.cols * (TILE + GAP) - GAP;
		float x0 = this.rightX + (this.rightW - gridW) / 2.0F;
		return new float[] { x0 + col * (TILE + GAP), this.gridY + 4 + row * (TILE + GAP) };
	}

	private void clampScroll() {
		this.scrollRow = MathHelper.clamp(this.scrollRow, 0, Math.max(0, totalRows() - this.rowsVisible));
	}

	private Tile tileAt(int mx, int my) {
		List<Tile> tiles = tiles();
		for (int i = 0; i < tiles.size(); i++) {
			float[] r = tileRect(i);
			if (r != null && inside(mx, my, r[0], r[1], TILE, TILE)) return tiles.get(i);
		}
		return null;
	}

	private String hoveredTileName(int mx, int my) {
		Tile t = tileAt(mx, my);
		return t == null ? null : t.name;
	}

	// ------------------------------------------------------------------
	// Input
	// ------------------------------------------------------------------

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (!this.nameLocked) this.nameBox.mouseClicked(mx, my, button);
		if (button == 1) { // right-click an upload: remove it
			Tile t = tileAt(mx, my);
			if (t != null && t.kind == Tile.CUSTOM) removeUpload(t);
			return;
		}
		if (button != 0) return;
		float wb = Render2D.widthF(this.walking ? "Walking" : "Standing") * 0.7F + 12;
		if (inside(mx, my, this.leftX + 6, this.previewY + 6, wb, 12)) {
			this.walking = !this.walking;
			click();
			return;
		}
		if (inside(mx, my, this.leftX, this.previewY, this.leftW, this.previewH)) {
			this.dragging = true;
			this.lastDragX = mx;
			return;
		}
		float y = this.previewY + this.previewH + 4;
		if (!this.nameLocked && inside(mx, my, this.leftX + this.leftW - 20, y + 10, 20, 16)) {
			this.pendingName = randomName();
			this.nameBox.setText(this.pendingName);
			click();
			return;
		}
		if (showArmsToggle()) {
			float ay = y + 38;
			CustomSkin cs = EaglerProfile.customSkins.get(this.pendingCustomSkin);
			if (inside(mx, my, this.leftX + 28, ay, pillW("Classic"), 12)) {
				cs.model = SkinModel.STEVE;
				click();
				return;
			}
			if (inside(mx, my, this.leftX + 28 + pillW("Classic") + 4, ay, pillW("Slim"), 12)) {
				cs.model = SkinModel.ALEX;
				click();
				return;
			}
		}
		float tx = this.rightX + 8;
		String[] tabs = { "Skins", "Capes" };
		for (int i = 0; i < tabs.length; i++) {
			float w = Render2D.widthF(tabs[i]) + 16;
			if (inside(mx, my, tx, this.previewY + 5, w, 14)) {
				if (this.tab != i) {
					this.tab = i;
					this.scrollRow = 0;
				}
				click();
				return;
			}
			tx += w + 4;
		}
		Tile t = tileAt(mx, my);
		if (t != null) {
			pick(t);
			click();
			return;
		}
		float w = 80, h = 18, by = this.bottomY, cx = this.width - 8 - w, dx = cx - 6 - w;
		if (inside(mx, my, dx, by, w, h)) {
			if (validName(this.pendingName.trim())) {
				click();
				onDone();
			} else {
				say("Pick a name first: 3-16 letters, numbers or _", true);
			}
			return;
		}
		if (inside(mx, my, cx, by, w, h)) {
			click();
			onCancel();
		}
	}

	private void pick(Tile t) {
		if (t.kind == Tile.UPLOAD) {
			this.uploading = t.skin ? TAB_SKINS : TAB_CAPES;
			EagRuntime.displayFileChooser("image/png", "png");
			return;
		}
		if (t.skin) {
			if (t.kind == Tile.CUSTOM) {
				this.pendingPresetSkin = -1;
				this.pendingCustomSkin = t.id;
			} else {
				this.pendingPresetSkin = t.id;
				this.pendingCustomSkin = -1;
			}
			return;
		}
		this.pendingExtraCape = -1;
		if (t.kind == Tile.EXTRA) {
			this.pendingExtraCape = t.id;
			this.pendingPresetCape = -1;
			this.pendingCustomCape = -1;
		} else if (t.kind == Tile.CUSTOM) {
			this.pendingPresetCape = -1;
			this.pendingCustomCape = t.id;
		} else {
			this.pendingPresetCape = t.id; // NONE is preset 0
			this.pendingCustomCape = -1;
		}
	}

	private void removeUpload(Tile t) {
		if (t.skin) {
			CustomSkin s = EaglerProfile.customSkins.remove(t.id);
			s.delete();
			if (this.pendingPresetSkin < 0) {
				if (this.pendingCustomSkin == t.id) {
					this.pendingPresetSkin = 0;
					this.pendingCustomSkin = -1;
				} else if (this.pendingCustomSkin > t.id) {
					this.pendingCustomSkin--;
				}
			}
			fixSavedIndices(true, t.id);
		} else {
			CustomCape c = EaglerProfile.customCapes.remove(t.id);
			c.delete();
			if (this.pendingPresetCape < 0 && this.pendingExtraCape < 0) {
				if (this.pendingCustomCape == t.id) {
					this.pendingPresetCape = 0;
					this.pendingCustomCape = -1;
				} else if (this.pendingCustomCape > t.id) {
					this.pendingCustomCape--;
				}
			}
			fixSavedIndices(false, t.id);
		}
		EaglerProfile.save();
		clampScroll();
		click();
		say("Removed " + trim(t.name.replace(" (yours)", ""), 160, 0.8F), false);
	}

	/** Keeps the saved profile pointing at the same upload after one before it is removed. */
	private static void fixSavedIndices(boolean skin, int removed) {
		if (skin) {
			if (EaglerProfile.presetSkinId < 0) {
				if (EaglerProfile.customSkinId == removed) {
					EaglerProfile.presetSkinId = 0;
					EaglerProfile.customSkinId = -1;
				} else if (EaglerProfile.customSkinId > removed) {
					EaglerProfile.customSkinId--;
				}
			}
		} else if (EaglerProfile.presetCapeId < 0) {
			if (EaglerProfile.customCapeId == removed) {
				EaglerProfile.presetCapeId = 0;
				EaglerProfile.customCapeId = -1;
			} else if (EaglerProfile.customCapeId > removed) {
				EaglerProfile.customCapeId--;
			}
		}
	}

	@Override
	public void updateScreen() {
		this.nameBox.updateCursorCounter();
		if (this.uploading >= 0 && EagRuntime.fileChooserHasResult()) {
			FileChooserResult r = EagRuntime.getFileChooserResult();
			boolean skin = this.uploading == TAB_SKINS;
			this.uploading = -1;
			if (r == null || r.fileData == null) return; // closed the picker
			ImageData img = ImageData.loadImageFile(r.fileData, ImageData.getMimeFromType(r.fileName));
			if (img == null) {
				say("That file isn't a PNG image", true);
				return;
			}
			String name = r.fileName.toLowerCase().endsWith(".png") ? r.fileName.substring(0, r.fileName.length() - 4) : r.fileName;
			if (skin) addSkin(img, name);
			else addCape(img, name);
		}
	}

	private void addSkin(ImageData img, String name) {
		boolean legacy = img.width == 64 && img.height == 32;
		if (!legacy && !(img.width == 64 && img.height == 64)) {
			say("That isn't a skin: use a 64x64 (or 64x32) PNG", true);
			return;
		}
		if (legacy) {
			ImageData converted = new ImageData(64, 64, true);
			SkinConverter.convert64x32to64x64(img, converted);
			img = converted;
		}
		byte[] raw = new byte[16384];
		for (int i = 0; i < 4096; ++i) {
			int j = i << 2, k = img.pixels[i];
			raw[j] = (byte) (k >>> 24);
			raw[j + 1] = (byte) (k >>> 16);
			raw[j + 2] = (byte) (k >>> 8);
			raw[j + 3] = (byte) (k & 0xFF);
		}
		for (int y = 20; y < 32; ++y) { // the body has no see-through part
			for (int x = 16; x < 40; ++x) raw[(y << 8) | (x << 2)] = (byte) 0xff;
		}
		int k = EaglerProfile.addCustomSkin(name, raw);
		if (k < 0) return;
		this.pendingPresetSkin = -1;
		this.pendingCustomSkin = k;
		EaglerProfile.save();
		this.tab = TAB_SKINS;
		this.scrollRow = 0;
		say("Skin added: pick Classic or Slim arms if they look off", false);
	}

	private void addCape(ImageData img, String name) {
		if (!((img.width == 32 || img.width == 64) && img.height == 32)) {
			say("That isn't a cape: use a 64x32 (or 32x32) PNG", true);
			return;
		}
		byte[] resized = new byte[1173];
		SkinConverter.convertCape32x32RGBAto23x17RGB(img, resized);
		int k = EaglerProfile.addCustomCape(name, resized);
		if (k < 0) return;
		this.pendingExtraCape = -1;
		this.pendingPresetCape = -1;
		this.pendingCustomCape = k;
		EaglerProfile.save();
		this.tab = TAB_CAPES;
		this.scrollRow = 0;
		say("Cape added", false);
	}

	@Override
	protected void mouseClickMove(int mx, int my, int button, long timeSinceLastClick) {
		if (this.dragging && button == 0) {
			this.previewYaw += (mx - this.lastDragX) * 1.5F;
			this.lastDragX = mx;
		}
	}

	@Override
	protected void mouseReleased(int mx, int my, int state) {
		this.dragging = false;
		super.mouseReleased(mx, my, state);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0) return;
		int dir = wheel > 0 ? 1 : -1;
		if (inside(this.mouseX, this.mouseY, this.rightX, this.gridY, this.rightW, this.gridH)) {
			this.scrollRow -= dir;
			clampScroll();
		} else if (inside(this.mouseX, this.mouseY, this.leftX, this.previewY, this.leftW, this.previewH)) {
			this.previewYaw += dir * 15.0F;
		}
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) { // escape
			onCancel();
			return;
		}
		if (key == 28 || key == 156) { // enter
			if (validName(this.pendingName.trim())) onDone();
			return;
		}
		if (this.nameLocked) return;
		String before = this.nameBox.getText();
		this.nameBox.textboxKeyTyped(c, key);
		String text = this.nameBox.getText();
		if (!allowedName(text)) {
			this.nameBox.setText(before);
			text = before;
		}
		this.pendingName = text;
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		for (int i = 0; i < this.extraPreview.length; i++) {
			if (this.extraPreview[i] != null) this.extraPreview[i].delete();
			this.extraPreview[i] = null;
		}
	}

	private static void click() {
		borealis.client.ui.UiSound.click();
	}

	// ------------------------------------------------------------------
	// Commit / revert
	// ------------------------------------------------------------------

	private void onDone() {
		String name = this.pendingName.trim();
		EaglerProfile.setName(validName(name) ? name : this.originalName);
		borealis.client.util.Accounts.setGameName(EaglerProfile.getName()); // per account; the account name stays
		if (this.pendingPresetSkin >= 0) {
			EaglerProfile.presetSkinId = this.pendingPresetSkin;
			EaglerProfile.customSkinId = -1;
		} else {
			EaglerProfile.presetSkinId = -1;
			EaglerProfile.customSkinId = this.pendingCustomSkin;
		}
		if (this.pendingExtraCape >= 0) {
			// stored as one of your custom capes (made once, reused after)
			String stored = BorealisExtraCapes.storedName(this.pendingExtraCape);
			int idx = -1;
			for (int i = 0; i < EaglerProfile.customCapes.size(); i++) {
				if (EaglerProfile.customCapes.get(i).name.equalsIgnoreCase(stored)) idx = i;
			}
			if (idx < 0) idx = EaglerProfile.addCustomCape(stored, BorealisExtraCapes.data(this.pendingExtraCape));
			EaglerProfile.presetCapeId = -1;
			EaglerProfile.customCapeId = idx;
		} else if (this.pendingPresetCape >= 0) {
			EaglerProfile.presetCapeId = this.pendingPresetCape;
			EaglerProfile.customCapeId = -1;
		} else {
			EaglerProfile.presetCapeId = -1;
			EaglerProfile.customCapeId = this.pendingCustomCape;
		}
		EaglerProfile.save();
		if (!this.mc.gameSettings.hideDefaultUsernameWarning && EaglerProfile.isDefaultUsername(EaglerProfile.getName())) {
			this.mc.displayGuiScreen(new GuiScreenDefaultUsernameNote(this, this.parent));
		} else {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	private void onCancel() {
		this.mc.displayGuiScreen(this.parent);
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	private static final String[] NAME_A = { "Swift", "Lucky", "Silent", "Frosty", "Crimson", "Mossy", "Golden", "Shadow", "Rapid", "Cosmic",
			"Sunny", "Stormy", "Mellow", "Clever", "Brave", "Polar", "Nova", "Ember" };
	private static final String[] NAME_B = { "Fox", "Creeper", "Otter", "Falcon", "Golem", "Panda", "Wolf", "Axolotl", "Comet", "Pickaxe",
			"Ocelot", "Raven", "Blaze", "Turtle", "Lynx", "Phantom", "Allay", "Badger" };

	private static String randomName() {
		java.util.Random r = new java.util.Random();
		String n = NAME_A[r.nextInt(NAME_A.length)] + NAME_B[r.nextInt(NAME_B.length)];
		if (n.length() > 13) n = n.substring(0, 13);
		return n + (10 + r.nextInt(990));
	}

	private static boolean inside(double mx, double my, double x, double y, double w, double h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static boolean allowedName(String value) {
		if (value.length() > 16) return false;
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_')) return false;
		}
		return true;
	}

	private static boolean validName(String n) {
		return n.length() >= 3 && allowedName(n);
	}

	/** Cuts s with "..." so it fits w pixels at the given text scale. */
	private static String trim(String s, float w, float scale) {
		if (Render2D.widthF(s) * scale <= w) return s;
		while (s.length() > 1 && Render2D.widthF(s + "...") * scale > w) s = s.substring(0, s.length() - 1);
		return s + "...";
	}
}
