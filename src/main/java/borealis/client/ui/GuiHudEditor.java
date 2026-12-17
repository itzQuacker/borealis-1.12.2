package borealis.client.ui;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import borealis.client.module.render.HUD;
import borealis.client.module.render.HUD.Element;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;

/**
 * Drag-and-drop HUD layout editor. Elements snap to the screen edges and
 * centre lines; the panel in the middle toggles elements and resets the layout.
 */
public class GuiHudEditor extends GuiScreen {

	private static final float SNAP = 5;
	private static final int KEY_ESCAPE = 1;

	private Element dragging;
	private float offX, offY;
	private boolean snapX, snapY, panelHidden;
	private final Map<Object, Anim> anims = new HashMap<Object, Anim>();

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private HUD hud() {
		return HUD.INSTANCE;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		HUD hud = hud();
		if (hud == null) return;
		Render2D.rect(0, 0, width, height, 0x40000000);
		float s = hud.hudScale();
		ScaledResolution sr = new ScaledResolution(mc);
		float sw = sr.getScaledWidth() / s, sh = sr.getScaledHeight() / s;
		float mx = mouseX / s, my = mouseY / s;

		if (dragging != null) {
			if (!Mouse.isButtonDown(0)) {
				dragging = null;
			} else {
				float nx = mx - offX, ny = my - offY;
				snapX = snapY = false;
				if (Math.abs(nx + dragging.w / 2 - sw / 2) < SNAP) { nx = sw / 2 - dragging.w / 2; snapX = true; }
				if (Math.abs(ny + dragging.h / 2 - sh / 2) < SNAP) { ny = sh / 2 - dragging.h / 2; snapY = true; }
				if (nx < SNAP) nx = 2;
				if (ny < SNAP) ny = 2;
				if (nx + dragging.w > sw - SNAP) nx = sw - dragging.w - 2;
				if (ny + dragging.h > sh - SNAP) ny = sh - dragging.h - 2;
				dragging.moveTo(nx, ny, sw, sh);
			}
		}

		// centre guides
		Render2D.rect(width / 2.0F - 0.5F, 0, 1, height, snapX && dragging != null ? Theme.accent() : 0x22FFFFFF);
		Render2D.rect(0, height / 2.0F - 0.5F, width, 1, snapY && dragging != null ? Theme.accent() : 0x22FFFFFF);

		hud.renderAll(true);

		for (Element e : hud.elements) {
			if (!e.enabled()) continue;
			float x = e.x * s, y = e.y * s, w = e.w * s, h = e.h * s;
			boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
			int c = e == dragging ? Theme.accent() : hover ? 0xCCFFFFFF : 0x55FFFFFF;
			outline(x - 2, y - 2, w + 4, h + 4, c);
			if (hover || e == dragging) {
				float tw = Render2D.widthF(e.title) * 0.7F + 6;
				Render2D.roundedRect(x - 2, y - 13, tw, 10, 3, Theme.accent());
				Render2D.textScaled(e.title, x + 1, y - 11, 0.7F, 0xFFFFFFFF);
			}
		}
		if (dragging == null && !panelHidden) drawPanel(mouseX, mouseY); // out of the way while you place something
		if (panelHidden) {
			String hint = "Press H to show the layout panel";
			Render2D.textScaled(hint, width / 2.0F - Render2D.widthF(hint) * 0.4F, height - 14, 0.8F, 0xCCFFFFFF);
		}
	}

	private static void outline(float x, float y, float w, float h, int c) {
		Render2D.rect(x, y, w, 1, c);
		Render2D.rect(x, y + h - 1, w, 1, c);
		Render2D.rect(x, y, 1, h, c);
		Render2D.rect(x + w - 1, y, 1, h, c);
	}

	// ---- centre panel: element toggles + buttons ---------------------------------------

	private float panelX, panelY;
	private static final float PW = 300, ROW = 14;

	private void drawPanel(int mx, int my) {
		HUD hud = hud();
		int rows = (hud.elements.size() + 1) / 2; // two columns
		float ph = 26 + rows * ROW + 26;
		panelX = width / 2.0F - PW / 2;
		panelY = height / 2.0F - ph / 2;
		Render2D.shadow(panelX, panelY, PW, ph, 8, 80);
		Render2D.roundedRect(panelX, panelY, PW, ph, 8, Theme.PANEL);
		Render2D.text("HUD layout", panelX + 9, panelY + 7, Theme.TEXT);
		Render2D.textScaled("drag elements to move them  |  H hides this panel", panelX + 9, panelY + 17, 0.65F, Theme.TEXT_DIM);
		float top = panelY + 26;
		for (int i = 0; i < hud.elements.size(); i++) {
			Element e = hud.elements.get(i);
			float cx = panelX + (i % 2) * (PW / 2), y = top + (i / 2) * ROW;
			boolean on = e.enabled();
			float t = anim(e, 0.25F).update(on ? 1 : 0);
			Render2D.textScaled(Render2D.trim(e.title, PW / 2 - 44, 0.75F), cx + 9, y + 3, 0.75F, on ? Theme.TEXT : Theme.TEXT_DIM);
			float sx = cx + PW / 2 - 30;
			Render2D.roundedRect(sx, y + 1, 20, 10, 5, Render2D.lerpColor(Theme.SWITCH_OFF, Theme.accent(), t));
			Render2D.circle(sx + 5 + 10 * t, y + 6, 3.8F, 0xFFFFFFFF);
		}
		float y = top + ((hud.elements.size() + 1) / 2) * ROW + 4;
		button(panelX + 9, y, 72, "Reset all", false, mx, my);
		button(panelX + PW - 9 - 72, y, 72, "Done", true, mx, my);
	}

	private void button(float x, float y, float w, String label, boolean primary, int mx, int my) {
		boolean hover = mx >= x && mx <= x + w && my >= y && my <= y + 16;
		int accent = Theme.accent();
		int bg = primary ? (hover ? accent : Render2D.lerpColor(accent, 0xFF000000, 0.15F)) : hover ? Theme.CARD_HOVER : Theme.CARD;
		Render2D.roundedRect(x, y, w, 16, 5, bg);
		float lw = Render2D.widthF(label) * 0.8F;
		Render2D.textScaled(label, x + w / 2 - lw / 2, y + 4.5F, 0.8F, 0xFFFFFFFF);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		HUD hud = hud();
		if (hud == null || button != 0) return;
		// panel first
		float top = panelY + 26;
		if (panelHidden) top = -10000;
		for (int i = 0; i < hud.elements.size(); i++) {
			float cx = panelX + (i % 2) * (PW / 2), ry = top + (i / 2) * ROW;
			if (mouseX >= cx && mouseX <= cx + PW / 2 && mouseY >= ry && mouseY < ry + ROW) {
				hudToggle(hud.elements.get(i));
				return;
			}
		}
		float y = top + ((hud.elements.size() + 1) / 2) * ROW + 4;
		if (mouseY >= y && mouseY <= y + 16) {
			if (mouseX >= panelX + 9 && mouseX <= panelX + 81) {
				for (Element e : hud.elements) e.reset();
				return;
			}
			if (mouseX >= panelX + PW - 81 && mouseX <= panelX + PW - 9) {
				mc.displayGuiScreen(null);
				return;
			}
		}
		// then elements (topmost last drawn first)
		float s = hud.hudScale();
		for (int i = hud.elements.size() - 1; i >= 0; i--) {
			Element e = hud.elements.get(i);
			if (!e.enabled()) continue;
			float mx = mouseX / s, my = mouseY / s;
			if (mx >= e.x && mx <= e.x + e.w && my >= e.y && my <= e.y + e.h) {
				dragging = e;
				offX = mx - e.x;
				offY = my - e.y;
				return;
			}
		}
	}

	private static void hudToggle(Element e) {
		// element toggles are HUD settings; flip through the element's own toggle
		e.toggleSetting();
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		dragging = null;
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (key == KEY_ESCAPE) mc.displayGuiScreen(null);
		if (key == 35) panelHidden = !panelHidden; // H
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
