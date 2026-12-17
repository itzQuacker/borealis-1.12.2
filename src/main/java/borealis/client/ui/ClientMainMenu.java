package borealis.client.ui;

import borealis.client.Borealis;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.resources.I18n;

/**
 * Replacement title screen. It extends the game's own main menu so every
 * button keeps its original behaviour (first-run setup, singleplayer server
 * startup, credits, language...) and only the look changes.
 */
public class ClientMainMenu extends GuiMainMenu {

	private static final int ID_OPTIONS = 0, ID_SINGLEPLAYER = 1, ID_MULTIPLAYER = 2, ID_PROFILE = 4,
			ID_LANGUAGE = 5, ID_CREDITS = 14, ID_CLIENT_MODS = 50, ID_MESSAGES = 51;


	private final long openedAt = System.currentTimeMillis();
	private float cardX, cardY, cardW, cardH, centerX;
	private boolean skinShown, skinCentred;

	public ClientMainMenu() {
	}

	@Override
	public void initGui() {
		super.initGui(); // may redirect to first-run setup; keeps vanilla state
		if (mc.currentScreen != this) return;

		buttonList.clear();
		cardW = 210;
		float bigH = 24, smallH = 22, gap = 5;
		cardH = 10 + bigH * 4 + gap * 4 + smallH + 10;
		// the menu stays in the middle; your skin card sits centred in the space to its right
		// (on a narrow screen the two are centred together instead, or the card is hidden)
		float side = (width - cardW) / 2.0F;
		skinShown = width >= cardW + 16 + SKIN_W + 24;
		skinCentred = side >= SKIN_W + 16;
		cardX = skinShown && !skinCentred ? (width - (cardW + 16 + SKIN_W)) / 2.0F : side;
		centerX = cardX + cardW / 2;
		cardY = Math.max(height * 0.42F, 78);
		if (cardY + cardH + 26 > height) cardY = height - cardH - 26;

		int x = (int) cardX + 10, w = (int) cardW - 20;
		int y = (int) cardY + 10;
		buttonList.add(new MenuButton(ID_SINGLEPLAYER, x, y, w, (int) bigH, I18n.format("menu.singleplayer"), MenuButton.PLAY, true));
		y += bigH + gap;
		buttonList.add(new MenuButton(ID_MULTIPLAYER, x, y, w, (int) bigH, I18n.format("menu.multiplayer"), MenuButton.GLOBE, true));
		y += bigH + gap;
		buttonList.add(new MenuButton(ID_CLIENT_MODS, x, y, w, (int) bigH, "Client Mods", MenuButton.MODS, true));
		y += bigH + gap;
		buttonList.add(new MenuButton(ID_MESSAGES, x, y, w, (int) bigH, "Messages", MenuButton.CHAT, true));
		y += bigH + gap;
		int half = (w - (int) gap) / 2; // the profile is on your skin card now
		buttonList.add(new MenuButton(ID_OPTIONS, x, y, half, (int) smallH, "Settings", MenuButton.GEAR, false));
		buttonList.add(new MenuButton(ID_LANGUAGE, x + half + (int) gap, y, w - half - (int) gap, (int) smallH,
				"Language", MenuButton.LETTERS, false));
		String credits = I18n.format("menu.credits");
		int cw = fontRendererObj.getStringWidth(credits) + 16;
		buttonList.add(new MenuButton(ID_CREDITS, (int) (centerX - cw / 2.0F), (int) (cardY + cardH + 6), cw, 14, credits,
				MenuButton.NONE, false));
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float t = Anim.easeOut((System.currentTimeMillis() - openedAt) / 600.0F);

		// aurora borealis background (stars + flowing light curtains)
		Aurora.render(width, height);
		Render2D.gradient(0, height * 0.5F, width, height * 0.5F, 0x00000000, 0x80000000); // keep the buttons readable

		// title
		float titleY = Math.max(22, cardY - 64) + (1 - t) * -10;
		// each letter takes a colour from a slowly moving aurora gradient
		String name = Borealis.NAME;
		float titleScale = 3.0F;
		float tw = Render2D.widthF(name) * titleScale;
		float logoSize = 30, logoGap = 8;
		float tx = centerX - (tw + logoSize + logoGap) / 2.0F;
		Logo.draw(tx, titleY - 4, logoSize, t);
		tx += logoSize + logoGap;
		int[] aurora = { 0xFF6EE7B7, 0xFF34D399, 0xFF22D3EE, 0xFF818CF8, 0xFFC084FC, 0xFF6EE7B7 };
		double shift = (System.currentTimeMillis() % 6000L) / 6000.0;
		for (int i = 0; i < name.length(); i++) {
			String ch = name.substring(i, i + 1);
			double p = (i / (double) Math.max(1, name.length() - 1) * 0.6 + shift) % 1.0 * (aurora.length - 1);
			int k = (int) p;
			int c = Render2D.lerpColor(aurora[k], aurora[k + 1], (float) (p - k));
			Render2D.textBig(ch, tx, titleY, titleScale, Render2D.alpha(c, t));
			tx += Render2D.widthF(ch) * titleScale;
		}

		String sub = "Minecraft 1.12.2  |  " + Borealis.VERSION + "  |  Right Shift in game opens the menu";
		float sw = Render2D.width(sub) * 0.75F;
		Render2D.textScaled(sub, centerX - sw / 2.0F, titleY + 31, 0.75F, Render2D.alpha(0xFFB8BCC8, t));
		Render2D.roundedRect(centerX - 18, titleY + 41, 36, 1.5F, 0.75F, Render2D.alpha(Theme.accent(), t));

		// glass card behind the buttons, sliding up into place
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, (1 - t) * 14, 0);
		Render2D.shadow(cardX, cardY, cardW, cardH, 9, (int) (70 * t));
		Render2D.roundedRect(cardX, cardY, cardW, cardH, 9, Render2D.alpha(0xC00E0F14, t));
		Render2D.roundedRect(cardX + 12, cardY, cardW - 24, 0.7F, 0.35F, Render2D.alpha(0x30FFFFFF, t));
		for (GuiButton button : buttonList) {
			if (button.id == ID_CREDITS) continue;
			button.func_191745_a(mc, mouseX, mouseY, partialTicks);
		}
		GlStateManager.popMatrix();
		for (GuiButton button : buttonList) {
			if (button.id == ID_CREDITS) button.func_191745_a(mc, mouseX, mouseY, partialTicks);
		}

		drawSkinCard(mouseX, mouseY, t);
		drawCornerButtons(mouseX, mouseY, t);

		// footer: keep the version / copyright info (and its click actions)
		String left = "Eaglercraft 1.12.2 (" + EaglercraftVersion.projectOriginVersion + ")";
		Render2D.textScaled("Minecraft 1.12.2", 3, height - 18, 0.8F, 0x99FFFFFF);
		Render2D.textScaled(left, 3, height - 9, 0.8F, 0x99FFFFFF);
		String right = "Resources copyright Mojang AB";
		Render2D.text(right, width - fontRendererObj.getStringWidth(right) - 2, height - 10, 0x99FFFFFF);
	}


	// ---- small buttons in the top-left corner: What's new, Screenshots, Replays --------------

	private static final String[] CORNER = { "What's new", "Screenshots", "Replays" };

	private float[] cornerRect(int i) {
		float x = 8;
		for (int k = 0; k < i; k++) x += Render2D.widthF(CORNER[k]) * 0.8F + 26;
		return new float[] { x, 8, Render2D.widthF(CORNER[i]) * 0.8F + 20, 15 };
	}

	private void drawCornerButtons(int mx, int my, float t) {
		for (int i = 0; i < CORNER.length; i++) {
			float[] r = cornerRect(i);
			boolean hov = mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
			Render2D.roundedRect(r[0], r[1], r[2], r[3], 7, Render2D.alpha(hov ? 0xE02A2D3A : 0xB00E0F14, t));
			Render2D.textScaled(CORNER[i], r[0] + 14, r[1] + 4, 0.8F, Render2D.alpha(0xFFFFFFFF, t));
			if (i == 0) {
				boolean dot = GuiChangelog.unseen();
				Render2D.circle(r[0] + 7.5F, r[1] + 7.5F, 2.4F, dot ? 0xFFE5484D : Render2D.alpha(Theme.accent(), t));
			} else if (i == 2) { // a play triangle
				Render2D.triangle(r[0] + 5, r[1] + 4, r[0] + 5, r[1] + 11, r[0] + 11, r[1] + 7.5F, Render2D.alpha(Theme.accent(), t));
			} else {
				Render2D.roundedRect(r[0] + 4.5F, r[1] + 4.5F, 6, 6, 1.5F, Render2D.alpha(Theme.accent(), t));
				Render2D.circle(r[0] + 7.5F, r[1] + 7.5F, 1.4F, 0xFF0E0F14);
			}
		}
	}

	private boolean cornerClick(int mx, int my) {
		for (int i = 0; i < CORNER.length; i++) {
			float[] r = cornerRect(i);
			if (mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3]) {
				UiSound.click();
				if (i == 0) mc.displayGuiScreen(new GuiChangelog(this));
				else if (i == 2) mc.displayGuiScreen(new borealis.client.replay.GuiReplays(this));
				else mc.displayGuiScreen(new GuiScreenshots(this));
				return true;
			}
		}
		return false;
	}

	// ---- your skin on the right, like Essential's menu ---------------------------------------

	private float skinX, skinY;
	private static final float SKIN_W = 84, SKIN_H = 156;

	private boolean skinCardFits() {
		return skinShown;
	}

	private void drawSkinCard(int mouseX, int mouseY, float t) {
		if (!skinCardFits()) return;
		float right = cardX + cardW;
		skinX = skinCentred ? right + (width - right - SKIN_W) / 2 : right + 16;
		skinY = Math.max(8, cardY + cardH - SKIN_H); // bottom lined up with the menu
		Render2D.shadow(skinX, skinY, SKIN_W, SKIN_H, 9, (int) (60 * t));
		Render2D.roundedRect(skinX, skinY, SKIN_W, SKIN_H, 9, Render2D.alpha(0xB00E0F14, t));
		String name = net.lax1dude.eaglercraft.profile.EaglerProfile.getName();
		String shown = Render2D.trim(name, SKIN_W - 12, 1.0F);
		Render2D.textShadow(shown, skinX + SKIN_W / 2 - Render2D.widthF(shown) / 2, skinY + 8, Render2D.alpha(0xFFFFFFFF, t));

		// the player model looks toward the mouse
		net.lax1dude.eaglercraft.profile.SkinPreviewRenderer.renderPreview((int) (skinX + SKIN_W / 2), (int) (skinY + 128), mouseX, mouseY,
				false, net.lax1dude.eaglercraft.profile.EaglerProfile.getActiveSkinModel(),
				net.lax1dude.eaglercraft.profile.EaglerProfile.getActiveSkinResourceLocation(),
				net.lax1dude.eaglercraft.profile.EaglerProfile.getActiveCapeResourceLocation());
		net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();

		float bx = skinX + 8, by = skinY + SKIN_H - 22, bw = SKIN_W - 16;
		boolean hover = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + 15;
		if (hover) Render2D.accentRect(bx, by, bw, 15, 7);
		else Render2D.roundedRect(bx, by, bw, 15, 7, 0xFF1B1D25);
		Icons.person(bx + 10, by + 7.5F, 8, 0xFFFFFFFF);
		Render2D.textScaled("Wardrobe", bx + 18, by + 4, 0.8F, 0xFFFFFFFF);
		GlStateManager.enableDepth();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws java.io.IOException {
		if (button == 0 && cornerClick(mouseX, mouseY)) return;
		if (button == 0 && skinCardFits()) {
			boolean onCard = mouseX >= skinX && mouseX <= skinX + SKIN_W && mouseY >= skinY && mouseY <= skinY + SKIN_H;
			if (onCard) { // clicking your skin (or Wardrobe) opens the Wardrobe
				UiSound.click();
				mc.displayGuiScreen(new net.lax1dude.eaglercraft.profile.GuiWardrobe(this));
				return;
			}
		}
		super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	protected void actionPerformed(GuiButton button) throws java.io.IOException {
		if (button.id == ID_MESSAGES) { // the Friends panel, over the menu
			mc.displayGuiScreen(new GuiFriends(this));
			return;
		}
		if (button.id == ID_CLIENT_MODS) { // change every module and setting before joining a world
			borealis.client.module.render.ClickGUI gui = borealis.client.module.render.ClickGUI.INSTANCE;
			if (gui != null) gui.open();
			else mc.displayGuiScreen(new borealis.client.Clickgui.ClickGui());
			return;
		}
		super.actionPerformed(button);
	}

	/** Rounded menu button with an optional vector icon. */
	private static final class MenuButton extends GuiButton {
		static final int NONE = 0, PLAY = 1, GLOBE = 2, GEAR = 3, PERSON = 4, LETTERS = 5, MODS = 6, CHAT = 7;

		private final int icon;
		private final boolean primary;
		private final Anim hover = new Anim(0, 0.25F);

		MenuButton(int id, int x, int y, int w, int h, String text, int icon, boolean primary) {
			super(id, x, y, w, h, text);
			this.icon = icon;
			this.primary = primary;
		}

		@Override
		public void func_191745_a(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
			if (!this.visible) return;
			this.hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width
					&& mouseY < yPosition + height;
			float h = hover.update(hovered && enabled ? 1 : 0);
			int accent = Theme.accent();
			float x = xPosition, y = yPosition;

			if (icon == NONE) { // text-only link button
				int c = Render2D.lerpColor(0xFF9AA0AE, 0xFFFFFFFF, h);
				float tw = Render2D.width(displayString) * 0.8F;
				Render2D.textScaled(displayString, x + width / 2.0F - tw / 2.0F, y + 3, 0.8F, c);
				Render2D.rect(x + width / 2.0F - tw / 2.0F * h, y + 11, tw * h, 0.8F, accent);
				return;
			}

			int base = primary ? 0xFF1B1D25 : 0xFF16181F;
			int fill = Render2D.lerpColor(base, primary ? accent : 0xFF242733, h * (primary ? 0.85F : 1));
			int g0 = Theme.gradientStart(), g1 = Theme.gradientEnd(); // same colour twice unless Accent gradient is on
			Render2D.roundedGradientH(x, y, width, height, 6, Render2D.lerpColor(0xFF2A2D38, g0, h), Render2D.lerpColor(0xFF2A2D38, g1, h));
			if (primary) {
				Render2D.roundedGradientH(x + 1, y + 1, width - 2, height - 2, 5, Render2D.lerpColor(base, g0, h * 0.85F),
						Render2D.lerpColor(base, g1, h * 0.85F));
			} else {
				Render2D.roundedRect(x + 1, y + 1, width - 2, height - 2, 5, fill);
			}

			int fg = enabled ? 0xFFFFFFFF : 0xFF6A6F7C;
			float iconSize = primary ? 11 : 9;
			float slide = h * 2;
			if (primary) {
				float ix = x + 14 + slide, iy = y + height / 2.0F;
				drawIcon(ix, iy, iconSize, fg, fill);
				Render2D.textShadow(displayString, x + 28 + slide, y + height / 2.0F - 4, fg);
				if (icon == CHAT) drawFriendsInfo(x, y, h, fg);
				// right-side arrow that appears on hover
				GlStateManager.pushMatrix();
				GlStateManager.translate(x + width - 12 - (1 - h) * 4, iy, 0);
				GlStateManager.scale(-1, 1, 1);
				Icons.back(0, 0, 7, Render2D.alpha(fg, h));
				GlStateManager.popMatrix();
			} else {
				float tw = Render2D.width(displayString) * 0.8F;
				float total = iconSize + 4 + tw;
				float sx = x + width / 2.0F - total / 2.0F;
				drawIcon(sx + iconSize / 2, y + height / 2.0F, iconSize, fg, fill);
				Render2D.textScaled(displayString, sx + iconSize + 4, y + height / 2.0F - 3.2F, 0.8F, fg);
			}
		}

		/** Messages button: friends online, and a red badge with the number of new things. */
		private void drawFriendsInfo(float x, float y, float h, int fg) {
			borealis.client.module.misc.Friends f = borealis.client.module.misc.Friends.INSTANCE;
			if (f == null || !f.isToggled()) return;
			int online = 0;
			for (borealis.client.module.misc.Friends.Friend fr : f.friends.values()) if (fr.isOnline()) online++;
			float tx = x + 28 + h * 2 + Render2D.width(displayString) + 6;
			String sub = f.friends.isEmpty() ? "add friends" : online + " online";
			Render2D.textScaled(sub, tx, y + height / 2.0F - 2.6F, 0.7F, Render2D.alpha(fg, 0.55F));
			int n = f.unreadNotes();
			if (n > 0) {
				String c = n > 99 ? "99+" : Integer.toString(n);
				float bw = Math.max(11, Render2D.widthF(c) * 0.7F + 6);
				float bx = x + width - 20 - bw - h * 4, by = y + height / 2.0F - 5;
				Render2D.roundedRect(bx, by, bw, 10, 5, 0xFFE5484D);
				Render2D.textScaled(c, bx + bw / 2 - Render2D.widthF(c) * 0.35F, by + 2.4F, 0.7F, 0xFFFFFFFF);
			}
		}

		private void drawIcon(float cx, float cy, float s, int fg, int bg) {
			switch (icon) {
			case CHAT:
				if (ImageIcons.drawIfExists("mod/friends", cx, cy, s * 1.15F, fg)) break;
				Render2D.roundedRect(cx - s * 0.55F, cy - s * 0.45F, s * 1.1F, s * 0.72F, s * 0.22F, fg);
				Render2D.triangle(cx - s * 0.35F, cy + s * 0.2F, cx - s * 0.05F, cy + s * 0.2F, cx - s * 0.4F, cy + s * 0.5F, fg);
				for (int i = -1; i <= 1; i++) Render2D.circle(cx + i * s * 0.25F, cy - s * 0.09F, s * 0.07F, bg);
				break;
			case PLAY: Icons.play(cx, cy, s, fg); break;
			case GLOBE: Icons.globe(cx, cy, s, fg, bg); break;
			case GEAR: Icons.gear(cx, cy, s, fg, bg); break;
			case PERSON: Icons.person(cx, cy, s, fg); break;
			case MODS: Icons.grid(cx, cy, s, fg); break;
			case LETTERS:
				Render2D.textScaled("Aa", cx - Render2D.width("Aa") * 0.4F, cy - 3.2F, 0.8F, fg);
				break;
			default: break;
			}
		}
	}
}
