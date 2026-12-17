package borealis.client.module.render;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.module.misc.StreamerMode;
import borealis.client.settings.Setting;
import borealis.client.ui.Anim;
import borealis.client.ui.Icons;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.InvUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WaypointManager.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.MathHelper;

/**
 * The in-game HUD, made of movable elements. Each element has its own toggle;
 * "Edit layout" opens a drag-and-drop editor, and positions are saved as
 * fractions of the screen so they survive window resizes.
 */
public class HUD extends Module {

	public static HUD INSTANCE;

	// element toggles (the first five keep their old names so saved settings still apply)
	private final Setting watermark = addCheck("Watermark", true);
	private final Setting arrayList = addCheck("Module list", true);
	private final Setting coords = addCheck("Coords", true);
	private final Setting fps = addCheck("FPS", true);
	private final Setting rainbow = addCheck("Rainbow", false);
	private final Setting keystrokes = addCheck("Keystrokes", false);
	private final Setting armor = addCheck("Armor", true);
	private final Setting potions = addCheck("Potions", true);
	private final Setting compass = addCheck("Compass", true);
	private final Setting info = addCheck("Ping / speed / clock", false);
	private final Setting targetHud = addCheck("Target HUD", true);
	private final Setting combatStats = addCheck("Combo / reach / CPS", false);
	private final Setting cpsCounter = addCheck("CPS counter", true);
	private final Setting cpsRight = addCheck("CPS: show right click too", true);
	private final Setting comboCounter = addCheck("Combo counter", true);
	private final Setting comboReset = addSlider("Combo ends after (seconds)", 3, 1, 6, true);
	private final Setting hitMarker = addCheck("Hit marker", true);
	private final Setting minimap = addCheck("Minimap", true);
	private final Setting mapSize = addSlider("Minimap size", 84, 50, 160, true);
	private final Setting mapRange = addSlider("Minimap range", 40, 12, 64, true);
	private final Setting earnings = addCheck("Money / shards per hour", true);
	private final Setting resetEarnings = addCheck("Reset earnings", false);
	private final Setting statusLine = addCheck("Sprint / sneak status", true);
	private final Setting serverStats = addCheck("TPS / session time", true);
	private final Setting kdStats = addCheck("Kills / deaths", false);
	private final Setting resetKd = addCheck("Reset kills / deaths", false);
	private final Setting cooldowns = addCheck("Item cooldowns", true);
	private final Setting targetItems = addCheck("Target armour & items", true);
	private final Setting duraWarn = addCheck("Low durability warning", true);
	private final Setting duraAt = addSlider("Warn at % durability", 10, 3, 40, true);
	private final Setting duraSound = addCheck("Warning sound", true);
	// module list look
	private final Setting listSort = addMode("List sort", "Length", "Length", "Name");
	private final Setting listInfo = addCheck("List info text", true);
	private final Setting listBackground = addCheck("List background", true);
	private final Setting listColor = addMode("List colour", "Accent", "Accent", "Rainbow", "Category", "White", "Custom");
	private final Setting customListColor = addColor("Custom colour", 0x8B5CF6);
	// general
	private final Setting hudStyle = addMode("HUD style", "Glass", "Glass", "Solid", "Outline", "Clear");
	private final Setting pingGraph = addCheck("Ping graph", false);
	private final Setting scale = addSlider("HUD scale", 1.0, 0.6, 1.6, false);
	private final Setting editLayout = addCheck("Edit layout", false);

	private static final float LINE_H = 11;

	/** One movable HUD piece. */
	/** A HUD box in the chosen style: Glass (see-through), Solid, Outline (accent edge) or Clear (no box). */
	void box(float x, float y, float w, float h, float r, float a) {
		String st = hudStyle.getValString();
		if (st.equals("Clear")) return;
		if (st.equals("Solid")) { Render2D.roundedRect(x, y, w, h, r, Render2D.alpha(Theme.PANEL, Math.min(1F, a + 0.14F))); return; }
		if (st.equals("Outline")) {
			// accent edge around a solid dark box (the inside covers the accent, so only the edge shows)
			Render2D.roundedOutline(x, y, w, h, r, 1F, Render2D.alpha(Theme.accent(), Math.min(1F, a + 0.1F)), 0xFF000000 | (Theme.PANEL & 0xFFFFFF));
			return;
		}
		Render2D.roundedRect(x, y, w, h, r, Render2D.alpha(Theme.PANEL, a));
	}

	private final int[] pings = new int[60];
	private int pingCount, pingAt;
	private long lastPingSample;

	public abstract class Element {
		public final String id, title;
		final Setting toggle;
		final float defX, defY, alignX; // default anchor (screen fraction) and which edge it anchors
		public float x, y, w, h; // last drawn bounds, in scaled HUD pixels
		Float fx, fy;

		Element(String id, String title, Setting toggle, float defX, float defY, float alignX) {
			this.id = id;
			this.title = title;
			this.toggle = toggle;
			this.defX = defX;
			this.defY = defY;
			this.alignX = alignX;
		}

		public boolean enabled() {
			return toggle.getValBoolean();
		}

		public void toggleSetting() {
			toggle.setValBoolean(!toggle.getValBoolean());
		}

		/** Right-aligned content when the element sits on the right half of the screen. */
		boolean rightSide(float sw) {
			return x + w / 2 > sw / 2;
		}

		abstract void measure(float sw);

		abstract void draw(float sw);

		void place(float sw, float sh) {
			measure(sw);
			if (fx == null) {
				x = defX * sw - alignX * w;
				y = defY * sh;
			} else {
				x = fx * sw;
				y = fy * sh;
			}
			x = Math.max(0, Math.min(sw - w, x));
			y = Math.max(0, Math.min(sh - h, y));
			// keep clear of boss bars (raids, the wither, the dragon) at the top middle of the screen
			int boss = net.minecraft.client.Minecraft.getMinecraft().ingameGUI == null ? 0
					: net.minecraft.client.Minecraft.getMinecraft().ingameGUI.getBossOverlay().bpHeight();
			if (boss > 0 && y < boss && x < sw / 2 + 92 && x + w > sw / 2 - 92) y = Math.min(sh - h, boss);
		}

		public void moveTo(float nx, float ny, float sw, float sh) {
			fx = Math.max(0, Math.min(1, nx / sw));
			fy = Math.max(0, Math.min(1, ny / sh));
			Borealis.instance.extra.put("hud.pos." + id, fx + "," + fy);
		}

		public void reset() {
			fx = fy = null;
			Borealis.instance.extra.remove("hud.pos." + id);
		}
	}

	public final List<Element> elements = new ArrayList<Element>();
	private final Map<Module, Anim> slide = new HashMap<Module, Anim>();
	private final List<Long> leftClicks = new ArrayList<Long>(), rightClicks = new ArrayList<Long>();
	private boolean lastLeft, lastRight;

	// combat tracking for the target HUD, combo counter and hit marker
	private EntityLivingBase lastTarget;
	private long lastHitTime, markerTime;
	private int combo, lastHurtTime;
	/** Combo counter: hits that really landed (the target flinched) without you getting hit back. */
	private int hitCombo, bestCombo, lostCombo, targetHurtLast, peakCps;
	private long comboHitAt, comboLostAt, attackAt;
	private EntityLivingBase comboTarget;
	private float lastReach;
	private boolean markerCrit, editingNow;
	private final Anim targetHealth = new Anim(1, 0.18F), targetFade = new Anim(0, 0.2F);
	private EntityLivingBase shownTarget;

	// Eaglercraft's own FPS/coords overlay duplicates ours and overlapped the watermark
	private boolean hidVanillaHud, oldHudFps, oldHudCoords;

	public HUD() {
		super("HUD", "Movable HUD: watermark, modules, coords, keystrokes, armour...", Category.RENDER);
		this.visible = false;
		INSTANCE = this;
		buildElements();
		setToggled(true);
	}

	private Minecraft mcx() {
		return mc;
	}

	// ==========================================================================
	// lifecycle
	// ==========================================================================

	@Override
	public void onConfigLoaded() {
		for (Element e : elements) {
			String v = Borealis.instance.extra.get("hud.pos." + e.id);
			if (v == null) continue;
			try {
				String[] p = v.split(",");
				e.fx = Float.parseFloat(p[0]);
				e.fy = Float.parseFloat(p[1]);
			} catch (RuntimeException ignored) {
			}
		}
	}

	@Override
	public void onAttack(Entity t) {
		if (!(t instanceof EntityLivingBase) || mc.player == null) return;
		long now = System.currentTimeMillis();
		combo = t == lastTarget && now - lastHitTime < 4000 ? combo + 1 : 1;
		lastTarget = (EntityLivingBase) t;
		lastHitTime = now;
		attackAt = now;
		if (comboTarget != t) { // a new target starts a new combo
			endCombo();
			comboTarget = (EntityLivingBase) t;
			targetHurtLast = comboTarget.hurtTime;
		}
		lastReach = (float) eyeDistance(t);
		markerTime = now;
		markerCrit = !mc.player.onGround && mc.player.fallDistance > 0 && mc.player.motionY < 0 && !mc.player.isInWater();
	}

	/** A hit counts when the target flinches (its hurt time jumps) shortly after you swung at it. */
	private void tickCombo() {
		long now = System.currentTimeMillis();
		EntityLivingBase t = comboTarget;
		if (t != null) {
			if (!t.isEntityAlive() || t.world != mc.world) {
				endCombo();
				comboTarget = null;
			} else {
				if (t.hurtTime > targetHurtLast && now - attackAt < 600) {
					hitCombo++;
					comboHitAt = now;
					if (hitCombo > bestCombo) bestCombo = hitCombo;
				}
				targetHurtLast = t.hurtTime;
			}
		}
		if (hitCombo > 0 && now - comboHitAt > comboReset.getValDouble() * 1000) endCombo();
	}

	private void endCombo() {
		if (hitCombo >= 2) {
			lostCombo = hitCombo;
			comboLostAt = System.currentTimeMillis();
		}
		hitCombo = 0;
	}

	private double eyeDistance(Entity e) {
		double ex = mc.player.posX, ey = mc.player.posY + mc.player.getEyeHeight(), ez = mc.player.posZ;
		net.minecraft.util.math.AxisAlignedBB b = e.getEntityBoundingBox();
		double dx = ex - MathHelper.clamp(ex, b.minX, b.maxX);
		double dy = ey - MathHelper.clamp(ey, b.minY, b.maxY);
		double dz = ez - MathHelper.clamp(ez, b.minZ, b.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Who the target HUD shows: whoever you are hitting, or the mob/player under your crosshair. */
	private EntityLivingBase currentTarget() {
		if (mc.player == null || mc.world == null) return null;
		long now = System.currentTimeMillis();
		if (lastTarget != null && (lastTarget.world != mc.world || !lastTarget.isEntityAlive())) lastTarget = null;
		if (lastTarget != null && now - lastHitTime < 5000 && mc.player.getDistanceToEntity(lastTarget) < 16) return lastTarget;
		if (mc.pointedEntity instanceof EntityLivingBase && mc.pointedEntity.isEntityAlive()) return (EntityLivingBase) mc.pointedEntity;
		return null;
	}

	@Override
	public void onUpdate() {
		if (mc.player != null && minimap.getValBoolean()) borealis.client.ui.Minimap.tick((int) mapRange.getValDouble());
		if (resetEarnings.getValBoolean()) {
			resetEarnings.setValBoolean(false);
			startMoney = startShards = -1;
		}
		if (mc.player != null && earnings.getValBoolean() && ++readTimer >= 20) {
			readTimer = 0;
			readBalances();
		}
		if (mc.player != null) { // getting hit breaks your combo
			if (mc.player.hurtTime > lastHurtTime) {
				combo = 0;
				endCombo();
			}
			lastHurtTime = mc.player.hurtTime;
		}
		tickCombo();
		if (resetKd.getValBoolean()) {
			resetKd.setValBoolean(false);
			borealis.client.util.ServerStats.reset();
		}
		if (mc.player != null && duraWarn.getValBoolean()) checkDurability();
		if (editLayout.getValBoolean() && mc.player == null) editLayout.setValBoolean(false); // needs a world
		if (editLayout.getValBoolean()) { // works as a button in the ClickGUI
			editLayout.setValBoolean(false);
			mc.displayGuiScreen(null);
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiHudEditor();
		}
		if (mc.gameSettings == null || hidVanillaHud) return;
		oldHudFps = mc.gameSettings.hudFps;
		oldHudCoords = mc.gameSettings.hudCoords;
		mc.gameSettings.hudFps = false;
		mc.gameSettings.hudCoords = false;
		hidVanillaHud = true;
	}

	/** Items already warned about (by slot), so each one warns once until repaired or swapped. */
	private final Map<Integer, ItemStack> warned = new HashMap<Integer, ItemStack>();
	private long flashAt;
	private String flashText = "";

	private void checkDurability() {
		for (int slot = -2; slot < 4; slot++) {
			ItemStack s = slot == -2 ? mc.player.getHeldItemMainhand() : slot == -1 ? mc.player.getHeldItemOffhand()
					: mc.player.inventory.armorInventory.get(slot);
			if (InvUtil.isEmpty(s) || !s.isItemStackDamageable()) {
				warned.remove(slot);
				continue;
			}
			int left = s.getMaxDamage() - s.getItemDamage();
			boolean low = left * 100.0 / s.getMaxDamage() <= duraAt.getValDouble();
			ItemStack before = warned.get(slot);
			if (!low) {
				warned.remove(slot);
			} else if (before == null || before.getItem() != s.getItem()) {
				warned.put(slot, s);
				String what = slot >= 0 ? new String[] { "Boots", "Leggings", "Chestplate", "Helmet" }[slot] : s.getDisplayName();
				flashText = what + " is almost broken (" + left + " left)";
				flashAt = System.currentTimeMillis();
				borealis.client.ui.Notifications.push("Durability", flashText, false);
				if (duraSound.getValBoolean()) mc.player.playSound(net.minecraft.init.SoundEvents.BLOCK_ANVIL_LAND, 0.5F, 1.6F);
			}
		}
	}

	private void drawDurabilityFlash() {
		long age = System.currentTimeMillis() - flashAt;
		if (age > 1600) return;
		ScaledResolution sr = new ScaledResolution(mc);
		float a = (float) Math.sin(Math.min(1, age / 1600.0) * Math.PI) * 0.55F;
		int c = Render2D.alpha(0xFFEF4444, a);
		float w = sr.getScaledWidth(), h = sr.getScaledHeight(), e = 18;
		Render2D.gradient(0, 0, w, e, c, 0);
		Render2D.gradient(0, h - e, w, e, 0, c);
		Render2D.gradientH(0, 0, e, h, c, 0);
		Render2D.gradientH(w - e, 0, e, h, 0, c);
		float tw = Render2D.widthF(flashText) + 14;
		Render2D.roundedRect(w / 2 - tw / 2, h * 0.28F, tw, 15, 5, Render2D.alpha(0xFF7F1D1D, Math.min(1, a * 1.8F)));
		Render2D.text(flashText, w / 2 - tw / 2 + 7, h * 0.28F + 3.5F, Render2D.alpha(0xFFFFFFFF, Math.min(1, a * 1.8F)));
	}

	@Override
	public void onDisable() {
		if (!hidVanillaHud || mc.gameSettings == null) return;
		mc.gameSettings.hudFps = oldHudFps;
		mc.gameSettings.hudCoords = oldHudCoords;
		hidVanillaHud = false;
	}

	public float hudScale() {
		return (float) scale.getValDouble();
	}

	@Override
	public void onRender2D() {
		if (mc.player == null || mc.gameSettings.showDebugInfo) return;
		if (mc.currentScreen instanceof borealis.client.ui.GuiHudEditor) return; // the editor draws us
		trackClicks();
		renderAll(false);
		drawHitMarker();
		if (duraWarn.getValBoolean()) drawDurabilityFlash();
		if (mc.currentScreen instanceof GuiChat) chatDrag();
		else chatDragging = null;
	}

	// ---- drag elements around while chat is open (no need to open the editor) ----------

	private Element chatDragging;
	private float chatOffX, chatOffY;
	private boolean chatMouseWasDown;

	private void chatDrag() {
		ScaledResolution sr = new ScaledResolution(mc);
		float s = hudScale();
		float sw = sr.getScaledWidth() / s, sh = sr.getScaledHeight() / s;
		float mx = net.lax1dude.eaglercraft.Mouse.getX() * sr.getScaledWidth() / (float) mc.displayWidth / s;
		float my = (sr.getScaledHeight() - net.lax1dude.eaglercraft.Mouse.getY() * sr.getScaledHeight() / (float) mc.displayHeight - 1) / s;
		boolean down = net.lax1dude.eaglercraft.Mouse.isButtonDown(0);

		Element hover = null;
		for (int i = elements.size() - 1; i >= 0; i--) {
			Element e = elements.get(i);
			if (e.enabled() && mx >= e.x && mx <= e.x + e.w && my >= e.y && my <= e.y + e.h) {
				hover = e;
				break;
			}
		}
		if (down && !chatMouseWasDown && hover != null) {
			chatDragging = hover;
			chatOffX = mx - hover.x;
			chatOffY = my - hover.y;
		}
		if (!down) chatDragging = null;
		chatMouseWasDown = down;
		if (chatDragging != null) {
			float nx = Math.max(0, Math.min(sw - chatDragging.w, mx - chatOffX));
			float ny = Math.max(0, Math.min(sh - chatDragging.h, my - chatOffY));
			if (Math.abs(nx + chatDragging.w / 2 - sw / 2) < 4) nx = sw / 2 - chatDragging.w / 2; // snap to centre
			chatDragging.moveTo(nx, ny, sw, sh);
		}

		GlStateManager.pushMatrix();
		GlStateManager.scale(s, s, 1);
		Element show = chatDragging != null ? chatDragging : hover;
		if (show != null) {
			int c = chatDragging != null ? Theme.accent() : 0xAAFFFFFF;
			float x = show.x - 2, y = show.y - 2, w = show.w + 4, h = show.h + 4;
			Render2D.rect(x, y, w, 1, c);
			Render2D.rect(x, y + h - 1, w, 1, c);
			Render2D.rect(x, y, 1, h, c);
			Render2D.rect(x + w - 1, y, 1, h, c);
			float tw = Render2D.widthF(show.title) * 0.7F + 6;
			float ty = y > 12 ? y - 11 : y + h + 1;
			Render2D.roundedRect(x, ty, tw, 10, 3, Theme.accent());
			Render2D.textScaled(show.title, x + 3, ty + 2, 0.7F, 0xFFFFFFFF);
		}
		GlStateManager.popMatrix();
		String hint = "Drag HUD elements to move them  |  .hud for more";
		Render2D.textScaled(hint, sr.getScaledWidth() / 2.0F - Render2D.widthF(hint) * 0.35F, 24, 0.7F, 0xBBFFFFFF);
	}

	private void drawHitMarker() {
		if (!hitMarker.getValBoolean() || mc.gameSettings.thirdPersonView != 0) return;
		long age = System.currentTimeMillis() - markerTime;
		if (age > 350) return;
		float a = 1 - age / 350.0F;
		ScaledResolution sr = new ScaledResolution(mc);
		float cx = sr.getScaledWidth() / 2.0F, cy = sr.getScaledHeight() / 2.0F;
		int c = Render2D.alpha(markerCrit ? 0xFFFFC94D : 0xFFFFFFFF, a);
		float in = 3.5F + (1 - a) * 1.5F, out = in + 4;
		for (int i = 0; i < 4; i++) {
			float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1;
			Render2D.line(cx + sx * in, cy + sy * in, cx + sx * out, cy + sy * out, 1.4F, c);
		}
		if (markerCrit) Icons.spark(cx + 11, cy - 11, 7 * a + 2, c);
	}

	/** Draws every enabled element; the editor calls this too. */
	public void renderAll(boolean editing) {
		ScaledResolution sr = new ScaledResolution(mc);
		float s = hudScale();
		float sw = sr.getScaledWidth() / s, sh = sr.getScaledHeight() / s;
		GlStateManager.pushMatrix();
		GlStateManager.scale(s, s, 1);
		editingNow = editing;
		for (Element e : elements) {
			if (!e.enabled() && !editing) continue;
			e.place(sw, sh);
			if (!e.enabled()) continue;
			e.draw(sw);
		}
		GlStateManager.popMatrix();
	}

	private void trackClicks() {
		long now = System.currentTimeMillis();
		boolean l = mc.gameSettings.keyBindAttack.isKeyDown(), r = mc.gameSettings.keyBindUseItem.isKeyDown();
		if (l && !lastLeft) leftClicks.add(now);
		if (r && !lastRight) rightClicks.add(now);
		lastLeft = l;
		lastRight = r;
		while (!leftClicks.isEmpty() && now - leftClicks.get(0) > 1000) leftClicks.remove(0);
		while (!rightClicks.isEmpty() && now - rightClicks.get(0) > 1000) rightClicks.remove(0);
		if (leftClicks.size() > peakCps) peakCps = leftClicks.size();
	}

	private int color(int index) {
		if (rainbow.getValBoolean()) return RenderUtil.rainbow(index * 150L);
		return Theme.accent(index * 150L);
	}

	private static String dir(float yaw) {
		String[] d = { "South", "South-West", "West", "North-West", "North", "North-East", "East", "South-East" };
		int i = MathHelper.floor((MathHelper.wrapDegrees(yaw) + 180 + 22.5F) / 45.0F) & 7;
		return d[(i + 4) & 7];
	}

	// ==========================================================================
	// elements
	// ==========================================================================

	private void buildElements() {
		elements.add(new Element("watermark", "Watermark", watermark, 0.01F, 0.015F, 0) {
			String extra() {
				return fps.getValBoolean() ? Minecraft.getDebugFPS() + " fps" : Borealis.VERSION;
			}

			void measure(float sw) {
				w = 20 + Render2D.widthF(Borealis.NAME) + 9 + Render2D.widthF(extra()) + 8;
				h = 16;
			}

			void draw(float sw) {
				Render2D.shadow(x, y, w, h, 5, 45);
				box(x, y, w, h, 5, 0.88F);
				if (rainbow.getValBoolean()) Render2D.roundedRect(x + 3, y + 3, 10, 10, 3, color(0));
				else Render2D.accentRect(x + 3, y + 3, 10, 10, 3);
				Render2D.textShadow(Borealis.NAME, x + 17, y + 4, 0xFFFFFFFF);
				float dx = x + 17 + Render2D.widthF(Borealis.NAME) + 4;
				Render2D.rect(dx, y + 4, 1, 8, Theme.BORDER);
				Render2D.text(extra(), dx + 5, y + 4, Theme.TEXT_DIM);
			}
		});

		elements.add(new Element("modules", "Module list", arrayList, 0.99F, 0.015F, 1) {
			List<Module> mods = new ArrayList<Module>();

			String label(Module m) {
				String i = listInfo.getValBoolean() ? m.getInfo() : null;
				return i == null ? m.getName() : m.getName() + "  " + i;
			}

			void measure(float sw) {
				mods.clear();
				for (Module m : Borealis.instance.moduleManager.getModuleList()) {
					Anim a = slide.get(m);
					if (a == null) {
						a = new Anim(0, 0.2F);
						slide.put(m, a);
					}
					if (a.update(m.isToggled() && m.visible ? 1 : 0) > 0.01F) mods.add(m);
				}
				if (listSort.getValString().equals("Name")) {
					Collections.sort(mods, new Comparator<Module>() {
						public int compare(Module a, Module b) {
							return a.getName().compareToIgnoreCase(b.getName());
						}
					});
				} else {
					Collections.sort(mods, new Comparator<Module>() {
						public int compare(Module a, Module b) {
							return Float.compare(Render2D.widthF(label(b)), Render2D.widthF(label(a)));
						}
					});
				}
				float maxW = 40, hh = 0;
				for (Module m : mods) {
					maxW = Math.max(maxW, Render2D.widthF(label(m)) + 9);
					hh += (LINE_H + 1) * slide.get(m).get();
				}
				w = maxW;
				h = Math.max(LINE_H, hh);
			}

			int lineColor(Module m, int i) {
				String mode = listColor.getValString();
				if (mode.equals("Custom")) return customListColor.color(i * 150L);
				if (mode.equals("Rainbow")) return RenderUtil.rainbow(i * 150L);
				if (mode.equals("White")) return 0xFFFFFFFF;
				if (mode.equals("Category")) return Icons.tileColors(m.getCategory())[0];
				return color(i);
			}

			void draw(float sw) {
				boolean right = rightSide(sw);
				float yy = y;
				for (int i = 0; i < mods.size(); i++) {
					Module m = mods.get(i);
					float t = slide.get(m).get();
					String name = m.getName(), inf = listInfo.getValBoolean() ? m.getInfo() : null;
					float lw = Render2D.widthF(label(m)) + 9;
					float lx = right ? x + w - lw + (lw + 8) * (1 - Anim.easeOut(t)) : x - (lw + 8) * (1 - Anim.easeOut(t));
					int c = lineColor(m, i);
					if (listBackground.getValBoolean()) box(lx, yy, lw, LINE_H, 3, 0.78F * t);
					Render2D.roundedRect(right ? lx + lw - 2 : lx, yy + 2, 2, LINE_H - 4, 1, Render2D.alpha(c, t));
					float tx = lx + (right ? 3.5F : 5.5F);
					Render2D.textShadow(name, tx, yy + 2, Render2D.alpha(c, Math.max(0.05F, t)));
					if (inf != null) Render2D.text(inf, tx + Render2D.widthF(name) + 4, yy + 2, Render2D.alpha(Theme.TEXT_DIM, Math.max(0.05F, t)));
					yy += (LINE_H + 1) * t;
				}
			}
		});

		elements.add(new Element("coords", "Coordinates", coords, 0.01F, 0.9F, 0) {
			String main, other, facing;

			void measure(float sw) {
				main = HString.format("%.0f, %.0f, %.0f", mcx().player.posX, mcx().player.posY, mcx().player.posZ);
				other = mcx().player.dimension == -1 ? HString.format("Overworld %.0f, %.0f", mcx().player.posX * 8, mcx().player.posZ * 8)
						: mcx().player.dimension == 0 ? HString.format("Nether %.0f, %.0f", mcx().player.posX / 8, mcx().player.posZ / 8) : null;
				facing = dir(mcx().player.rotationYaw);
				w = 30 + Render2D.widthF(main) + 8 + Render2D.widthF(facing) + 8;
				if (other != null) w = Math.max(w, Render2D.widthF(other) * 0.75F + 34);
				h = other != null ? 25 : 16;
			}

			void draw(float sw) {
				StreamerMode sm = StreamerMode.active;
				if (sm != null && sm.hidesCoords()) return;
				if (mcx().currentScreen instanceof GuiChat && y > 200) return; // don't sit on top of chat
				box(x, y, w, h, 5, 0.88F);
				Render2D.roundedRect(x + 3, y + 3, 22, 10, 3, Render2D.alpha(color(0), 0.25F));
				Render2D.textScaled("XYZ", x + 7, y + 5.5F, 0.75F, color(0));
				Render2D.text(main, x + 29, y + 4, Theme.TEXT);
				Render2D.text(facing, x + 29 + Render2D.widthF(main) + 8, y + 4, Theme.TEXT_DIM);
				if (other != null) Render2D.textScaled(other, x + 29, y + 15.5F, 0.75F, Theme.TEXT_FAINT);
			}
		});

		elements.add(new Element("keystrokes", "Keystrokes", keystrokes, 0.01F, 0.42F, 0) {
			void measure(float sw) {
				w = 3 * 20 + 2 * 2;
				h = 20 * 3 + 12 + 2 * 3;
			}

			void key(float kx, float ky, float kw, float kh, String label, boolean down, String sub) {
				float t = keyAnim(label).update(down ? 1 : 0);
				Render2D.roundedRect(kx, ky, kw, kh, 4, Render2D.lerpColor(Render2D.alpha(Theme.PANEL, 0.8F), Theme.accent(), t));
				float lw = Render2D.widthF(label);
				Render2D.text(label, kx + kw / 2 - lw / 2, ky + kh / 2 - (sub != null ? 6.5F : 4.5F), down ? 0xFFFFFFFF : Theme.TEXT);
				if (sub != null) {
					float sw2 = Render2D.widthF(sub) * 0.65F;
					Render2D.textScaled(sub, kx + kw / 2 - sw2 / 2, ky + kh / 2 + 3, 0.65F, down ? 0xFFFFFFFF : Theme.TEXT_DIM);
				}
			}

			void draw(float sw) {
				float k = 20, g = 2;
				key(x + k + g, y, k, k, "W", mcx().gameSettings.keyBindForward.isKeyDown(), null);
				key(x, y + k + g, k, k, "A", mcx().gameSettings.keyBindLeft.isKeyDown(), null);
				key(x + k + g, y + k + g, k, k, "S", mcx().gameSettings.keyBindBack.isKeyDown(), null);
				key(x + 2 * (k + g), y + k + g, k, k, "D", mcx().gameSettings.keyBindRight.isKeyDown(), null);
				float bw = (w - g) / 2;
				key(x, y + 2 * (k + g), bw, k, "LMB", mcx().gameSettings.keyBindAttack.isKeyDown(), leftClicks.size() + " CPS");
				key(x + bw + g, y + 2 * (k + g), bw, k, "RMB", mcx().gameSettings.keyBindUseItem.isKeyDown(), rightClicks.size() + " CPS");
				key(x, y + 3 * (k + g), w, 12, "______", mcx().gameSettings.keyBindJump.isKeyDown(), null);
			}
		});

		elements.add(new Element("armor", "Armour", armor, 0.5F, 0.80F, -0.6F) {
			List<ItemStack> items = new ArrayList<ItemStack>();

			void measure(float sw) {
				items.clear();
				for (int i = 3; i >= 0; i--) {
					ItemStack s = mcx().player.inventory.armorInventory.get(i);
					if (!InvUtil.isEmpty(s)) items.add(s);
				}
				ItemStack held = mcx().player.getHeldItemMainhand();
				if (!InvUtil.isEmpty(held) && held.isItemStackDamageable()) items.add(held);
				w = 40;
				h = Math.max(16, items.size() * 17);
			}

			void draw(float sw) {
				boolean right = rightSide(sw);
				float yy = y;
				for (ItemStack s : items) {
					float ix = right ? x + w - 16 : x;
					RenderHelper.enableGUIStandardItemLighting();
					mcx().getRenderItem().renderItemAndEffectIntoGUI(s, (int) ix, (int) yy);
					RenderHelper.disableStandardItemLighting();
					if (s.isItemStackDamageable()) {
						int left = s.getMaxDamage() - s.getItemDamage();
						float frac = left / (float) Math.max(1, s.getMaxDamage());
						int c = Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, frac);
						String t = String.valueOf(left);
						float tw = Render2D.widthF(t) * 0.8F;
						Render2D.textScaled(t, right ? ix - tw - 3 : ix + 19, yy + 4, 0.8F, c);
					}
					yy += 17;
				}
			}
		});

		elements.add(new Element("potions", "Potion effects", potions, 0.99F, 0.45F, 1) {
			List<PotionEffect> effects = new ArrayList<PotionEffect>();

			void measure(float sw) {
				effects.clear();
				effects.addAll(mcx().player.getActivePotionEffects());
				float mw = 60;
				for (PotionEffect e : effects) mw = Math.max(mw, Render2D.widthF(name(e)) + 14);
				w = mw;
				h = Math.max(12, effects.size() * 21);
			}

			String name(PotionEffect e) {
				String n = I18n.format(e.getEffectName());
				int a = e.getAmplifier();
				return a > 0 ? n + " " + (a + 1) : n;
			}

			void draw(float sw) {
				boolean right = rightSide(sw);
				float yy = y;
				for (PotionEffect e : effects) {
					int c = 0xFF000000 | e.getPotion().getLiquidColor();
					String n = name(e), time = Potion.getPotionDurationString(e, 1.0F);
					box(x, yy, w, 19, 5, 0.82F);
					Render2D.roundedRect(right ? x + w - 3 : x, yy + 3, 3, 13, 1.5F, c);
					float tx = right ? x + w - 7 - Render2D.widthF(n) : x + 7;
					Render2D.text(n, tx, yy + 2, Theme.TEXT);
					float tw = Render2D.widthF(time) * 0.75F;
					Render2D.textScaled(time, right ? x + w - 7 - tw : x + 7, yy + 11.5F, 0.75F, e.getDuration() < 200 ? 0xFFFCA5A5 : Theme.TEXT_DIM);
					yy += 21;
				}
			}
		});

		elements.add(new Element("compass", "Compass", compass, 0.5F, 0.012F, 0.5F) {
			void measure(float sw) {
				w = 180;
				h = 20;
			}

			void draw(float sw) {
				float yaw = mcx().player.rotationYaw;
				box(x, y, w, h - 6, 5, 0.82F);
				float cx = x + w / 2, half = w / 2 - 6;
				String[] names = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };
				for (int i = 0; i < 8; i++) {
					float rel = MathHelper.wrapDegrees(i * 45 - yaw);
					if (Math.abs(rel) > 90) continue;
					float px = cx + rel / 90 * half;
					boolean major = i % 2 == 0;
					String n = names[i];
					float s = major ? 0.85F : 0.65F;
					Render2D.textScaled(n, px - Render2D.widthF(n) * s / 2, y + (major ? 3 : 4), s, n.equals("N") ? 0xFFEF4444 : major ? Theme.TEXT : Theme.TEXT_DIM);
				}
				for (int deg = 0; deg < 360; deg += 15) { // ticks
					float rel = MathHelper.wrapDegrees(deg - yaw);
					if (Math.abs(rel) > 90 || deg % 45 == 0) continue;
					Render2D.rect(cx + rel / 90 * half - 0.4F, y + 10, 0.8F, 2.5F, Theme.TEXT_FAINT);
				}
				// waypoint markers
				for (Waypoint wp : Borealis.instance.waypoints.all()) {
					if (!wp.visible || wp.dimension != mcx().player.dimension) continue;
					double dx = wp.x + 0.5 - mcx().player.posX, dz = wp.z + 0.5 - mcx().player.posZ;
					float ang = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
					float rel = MathHelper.wrapDegrees(ang - yaw);
					float px = cx + Math.max(-90, Math.min(90, rel)) / 90 * half;
					Render2D.quad(px, y + 10, px - 3.5F, y + 14, px, y + 18, px + 3.5F, y + 14, wp.color);
					if (Math.abs(rel) < 8) {
						String d = wp.name + " " + (int) Math.sqrt(dx * dx + dz * dz) + "m";
						float tw = Render2D.widthF(d) * 0.7F;
						box(px - tw / 2 - 3, y + h, tw + 6, 9, 4, 0.85F);
						Render2D.textScaled(d, px - tw / 2, y + h + 2, 0.7F, Theme.TEXT);
					}
				}
				Render2D.rect(cx - 0.5F, y + 1, 1, h - 8, Theme.accent());
			}
		});

		elements.add(new Element("info", "Ping / speed / clock", info, 0.01F, 0.07F, 0) {
			String text;

			void measure(float sw) {
				int ping = 0;
				if (mcx().getConnection() != null) {
					NetworkPlayerInfo pi = mcx().getConnection().getPlayerInfo(mcx().player.getName());
					if (pi != null) ping = pi.getResponseTime();
				}
				double dx = mcx().player.posX - mcx().player.lastTickPosX, dz = mcx().player.posZ - mcx().player.lastTickPosZ;
				double bps = Math.sqrt(dx * dx + dz * dz) * 20;
				Calendar c = Calendar.getInstance();
				text = "§7Ping §f" + ping + "ms  §7Speed §f" + HString.format("%.1f", bps) + " b/s  §7"
						+ HString.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
				w = Render2D.widthF(text) + 12;
				h = 14;
			}

			void draw(float sw) {
				box(x, y, w, h, 5, 0.85F);
				Render2D.text(text, x + 6, y + 3, Theme.TEXT);
			}
		});

		elements.add(new Element("pinggraph", "Ping graph", pingGraph, 0.01F, 0.30F, 0) {
			int now, lo, hi, avg;

			void measure(float sw) {
				long t = System.currentTimeMillis();
				if (t - lastPingSample >= 1000) { // one sample a second, the last minute
					lastPingSample = t;
					int ping = 0;
					if (mcx().getConnection() != null) {
						NetworkPlayerInfo pi = mcx().getConnection().getPlayerInfo(mcx().player.getName());
						if (pi != null) ping = pi.getResponseTime();
					}
					pings[pingAt] = ping;
					pingAt = (pingAt + 1) % pings.length;
					if (pingCount < pings.length) pingCount++;
				}
				lo = Integer.MAX_VALUE; hi = 0; long sum = 0;
				for (int i = 0; i < pingCount; i++) { int v = pings[i]; lo = Math.min(lo, v); hi = Math.max(hi, v); sum += v; }
				if (pingCount == 0) lo = 0;
				avg = pingCount == 0 ? 0 : (int) (sum / pingCount);
				now = pingCount == 0 ? 0 : pings[(pingAt + pings.length - 1) % pings.length];
				w = 124;
				h = 44;
			}

			void draw(float sw) {
				box(x, y, w, h, 5, 0.85F);
				int c = now < 80 ? 0xFF22C55E : now < 160 ? 0xFFFACC15 : 0xFFEF4444;
				Render2D.text("§7Ping §f" + now + "ms", x + 6, y + 3, Theme.TEXT);
				Render2D.textScaled("avg " + avg + "  max " + hi, x + w - 6 - Render2D.widthF("avg " + avg + "  max " + hi) * 0.62F, y + 4.5F, 0.62F, Theme.TEXT_DIM);
				float gx = x + 6, gy = y + 15, gw = w - 12, gh = h - 20;
				Render2D.roundedRect(gx, gy, gw, gh, 3, Render2D.alpha(0xFF000000, 0.25F));
				int top = Math.max(100, hi + 20);
				float px = -1, py = -1;
				for (int i = 0; i < pingCount; i++) {
					int v = pings[(pingAt - pingCount + i + pings.length * 2) % pings.length];
					float xx = gx + gw * i / (pings.length - 1F), yy = gy + gh - gh * Math.min(1F, v / (float) top);
					if (px >= 0) Render2D.line(px, py, xx, yy, 1.4F, c);
					px = xx; py = yy;
				}
			}
		});

		elements.add(new Element("target", "Target HUD", targetHud, 0.5F, 0.66F, 0.5F) {
			EntityLivingBase t;

			void measure(float sw) {
				EntityLivingBase cur = currentTarget();
				if (cur == null && editingNow) cur = mcx().player; // preview while moving it
				if (cur != null) {
					if (cur != shownTarget) targetHealth.set(cur.getHealth() / Math.max(1, cur.getMaxHealth()));
					shownTarget = cur;
				}
				targetFade.update(cur != null ? 1 : 0);
				t = shownTarget;
				w = 156;
				h = 46;
				if (t != null && targetItems.getValBoolean() && hasGear(t)) h = 60;
			}

			void draw(float sw) {
				float fade = targetFade.get();
				if (t == null || fade < 0.02F) return;
				float hurt = t.hurtTime / 10.0F;
				int panel = Render2D.lerpColor(Theme.PANEL, 0xFF3A1418, hurt * 0.7F);
				Render2D.shadow(x, y, w, h, 7, (int) (60 * fade));
				Render2D.roundedRect(x, y, w, h, 7, Render2D.alpha(panel, 0.92F * fade));

				// head (shrinks a little when it takes a hit)
				float hs = 30 - hurt * 4, hx = x + 8 + (30 - hs) / 2, hy = y + 8 + (30 - hs) / 2;
				if (t instanceof AbstractClientPlayer) {
					drawHead((AbstractClientPlayer) t, hx, hy, hs, fade, hurt);
				} else {
					Render2D.roundedRect(hx, hy, hs, hs, 5, Render2D.alpha(Theme.accent(), fade));
					String letter = t.getName().isEmpty() ? "?" : t.getName().substring(0, 1).toUpperCase();
					Render2D.textBig(letter, hx + hs / 2 - Render2D.widthF(letter), hy + hs / 2 - 8, 2.0F, Render2D.alpha(0xFFFFFFFF, fade));
				}

				float tx = x + 46;
				float hp = t.getHealth() + t.getAbsorptionAmount(), max = Math.max(1, t.getMaxHealth());
				boolean self = t == mcx().player;
				// winning / losing pill
				String state = null;
				int stateColor = 0;
				if (!self) {
					float mine = mcx().player.getHealth() + mcx().player.getAbsorptionAmount();
					state = hp < mine ? "Winning" : hp > mine ? "Losing" : "Even";
					stateColor = hp < mine ? 0xFF16A34A : hp > mine ? 0xFFDC2626 : 0xFF64748B;
				}
				float pillW = state == null ? 0 : Render2D.widthF(state) * 0.7F + 8;
				String name = Render2D.trim(t.getName(), w - 54 - pillW - 4, 1.0F);
				Render2D.textShadow(name, tx, y + 7, Render2D.alpha(0xFFFFFFFF, fade));
				if (state != null) {
					float px = x + w - 8 - pillW;
					Render2D.roundedRect(px, y + 6.5F, pillW, 10, 5, Render2D.alpha(stateColor, fade));
					Render2D.textScaled(state, px + 4, y + 8.5F, 0.7F, Render2D.alpha(0xFFFFFFFF, fade));
				}

				// health bar (absorption shown in gold past the end)
				float frac = targetHealth.update(Math.min(1, t.getHealth() / max));
				float bw = w - 54;
				Render2D.roundedRect(tx, y + 21, bw, 5, 2.5F, Render2D.alpha(Theme.CARD, fade));
				Render2D.roundedRect(tx, y + 21, Math.max(5, bw * frac), 5, 2.5F,
						Render2D.alpha(Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, frac), fade));
				if (t.getAbsorptionAmount() > 0) {
					float af = Math.min(1, t.getAbsorptionAmount() / max);
					Render2D.roundedRect(tx + bw * (1 - af), y + 21, bw * af, 5, 2.5F, Render2D.alpha(0xFFFACC15, fade * 0.85F));
				}

				// stats row
				float sy = y + 34;
				int dim = Render2D.alpha(Theme.TEXT_DIM, fade), txt = Render2D.alpha(0xFFFFFFFF, fade);
				Icons.heart(tx + 3.5F, sy + 2.5F, 7, Render2D.alpha(0xFFEF4444, fade));
				String hpText = HString.format("%.1f", hp / 2.0F);
				Render2D.textScaled(hpText, tx + 9, sy, 0.75F, txt);
				float cx = tx + 11 + Render2D.widthF(hpText) * 0.75F + 6;
				Icons.shield(cx + 3, sy + 2.5F, 7, Render2D.alpha(0xFF93C5FD, fade));
				String ar = String.valueOf(t.getTotalArmorValue());
				Render2D.textScaled(ar, cx + 8.5F, sy, 0.75F, txt);
				cx += 10.5F + Render2D.widthF(ar) * 0.75F + 6;
				if (!self) {
					Icons.reach(cx + 4, sy + 2.5F, 8, dim);
					String d = HString.format("%.1fm", mcx().player.getDistanceToEntity(t));
					Render2D.textScaled(d, cx + 10, sy, 0.75F, txt);
				}
				if (h > 50) drawGear(x + 8, y + 45, fade);
			}

			boolean hasGear(EntityLivingBase e) {
				for (ItemStack s : e.getEquipmentAndArmor()) if (!InvUtil.isEmpty(s)) return true;
				return false;
			}

			/** Armour (helmet first), then main hand and off hand, small, with durability bars. */
			void drawGear(float gx, float gy, float fade) {
				List<ItemStack> gear = new ArrayList<ItemStack>();
				for (int i = 3; i >= 0; i--) gear.add(t.getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot.values()[2 + i]));
				gear.add(t.getHeldItemMainhand());
				gear.add(t.getHeldItemOffhand());
				float ix = gx;
				for (ItemStack s : gear) {
					if (InvUtil.isEmpty(s)) continue;
					GlStateManager.pushMatrix();
					GlStateManager.translate(ix, gy, 0);
					GlStateManager.scale(0.75F, 0.75F, 1);
					RenderHelper.enableGUIStandardItemLighting();
					mcx().getRenderItem().renderItemAndEffectIntoGUI(s, 0, 0);
					RenderHelper.disableStandardItemLighting();
					GlStateManager.popMatrix();
					if (s.isItemStackDamageable() && s.getMaxDamage() > 0) {
						float frac = 1 - s.getItemDamage() / (float) s.getMaxDamage();
						Render2D.rect(ix + 1, gy + 12.5F, 10, 1.2F, Render2D.alpha(0xFF000000, fade));
						Render2D.rect(ix + 1, gy + 12.5F, 10 * frac, 1.2F, Render2D.alpha(Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, frac), fade));
					}
					ix += 14;
				}
			}

			void drawHead(AbstractClientPlayer p, float hx, float hy, float hs, float fade, float hurt) {
				GlStateManager.enableTexture2D();
				GlStateManager.enableBlend();
				GlStateManager.color(1.0F, 1.0F - hurt * 0.5F, 1.0F - hurt * 0.5F, fade);
				mcx().getTextureManager().bindTexture(p.getLocationSkin());
				GlStateManager.pushMatrix();
				GlStateManager.translate(hx, hy, 0);
				GlStateManager.scale(hs / 32.0F, hs / 32.0F, 1);
				Gui.drawScaledCustomSizeModalRect(0, 0, 8.0F, 8.0F, 8, 8, 32, 32, 64.0F, 64.0F); // face
				Gui.drawScaledCustomSizeModalRect(0, 0, 40.0F, 8.0F, 8, 8, 32, 32, 64.0F, 64.0F); // hat layer
				GlStateManager.popMatrix();
				GlStateManager.color(1, 1, 1, 1);
			}
		});

		elements.add(new Element("combat", "Combo / reach / CPS", combatStats, 0.01F, 0.13F, 0) {
			String comboText, reachText, cpsText;

			void measure(float sw) {
				boolean fresh = System.currentTimeMillis() - lastHitTime < 4000;
				comboText = String.valueOf(fresh ? combo : 0);
				reachText = fresh || editingNow ? HString.format("%.2f", lastReach) : "-";
				cpsText = String.valueOf(leftClicks.size());
				w = 12 + seg(comboText, "combo") + seg(reachText, "m") + seg(cpsText, "CPS") + 4;
				h = 15;
			}

			float seg(String v, String unit) {
				return 11 + Render2D.widthF(v) + 2 + Render2D.widthF(unit) * 0.75F + 8;
			}

			float drawSeg(float sx, int iconKind, String v, String unit) {
				int c = Theme.accent();
				if (iconKind == 0) Icons.sword(sx + 4, y + 7.5F, 8, c);
				else if (iconKind == 1) Icons.reach(sx + 4, y + 7.5F, 8, c);
				else Icons.spark(sx + 4, y + 7.5F, 8, c);
				Render2D.text(v, sx + 11, y + 3.5F, Theme.TEXT);
				float ux = sx + 11 + Render2D.widthF(v) + 2;
				Render2D.textScaled(unit, ux, y + 5, 0.75F, Theme.TEXT_DIM);
				return ux + Render2D.widthF(unit) * 0.75F + 8;
			}

			void draw(float sw) {
				box(x, y, w, h, 5, 0.85F);
				float sx = x + 6;
				sx = drawSeg(sx, 0, comboText, "combo");
				sx = drawSeg(sx, 1, reachText, "m");
				drawSeg(sx, 2, cpsText, "CPS");
			}
		});

		elements.add(new Element("cps", "CPS counter", cpsCounter, 0.01F, 0.42F, 0) {
			String l, r;
			final Anim shown = new Anim(0, 0.25F);

			void measure(float sw) {
				l = String.valueOf(leftClicks.size());
				r = String.valueOf(rightClicks.size());
				w = 30 + Render2D.widthF(l) * 1.3F + (cpsRight.getValBoolean() ? Render2D.widthF(" | " + r) : 0) + 22;
				h = 18;
			}

			void draw(float sw) {
				float level = shown.update(Math.min(1, leftClicks.size() / 16.0F)); // eases with your click speed
				box(x, y, w, h, 5, 0.85F);
				Render2D.roundedRect(x, y + h - 2, w * level, 2, 1, Render2D.lerpColor(Theme.accent(), 0xFFEF4444, Math.max(0, level * 1.4F - 0.4F)));
				Icons.spark(x + 9, y + 9, 9, Theme.accent());
				float tx = x + 17;
				Render2D.textBig(l, tx, y + 3.5F, 1.3F, Theme.TEXT);
				tx += Render2D.widthF(l) * 1.3F + 2;
				if (cpsRight.getValBoolean()) {
					Render2D.text(" | " + r, tx, y + 5.5F, Theme.TEXT_DIM);
					tx += Render2D.widthF(" | " + r) + 2;
				}
				Render2D.textScaled("CPS", tx, y + 7, 0.72F, Theme.TEXT_DIM);
				if (editingNow || peakCps > 0) Render2D.textScaled("best " + peakCps, x + 2, y + h + 2, 0.62F, Theme.TEXT_FAINT);
			}
		});

		elements.add(new Element("combo", "Combo counter", comboCounter, 0.5F, 0.36F, 0.5F) {
			int lastShown;
			long popAt;

			void measure(float sw) {
				w = 70;
				h = 26;
			}

			void draw(float sw) {
				long now = System.currentTimeMillis();
				float cx = x + w / 2;
				if (hitCombo > 0) {
					if (hitCombo != lastShown) popAt = now;
					lastShown = hitCombo;
					float pop = Math.max(0, 1 - (now - popAt) / 200.0F); // pops up a little on every hit
					float sc = 1.6F + 0.5F * pop;
					// colour climbs from white through the accent to gold as the combo grows
					int col = hitCombo < 3 ? 0xFFFFFFFF : hitCombo < 6 ? Theme.accent() : 0xFFFFC53D;
					String n = hitCombo + "x";
					Render2D.textBig(n, cx - Render2D.widthF(n) * sc / 2, y + 2 - pop * 2, sc, col);
					String sub = "COMBO";
					Render2D.textScaled(sub, cx - Render2D.widthF(sub) * 0.35F, y + 17, 0.7F, Theme.TEXT_DIM);
					// time left before it ends
					float left = 1 - (now - comboHitAt) / (float) (comboReset.getValDouble() * 1000);
					Render2D.roundedRect(cx - 18, y + h - 1, 36 * Math.max(0, left), 1.5F, 0.75F, Render2D.alpha(col, 0.8F));
				} else if (now - comboLostAt < 1800 && lostCombo > 0) {
					float a = 1 - (now - comboLostAt) / 1800.0F;
					String t1 = lostCombo + " hit combo";
					Render2D.textScaled(t1, cx - Render2D.widthF(t1) * 0.45F, y + 4, 0.9F, Render2D.alpha(0xFFFFFFFF, a));
					String t2 = "best " + bestCombo;
					Render2D.textScaled(t2, cx - Render2D.widthF(t2) * 0.35F, y + 15, 0.7F, Render2D.alpha(Theme.TEXT_DIM, a));
				} else if (editingNow) {
					String n = "3x";
					Render2D.textBig(n, cx - Render2D.widthF(n) * 0.8F, y + 2, 1.6F, Theme.accent());
					Render2D.textScaled("COMBO", cx - Render2D.widthF("COMBO") * 0.35F, y + 17, 0.7F, Theme.TEXT_DIM);
				}
			}
		});

		elements.add(new Element("minimap", "Minimap", minimap, 0.01F, 0.16F, 0) {
			void measure(float sw) {
				w = h = (float) mapSize.getValDouble();
			}

			void draw(float sw) {
				borealis.client.ui.Minimap.draw(x, y, w, mcx().getRenderPartialTicks());
			}
		});

		elements.add(new Element("earnings", "Money / shards per hour", earnings, 0.99F, 0.62F, 1) {
			String line1, line2;

			void measure(float sw) {
				line1 = money >= 0 ? "\u00a77Money \u00a7f" + borealis.client.util.GuiUtil.formatAmount(money) + "  "
						+ perHour(money, startMoney, moneyStart) : null;
				line2 = shards >= 0 ? "\u00a77Shards \u00a7f" + borealis.client.util.GuiUtil.formatAmount(shards) + "  "
						+ perHour(shards, startShards, shardStart) : null;
				if (line1 == null && line2 == null && editingNow) line1 = "\u00a77Money / shards (read from the sidebar)";
				float a = line1 == null ? 0 : Render2D.widthF(line1), b = line2 == null ? 0 : Render2D.widthF(line2);
				w = Math.max(40, Math.max(a, b) + 12);
				h = (line1 != null ? 12 : 0) + (line2 != null ? 12 : 0) + 3;
				if (h < 6) h = 6;
			}

			void draw(float sw) {
				if (line1 == null && line2 == null) return;
				box(x, y, w, h, 5, 0.85F);
				float yy = y + 3;
				if (line1 != null) {
					Render2D.text(line1, x + 6, yy, Theme.TEXT);
					yy += 12;
				}
				if (line2 != null) Render2D.text(line2, x + 6, yy, Theme.TEXT);
			}
		});

		elements.add(new Element("server", "TPS / session time", serverStats, 0.01F, 0.70F, 0) {
			String text;

			void measure(float sw) {
				float tps = borealis.client.util.ServerStats.tps();
				String tc = tps < 0 ? "§7" : tps >= 18 ? "§a" : tps >= 13 ? "§e" : "§c";
				text = "§7TPS " + tc + (tps < 0 ? "-" : HString.format("%.1f", tps)) + "   §7Session §f"
						+ borealis.client.util.ServerStats.session();
				w = Render2D.widthF(text) + 12;
				h = 14;
			}

			void draw(float sw) {
				box(x, y, w, h, 5, 0.85F);
				Render2D.text(text, x + 6, y + 3, Theme.TEXT);
			}
		});

		elements.add(new Element("kd", "Kills / deaths", kdStats, 0.01F, 0.76F, 0) {
			String text;

			void measure(float sw) {
				text = "§7Kills §a" + borealis.client.util.ServerStats.kills + "  §7Deaths §c"
						+ borealis.client.util.ServerStats.deaths + "  §7K/D §f" + borealis.client.util.ServerStats.kd()
						+ "  §7Streak §e" + borealis.client.util.ServerStats.streak;
				w = Render2D.widthF(text) + 22;
				h = 14;
			}

			void draw(float sw) {
				box(x, y, w, h, 5, 0.85F);
				Icons.sword(x + 8, y + 7, 8, Theme.accent());
				Render2D.text(text, x + 16, y + 3, Theme.TEXT);
			}
		});

		elements.add(new Element("cooldowns", "Item cooldowns", cooldowns, 0.5F, 0.58F, 0.5F) {
			List<ItemStack> items = new ArrayList<ItemStack>();
			List<Float> left = new ArrayList<Float>();

			void measure(float sw) {
				items.clear();
				left.clear();
				float pt = mcx().getRenderPartialTicks();
				java.util.Set<net.minecraft.item.Item> seen = new java.util.HashSet<net.minecraft.item.Item>();
				for (int i = -1; i < 9; i++) {
					ItemStack s = i < 0 ? mcx().player.getHeldItemOffhand() : mcx().player.inventory.getStackInSlot(i);
					if (InvUtil.isEmpty(s) || !seen.add(s.getItem())) continue;
					float cd = mcx().player.getCooldownTracker().getCooldown(s.getItem(), pt);
					if (cd > 0) {
						items.add(s);
						left.add(cd);
					}
				}
				if (items.isEmpty() && editingNow) {
					items.add(new ItemStack(net.minecraft.init.Items.ENDER_PEARL));
					left.add(0.6F);
				}
				w = 70;
				h = Math.max(14, items.size() * 15);
			}

			void draw(float sw) {
				float yy = y;
				for (int i = 0; i < items.size(); i++) {
					box(x, yy, w, 13, 4, 0.85F);
					GlStateManager.pushMatrix();
					GlStateManager.translate(x + 2, yy + 1, 0);
					GlStateManager.scale(0.7F, 0.7F, 1);
					RenderHelper.enableGUIStandardItemLighting();
					mcx().getRenderItem().renderItemAndEffectIntoGUI(items.get(i), 0, 0);
					RenderHelper.disableStandardItemLighting();
					GlStateManager.popMatrix();
					float f = left.get(i);
					Render2D.roundedRect(x + 16, yy + 5, w - 20, 3, 1.5F, Theme.CARD);
					Render2D.roundedRect(x + 16, yy + 5, Math.max(3, (w - 20) * f), 3, 1.5F, Render2D.lerpColor(0xFF22C55E, 0xFFEF4444, f));
					yy += 15;
				}
			}
		});

		elements.add(new Element("status", "Sprint / sneak status", statusLine, 0.01F, 0.84F, 0) {
			String text;

			void measure(float sw) {
				borealis.client.module.movement.ToggleSprintSneak t = borealis.client.module.movement.ToggleSprintSneak.INSTANCE;
				text = t == null ? null : t.status();
				if (text == null && editingNow) text = "Sprinting (toggled)";
				w = text == null ? 20 : Render2D.widthF(text) * 0.8F + 10;
				h = 11;
			}

			void draw(float sw) {
				if (text == null) return;
				box(x, y, w, h, 4, 0.75F);
				Render2D.textScaled(text, x + 5, y + 2.5F, 0.8F, Theme.TEXT);
			}
		});
	}

	// ---- money / shards from the server's sidebar -------------------------------------------

	private double money = -1, shards = -1, startMoney = -1, startShards = -1;
	private long moneyStart, shardStart;
	private int readTimer;
	private String trackedServer = "";
	private static final java.util.regex.Pattern AMOUNT = java.util.regex.Pattern
			.compile("([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kKmMbBtT])?(?![a-zA-Z])");

	private static double amountAfter(String line, String word) {
		int i = line.toLowerCase().indexOf(word);
		if (i < 0) return -1;
		java.util.regex.Matcher m = AMOUNT.matcher(line.substring(i + word.length()));
		if (!m.find()) return -1;
		try {
			return borealis.client.util.GuiUtil.parseAmount(m.group(1), m.group(2));
		} catch (RuntimeException e) {
			return -1;
		}
	}

	private void readBalances() {
		String server = mc.getCurrentServerData() == null ? "sp" : mc.getCurrentServerData().serverIP;
		if (!server.equals(trackedServer)) { // new server: start counting again
			trackedServer = server;
			startMoney = startShards = -1;
		}
		net.minecraft.scoreboard.Scoreboard sb = mc.world.getScoreboard();
		net.minecraft.scoreboard.ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
		money = shards = -1;
		if (obj == null) return;
		for (net.minecraft.scoreboard.Score sc : sb.getSortedScores(obj)) {
			net.minecraft.scoreboard.ScorePlayerTeam t = sb.getPlayersTeam(sc.getPlayerName());
			String line = borealis.client.util.GuiUtil.strip(net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(t, sc.getPlayerName()));
			String l = line.toLowerCase();
			if (shards < 0 && l.contains("shard")) shards = amountAfter(line, "shard");
			else if (money < 0) {
				for (String w : new String[] { "money", "balance", "bal", "coins", "$" }) {
					if (!l.contains(w)) continue;
					double v = amountAfter(line, w);
					if (v >= 0) {
						money = v;
						break;
					}
				}
			}
		}
		long now = System.currentTimeMillis();
		if (money >= 0 && startMoney < 0) {
			startMoney = money;
			moneyStart = now;
		}
		if (shards >= 0 && startShards < 0) {
			startShards = shards;
			shardStart = now;
		}
	}

	private static String perHour(double now, double start, long since) {
		double hours = Math.max(1.0 / 60, (System.currentTimeMillis() - since) / 3600000.0);
		double rate = (now - start) / hours;
		String r = borealis.client.util.GuiUtil.formatAmount(Math.abs(rate));
		return (rate >= 0 ? "\u00a7a+" : "\u00a7c-") + r + "/h";
	}

	private final Map<String, Anim> keyAnims = new HashMap<String, Anim>();

	private Anim keyAnim(String key) {
		Anim a = keyAnims.get(key);
		if (a == null) {
			a = new Anim(0, 0.35F);
			keyAnims.put(key, a);
		}
		return a;
	}
}
