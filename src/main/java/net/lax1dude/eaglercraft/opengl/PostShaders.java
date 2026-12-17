package net.lax1dude.eaglercraft.opengl;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.internal.IProgramGL;
import net.lax1dude.eaglercraft.internal.IShaderGL;
import net.lax1dude.eaglercraft.internal.IUniformGL;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.BPOptions;

/**
 * Borealis shaders: a full-screen pass over the finished world picture (before
 * the HUD and menus) that grades colours, adds bloom around bright light, a
 * vignette, sharpening, film grain or a retro look. Presets and sliders are on
 * the Shaders screen in Options.
 */
public final class PostShaders {

	private static final String FSH = "EAGLER_IN(vec2, v_position2f)\n"
			+ "EAGLER_FRAG_OUT()\n"
			+ "uniform sampler2D u_tex;\n"
			+ "uniform vec2 u_texel2f;\n"
			+ "uniform vec4 u_grade4f;\n" // saturation, contrast, brightness, strength
			+ "uniform vec3 u_tint3f;\n"
			+ "uniform vec4 u_fx4f;\n" // vignette, bloom, sharpen, grain
			+ "uniform vec2 u_extra2f;\n" // posterize levels, time
			+ "float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }\n"
			+ "void main() {\n"
			+ "  vec2 uv = v_position2f;\n"
			+ "  vec3 base = EAGLER_TEXTURE_2D(u_tex, uv).rgb;\n"
			+ "  vec3 c = base;\n"
			+ "  if (u_fx4f.z > 0.0) {\n"
			+ "    vec3 n = EAGLER_TEXTURE_2D(u_tex, uv + vec2(u_texel2f.x, 0.0)).rgb + EAGLER_TEXTURE_2D(u_tex, uv - vec2(u_texel2f.x, 0.0)).rgb\n"
			+ "      + EAGLER_TEXTURE_2D(u_tex, uv + vec2(0.0, u_texel2f.y)).rgb + EAGLER_TEXTURE_2D(u_tex, uv - vec2(0.0, u_texel2f.y)).rgb;\n"
			+ "    c += (c * 4.0 - n) * u_fx4f.z * 0.3;\n"
			+ "  }\n"
			+ "  if (u_fx4f.y > 0.0) {\n"
			+ "    vec3 b = vec3(0.0);\n"
			+ "    for (int i = 0; i < 12; ++i) {\n"
			+ "      float a = float(i) * 0.5236;\n"
			+ "      float r = mod(float(i), 2.0) < 0.5 ? 5.0 : 11.0;\n"
			+ "      vec3 s = EAGLER_TEXTURE_2D(u_tex, uv + vec2(cos(a), sin(a)) * r * u_texel2f).rgb;\n"
			+ "      b += max(s - vec3(0.72), vec3(0.0));\n"
			+ "    }\n"
			+ "    c += b / 12.0 * u_fx4f.y * 1.6;\n"
			+ "  }\n"
			+ "  c = c * u_grade4f.z * u_tint3f;\n"
			+ "  c = mix(vec3(luma(c)), c, u_grade4f.x);\n"
			+ "  c = (c - 0.5) * u_grade4f.y + 0.5;\n"
			+ "  if (u_extra2f.x > 0.5) c = floor(c * u_extra2f.x + 0.5) / u_extra2f.x;\n"
			+ "  if (u_fx4f.x > 0.0) c *= 1.0 - u_fx4f.x * smoothstep(0.3, 0.9, length(uv - 0.5) * 1.35);\n"
			+ "  if (u_fx4f.w > 0.0) {\n"
			+ "    float g = fract(sin(dot(uv * 1000.0 + u_extra2f.y, vec2(12.9898, 78.233))) * 43758.5453);\n"
			+ "    c += (g - 0.5) * u_fx4f.w;\n"
			+ "  }\n"
			+ "  EAGLER_FRAG_COLOR = vec4(mix(base, clamp(c, 0.0, 1.0), u_grade4f.w), 1.0);\n"
			+ "}\n";

	/** Presets: saturation, contrast, brightness, tint r g b, vignette, bloom, sharpen, grain, posterize. */
	private static final float[][] PRESETS = {
			{ 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 0 }, // Off
			{ 1.35F, 1.10F, 1.02F, 1, 1, 1, 0.15F, 0.25F, 0.3F, 0, 0 }, // Vibrant
			{ 0.90F, 1.15F, 0.98F, 1.05F, 1.0F, 0.92F, 0.45F, 0.35F, 0.15F, 0.035F, 0 }, // Cinematic
			{ 1.15F, 1.05F, 1.03F, 1.12F, 1.0F, 0.82F, 0.25F, 0.40F, 0, 0, 0 }, // Warm Sunset
			{ 0.85F, 1.05F, 0.95F, 0.85F, 0.95F, 1.15F, 0.35F, 0.20F, 0, 0.02F, 0 }, // Cool Night
			{ 1.10F, 0.95F, 1.05F, 1.03F, 1.0F, 1.05F, 0.20F, 0.80F, 0, 0, 0 }, // Dreamy
			{ 1.10F, 1.05F, 1.0F, 1, 1, 1, 0.25F, 0, 0, 0.05F, 6 }, // Retro
			{ 0.0F, 1.30F, 1.0F, 1, 1, 1, 0.50F, 0.15F, 0.2F, 0.06F, 0 } }; // Noir
	public static final String[] NAMES = { "OFF", "Vibrant", "Cinematic", "Warm Sunset", "Cool Night", "Dreamy", "Retro", "Noir" };

	private static IProgramGL program;
	private static IUniformGL uTex, uTexel, uGrade, uTint, uFx, uExtra;
	private static boolean failed;
	private static GameOverlayFramebuffer copy;

	private PostShaders() {
	}

	/** Whether the shaders could be set up on this device (false shows a note on the Shaders screen). */
	public static boolean failed() {
		return failed;
	}

	private static boolean init() {
		if (program != null) return true;
		if (failed) return false;
		try {
			DrawUtils.init();
			IShaderGL frag = _wglCreateShader(GL_FRAGMENT_SHADER);
			_wglShaderSource(frag, GLSLHeader.getFragmentHeaderCompat(FSH, "precision lowp int;\nprecision highp float;\nprecision highp sampler2D;\n"));
			_wglCompileShader(frag);
			if (_wglGetShaderi(frag, GL_COMPILE_STATUS) != GL_TRUE) {
				EaglercraftGPU.logger.error("[Borealis] shaders: {}", _wglGetShaderInfoLog(frag));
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
				EaglercraftGPU.logger.error("[Borealis] shaders link: {}", _wglGetProgramInfoLog(p));
				failed = true;
				return false;
			}
			program = p;
			EaglercraftGPU.bindGLShaderProgram(p);
			uTex = _wglGetUniformLocation(p, "u_tex");
			uTexel = _wglGetUniformLocation(p, "u_texel2f");
			uGrade = _wglGetUniformLocation(p, "u_grade4f");
			uTint = _wglGetUniformLocation(p, "u_tint3f");
			uFx = _wglGetUniformLocation(p, "u_fx4f");
			uExtra = _wglGetUniformLocation(p, "u_extra2f");
			_wglUniform1i(uTex, 0);
			copy = new GameOverlayFramebuffer(false);
			return true;
		} catch (Throwable t) {
			EaglercraftGPU.logger.error("[Borealis] shaders unavailable: {}", t.toString());
			failed = true;
			return false;
		}
	}

	/** EntityRenderer: right after the world (and hand) is drawn, before the HUD. */
	public static void apply() {
		int preset = BPOptions.get(BPOptions.SHADER_PRESET).index();
		if (preset <= 0 || preset >= PRESETS.length) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || !init()) return;
		try {
			int w = mc.displayWidth, h = mc.displayHeight;
			float[] p = PRESETS[preset];
			// copy what's on screen into a texture, then draw it back through the shader
			copy.beginRender(w, h);
			copy.endRender();
			GlStateManager.setActiveTexture(GL_TEXTURE0);
			GlStateManager.bindTexture(copy.getTexture());
			EaglercraftGPU.glCopyTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
			GlStateManager.viewport(0, 0, w, h);
			GlStateManager.disableDepth();
			GlStateManager.depthMask(false);
			GlStateManager.disableBlend();
			EaglercraftGPU.bindGLShaderProgram(program);
			float strength = (float) BPOptions.SHADER_STRENGTH.get();
			_wglUniform2f(uTexel, 1.0F / w, 1.0F / h);
			_wglUniform4f(uGrade, p[0], p[1], p[2], strength);
			_wglUniform3f(uTint, p[3], p[4], p[5]);
			_wglUniform4f(uFx, p[6] * (float) BPOptions.SHADER_VIGNETTE.get() * 2.0F, p[7] * (float) BPOptions.SHADER_BLOOM.get() * 2.0F,
					p[8] + (float) BPOptions.SHADER_SHARPEN.get(), p[9]);
			_wglUniform2f(uExtra, p[10], (float) (Minecraft.getSystemTime() % 100000L) / 1000.0F);
			DrawUtils.drawStandardQuad2D();
			GlStateManager.depthMask(true);
			GlStateManager.enableDepth();
		} catch (Throwable t) {
			EaglercraftGPU.logger.error("[Borealis] shaders failed: {}", t.toString());
			failed = true;
		}
	}
}
