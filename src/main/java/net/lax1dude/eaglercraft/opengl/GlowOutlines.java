package net.lax1dude.eaglercraft.opengl;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.internal.IProgramGL;
import net.lax1dude.eaglercraft.internal.IShaderGL;
import net.lax1dude.eaglercraft.internal.IUniformGL;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScorePlayerTeam;

/**
 * Borealis: the glowing outline you get from a spectral arrow or the
 * Glowing effect (Eaglercraft leaves the vanilla outline shader out, so
 * glowing mobs normally show nothing at all).
 *
 * The entities are drawn into an offscreen buffer with the depth test off,
 * so you get their whole silhouette even behind walls; then a full-screen
 * pass draws a crisp coloured edge around each silhouette on top of the
 * world, the same way the vanilla entity_outline shader does.
 *
 * Modules ask for an outline with {@link #request} during their 3D pass;
 * {@link #flush} draws everything once per frame. Entities that are really
 * glowing (spectral arrow, /effect glowing) are added automatically, in
 * their team colour like vanilla, white when they have no team.
 */
public final class GlowOutlines {

	private static final String FSH = "EAGLER_IN(vec2, v_position2f)\n"
			+ "EAGLER_FRAG_OUT()\n"
			+ "uniform sampler2D u_silhouette;\n"
			+ "uniform vec2 u_texel2f;\n"
			+ "uniform vec4 u_color4f;\n"
			+ "uniform float u_width1f;\n"
			+ "void main() {\n"
			+ "  float self = EAGLER_TEXTURE_2D(u_silhouette, v_position2f).a;\n"
			+ "  float best = 99.0;\n"
			// nearest pixel of the other kind (outside -> nearest silhouette pixel, inside -> nearest empty pixel)
			+ "  for (int x = -3; x <= 3; ++x) {\n"
			+ "    for (int y = -3; y <= 3; ++y) {\n"
			+ "      vec2 o = vec2(float(x), float(y));\n"
			+ "      float d = length(o);\n"
			+ "      if (d > u_width1f + 0.5) continue;\n"
			+ "      float s = EAGLER_TEXTURE_2D(u_silhouette, v_position2f + o * u_texel2f).a;\n"
			+ "      if ((self > 0.0) != (s > 0.0)) best = min(best, d);\n"
			+ "    }\n"
			+ "  }\n"
			// inside the silhouette only a thin inner edge; outside, the full outline width with a soft fade like the vanilla blur
			+ "  float reach = self > 0.0 ? 1.0 : u_width1f + 0.5;\n"
			+ "  if (best > reach) discard;\n"
			+ "  float a = self > 0.0 ? 1.0 : clamp(1.15 - (best - 1.0) / (u_width1f + 0.5), 0.0, 1.0);\n"
			+ "  EAGLER_FRAG_COLOR = vec4(u_color4f.rgb, u_color4f.a * a);\n"
			+ "}\n";

	private static IProgramGL program;
	private static IUniformGL uTex, uTexel, uColor, uWidth;
	private static boolean failed;
	/** True while entity silhouettes are being drawn (enchantment glint is skipped: without depth it would fill the whole item square). */
	public static boolean drawing;
	private static GameOverlayFramebuffer buffer;

	/** colour (0xRRGGBB) -> entities to outline in it this frame. */
	private static final Map<Integer, List<Entity>> requests = new LinkedHashMap<Integer, List<Entity>>();
	private static float widthPx = 2.0F, opacity = 1.0F;

	private GlowOutlines() {
	}

	/** Outline this entity in this colour (0xRRGGBB) this frame. */
	public static void request(Entity e, int rgb) {
		if (e == null) return;
		Integer key = Integer.valueOf(rgb & 0xFFFFFF);
		List<Entity> l = requests.get(key);
		if (l == null) requests.put(key, l = new ArrayList<Entity>());
		if (!l.contains(e)) l.add(e);
	}

	/** Outline thickness in screen pixels (about 1-3) and opacity (0-1), for this frame. */
	public static void style(float width, float alpha) {
		widthPx = Math.max(1.0F, Math.min(3.0F, width));
		opacity = Math.max(0.0F, Math.min(1.0F, alpha));
	}

	private static boolean init() {
		if (program != null) return true;
		if (failed) return false;
		try {
			DrawUtils.init();
			IShaderGL frag = _wglCreateShader(GL_FRAGMENT_SHADER);
			_wglShaderSource(frag, GLSLHeader.getFragmentHeaderCompat(FSH,
					"precision lowp int;\nprecision highp float;\nprecision highp sampler2D;\n"));
			_wglCompileShader(frag);
			if (_wglGetShaderi(frag, GL_COMPILE_STATUS) != GL_TRUE) {
				EaglercraftGPU.logger.error("[Borealis] glow outline shader: {}", _wglGetShaderInfoLog(frag));
				failed = true;
				return false;
			}
			IProgramGL p = _wglCreateProgram();
			_wglAttachShader(p, DrawUtils.vshLocal);
			_wglAttachShader(p, frag);
			if (EaglercraftGPU.checkOpenGLESVersion() == 200) VSHInputLayoutParser.applyLayout(p, DrawUtils.vshLocalLayout);
			_wglLinkProgram(p);
			_wglDetachShader(p, DrawUtils.vshLocal);
			_wglDetachShader(p, frag);
			_wglDeleteShader(frag);
			if (_wglGetProgrami(p, GL_LINK_STATUS) != GL_TRUE) {
				EaglercraftGPU.logger.error("[Borealis] glow outline link: {}", _wglGetProgramInfoLog(p));
				failed = true;
				return false;
			}
			program = p;
			EaglercraftGPU.bindGLShaderProgram(p);
			uTex = _wglGetUniformLocation(p, "u_silhouette");
			uTexel = _wglGetUniformLocation(p, "u_texel2f");
			uColor = _wglGetUniformLocation(p, "u_color4f");
			uWidth = _wglGetUniformLocation(p, "u_width1f");
			_wglUniform1i(uTex, 0);
			buffer = new GameOverlayFramebuffer(false);
			return true;
		} catch (Throwable t) {
			EaglercraftGPU.logger.error("[Borealis] glow outlines unavailable: {}", t.toString());
			failed = true;
			return false;
		}
	}

	/** The vanilla glowing colour: the team colour, or white. */
	private static int teamColour(Entity e) {
		if (e.getTeam() instanceof ScorePlayerTeam) {
			String s = FontRenderer.getFormatFromString(((ScorePlayerTeam) e.getTeam()).getColorPrefix());
			if (s.length() >= 2) return Minecraft.getMinecraft().fontRendererObj.getColorCode(s.charAt(1)) & 0xFFFFFF;
		}
		return 0xFFFFFF;
	}

	/** Draws every outline asked for this frame (call once, after the world). */
	public static void flush(float pt) {
		Minecraft mc = Minecraft.getMinecraft();
		try {
			if (mc.world == null || mc.player == null) return;
			for (Entity e : mc.world.loadedEntityList) { // really glowing (spectral arrow, Glowing effect)
				if (e.isGlowing() && (e != mc.getRenderViewEntity() || mc.gameSettings.thirdPersonView != 0)) request(e, teamColour(e));
			}
			if (requests.isEmpty() || !init()) return;
			int w = mc.displayWidth, h = mc.displayHeight;
			RenderManager rm = mc.getRenderManager();
			for (Map.Entry<Integer, List<Entity>> group : requests.entrySet()) {
				// 1: silhouettes, whole even behind walls
				buffer.beginRender(w, h);
				GlStateManager.viewport(0, 0, w, h);
				GlStateManager.colorMask(true, true, true, true);
				GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
				GlStateManager.clear(GL_COLOR_BUFFER_BIT);
				GlStateManager.disableDepth();
				GlStateManager.depthMask(false);
				GlStateManager.disableBlend();
				GlStateManager.enableTexture2D();
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				rm.setRenderOutlines(true); // no name tags, no hurt tint
				drawing = true;
				GlStateManager.enableAlpha();
				GlStateManager.alphaFunc(516, 0.1F); // see-through pixels of items and skins are not part of the shape
				for (Entity e : group.getValue()) {
					if (e.isDead || e.world != mc.world) continue;
					try {
						rm.renderEntityStatic(e, pt, false);
					} catch (RuntimeException ex) {
						// one odd entity must not stop the others
					}
				}
				rm.setRenderOutlines(false);
				drawing = false;
				buffer.endRender();

				// 2: the outline on top of the world
				GlStateManager.viewport(0, 0, w, h);
				GlStateManager.disableDepth();
				GlStateManager.depthMask(false);
				GlStateManager.enableBlend();
				GlStateManager.tryBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ZERO);
				EaglercraftGPU.bindGLShaderProgram(program);
				GlStateManager.setActiveTexture(GL_TEXTURE0);
				GlStateManager.bindTexture(buffer.getTexture());
				int rgb = group.getKey().intValue();
				_wglUniform2f(uTexel, 1.0F / w, 1.0F / h);
				_wglUniform4f(uColor, (rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F, opacity);
				_wglUniform1f(uWidth, widthPx * Math.max(1.0F, h / 720.0F));
				DrawUtils.drawStandardQuad2D();
			}
			GlStateManager.depthMask(true);
			GlStateManager.enableDepth();
			GlStateManager.disableBlend();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		} catch (Throwable t) {
			EaglercraftGPU.logger.error("[Borealis] glow outlines failed: {}", t.toString());
			failed = true;
		} finally {
			drawing = false;
			requests.clear();
			widthPx = 2.0F;
			opacity = 1.0F;
		}
	}
}
