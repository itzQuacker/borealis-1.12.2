package borealis.client.ui;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ServerListEntryNormal;
import net.minecraft.client.gui.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * Restyled server list. It extends the game's multiplayer screen so joining,
 * adding, editing, deleting, reordering, pinging and keyboard shortcuts all
 * keep working; only the drawing is replaced. Cards are drawn exactly where
 * the vanilla list maps its clicks, so selection and double-click-to-join
 * line up.
 */
public class ClientMultiplayer extends GuiMultiplayer {

	private static final int ID_CANCEL = 0, ID_JOIN = 1, ID_DELETE = 2, ID_ADD = 3, ID_DIRECT = 4, ID_EDIT = 7,
			ID_REFRESH = 8;
	private static final int TOP = 48, BOTTOM = 36, BUTTON_H = 20;
	private static final int CARD = 0xF0161820, CARD_HOVER = 0xF01E212B, CARD_SELECTED = 0xF01B1F2C;
	private static final ResourceLocation UNKNOWN_SERVER = new ResourceLocation("textures/misc/unknown_server.png");

	private final long openedAt = System.currentTimeMillis();
	private final Map<Object, Anim> anims = new HashMap<Object, Anim>();

	public ClientMultiplayer(GuiScreen parent) {
		super(parent);
	}

	@Override
	public void initGui() {
		super.initGui();
		ServerSelectionList list = getServerListSelector();
		list.setDimensions(width, height, TOP, height - BOTTOM);

		int listW = list.getListWidth();
		int left = list.bcRowX() - 4, right = left + listW + 4;
		for (GuiButton b : buttonList) {
			switch (b.id) {
			case ID_ADD:
				b.width = 84;
				b.xPosition = right - 84;
				b.yPosition = 14;
				break;
			case ID_DIRECT:
				b.width = 92;
				b.xPosition = right - 84 - 6 - 92;
				b.yPosition = 14;
				break;
			default:
				break;
			}
		}
		// footer row: Join, Edit, Delete, Refresh, Back
		int[] ids = { ID_JOIN, ID_EDIT, ID_DELETE, ID_REFRESH, ID_CANCEL };
		int[] widths = { 96, 60, 60, 64, 60 };
		int gap = 5, total = gap * (ids.length - 1);
		for (int w : widths) total += w;
		int x = width / 2 - total / 2, y = height - BUTTON_H - 8;
		for (int i = 0; i < ids.length; i++) {
			for (GuiButton b : buttonList) {
				if (b.id != ids[i]) continue;
				b.xPosition = x;
				b.yPosition = y;
				b.width = widths[i];
			}
			x += widths[i] + gap;
		}
	}

	// ==========================================================================

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		ServerSelectionList list = getServerListSelector();
		list.bcUpdate(mouseX, mouseY); // what the vanilla list does in drawScreen
		float t = Anim.easeOut((System.currentTimeMillis() - openedAt) / 400.0F);

		Aurora.render(width, height);
		Render2D.rect(0, 0, width, height, 0x66000000); // dim it a little behind the server cards

		int listW = list.getListWidth();
		int rowX = list.bcRowX();
		int top = list.bcTop(), bottom = list.bcBottom();
		int n = list.bcSize();
		boolean inList = mouseY >= top && mouseY <= bottom;

		for (int i = 0; i < n; i++) {
			int y = list.bcRowY(i);
			if (y + 34 < top || y > bottom) continue;
			drawCard(list, i, rowX, y, listW, mouseX, mouseY, inList, partialTicks);
		}

		if (n == 0) {
			String a = "No servers yet";
			String b = "Use \"Add server\" to save one, or \"Direct connect\" to join once";
			Render2D.textBig(a, width / 2.0F - Render2D.widthF(a) * 1.3F / 2, top + 34, 1.3F, 0xFFE5E7EB);
			float bw = Render2D.widthF(b) * 0.8F;
			Render2D.textScaled(b, width / 2.0F - bw / 2, top + 54, 0.8F, 0xFF8A90A0);
		}

		// clip scrolled cards: header and footer get a solid dark band with a soft fade
		Render2D.rect(0, 0, width, top, 0xF0060A14);
		Render2D.rect(0, bottom, width, height - bottom, 0xF0060A14);
		Render2D.gradient(0, top, width, 8, 0xF0060A14, 0x00060A14);
		Render2D.gradient(0, bottom - 8, width, 8, 0x00060A14, 0xF0060A14);

		drawScrollbar(list, rowX + listW + 6, top, bottom, n);

		// header
		int left = rowX - 4;
		float ty = 12 + (1 - t) * -6;
		Render2D.textBig(I18n.format("multiplayer.title"), left, ty, 1.6F, Render2D.alpha(0xFFFFFFFF, t));
		String sub = n == 1 ? "1 saved server" : n + " saved servers";
		Render2D.textScaled(sub, left + 1, ty + 18, 0.75F, Render2D.alpha(0xFF8A90A0, t));

		for (GuiButton b : buttonList) drawButton(b, mouseX, mouseY);
	}

	private void drawCard(ServerSelectionList list, int index, int x, int y, int w, int mx, int my, boolean inList,
			float pt) {
		ServerListEntryNormal entry = list.bcEntry(index);
		ServerData server = entry.getServerData();
		if (!server.pinged) { // the vanilla row starts the ping the first time it is drawn
			server.pinged = true;
			server.pingToServer = -2L;
			server.serverMOTD = "";
			server.populationInfo = "";
		}

		boolean hover = inList && mx >= x - 4 && mx <= x + w && my >= y - 1 && my <= y + 33;
		boolean selected = list.getSelected() == index;
		float h = anim("h" + index, 0.3F).update(hover ? 1 : 0);
		float s = anim("s" + index, 0.25F).update(selected ? 1 : 0);
		int accent = Theme.accent();

		float cx = x - 4, cw = w + 4;
		Render2D.roundedRect(cx, y - 1, cw, 34, 7, Render2D.lerpColor(0xFF23262F, accent, s));
		Render2D.roundedRect(cx + 1, y, cw - 2, 32, 6, Render2D.lerpColor(Render2D.lerpColor(CARD, CARD_HOVER, h), CARD_SELECTED, s));
		if (s > 0.01F) Render2D.gradientH(cx + 1, y, cw * 0.5F, 32, Render2D.alpha(accent, 0.12F * s), 0x00000000);

		// icon (clicks on the left half reorder, right half joins - same as vanilla)
		mc.getTextureManager().bindTexture(server.iconTextureObject != null ? server.iconResourceLocation : UNKNOWN_SERVER);
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableBlend();
		Gui.drawModalRectWithCustomSizedTexture(x, y, 0.0F, 0.0F, 32, 32, 32.0F, 32.0F);
		boolean overIcon = hover && mx >= x && mx < x + 32 && my >= y && my < y + 32;
		if (overIcon) {
			Render2D.rect(x, y, 32, 32, 0x99000000);
			Render2D.triangle(x + 20, y + 10, x + 20, y + 22, x + 29, y + 16, mx > x + 16 ? 0xFFFFFFFF : 0xB0FFFFFF);
			if (canMoveUp(entry, index))
				Render2D.triangle(x + 3, y + 13, x + 13, y + 13, x + 8, y + 6, mx <= x + 16 && my < y + 16 ? 0xFFFFFFFF : 0xB0FFFFFF);
			if (canMoveDown(entry, index))
				Render2D.triangle(x + 3, y + 19, x + 8, y + 26, x + 13, y + 19, mx <= x + 16 && my > y + 16 ? 0xFFFFFFFF : 0xB0FFFFFF);
		}

		// text
		float tx = x + 40;
		int rightW = 74;
		Render2D.text(Render2D.trim(server.serverName, w - 40 - rightW, 1), tx, y + 3, 0xFFF3F4F6);
		String[] motd = server.serverMOTD == null ? new String[0] : server.serverMOTD.split("\n");
		for (int k = 0; k < 2; k++) {
			float ly = y + 14 + k * 8.5F;
			if (k < motd.length && !motd[k].trim().isEmpty()) {
				Render2D.textScaled(Render2D.trim(motd[k], w - 40 - 8, 0.8F), tx, ly, 0.8F, 0xFF9AA0AE);
			} else if (k == 1 || motd.length == 0) {
				String ip = server.hideAddress ? I18n.format("selectServer.hiddenAddress") : server.serverIP;
				Render2D.textScaled(ip, tx, ly, 0.8F, 0xFF5D6372);
				break;
			}
		}

		drawStatus(server, index, x + w - 4, y);
	}

	/** Player count, ping bars and ping text, right-aligned at {@code right}. */
	private void drawStatus(ServerData server, int index, float right, float y) {
		boolean outdated = server.version != 340;
		boolean pinging = server.pingToServer == -2L;
		boolean offline = !pinging && server.pingToServer < 0L;

		int lit;
		int color;
		String label;
		if (outdated) {
			lit = 0;
			color = 0xFFEF4444;
			label = server.gameVersion;
		} else if (pinging) {
			lit = -1;
			color = Theme.accent();
			label = "...";
		} else if (offline) {
			lit = 0;
			color = 0xFFEF4444;
			label = "offline";
		} else {
			long p = server.pingToServer;
			lit = p < 150 ? 5 : p < 300 ? 4 : p < 600 ? 3 : p < 1000 ? 2 : 1;
			color = p < 150 ? 0xFF22C55E : p < 300 ? 0xFF84CC16 : p < 600 ? 0xFFEAB308 : p < 1000 ? 0xFFF97316 : 0xFFEF4444;
			label = p + "ms";
		}

		// bars
		float bx = right - 14, by = y + 2;
		long wave = System.currentTimeMillis() / 120 + index * 2;
		for (int b = 0; b < 5; b++) {
			float bh = 2 + b * 2;
			boolean on = lit < 0 ? (wave % 6) == b || (wave % 6) == b + 1 : b < lit;
			Render2D.roundedRect(bx + b * 3, by + 10 - bh, 2, bh, 0.8F, on ? color : 0xFF2D313C);
		}
		float lw = Render2D.widthF(label) * 0.65F;
		Render2D.textScaled(label, right - lw, y + 14, 0.65F, Render2D.alpha(color, 0.9F));

		// player count / version warning
		if (outdated) {
			String warn = "Outdated";
			float ww = Render2D.widthF(warn) * 0.7F + 8;
			Render2D.roundedRect(right - 20 - ww, y + 1, ww, 10, 5, 0x40EF4444);
			Render2D.textScaled(warn, right - 16 - ww, y + 3, 0.7F, 0xFFFCA5A5);
		} else if (server.populationInfo != null && !server.populationInfo.isEmpty()) {
			float pw = Render2D.widthF(server.populationInfo) * 0.8F;
			Render2D.textScaled(server.populationInfo, right - 20 - pw, y + 2, 0.8F, 0xFFB8BECB);
		}
	}

	private void drawScrollbar(ServerSelectionList list, float x, int top, int bottom, int n) {
		int max = list.getMaxScroll();
		if (max <= 0) return;
		float h = bottom - top;
		float content = n * list.bcSlotHeight() + 4;
		float thumb = Math.max(16, h * h / content);
		float pos = top + (h - thumb) * (list.getAmountScrolled() / (float) max);
		Render2D.roundedRect(x, top, 3, h, 1.5F, 0x22FFFFFF);
		Render2D.roundedRect(x, pos, 3, thumb, 1.5F, Render2D.alpha(Theme.accent(), 0.8F));
	}

	private void drawButton(GuiButton b, int mx, int my) {
		if (!b.visible) return;
		boolean over = b.enabled && mx >= b.xPosition && my >= b.yPosition && mx < b.xPosition + b.width
				&& my < b.yPosition + BUTTON_H;
		float h = anim(b, 0.25F).update(over ? 1 : 0);
		int accent = Theme.accent();
		boolean primary = b.id == ID_JOIN || b.id == ID_ADD;
		boolean danger = b.id == ID_DELETE;
		float x = b.xPosition, y = b.yPosition, w = b.width;

		int border, fill;
		if (!b.enabled) {
			border = 0xFF20232B;
			fill = 0xFF12141A;
		} else if (primary) {
			border = Render2D.lerpColor(Render2D.lerpColor(accent, 0xFF000000, 0.2F), 0xFFFFFFFF, h * 0.25F);
			fill = Render2D.lerpColor(Render2D.lerpColor(accent, 0xFF000000, 0.15F), accent, h);
		} else {
			int hot = danger ? 0xFFEF4444 : accent;
			border = Render2D.lerpColor(0xFF2A2D38, hot, h);
			fill = Render2D.lerpColor(0xFF16181F, danger ? 0xFF3A1A1E : 0xFF1F2330, h);
		}
		Render2D.roundedRect(x, y, w, BUTTON_H, 6, border);
		Render2D.roundedRect(x + 1, y + 1, w - 2, BUTTON_H - 2, 5, fill);

		int fg = b.enabled ? 0xFFFFFFFF : 0xFF5A5F6B;
		String label = b.displayString;
		float iconW = 0;
		if (b.id == ID_JOIN || b.id == ID_ADD || b.id == ID_DIRECT) iconW = 10;
		float lw = Render2D.widthF(label) * 0.85F;
		float sx = x + w / 2 - (lw + iconW) / 2;
		float cy = y + BUTTON_H / 2.0F;
		if (b.id == ID_JOIN) Icons.play(sx + 3, cy, 8, fg);
		else if (b.id == ID_ADD) {
			Render2D.rect(sx + 0.5F, cy - 0.7F, 6, 1.4F, fg);
			Render2D.rect(sx + 2.8F, cy - 3, 1.4F, 6, fg);
		} else if (b.id == ID_DIRECT) Icons.globe(sx + 3, cy, 8, fg, fill);
		Render2D.textScaled(label, sx + iconW, cy - 3.5F, 0.85F, fg);
	}

	private Anim anim(Object key, float speed) {
		Anim a = anims.get(key);
		if (a == null) {
			a = new Anim(0, speed);
			anims.put(key, a);
		}
		return a;
	}
}
