package borealis.client.util;

import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/**
 * World-space drawing helpers. Every method takes world coordinates and
 * converts them to camera-relative ones, so modules never deal with the
 * render offset themselves. Call {@link #begin3D} / {@link #end3D} around
 * any batch of drawing done from {@code onRender3D}.
 */
public final class RenderUtil {

	private static final Minecraft mc = Minecraft.getMinecraft();

	private static double camX, camY, camZ;

	private RenderUtil() {
	}

	/** Interpolated position of an entity for the current frame. */
	public static double[] interp(Entity e, float pt) {
		return new double[] { e.lastTickPosX + (e.posX - e.lastTickPosX) * pt,
				e.lastTickPosY + (e.posY - e.lastTickPosY) * pt,
				e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt };
	}

	/** Bounding box of an entity, moved to where it is drawn this frame. */
	public static AxisAlignedBB interpBox(Entity e, float pt) {
		double[] p = interp(e, pt);
		return e.getEntityBoundingBox().offset(p[0] - e.posX, p[1] - e.posY, p[2] - e.posZ);
	}

	public static void begin3D(float lineWidth, float pt) {
		Entity view = mc.getRenderViewEntity();
		double[] c = interp(view, pt);
		camX = c[0];
		camY = c[1];
		camZ = c[2];
		tracerStartReady = false;
		GlStateManager.pushMatrix();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		mc.entityRenderer.disableLightmap();
		EaglercraftGPU.glLineWidth(lineWidth);
	}

	public static void end3D() {
		flushBoxes();
		EaglercraftGPU.glLineWidth(1.0F);
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.enableTexture2D();
		GlStateManager.disableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		// the lightmap is already off where the world pass calls us; turning it back on
		// here left the HUD dark in third person (no hand render to reset it)
		GlStateManager.popMatrix();
	}

	// queued boxes: everything drawn between begin3D/end3D goes out in two draw calls
	private static float[] fillBuf = new float[7 * 24 * 64], lineBuf = new float[7 * 24 * 64];
	private static int fillLen, lineLen;

	/** Outline (and optionally a translucent fill) around a world-space box. */
	public static void box(AxisAlignedBB bb, int color, boolean fill) {
		box(bb, color, fill, true);
	}

	/** A world-space box: translucent fill and/or outline. */
	public static void box(AxisAlignedBB bb, int color, boolean fill, boolean outline) {
		float r = (color >> 16 & 255) / 255.0F;
		float g = (color >> 8 & 255) / 255.0F;
		float b = (color & 255) / 255.0F;
		float a = (color >> 24 & 255) / 255.0F;
		if (a == 0.0F) a = 1.0F;
		float x0 = (float) (bb.minX - camX), y0 = (float) (bb.minY - camY), z0 = (float) (bb.minZ - camZ);
		float x1 = (float) (bb.maxX - camX), y1 = (float) (bb.maxY - camY), z1 = (float) (bb.maxZ - camZ);
		if (fill) {
			float fa = a * 0.2F;
			face(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, fa); // bottom
			face(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, fa); // top
			face(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, fa); // north
			face(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, fa); // south
			face(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, fa); // west
			face(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, fa); // east
		}
		if (!outline) return;
		// 12 edges
		edge(x0, y0, z0, x1, y0, z0, r, g, b, a); edge(x1, y0, z0, x1, y0, z1, r, g, b, a);
		edge(x1, y0, z1, x0, y0, z1, r, g, b, a); edge(x0, y0, z1, x0, y0, z0, r, g, b, a);
		edge(x0, y1, z0, x1, y1, z0, r, g, b, a); edge(x1, y1, z0, x1, y1, z1, r, g, b, a);
		edge(x1, y1, z1, x0, y1, z1, r, g, b, a); edge(x0, y1, z1, x0, y1, z0, r, g, b, a);
		edge(x0, y0, z0, x0, y1, z0, r, g, b, a); edge(x1, y0, z0, x1, y1, z0, r, g, b, a);
		edge(x1, y0, z1, x1, y1, z1, r, g, b, a); edge(x0, y0, z1, x0, y1, z1, r, g, b, a);
	}

	private static void face(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
			float dx, float dy, float dz, float r, float g, float b, float a) {
		fillBuf = ensure(fillBuf, fillLen + 28);
		fillLen = put(fillBuf, fillLen, ax, ay, az, r, g, b, a);
		fillLen = put(fillBuf, fillLen, bx, by, bz, r, g, b, a);
		fillLen = put(fillBuf, fillLen, cx, cy, cz, r, g, b, a);
		fillLen = put(fillBuf, fillLen, dx, dy, dz, r, g, b, a);
	}

	private static void edge(float ax, float ay, float az, float bx, float by, float bz, float r, float g, float b, float a) {
		lineBuf = ensure(lineBuf, lineLen + 14);
		lineLen = put(lineBuf, lineLen, ax, ay, az, r, g, b, a);
		lineLen = put(lineBuf, lineLen, bx, by, bz, r, g, b, a);
	}

	private static float[] ensure(float[] buf, int need) {
		if (need <= buf.length) return buf;
		float[] n = new float[Math.max(need, buf.length * 2)];
		System.arraycopy(buf, 0, n, 0, buf.length);
		return n;
	}

	private static int put(float[] buf, int i, float x, float y, float z, float r, float g, float b, float a) {
		buf[i] = x; buf[i + 1] = y; buf[i + 2] = z; buf[i + 3] = r; buf[i + 4] = g; buf[i + 5] = b; buf[i + 6] = a;
		return i + 7;
	}

	/** Sends every queued box to the GPU: one draw for fills, one for outlines. */
	public static void flushBoxes() {
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer buf = tess.getBuffer();
		if (fillLen > 0) {
			GlStateManager.disableCull();
			buf.begin(7, DefaultVertexFormats.POSITION_COLOR);
			for (int i = 0; i < fillLen; i += 7) buf.pos(fillBuf[i], fillBuf[i + 1], fillBuf[i + 2]).color(fillBuf[i + 3], fillBuf[i + 4], fillBuf[i + 5], fillBuf[i + 6]).endVertex();
			tess.draw();
			GlStateManager.enableCull();
			fillLen = 0;
		}
		if (lineLen > 0) {
			buf.begin(1, DefaultVertexFormats.POSITION_COLOR);
			for (int i = 0; i < lineLen; i += 7) buf.pos(lineBuf[i], lineBuf[i + 1], lineBuf[i + 2]).color(lineBuf[i + 3], lineBuf[i + 4], lineBuf[i + 5], lineBuf[i + 6]).endVertex();
			tess.draw();
			lineLen = 0;
		}
	}

	/** A beacon-style light column at a block position, fading toward the top. */
	public static void beam(int bx, int by, int bz, int color, float alpha) {
		flushBoxes();
		float r = (color >> 16 & 255) / 255.0F, g = (color >> 8 & 255) / 255.0F, b = (color & 255) / 255.0F;
		float x0 = (float) (bx + 0.3 - camX), x1 = (float) (bx + 0.7 - camX);
		float z0 = (float) (bz + 0.3 - camZ), z1 = (float) (bz + 0.7 - camZ);
		float y0 = (float) (by - camY), y1 = (float) (256 - camY);
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer buf = tess.getBuffer();
		GlStateManager.disableCull();
		buf.begin(7, DefaultVertexFormats.POSITION_COLOR);
		float[][] sides = { { x0, z0, x1, z0 }, { x1, z0, x1, z1 }, { x1, z1, x0, z1 }, { x0, z1, x0, z0 } };
		for (float[] sd : sides) {
			buf.pos(sd[0], y0, sd[1]).color(r, g, b, alpha).endVertex();
			buf.pos(sd[2], y0, sd[3]).color(r, g, b, alpha).endVertex();
			buf.pos(sd[2], y1, sd[3]).color(r, g, b, 0.0F).endVertex();
			buf.pos(sd[0], y1, sd[1]).color(r, g, b, 0.0F).endVertex();
		}
		tess.draw();
		GlStateManager.enableCull();
	}

	/** Camera position for this frame (valid between begin3D and end3D). */
	public static double camX() {
		return camX;
	}

	public static double camY() {
		return camY;
	}

	public static double camZ() {
		return camZ;
	}

	// where tracer lines start (just in front of the eye); worked out once per frame
	private static boolean tracerStartReady;
	private static float tsx, tsy, tsz;

	/**
	 * Line from the middle of the screen to a world-space point. Lines are queued
	 * with the box outlines and all sent in one draw call (at end3D, or before a label),
	 * so hundreds of tracers cost about the same as one.
	 */
	public static void tracer(double x, double y, double z, int color) {
		if (!tracerStartReady) {
			Entity view = mc.getRenderViewEntity();
			float pt = mc.getRenderPartialTicks();
			float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * pt;
			float yaw = view.prevRotationYaw + (view.rotationYaw - view.prevRotationYaw) * pt;
			double p = Math.toRadians(pitch), yw = Math.toRadians(yaw);
			// unit vector (0,0,1) turned by -pitch then -yaw, as the old Vec3d code did
			double cy = Math.cos(p);
			tsx = (float) (-Math.sin(yw) * cy);
			tsy = (float) (-Math.sin(p)) + view.getEyeHeight();
			tsz = (float) (Math.cos(yw) * cy);
			tracerStartReady = true;
		}
		float r = (color >> 16 & 255) / 255.0F;
		float g = (color >> 8 & 255) / 255.0F;
		float b = (color & 255) / 255.0F;
		float a = (color >> 24 & 255) / 255.0F;
		if (a == 0.0F) a = 1.0F;
		lineBuf = ensure(lineBuf, lineLen + 14);
		lineLen = put(lineBuf, lineLen, tsx, tsy, tsz, r, g, b, a);
		lineLen = put(lineBuf, lineLen, (float) (x - camX), (float) (y - camY), (float) (z - camZ), r, g, b, a);
	}

	/** A straight line between two world points (queued with the box outlines). */
	public static void line(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
		float r = (color >> 16 & 255) / 255.0F;
		float g = (color >> 8 & 255) / 255.0F;
		float b = (color & 255) / 255.0F;
		float a = (color >> 24 & 255) / 255.0F;
		if (a == 0.0F) a = 1.0F;
		lineBuf = ensure(lineBuf, lineLen + 14);
		lineLen = put(lineBuf, lineLen, (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ), r, g, b, a);
		lineLen = put(lineBuf, lineLen, (float) (x2 - camX), (float) (y2 - camY), (float) (z2 - camZ), r, g, b, a);
	}

	/** A filled four-corner shape in the world, each corner with its own colour (for soft gradients). */
	public static void quad(double x1, double y1, double z1, int c1, double x2, double y2, double z2, int c2, double x3, double y3, double z3,
			int c3, double x4, double y4, double z4, int c4) {
		fillBuf = ensure(fillBuf, fillLen + 28);
		fillLen = putC(fillBuf, fillLen, x1, y1, z1, c1);
		fillLen = putC(fillBuf, fillLen, x2, y2, z2, c2);
		fillLen = putC(fillBuf, fillLen, x3, y3, z3, c3);
		fillLen = putC(fillBuf, fillLen, x4, y4, z4, c4);
	}

	private static int putC(float[] buf, int i, double x, double y, double z, int c) {
		return put(buf, i, (float) (x - camX), (float) (y - camY), (float) (z - camZ), (c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F,
				(c & 255) / 255.0F, (c >>> 24) / 255.0F);
	}

	/**
	 * A flat glowing band around (x, y, z): solid {@code inner} colour at radius r0
	 * fading to {@code outer} at r1 (use a fully see-through outer for a soft glow).
	 */
	public static void band(double x, double y, double z, double r0, double r1, int inner, int outer, int segments) {
		double step = Math.PI * 2 / segments;
		for (int i = 0; i < segments; i++) {
			double a = i * step, b = (i + 1) * step;
			double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
			quad(x + ca * r0, y, z + sa * r0, inner, x + cb * r0, y, z + sb * r0, inner, x + cb * r1, y, z + sb * r1, outer, x + ca * r1, y,
					z + sa * r1, outer);
		}
	}

	/**
	 * An upright curtain hanging from a circle: {@code top} colour at height y,
	 * fading to {@code bottom} at y - drop (or rising, for a negative drop).
	 */
	public static void curtain(double x, double y, double z, double r, double drop, int top, int bottom, int segments) {
		double step = Math.PI * 2 / segments;
		for (int i = 0; i < segments; i++) {
			double a = i * step, b = (i + 1) * step;
			double ax = x + Math.cos(a) * r, az = z + Math.sin(a) * r, bx = x + Math.cos(b) * r, bz = z + Math.sin(b) * r;
			quad(ax, y, az, top, bx, y, bz, top, bx, y - drop, bz, bottom, ax, y - drop, az, bottom);
		}
	}

	/** Glow mode: what's drawn next adds light instead of covering (looks like neon). Call with false to go back. */
	public static void additive(boolean on) {
		flushBoxes();
		if (on) GlStateManager.blendFunc(770, 1);
		else GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	/** A flat circle around (x, y, z). */
	public static void ring(double x, double y, double z, double radius, int color, int segments) {
		double step = Math.PI * 2 / segments;
		double px = x + radius, pz = z;
		for (int i = 1; i <= segments; i++) {
			double nx = x + Math.cos(i * step) * radius, nz = z + Math.sin(i * step) * radius;
			line(px, y, pz, nx, y, nz, color);
			px = nx;
			pz = nz;
		}
	}

	/** Floating text that always faces the camera, like a vanilla nametag. */
	public static void label(String text, double x, double y, double z) {
		flushBoxes();
		RenderManager rm = mc.getRenderManager();
		boolean thirdPersonFront = mc.gameSettings.thirdPersonView == 2;
		GlStateManager.enableTexture2D();
		EntityRenderer.drawNameplate(mc.fontRendererObj, text, (float) (x - camX), (float) (y - camY),
				(float) (z - camZ), 0, rm.playerViewY, rm.playerViewX, thirdPersonFront, false);
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	public static int rainbow(long offsetMs) {
		float hue = ((System.currentTimeMillis() + offsetMs) % 4000L) / 4000.0F;
		return 0xFF000000 | hsb(hue, 0.6F, 1.0F);
	}

	/** HSB to packed RGB (java.awt is not available in the browser build). */
	public static int hsb(float hue, float sat, float bri) {
		float h = (hue - (float) Math.floor(hue)) * 6.0F;
		int sector = (int) h;
		float f = h - sector;
		float p = bri * (1.0F - sat);
		float q = bri * (1.0F - sat * f);
		float t = bri * (1.0F - sat * (1.0F - f));
		float r, g, b;
		switch (sector) {
		case 0: r = bri; g = t; b = p; break;
		case 1: r = q; g = bri; b = p; break;
		case 2: r = p; g = bri; b = t; break;
		case 3: r = p; g = q; b = bri; break;
		case 4: r = t; g = p; b = bri; break;
		default: r = bri; g = p; b = q; break;
		}
		return ((int) (r * 255.0F + 0.5F) << 16) | ((int) (g * 255.0F + 0.5F) << 8) | (int) (b * 255.0F + 0.5F);
	}
}
