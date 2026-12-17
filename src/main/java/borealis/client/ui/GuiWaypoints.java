package borealis.client.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.util.WaypointManager;
import borealis.client.util.WaypointManager.Waypoint;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiScreen;

/**
 * Waypoint manager screen (B in game, or ".wp"). Lists this world's
 * waypoints by distance and edits them: name, coordinates, colour, visibility
 * and beam.
 */
public class GuiWaypoints extends GuiScreen {

	private static final float W = 380, H = 232, HEAD = 40, ROW = 26, GAP = 3, PAD = 10;
	private static final int KEY_ESCAPE = 1, KEY_TAB = 15, KEY_RETURN = 28;

	private static boolean allDimensions;

	private final long openedAt = System.currentTimeMillis();
	private final Anim scroll = new Anim(0, 0.3F);
	private float scrollTarget, contentHeight;
	private final Map<Object, Anim> anims = new HashMap<Object, Anim>();
	private float scale = 1, px, py;
	private int vmx, vmy;
	private Waypoint confirmDelete;

	// editor state (null = list view)
	private Waypoint editing;
	private boolean creating;
	private TextField fName, fX, fY, fZ;
	private int editColor;
	private boolean editVisible, editBeam;

	public GuiWaypoints() {
	}

	/** Opens the editor straight away for a new waypoint at the player's position. */
	public static GuiWaypoints createNew() {
		GuiWaypoints g = new GuiWaypoints();
		g.startEdit(null);
		return g;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		scale = Math.min(1.0F, Math.min((width - 8) / W, (height - 8) / H));
	}

	private WaypointManager wm() {
		return Borealis.instance.waypoints;
	}

	private List<Waypoint> shown() {
		List<Waypoint> out = new ArrayList<Waypoint>();
		for (Waypoint w : wm().all()) {
			if (allDimensions || mc.player == null || w.dimension == mc.player.dimension) out.add(w);
		}
		if (mc.player != null) {
			final double x = mc.player.posX, y = mc.player.posY, z = mc.player.posZ;
			Collections.sort(out, new Comparator<Waypoint>() {
				public int compare(Waypoint a, Waypoint b) {
					return Double.compare(a.distanceTo(x, y, z), b.distanceTo(x, y, z));
				}
			});
		}
		return out;
	}

	// ==========================================================================

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float open = Anim.easeOut((System.currentTimeMillis() - openedAt) / 260.0F);
		vmx = (int) (mouseX / scale);
		vmy = (int) (mouseY / scale);
		Render2D.rect(0, 0, width, height, Render2D.alpha(0x88000000, open));

		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, 1);
		float vw = width / scale, vh = height / scale;
		px = (vw - W) / 2;
		py = (vh - H) / 2 + (1 - open) * 10;
		Render2D.shadow(px, py, W, H, 9, (int) (100 * open));
		Render2D.roundedRect(px, py, W, H, 9, Theme.PANEL);

		if (editing != null || creating) drawEditor();
		else drawList();

		GlStateManager.popMatrix();
	}

	private void drawHeader(String title, String sub) {
		Render2D.textBig(title, px + PAD, py + 9, 1.35F, Theme.TEXT);
		Render2D.textScaled(sub, px + PAD + 1, py + 25, 0.72F, Theme.TEXT_DIM);
		Render2D.rect(px + PAD, py + HEAD - 1, W - PAD * 2, 1, Theme.BORDER);
	}

	private void drawList() {
		List<Waypoint> list = shown();
		String dim = mc.player == null ? "" : dimName(mc.player.dimension);
		drawHeader("Waypoints", list.size() + (list.size() == 1 ? " waypoint" : " waypoints")
				+ (allDimensions ? " in all dimensions" : " in the " + dim));

		// header buttons
		pill(px + W - PAD - 82, py + 11, 82, "+  Add here", true, "add");
		pill(px + W - PAD - 82 - 6 - 96, py + 11, 96, allDimensions ? "All dimensions" : "This dimension", false, "dim");

		float top = py + HEAD + 6, bottom = py + H - 22;
		float maxScroll = Math.max(0, contentHeight - (bottom - top));
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		float off = scroll.update(scrollTarget);
		float y = top - off;
		float x = px + PAD, w = W - PAD * 2;
		boolean inView = vmy >= top && vmy <= bottom;

		for (Waypoint wp : list) {
			if (y + ROW >= top && y <= bottom) drawRow(wp, x, y, w, inView);
			y += ROW + GAP;
		}
		contentHeight = list.size() * (ROW + GAP);
		if (list.isEmpty()) {
			String a = "No waypoints here yet";
			String b = "Press \"+ Add here\" to mark where you are standing";
			Render2D.text(a, px + W / 2 - Render2D.widthF(a) / 2, top + 40, Theme.TEXT);
			Render2D.textScaled(b, px + W / 2 - Render2D.widthF(b) * 0.4F, top + 54, 0.8F, Theme.TEXT_DIM);
		}

		// clip: repaint the strips above and below the list
		Render2D.rect(px, py + HEAD, W, top - py - HEAD, Theme.PANEL);
		Render2D.rect(px + 8, bottom, W - 16, py + H - bottom - 8, Theme.PANEL);
		Render2D.roundedRect(px, py + H - 16, W, 16, 9, Theme.PANEL);
		Render2D.textScaled("Click a colour dot to recolour  |  B or Esc closes", px + PAD, py + H - 15, 0.7F, Theme.TEXT_FAINT);
		if (maxScroll > 0) {
			float h = bottom - top, barH = Math.max(14, h * h / (h + maxScroll));
			Render2D.roundedRect(px + W - 5, top + (h - barH) * (off / maxScroll), 2, barH, 1, 0x50FFFFFF);
		}
	}

	private void drawRow(Waypoint wp, float x, float y, float w, boolean inView) {
		boolean hover = inView && inside(vmx, vmy, x, y, w, ROW);
		float h = anim("h" + System.identityHashCode(wp), 0.3F).update(hover ? 1 : 0);
		Render2D.roundedRect(x, y, w, ROW, 6, Render2D.lerpColor(Theme.CARD, Theme.CARD_HOVER, h));

		// colour dot
		Render2D.circle(x + 13, y + ROW / 2, 6, wp.visible ? wp.color : Render2D.alpha(wp.color, 0.35F));
		if (wp.isDeath()) Render2D.rect(x + 10.5F, y + ROW / 2 - 0.6F, 5, 1.2F, 0xFF000000);

		Render2D.text(Render2D.trim(wp.name, w - 190, 1), x + 26, y + 4, wp.visible ? Theme.TEXT : Theme.TEXT_FAINT);
		String coords = wp.x + ", " + wp.y + ", " + wp.z;
		Render2D.textScaled(coords, x + 26, y + 15, 0.7F, Theme.TEXT_DIM);

		// dimension tag + distance
		float rx = x + w - 68;
		String dim = dimShort(wp.dimension);
		float dw = Render2D.widthF(dim) * 0.65F + 8;
		Render2D.roundedRect(rx - dw - 50, y + 8, dw, 10, 5, dimColor(wp.dimension));
		Render2D.textScaled(dim, rx - dw - 46, y + 10, 0.65F, 0xFFFFFFFF);
		if (mc.player != null && wp.dimension == mc.player.dimension) {
			String d = (int) wp.distanceTo(mc.player.posX, mc.player.posY, mc.player.posZ) + "m";
			Render2D.textScaled(d, rx - 44, y + 9, 0.8F, Theme.TEXT_DIM);
		}

		// actions: eye, edit, delete
		iconButton(x + w - 60, y + 5, "eye", wp);
		iconButton(x + w - 40, y + 5, "edit", wp);
		iconButton(x + w - 20, y + 5, "del", wp);
	}

	private void iconButton(float x, float y, String kind, Waypoint wp) {
		boolean hover = inside(vmx, vmy, x, y, 16, 16);
		boolean armed = kind.equals("del") && confirmDelete == wp;
		int bg = armed ? 0xFFB91C1C : hover ? 0xFF2A2E3A : 0x00000000;
		if ((bg >>> 24) != 0) Render2D.roundedRect(x, y, 16, 16, 4, bg);
		int fg = armed ? 0xFFFFFFFF : hover ? Theme.TEXT : Theme.TEXT_DIM;
		float cx = x + 8, cy = y + 8;
		if (kind.equals("eye")) {
			Icons.eye(cx, cy, 11, fg, bg == 0 ? Theme.CARD : bg);
			if (!wp.visible) Render2D.line(cx - 5, cy + 4, cx + 5, cy - 4, 1.2F, fg);
		} else if (kind.equals("edit")) {
			Render2D.line(cx - 3.5F, cy + 3.5F, cx + 3, cy - 3, 1.6F, fg);
			Render2D.triangle(cx - 4.5F, cy + 4.5F, cx - 4, cy + 2.2F, cx - 2.2F, cy + 4, fg);
		} else {
			Render2D.line(cx - 3.5F, cy - 3.5F, cx + 3.5F, cy + 3.5F, 1.4F, fg);
			Render2D.line(cx - 3.5F, cy + 3.5F, cx + 3.5F, cy - 3.5F, 1.4F, fg);
		}
	}

	// ---- editor ---------------------------------------------------------------------

	private void startEdit(Waypoint wp) {
		editing = wp;
		creating = wp == null;
		int x = 0, y = 64, z = 0;
		if (mc != null && mc.player != null) {
			x = (int) Math.floor(mc.player.posX);
			y = (int) Math.floor(mc.player.posY);
			z = (int) Math.floor(mc.player.posZ);
		}
		String name = wp != null ? wp.name : Borealis.instance.waypoints.freeName("Waypoint");
		fName = new TextField("Name", name, false);
		fX = new TextField("X", String.valueOf(wp != null ? wp.x : x), true);
		fY = new TextField("Y", String.valueOf(wp != null ? wp.y : y), true);
		fZ = new TextField("Z", String.valueOf(wp != null ? wp.z : z), true);
		fName.focused = true;
		editColor = wp != null ? wp.color : WaypointManager.COLORS[Borealis.instance.waypoints.all().size() % WaypointManager.COLORS.length];
		editVisible = wp == null || wp.visible;
		editBeam = wp == null || wp.beam;
	}

	private void drawEditor() {
		drawHeader(creating ? "New waypoint" : "Edit waypoint", creating ? "Starts at your position" : editing.name);
		float x = px + PAD, y = py + HEAD + 18, w = W - PAD * 2;
		fName.setBounds(x, y, w);
		fName.draw(vmx, vmy);
		y += 32;
		float third = (w - 12) / 3;
		fX.setBounds(x, y, third);
		fY.setBounds(x + third + 6, y, third);
		fZ.setBounds(x + (third + 6) * 2, y, third);
		fX.draw(vmx, vmy);
		fY.draw(vmx, vmy);
		fZ.draw(vmx, vmy);
		y += 26;

		Render2D.textScaled("Colour", x + 1, y, 0.72F, Theme.TEXT_DIM);
		y += 9;
		for (int i = 0; i < WaypointManager.COLORS.length; i++) {
			float cx = x + 9 + i * 22, cy = y + 9;
			if (WaypointManager.COLORS[i] == editColor) Render2D.circle(cx, cy, 9, 0xFFFFFFFF);
			Render2D.circle(cx, cy, 7, WaypointManager.COLORS[i]);
		}
		y += 26;
		toggle(x, y, "Show in world", editVisible, "vis");
		toggle(x + 150, y, "Beacon beam", editBeam, "beam");

		float by = py + H - 30;
		pill(x, by, 104, "Use my position", false, "here");
		if (!creating) pill(x + 110, by, 70, "Delete", false, "edel");
		pill(px + W - PAD - 80, by, 80, "Save", true, "save");
		pill(px + W - PAD - 80 - 6 - 70, by, 70, "Cancel", false, "cancel");
	}

	private void toggle(float x, float y, String label, boolean on, String id) {
		float t = anim(id, 0.25F).update(on ? 1 : 0);
		Render2D.roundedRect(x, y, 24, 13, 6.5F, Render2D.lerpColor(Theme.SWITCH_OFF, Theme.accent(), t));
		Render2D.circle(x + 6.5F + 11 * t, y + 6.5F, 5, 0xFFFFFFFF);
		Render2D.text(label, x + 30, y + 2, Theme.TEXT);
	}

	private void pill(float x, float y, float w, String label, boolean primary, Object id) {
		boolean hover = inside(vmx, vmy, x, y, w, 18);
		float h = anim(id, 0.25F).update(hover ? 1 : 0);
		int accent = Theme.accent();
		int bg = primary ? Render2D.lerpColor(Render2D.lerpColor(accent, 0xFF000000, 0.15F), accent, h)
				: Render2D.lerpColor(Theme.CARD, Theme.CARD_HOVER, h);
		Render2D.roundedRect(x, y, w, 18, 6, primary ? bg : Render2D.lerpColor(Theme.BORDER, accent, h));
		Render2D.roundedRect(x + 1, y + 1, w - 2, 16, 5, bg);
		float lw = Render2D.widthF(label) * 0.85F;
		Render2D.textScaled(label, x + w / 2 - lw / 2, y + 5, 0.85F, 0xFFFFFFFF);
	}

	private void save() {
		String name = fName.text.trim().isEmpty() ? "Waypoint" : fName.text.trim();
		int x = fX.intValue(0), y = fY.intValue(64), z = fZ.intValue(0);
		if (creating) {
			Waypoint w = new Waypoint(name, x, y, z, mc.player != null ? mc.player.dimension : 0);
			w.color = editColor;
			w.visible = editVisible;
			w.beam = editBeam;
			wm().add(w);
		} else {
			editing.name = name;
			editing.x = x;
			editing.y = y;
			editing.z = z;
			editing.color = editColor;
			editing.visible = editVisible;
			editing.beam = editBeam;
		}
		closeEditor();
	}

	private void closeEditor() {
		editing = null;
		creating = false;
	}

	// ==========================================================================
	// input
	// ==========================================================================

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		int mx = (int) (mouseX / scale), my = (int) (mouseY / scale);
		if (editing != null || creating) {
			clickEditor(mx, my);
			return;
		}
		if (inside(mx, my, px + W - PAD - 82, py + 11, 82, 18)) {
			startEdit(null);
			return;
		}
		if (inside(mx, my, px + W - PAD - 82 - 6 - 96, py + 11, 96, 18)) {
			allDimensions = !allDimensions;
			return;
		}
		float top = py + HEAD + 6, bottom = py + H - 22;
		if (my < top || my > bottom) return;
		float y = top - scroll.get(), x = px + PAD, w = W - PAD * 2;
		for (Waypoint wp : shown()) {
			if (inside(mx, my, x, y, w, ROW)) {
				if (inside(mx, my, x + 5, y + 5, 16, 16)) { // colour dot cycles colours
					wp.color = nextColor(wp.color);
				} else if (inside(mx, my, x + w - 60, y + 5, 16, 16)) {
					wp.visible = !wp.visible;
				} else if (inside(mx, my, x + w - 40, y + 5, 16, 16)) {
					startEdit(wp);
				} else if (inside(mx, my, x + w - 20, y + 5, 16, 16)) {
					if (confirmDelete == wp) {
						wm().remove(wp);
						confirmDelete = null;
					} else {
						confirmDelete = wp; // second click deletes
					}
					return;
				} else {
					startEdit(wp);
				}
				confirmDelete = null;
				return;
			}
			y += ROW + GAP;
		}
	}

	private void clickEditor(int mx, int my) {
		TextField[] fields = { fName, fX, fY, fZ };
		for (TextField f : fields) f.focused = f.inside(mx, my);
		float x = px + PAD, y = py + HEAD + 18 + 32 + 26 + 9;
		for (int i = 0; i < WaypointManager.COLORS.length; i++) {
			if (inside(mx, my, x + 9 + i * 22 - 8, y + 1, 16, 16)) editColor = WaypointManager.COLORS[i];
		}
		y += 26;
		if (inside(mx, my, x, y, 140, 14)) editVisible = !editVisible;
		if (inside(mx, my, x + 150, y, 140, 14)) editBeam = !editBeam;

		float by = py + H - 30;
		if (inside(mx, my, x, by, 104, 18) && mc.player != null) {
			fX.text = String.valueOf((int) Math.floor(mc.player.posX));
			fY.text = String.valueOf((int) Math.floor(mc.player.posY));
			fZ.text = String.valueOf((int) Math.floor(mc.player.posZ));
		} else if (!creating && inside(mx, my, x + 110, by, 70, 18)) {
			wm().remove(editing);
			closeEditor();
		} else if (inside(mx, my, px + W - PAD - 80, by, 80, 18)) {
			save();
		} else if (inside(mx, my, px + W - PAD - 80 - 6 - 70, by, 70, 18)) {
			closeEditor();
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) scrollTarget += wheel > 0 ? -(ROW + GAP) : (ROW + GAP);
	}

	@Override
	protected void keyTyped(char c, int key) throws IOException {
		if (editing != null || creating) {
			if (key == KEY_ESCAPE) {
				closeEditor();
				return;
			}
			if (key == KEY_RETURN) {
				save();
				return;
			}
			TextField[] fields = { fName, fX, fY, fZ };
			if (key == KEY_TAB) {
				int cur = 0;
				for (int i = 0; i < fields.length; i++) if (fields[i].focused) cur = i;
				for (TextField f : fields) f.focused = false;
				fields[(cur + 1) % fields.length].focused = true;
				return;
			}
			for (TextField f : fields) f.keyTyped(c, key);
			return;
		}
		if (key == KEY_ESCAPE || key == Borealis.waypointKey()) {
			mc.displayGuiScreen(null);
		}
	}

	// ==========================================================================

	private static int nextColor(int c) {
		for (int i = 0; i < WaypointManager.COLORS.length; i++) {
			if (WaypointManager.COLORS[i] == c) return WaypointManager.COLORS[(i + 1) % WaypointManager.COLORS.length];
		}
		return WaypointManager.COLORS[0];
	}

	static String dimName(int d) {
		return d == -1 ? "Nether" : d == 1 ? "End" : "Overworld";
	}

	private static String dimShort(int d) {
		return d == -1 ? "NETHER" : d == 1 ? "END" : "OVERWORLD";
	}

	private static int dimColor(int d) {
		return d == -1 ? 0xFF9F1239 : d == 1 ? 0xFF6D28D9 : 0xFF15803D;
	}

	private Anim anim(Object key, float speed) {
		Anim a = anims.get(key);
		if (a == null) {
			a = new Anim(0, speed);
			anims.put(key, a);
		}
		return a;
	}

	private static boolean inside(float mx, float my, float x, float y, float w, float h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}
}
