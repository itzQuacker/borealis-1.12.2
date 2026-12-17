package borealis.client.module.render;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Shows entities through walls.
 *
 * "2D" (default) draws a clean screen-space box around each entity with a
 * health bar, name and distance; "Corners" draws just the corner brackets;
 * "3D box" / "Outline" / "Fill" draw in the world like before.
 */
public class ESP extends Module {

	private final Setting players = addCheck("Players", true);
	private final Setting mobs = addCheck("Mobs", true);
	private final Setting animals = addCheck("Animals", false);
	private final Setting items = addCheck("Items", false);
	private final Setting style = addMode("Style", "Glowing", "Glowing", "Glow", "2D", "Corners", "3D box", "Outline", "Fill");
	private final Setting glowWidth = addSlider("Glowing width", 2, 1, 3, false);
	private final Setting colorMode = addMode("Colour", "Type", "Type", "Health", "Accent", "Custom");
	private final Setting customColorMode = addColor("Custom colour", 0x8B5CF6);
	private final Setting healthBar = addCheck("Health bar", true);
	private final Setting names = addCheck("Names", true);
	private final Setting distance = addCheck("Distance", false);
	private final Setting glow = addCheck("Soft fill", true);
	private final Setting width = addSlider("Line width", 1.5, 0.5, 4.0, false);
	private final Setting range = addSlider("Range", 128, 16, 256, true);
	private final Setting distFade = addCheck("Fade far away", true);

	/** One entity's box on screen this frame. */
	private static final class Box {
		Entity e;
		int color;
		float x0, y0, x1, y1;
		double dist;
	}

	private final List<Box> boxes = new ArrayList<Box>();
	private final java.util.HashMap<Integer, Float> shownHealth = new java.util.HashMap<Integer, Float>();
	private final float[] mv = new float[16], proj = new float[16];

	public ESP() {
		super("ESP", "See entities through walls: 2D boxes, health bars and names", Category.RENDER);
	}

	private boolean screenStyle() {
		String s = style.getValString();
		return s.equals("2D") || s.equals("Corners") || s.equals("Glow") || s.equals("Glowing");
	}

	@Override
	public void onRender3D(float pt) {
		boxes.clear();
		if (shownHealth.size() > 400) shownHealth.clear();
		if (!PlayerUtil.inGame()) return;
		String s = style.getValString();
		double r2 = range.getValDouble() * range.getValDouble();
		boolean flat = screenStyle();
		boolean glowing = s.equals("Glowing");
		if (glowing) net.lax1dude.eaglercraft.opengl.GlowOutlines.style((float) glowWidth.getValDouble(), 1.0F);
		RenderUtil.begin3D((float) width.getValDouble(), pt);
		if (flat) {
			GlStateManager.getFloat(RealOpenGLEnums.GL_MODELVIEW_MATRIX, mv);
			GlStateManager.getFloat(RealOpenGLEnums.GL_PROJECTION_MATRIX, proj);
		}
		for (Entity e : mc.world.loadedEntityList) {
			if (e == mc.player && mc.gameSettings.thirdPersonView == 0) continue;
			if (mc.player.getDistanceSqToEntity(e) > r2) continue;
			int color = colorFor(e);
			if (color == 0) continue;
			AxisAlignedBB bb = RenderUtil.interpBox(e, pt);
			if (glowing) net.lax1dude.eaglercraft.opengl.GlowOutlines.request(e, color); // like a spectral arrow hit
			if (flat) {
				Box b = project(bb);
				if (b == null) continue;
				b.e = e;
				b.color = color;
				b.dist = Math.sqrt(mc.player.getDistanceSqToEntity(e));
				boxes.add(b);
			} else {
				RenderUtil.box(bb, color, !s.equals("Outline"), !s.equals("Fill"));
			}
		}
		RenderUtil.end3D();
	}

	/** Screen rectangle (scaled GUI pixels) around a world box, or null if it's behind you. */
	private Box project(AxisAlignedBB bb) {
		ScaledResolution sr = new ScaledResolution(mc);
		float sw = sr.getScaledWidth(), sh = sr.getScaledHeight();
		double cx = RenderUtil.camX(), cy = RenderUtil.camY(), cz = RenderUtil.camZ();
		float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
		for (int i = 0; i < 8; i++) {
			float x = (float) (((i & 1) == 0 ? bb.minX : bb.maxX) - cx);
			float y = (float) (((i & 2) == 0 ? bb.minY : bb.maxY) - cy);
			float z = (float) (((i & 4) == 0 ? bb.minZ : bb.maxZ) - cz);
			// eye space
			float ex = mv[0] * x + mv[4] * y + mv[8] * z + mv[12];
			float ey = mv[1] * x + mv[5] * y + mv[9] * z + mv[13];
			float ez = mv[2] * x + mv[6] * y + mv[10] * z + mv[14];
			float ew = mv[3] * x + mv[7] * y + mv[11] * z + mv[15];
			// clip space
			float px = proj[0] * ex + proj[4] * ey + proj[8] * ez + proj[12] * ew;
			float py = proj[1] * ex + proj[5] * ey + proj[9] * ez + proj[13] * ew;
			float pw = proj[3] * ex + proj[7] * ey + proj[11] * ez + proj[15] * ew;
			if (pw <= 0.5F) return null; // a corner is behind (or right next to) the camera
			float sx = (px / pw * 0.5F + 0.5F) * sw, sy = (1 - (py / pw * 0.5F + 0.5F)) * sh;
			minX = Math.min(minX, sx);
			maxX = Math.max(maxX, sx);
			minY = Math.min(minY, sy);
			maxY = Math.max(maxY, sy);
		}
		if (maxX < 0 || maxY < 0 || minX > sw || minY > sh) return null;
		if (maxX - minX > sw * 1.2F || maxY - minY > sh * 1.2F) return null; // too close to box sensibly
		Box b = new Box();
		b.x0 = minX;
		b.y0 = minY;
		b.x1 = maxX;
		b.y1 = maxY;
		return b;
	}

	@Override
	public void onRender2D() {
		if (!screenStyle() || boxes.isEmpty()) return;
		boolean corners = style.getValString().equals("Corners");
		boolean glowStyle = style.getValString().equals("Glow");
		boolean outlined = style.getValString().equals("Glowing"); // the outline is drawn in 3D: only names and bars here
		float lw = (float) Math.max(1.0, width.getValDouble() * 0.75);
		for (Box b : boxes) {
			float x = b.x0, y = b.y0, w = Math.max(2, b.x1 - b.x0), h = Math.max(2, b.y1 - b.y0);
			// further away = softer, so close enemies stand out
			float vis = distFade.getValBoolean() ? Math.max(0.35F, Math.min(1, 1.15F - (float) (b.dist / range.getValDouble()))) : 1;
			int col = Render2D.alpha(b.color, vis);
			if (glow.getValBoolean() && !outlined) Render2D.gradient(x, y, w, h, Render2D.alpha(b.color, 0.05F * vis), Render2D.alpha(b.color, 0.22F * vis));
			if (outlined) {
				// nothing: the glowing outline hugs their shape
			} else if (glowStyle) {
				// neon: a soft halo spreading out from a bright rounded edge
				for (int i = 4; i >= 1; i--) {
					float g = i * 1.2F;
					outline(x - g, y - g, w + g * 2, h + g * 2, 1.2F, Render2D.alpha(b.color, 0.16F * vis * (1 - i / 5.0F)));
				}
				outline(x - 0.5F, y - 0.5F, w + 1, h + 1, lw + 1, Render2D.alpha(0x99000000, vis));
				outline(x, y, w, h, lw, col);
				Render2D.gradient(x + lw, y + lw, w - lw * 2, Math.max(0, h * 0.3F), Render2D.alpha(0xFFFFFFFF, 0.10F * vis), 0x00FFFFFF); // sheen at the top
			} else if (corners) {
				float cl = Math.min(w, h) * 0.28F;
				corner(x, y, cl, lw, b.color, 1, 1);
				corner(x + w, y, cl, lw, b.color, -1, 1);
				corner(x, y + h, cl, lw, b.color, 1, -1);
				corner(x + w, y + h, cl, lw, b.color, -1, -1);
			} else {
				outline(x - 0.5F, y - 0.5F, w + 1, h + 1, lw + 1, Render2D.alpha(0x99000000, vis)); // dark edge keeps it readable on any background
				outline(x, y, w, h, lw, col);
			}

			if (healthBar.getValBoolean() && b.e instanceof EntityLivingBase) {
				EntityLivingBase l = (EntityLivingBase) b.e;
				float frac = Render2D.clamp01(l.getHealth() / Math.max(1, l.getMaxHealth()));
				float bx = x - 4.5F;
				// the bar eases to the new health instead of jumping
				Float shown = shownHealth.get(l.getEntityId());
				float sf = shown == null ? frac : shown + (frac - shown) * 0.2F;
				shownHealth.put(l.getEntityId(), sf);
				Render2D.roundedRect(bx - 0.75F, y - 0.75F, 3F, h + 1.5F, 1.2F, Render2D.alpha(0xAA000000, vis));
				Render2D.gradient(bx, y + h * (1 - sf), 1.5F, h * sf, Render2D.alpha(Render2D.lerpColor(0xFFFACC15, 0xFF22C55E, sf), vis),
						Render2D.alpha(Render2D.lerpColor(0xFFEF4444, 0xFF16A34A, sf), vis));
				if (sf < 0.5F) { // low: show the number too
					String hp = String.valueOf(Math.round(l.getHealth()));
					Render2D.textScaled(hp, bx - Render2D.widthF(hp) * 0.55F - 1.5F, y + h * (1 - sf) - 2, 0.55F,
							Render2D.alpha(0xFFFFFFFF, vis));
				}
				if (l.getAbsorptionAmount() > 0) {
					float af = Render2D.clamp01(l.getAbsorptionAmount() / Math.max(1, l.getMaxHealth()));
					Render2D.rect(bx, y + h * (1 - af), 1.5F, h * af, 0xCCFACC15);
				}
			}

			if (names.getValBoolean()) {
				String n = b.e instanceof EntityItem ? ((EntityItem) b.e).getEntityItem().getDisplayName() : b.e.getName();
				if (b.e instanceof EntityPlayer && Borealis.instance.friends.isFriend(b.e.getName())) n = "§a" + n;
				float tw = Render2D.widthF(n) * 0.75F;
				float tx = x + w / 2 - tw / 2, ty = y - 10;
				Render2D.roundedRect(tx - 3, ty - 1.5F, tw + 6, 9, 3, 0xA0101218);
				Render2D.textScaled(n, tx, ty, 0.75F, 0xFFFFFFFF);
			}
			if (distance.getValBoolean()) {
				String d = HString.format("%.0fm", b.dist);
				float tw = Render2D.widthF(d) * 0.65F;
				Render2D.textScaled(d, x + w / 2 - tw / 2, y + h + 2, 0.65F, 0xDDFFFFFF);
			}
		}
	}

	private static void outline(float x, float y, float w, float h, float t, int c) {
		Render2D.rect(x, y, w, t, c);
		Render2D.rect(x, y + h - t, w, t, c);
		Render2D.rect(x, y + t, t, h - t * 2, c);
		Render2D.rect(x + w - t, y + t, t, h - t * 2, c);
	}

	/** An L-shaped bracket at a box corner; dx/dy point into the box. */
	private static void corner(float x, float y, float len, float t, int c, int dx, int dy) {
		Render2D.rect(dx > 0 ? x : x - len, dy > 0 ? y : y - t, len, t, c);
		Render2D.rect(dx > 0 ? x : x - t, dy > 0 ? y : y - len, t, len, c);
	}

	/** Colour for an entity, or 0 to skip it. */
	static int colorFor(Entity e) {
		ESP esp = (ESP) Borealis.instance.moduleManager.getModule("ESP");
		int base;
		if (e instanceof EntityPlayer) {
			if (!esp.players.getValBoolean()) return 0;
			base = Borealis.instance.friends.isFriend(e.getName()) ? 0xFF4ADE80 : 0xFFF87171;
		} else if (e instanceof IMob) {
			if (!esp.mobs.getValBoolean()) return 0;
			base = 0xFFFB923C;
		} else if (e instanceof EntityAnimal) {
			if (!esp.animals.getValBoolean()) return 0;
			base = 0xFF67E8F9;
		} else if (e instanceof EntityItem) {
			if (!esp.items.getValBoolean()) return 0;
			base = 0xFFFDE047;
		} else {
			return 0;
		}
		String cm = esp.colorMode.getValString();
		if (cm.equals("Custom")) return esp.customColorMode.color(e.getEntityId() * 97L);
		if (cm.equals("Accent")) return Theme.accent();
		if (cm.equals("Health") && e instanceof EntityLivingBase) {
			EntityLivingBase l = (EntityLivingBase) e;
			return Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, l.getHealth() / Math.max(1, l.getMaxHealth()));
		}
		return base;
	}
}
