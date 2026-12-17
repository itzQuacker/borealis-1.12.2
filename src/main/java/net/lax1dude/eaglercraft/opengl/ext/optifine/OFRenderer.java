package net.lax1dude.eaglercraft.opengl.ext.optifine;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;
import static net.lax1dude.eaglercraft.opengl.ext.deferred.ExtGLEnums.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.internal.IProgramGL;
import net.lax1dude.eaglercraft.internal.IUniformGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.buffer.FloatBuffer;
import net.lax1dude.eaglercraft.opengl.DrawUtils;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.FixedFunctionPipeline;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.IExtPipelineCompiler;
import net.lax1dude.eaglercraft.vector.Matrix4f;
import net.lax1dude.eaglercraft.vector.Vector3f;
import net.lax1dude.eaglercraft.vector.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * Borealis: runs an OptiFine shader pack. The world is drawn into 8 colour buffers with the
 * pack's gbuffers programs (through the fixed-function pipeline's extension hook, so every draw
 * call of the game goes through them), with a shadow map from the pack's shadow program, then
 * the pack's deferred/composite passes and its final pass draw the picture to the screen.
 */
public final class OFRenderer implements IExtPipelineCompiler {

	private static final Logger logger = LogManager.getLogger("OptiFineShaders");

	public static OFRenderer instance;
	/** Why the selected pack couldn't be used (shown in the Shader Packs screen), or null. */
	public static String loadError;
	/** Programs of the current pack that couldn't be translated (the pack still runs without them). */
	public static final List<String> problems = new ArrayList<String>();

	// gbuffers programs (and phases), as in OptiFine 1.8
	public static final int BASIC = 0, TEXTURED = 1, TEXTURED_LIT = 2, SKYBASIC = 3, SKYTEXTURED = 4, CLOUDS = 5, TERRAIN = 6,
			DAMAGEDBLOCK = 7, WATER = 8, BLOCK = 9, BEACONBEAM = 10, ENTITIES = 11, ARMOR_GLINT = 12, SPIDEREYES = 13, HAND = 14,
			WEATHER = 15, SHADOW = 16, SKY = 17;
	static final String[] NAMES = { "gbuffers_basic", "gbuffers_textured", "gbuffers_textured_lit", "gbuffers_skybasic",
			"gbuffers_skytextured", "gbuffers_clouds", "gbuffers_terrain", "gbuffers_damagedblock", "gbuffers_water", "gbuffers_block",
			"gbuffers_beaconbeam", "gbuffers_entities", "gbuffers_armor_glint", "gbuffers_spidereyes", "gbuffers_hand", "gbuffers_weather",
			"shadow" };
	static final int[] FALLBACK = { -1, BASIC, TEXTURED, BASIC, TEXTURED, TEXTURED, TEXTURED_LIT, TERRAIN, TERRAIN, TERRAIN, TEXTURED,
			TEXTURED_LIT, TEXTURED, TEXTURED, TEXTURED_LIT, TEXTURED_LIT, -1 };
	static final int BUILTIN_BASIC = 17, BUILTIN_TEXTURED = 18, BUILTIN_LIT = 19;

	/** The phase the game is drawing (set by the render hooks). */
	public static int phase = TEXTURED;
	static boolean inFrame, inShadow;

	final Minecraft mc;
	final OFPack pack;
	final OFTranslator.Program[] progs = new OFTranslator.Program[20];
	final int[] resolved = new int[NAMES.length];

	static final class Pass {
		OFTranslator.Program p;
		IProgramGL gl;
		Uniforms u;
	}

	final Pass[] deferred = new Pass[8], composite = new Pass[8];
	Pass finalPass, depthMerge;

	// colour buffers
	static final String[][] BUF_NAMES = { { "gcolor", "colortex0" }, { "gdepth", "colortex1" }, { "gnormal", "colortex2" },
			{ "composite", "colortex3" }, { "gaux1", "colortex4" }, { "gaux2", "colortex5" }, { "gaux3", "colortex6" },
			{ "gaux4", "colortex7" } };
	final String[] formats = new String[8];
	final boolean[] used = new boolean[8], mipmap = new boolean[8];
	final int[][] tex = new int[8][2];
	final int[] cur = new int[8];
	int depth0 = -1, depth1 = -1, depth2 = -1, shadowDepth = -1, shadowColor0 = -1, shadowColor1 = -1, noise = -1, flatNormal = -1,
			blackTex = -1;
	IFramebufferGL gbufferFBO, compositeFBO, depth1FBO, depth2FBO, shadowFBO;
	int width = -1, height = -1, maxBuffers = 4;
	int drawMask = -1;

	// settings read from the pack's sources
	int shadowRes = 1024;
	float shadowDistance = 160.0F, sunPathRotation = 0.0F, shadowInterval = 2.0F, centerDepthHalflife = 1.0F, eyeBrightnessHalflife = 10.0F,
			wetnessHalflife = 600.0F, drynessHalflife = 200.0F;
	int noiseRes = 256;

	OFRenderer(Minecraft mc, OFPack pack) {
		this.mc = mc;
		this.pack = pack;
		for (int i = 0; i < 8; i++) {
			this.tex[i][0] = this.tex[i][1] = -1;
		}
	}

	// ------------------------------------------------------------------ loading

	/** Loads (or unloads, with null) the selected pack. On failure {@link #loadError} says why. */
	public static void select(String name) {
		if (instance != null) {
			instance.destroy();
			instance = null;
		}
		loadError = null;
		problems.clear();
		if (name == null || name.isEmpty()) return;
		try {
			OFPack pack = OFPack.load(name);
			OFRenderer r = new OFRenderer(Minecraft.getMinecraft(), pack);
			r.init();
			instance = r;
			FixedFunctionPipeline.loadExtensionPipeline(r);
			logger.info("Loaded OptiFine shader pack \"{}\" ({} problem(s))", name, problems.size());
			for (String p : problems) logger.warn("  {}", p);
		} catch (Throwable t) {
			logger.error("Could not load shader pack \"{}\"", name);
			logger.error(t);
			loadError = t.getMessage() != null ? t.getMessage() : t.toString();
			instance = null;
		}
	}

	public static boolean active() {
		return instance != null;
	}

	/** Switch program for a part of a frame (e.g. block entities inside the entity pass); returns what to restore, or -1. */
	public static int pushPhase(int p) {
		if (!inFrame || inShadow) return -1;
		int old = phase;
		phase = p;
		return old;
	}

	public static void popPhase(int old) {
		if (old >= 0) phase = old;
	}

	/** The pack whose block ids go in the chunks being built (null without one). */
	public static OFPack packForChunks() {
		return instance != null ? instance.pack : null;
	}

	/** Chunks need normals (and block ids) for the pack's terrain programs. */
	public static boolean wantsNormals() {
		return instance != null;
	}

	private void init() {
		DrawUtils.bpInit();
		int dim = this.mc.world != null ? this.mc.world.provider.getDimensionType().getId() : 0;
		StringBuilder all = new StringBuilder();
		// gbuffers + shadow
		for (int i = 0; i < NAMES.length; i++) {
			String v = this.pack.source(NAMES[i], ".vsh", dim), f = this.pack.source(NAMES[i], ".fsh", dim);
			if (v == null || f == null) continue;
			if (!enabled(NAMES[i])) continue;
			all.append(v).append('\n').append(f).append('\n');
			OFTranslator.Program p = OFTranslator.translate(NAMES[i], v, f, false);
			if (OFTranslator.fix(p)) this.progs[i] = p;
			else problems.add(p.error);
		}
		this.progs[BUILTIN_BASIC] = builtin("builtin_basic", false, false);
		this.progs[BUILTIN_TEXTURED] = builtin("builtin_textured", true, false);
		this.progs[BUILTIN_LIT] = builtin("builtin_textured_lit", true, true);
		for (int i = 0; i < NAMES.length; i++) {
			int r = i;
			while (r >= 0 && this.progs[r] == null) r = FALLBACK[r];
			if (r < 0) {
				r = i == SHADOW ? -1 : (i == BASIC || i == SKYBASIC) ? BUILTIN_BASIC : (i == TEXTURED || i == SKYTEXTURED || i == CLOUDS
						|| i == BEACONBEAM || i == ARMOR_GLINT || i == SPIDEREYES) ? BUILTIN_TEXTURED : BUILTIN_LIT;
			}
			this.resolved[i] = r;
		}
		// deferred / composite / final
		for (int i = 0; i < 8; i++) {
			String n = i == 0 ? "deferred" : "deferred" + i;
			this.deferred[i] = loadPass(n, dim, all);
			n = i == 0 ? "composite" : "composite" + i;
			this.composite[i] = loadPass(n, dim, all);
		}
		this.finalPass = loadPass("final", dim, all);
		if (this.finalPass == null) this.finalPass = builtinFinal();
		for (OFTranslator.Program p : this.progs) {
			if (p != null) all.append(p.allText).append('\n');
		}
		readSettings(all.toString());
		this.maxBuffers = Math.min(8, Math.max(1, _wglGetInteger(0x8CDF))); // GL_MAX_COLOR_ATTACHMENTS
		this.depthMerge = buildDepthMerge();
		makeNoise();
	}

	private boolean enabled(String program) {
		String cond = this.pack.props.get("program." + program + ".enabled");
		if (cond == null) return true;
		return evalBool(cond);
	}

	/** program.X.enabled = OPTION && !OTHER: an option is on when its #define is there. */
	private boolean evalBool(String expr) {
		boolean result = true;
		for (String term : expr.split("&&")) {
			boolean any = false;
			for (String t : term.split("\\|\\|")) {
				t = t.trim().replace("(", "").replace(")", "");
				boolean neg = t.startsWith("!");
				if (neg) t = t.substring(1).trim();
				boolean v = t.equals("true") || (!t.equals("false") && definedAnywhere(t));
				any |= neg != v;
			}
			result &= any;
		}
		return result;
	}

	private boolean definedAnywhere(String opt) {
		Pattern p = Pattern.compile("(?m)^\\s*#\\s*define\\s+" + Pattern.quote(opt) + "\\b");
		for (Map.Entry<String, byte[]> e : this.pack.files.entrySet()) {
			if (!e.getKey().endsWith("sh") && !e.getKey().endsWith(".glsl") && !e.getKey().endsWith(".inc")) continue;
			if (p.matcher(new String(e.getValue(), java.nio.charset.StandardCharsets.UTF_8)).find()) return true;
		}
		return false;
	}

	private Pass loadPass(String name, int dim, StringBuilder all) {
		String v = this.pack.source(name, ".vsh", dim), f = this.pack.source(name, ".fsh", dim);
		if (v == null || f == null || !enabled(name)) return null;
		all.append(v).append('\n').append(f).append('\n');
		OFTranslator.Program p = OFTranslator.translate(name, v, f, true);
		if (!OFTranslator.fix(p)) {
			problems.add(p.error);
			return null;
		}
		return linkPass(p);
	}

	private Pass linkPass(OFTranslator.Program p) {
		StringBuilder err = new StringBuilder();
		IProgramGL gl = OFTranslator.link(OFTranslator.fullscreenVertex(p), OFTranslator.fullscreenFragment(p), err);
		if (gl == null) {
			problems.add(p.name + ": " + err.toString().trim());
			return null;
		}
		Pass ps = new Pass();
		ps.p = p;
		ps.gl = gl;
		EaglercraftGPU.bindGLShaderProgram(gl);
		ps.u = new Uniforms(this, gl, p, true);
		return ps;
	}

	private OFTranslator.Program builtin(String name, boolean textured, boolean lit) {
		String v = "#version 120\nvarying vec4 color;\nvarying vec2 coord0;\nvarying vec2 coord1;\nvoid main() {\n"
				+ "\tgl_Position = ftransform();\n\tcolor = gl_Color;\n\tcoord0 = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;\n"
				+ "\tcoord1 = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;\n\tgl_FogFragCoord = length((gl_ModelViewMatrix * gl_Vertex).xyz);\n}\n";
		String f = "#version 120\nuniform sampler2D texture;\nuniform sampler2D lightmap;\nvarying vec4 color;\nvarying vec2 coord0;\nvarying vec2 coord1;\n"
				+ "void main() {\n\tvec4 c = color;\n" + (textured ? "\tc *= texture2D(texture, coord0);\n" : "")
				+ (lit ? "\tc *= texture2D(lightmap, coord1);\n" : "")
				+ "\tfloat fog = clamp((gl_FogFragCoord - gl_Fog.start) * gl_Fog.scale, 0.0, 1.0);\n"
				+ "\tc.rgb = mix(c.rgb, gl_Fog.color.rgb, fog);\n\tgl_FragData[0] = c;\n}\n";
		OFTranslator.Program p = OFTranslator.translate(name, v, f, false);
		OFTranslator.fix(p);
		return p;
	}

	private Pass builtinFinal() {
		String v = "#version 120\nvarying vec2 coord0;\nvoid main() {\n\tgl_Position = ftransform();\n\tcoord0 = gl_MultiTexCoord0.xy;\n}\n";
		String f = "#version 120\nuniform sampler2D gcolor;\nvarying vec2 coord0;\nvoid main() {\n\tgl_FragColor = texture2D(gcolor, coord0);\n}\n";
		OFTranslator.Program p = OFTranslator.translate("final", v, f, true);
		OFTranslator.fix(p);
		return linkPass(p);
	}

	private Pass buildDepthMerge() {
		String v = "#version 120\nvarying vec2 coord0;\nvoid main() {\n\tgl_Position = ftransform();\n\tcoord0 = gl_MultiTexCoord0.xy;\n}\n";
		String f = "#version 120\nuniform sampler2D depthtex2;\nvarying vec2 coord0;\nvoid main() {\n\tgl_FragDepth = texture2D(depthtex2, coord0).r;\n\tgl_FragData[0] = vec4(0.0);\n}\n";
		OFTranslator.Program p = OFTranslator.translate("bp_depth_merge", v, f, true);
		OFTranslator.fix(p);
		return linkPass(p);
	}

	private static final Pattern FORMAT = Pattern.compile("const\\s+int\\s+(\\w+?)Format\\s*=\\s*(\\w+)");
	private static final Pattern CONST = Pattern.compile("const\\s+(?:float|int|bool)\\s+(\\w+)\\s*=\\s*([-0-9.eEfF]+|true|false)");

	private void readSettings(String all) {
		all = OFTranslator.stripComments(all);
		Matcher m = FORMAT.matcher(all);
		while (m.find()) {
			int b = bufferIndex(m.group(1));
			if (b >= 0) this.formats[b] = m.group(2);
		}
		m = CONST.matcher(all);
		while (m.find()) {
			String k = m.group(1), val = m.group(2).replaceAll("[fF]$", "");
			try {
				if (k.endsWith("MipmapEnabled")) {
					int b = bufferIndex(k.substring(0, k.length() - "MipmapEnabled".length()));
					if (b >= 0) this.mipmap[b] = val.equals("true");
					continue;
				}
				if (val.equals("true") || val.equals("false")) continue;
				float f = Float.parseFloat(val);
				if (k.equals("shadowMapResolution")) this.shadowRes = Math.max(256, Math.min(4096, (int) f));
				else if (k.equals("shadowDistance")) this.shadowDistance = f;
				else if (k.equals("sunPathRotation")) this.sunPathRotation = f;
				else if (k.equals("shadowIntervalSize")) this.shadowInterval = f;
				else if (k.equals("centerDepthHalflife")) this.centerDepthHalflife = f;
				else if (k.equals("eyeBrightnessHalflife")) this.eyeBrightnessHalflife = f;
				else if (k.equals("wetnessHalflife")) this.wetnessHalflife = f;
				else if (k.equals("drynessHalflife")) this.drynessHalflife = f;
				else if (k.equals("noiseTextureResolution")) this.noiseRes = Math.max(16, Math.min(1024, (int) f));
			} catch (NumberFormatException e) {
			}
		}
		// which colour buffers the pack uses at all
		String text = all;
		this.used[0] = true;
		for (int i = 0; i < 8; i++) {
			for (String n : BUF_NAMES[i]) {
				if (Pattern.compile("\\b" + n + "\\b").matcher(text).find()) this.used[i] = true;
			}
		}
		for (OFTranslator.Program p : this.progs) markWrites(p);
		for (Pass ps : this.deferred) markWrites(ps == null ? null : ps.p);
		for (Pass ps : this.composite) markWrites(ps == null ? null : ps.p);
	}

	private void markWrites(OFTranslator.Program p) {
		if (p == null) return;
		int m = p.writeMask();
		for (int i = 0; i < 8; i++) {
			if ((m & (1 << i)) != 0) this.used[i] = true;
		}
	}

	static int bufferIndex(String name) {
		for (int i = 0; i < 8; i++) {
			for (String n : BUF_NAMES[i]) {
				if (n.equals(name)) return i;
			}
		}
		return -1;
	}

	private void makeNoise() {
		this.flatNormal = solid(0xFF7F7FFF);
		this.blackTex = solid(0x00000000);
		String path = this.pack.props.get("texture.noise");
		if (path != null) {
			byte[] b = this.pack.bytes(path.trim());
			if (b != null) {
				try {
					net.lax1dude.eaglercraft.opengl.ImageData img = net.minecraft.client.renderer.texture.TextureUtil
							.readBufferedImage(new net.lax1dude.eaglercraft.EaglerInputStream(b));
					this.noise = GlStateManager.generateTexture();
					net.minecraft.client.renderer.texture.TextureUtil.uploadTextureImageAllocate(this.noise, img, true, false);
					return;
				} catch (Throwable t) {
					problems.add("texture.noise: " + t);
				}
			}
		}
		int n = this.noiseRes;
		ByteBuffer buf = EagRuntime.allocateByteBuffer(n * n * 4);
		long seed = 1234567L;
		for (int i = 0; i < n * n * 4; i++) {
			seed = seed * 6364136223846793005L + 1442695040888963407L;
			buf.put((byte) (seed >>> 56));
		}
		buf.flip();
		this.noise = GlStateManager.generateTexture();
		GlStateManager.bindTexture(this.noise);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_REPEAT);
		_wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, n, n, 0, GL_RGBA, GL_UNSIGNED_BYTE, buf);
		EagRuntime.freeByteBuffer(buf);
	}

	private static int solid(int argb) {
		int t = GlStateManager.generateTexture();
		GlStateManager.bindTexture(t);
		ByteBuffer buf = EagRuntime.allocateByteBuffer(4);
		buf.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
		buf.flip();
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
		_wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, buf);
		EagRuntime.freeByteBuffer(buf);
		return t;
	}

	// ------------------------------------------------------------------ buffers

	private void ensureBuffers() {
		int w = this.mc.displayWidth, h = this.mc.displayHeight;
		if (w == this.width && h == this.height && this.gbufferFBO != null) return;
		this.width = w;
		this.height = h;
		if (this.gbufferFBO == null) {
			this.gbufferFBO = _wglCreateFramebuffer();
			this.compositeFBO = _wglCreateFramebuffer();
			this.depth1FBO = _wglCreateFramebuffer();
			this.depth2FBO = _wglCreateFramebuffer();
			this.depth0 = GlStateManager.generateTexture();
			this.depth1 = GlStateManager.generateTexture();
			this.depth2 = GlStateManager.generateTexture();
		}
		for (int d : new int[] { this.depth0, this.depth1, this.depth2 }) {
			GlStateManager.bindTexture(d);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
			_wglTexImage2D(GL_TEXTURE_2D, 0, _GL_DEPTH_COMPONENT32F, w, h, 0, _GL_DEPTH_COMPONENT, GL_FLOAT, (ByteBuffer) null);
		}
		for (int i = 0; i < 8; i++) {
			if (!this.used[i] || i >= this.maxBuffers) continue;
			for (int k = 0; k < 2; k++) {
				if (this.tex[i][k] == -1) this.tex[i][k] = GlStateManager.generateTexture();
				GlStateManager.bindTexture(this.tex[i][k]);
				allocColor(this.formats[i], w, h);
				boolean mip = this.mipmap[i];
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, mip ? GL_LINEAR_MIPMAP_LINEAR : GL_LINEAR);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
				if (mip) _wglGenerateMipmap(GL_TEXTURE_2D);
			}
		}
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.depth1FBO);
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.depth1), 0);
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.depth2FBO);
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.depth2), 0);
		attachGBuffers();
		_wglBindFramebuffer(_GL_FRAMEBUFFER, null);
	}

	private void allocColor(String fmt, int w, int h) {
		String f = fmt == null ? "RGBA8" : fmt.toUpperCase();
		boolean hdr = f.contains("16") || f.contains("32") || f.contains("F") && !f.equals("RGBA8");
		if (f.equals("RGB10_A2")) {
			_wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGB10_A2, w, h, 0, GL_RGBA, GL_UNSIGNED_INT_2_10_10_10_REV, (ByteBuffer) null);
		} else if (hdr && EaglercraftGPU.checkHasHDRFramebufferSupportWithFilter()) {
			EaglercraftGPU.createFramebufferHDR16FTexture(GL_TEXTURE_2D, 0, w, h, GL_RGBA, true);
		} else {
			_wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
		}
	}

	private void attachGBuffers() {
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.gbufferFBO);
		for (int i = 0; i < this.maxBuffers; i++) {
			int t = this.used[i] ? this.tex[i][this.cur[i]] : -1;
			_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_COLOR_ATTACHMENT0 + i, GL_TEXTURE_2D, t == -1 ? null : EaglercraftGPU.getNativeTexture(t), 0);
		}
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.depth0), 0);
	}

	/** glDrawBuffers for a set of colour buffers (bit per buffer) on the bound framebuffer. */
	private void drawBuffers(int mask) {
		int top = 0;
		for (int i = 0; i < this.maxBuffers; i++) {
			if ((mask & (1 << i)) != 0 && (inShadow ? i < 2 : this.used[i])) top = i + 1;
		}
		if (top == 0) {
			_wglDrawBuffers(new int[] { GL_NONE });
			return;
		}
		int[] b = new int[top];
		for (int i = 0; i < top; i++) b[i] = (mask & (1 << i)) != 0 && (inShadow ? i < 2 : this.used[i]) ? _GL_COLOR_ATTACHMENT0 + i : GL_NONE;
		_wglDrawBuffers(b);
	}

	private void ensureShadow() {
		if (this.shadowFBO != null) return;
		this.shadowFBO = _wglCreateFramebuffer();
		this.shadowDepth = GlStateManager.generateTexture();
		this.shadowColor0 = GlStateManager.generateTexture();
		this.shadowColor1 = GlStateManager.generateTexture();
		int r = this.shadowRes;
		GlStateManager.bindTexture(this.shadowDepth);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
		_wglTexImage2D(GL_TEXTURE_2D, 0, _GL_DEPTH_COMPONENT32F, r, r, 0, _GL_DEPTH_COMPONENT, GL_FLOAT, (ByteBuffer) null);
		for (int t : new int[] { this.shadowColor0, this.shadowColor1 }) {
			GlStateManager.bindTexture(t);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
			_wglTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, r, r, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
		}
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.shadowFBO);
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.shadowColor0), 0);
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_COLOR_ATTACHMENT0 + 1, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.shadowColor1), 0);
		_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, EaglercraftGPU.getNativeTexture(this.shadowDepth), 0);
		_wglBindFramebuffer(_GL_FRAMEBUFFER, null);
	}

	void destroy() {
		if (FixedFunctionPipeline.bpIsExtensionProvider(this)) FixedFunctionPipeline.loadExtensionPipeline(null);
		for (Pass p : this.deferred) deletePass(p);
		for (Pass p : this.composite) deletePass(p);
		deletePass(this.finalPass);
		deletePass(this.depthMerge);
		for (int i = 0; i < 8; i++) {
			for (int k = 0; k < 2; k++) {
				if (this.tex[i][k] != -1) GlStateManager.deleteTexture(this.tex[i][k]);
			}
		}
		for (int t : new int[] { this.depth0, this.depth1, this.depth2, this.shadowDepth, this.shadowColor0, this.shadowColor1, this.noise,
				this.flatNormal, this.blackTex }) {
			if (t != -1) GlStateManager.deleteTexture(t);
		}
		for (IFramebufferGL f : new IFramebufferGL[] { this.gbufferFBO, this.compositeFBO, this.depth1FBO, this.depth2FBO, this.shadowFBO }) {
			if (f != null) _wglDeleteFramebuffer(f);
		}
	}

	private static void deletePass(Pass p) {
		if (p != null && p.gl != null) _wglDeleteProgram(p.gl);
	}

	// ------------------------------------------------------------------ the frame (called from EntityRenderer)

	final Frame frame = new Frame();
	long startMillis = System.currentTimeMillis(), lastFrameNanos;

	/** Before the world: the colour buffers, cleared like OptiFine does (gcolor gets the fog colour from the game's clear). */
	public void beginFrame(float partialTicks) {
		ensureBuffers();
		inFrame = true;
		phase = TEXTURED;
		this.frame.update(this, partialTicks);
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.gbufferFBO);
		GlStateManager.viewport(0, 0, this.width, this.height);
		for (int i = 1; i < this.maxBuffers; i++) {
			if (!this.used[i]) continue;
			drawBuffers(1 << i);
			if (i == 1) GlStateManager.clearColor(1.0F, 1.0F, 1.0F, 1.0F);
			else GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
			GlStateManager.clear(GL_COLOR_BUFFER_BIT);
		}
		drawBuffers(1);
		this.drawMask = 1;
		bindWorldTextures();
		GlStateManager.enableExtensionPipeline();
	}

	/** Textures the pack's world programs may read (shadows, noise, the depth before water). */
	private void bindWorldTextures() {
		bind(2, this.flatNormal);
		bind(3, this.blackTex);
		bind(4, this.shadowDepth != -1 ? this.shadowDepth : this.blackTex);
		bind(5, this.shadowDepth != -1 ? this.shadowDepth : this.blackTex);
		bind(11, this.depth1);
		bind(13, this.shadowColor0 != -1 ? this.shadowColor0 : this.blackTex);
		bind(14, this.shadowColor1 != -1 ? this.shadowColor1 : this.blackTex);
		bind(15, this.noise);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
	}

	private static void bind(int unit, int texture) {
		GlStateManager.setActiveTexture(GL_TEXTURE0 + unit);
		GlStateManager.bindTexture(texture);
	}

	public void captureFog() {
		float[] fog = new float[9];
		GlStateManager.bpFogState(fog);
		this.frame.fogColor.set(fog[5], fog[6], fog[7]);
		this.frame.fogMode = fog[0] < 0.5F ? 0 : fog[1] > 0.5F ? 2048 : 9729;
	}

	public String prop(String key) {
		String v = this.pack.props.get(key);
		return v == null ? null : v.trim();
	}

	public String packName() {
		return this.pack.name;
	}

	/** Right after the camera is set up: the pack's matrices. */
	public void captureCamera(float partialTicks) {
		this.frame.camera(this, partialTicks);
	}

	/** After the terrain is set up: the shadow map, if the pack has a shadow program. */
	public void shadowPass(net.minecraft.client.renderer.RenderGlobal rg, Entity view, float partialTicks) {
		if (this.resolved[SHADOW] < 0) return;
		ensureShadow();
		Frame f = this.frame;
		GlStateManager.matrixMode(GL_PROJECTION);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		float d = this.shadowDistance;
		GlStateManager.ortho(-d, d, -d, d, 0.05F, 256.0F);
		f.shadowProj.load(GlStateManager.getProjectionReference());
		GlStateManager.matrixMode(GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.translate(0.0F, 0.0F, -100.0F);
		GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
		float angle = f.celestialAngle * -360.0F;
		float interval = this.shadowInterval > 0 ? angle % this.shadowInterval - this.shadowInterval * 0.5F : 0.0F;
		GlStateManager.rotate((f.sunAngle <= 0.5F ? angle : angle + 180.0F) - interval, 0.0F, 0.0F, 1.0F);
		GlStateManager.rotate(this.sunPathRotation, 1.0F, 0.0F, 0.0F);
		float t = this.shadowInterval, t2 = t / 2.0F;
		if (t > 0) GlStateManager.translate((float) (f.camX % t) - t2, (float) (f.camY % t) - t2, (float) (f.camZ % t) - t2);
		f.shadowMV.load(GlStateManager.getModelViewReference());
		Matrix4f.invert(f.shadowProj, f.shadowProjInv);
		Matrix4f.invert(f.shadowMV, f.shadowMVInv);

		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.shadowFBO);
		inShadow = true;
		GlStateManager.viewport(0, 0, this.shadowRes, this.shadowRes);
		drawBuffers(3);
		GlStateManager.clearColor(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
		this.drawMask = -1;
		bind(4, this.blackTex);
		bind(5, this.blackTex);
		bind(13, this.blackTex);
		bind(14, this.blackTex);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		net.minecraft.util.math.AxisAlignedBB box = new net.minecraft.util.math.AxisAlignedBB(f.camX - d, f.camY - d, f.camZ - d, f.camX + d,
				f.camY + d, f.camZ + d);
		this.mc.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
		net.minecraft.client.renderer.RenderGlobal.ChunkCullAdapter all = c -> false;
		this.mc.entityRenderer.enableLightmap();
		rg.renderBlockLayerShadow(net.minecraft.util.BlockRenderLayer.SOLID, box, all);
		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(516, 0.1F);
		rg.renderBlockLayerShadow(net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED, box, all);
		rg.renderBlockLayerShadow(net.minecraft.util.BlockRenderLayer.CUTOUT, box, all);
		final double cx = f.camX, cy = f.camY, cz = f.camZ;
		final double d2 = d * d;
		rg.renderShadowLODEntities(view, partialTicks, c -> false, (c, rm, e) -> e.getDistanceSq(cx, cy, cz) > d2);
		this.mc.entityRenderer.disableLightmap();
		inShadow = false;
		GlStateManager.matrixMode(GL_PROJECTION);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(GL_MODELVIEW);
		GlStateManager.popMatrix();
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.gbufferFBO);
		GlStateManager.viewport(0, 0, this.width, this.height);
		this.drawMask = -1;
		bindWorldTextures();
	}

	/** Before water: depthtex1 (no translucent), then the deferred passes. */
	public void beforeTranslucent() {
		blitDepth(this.depth1FBO);
		boolean any = false;
		for (Pass p : this.deferred) any |= p != null;
		if (any) {
			GlStateManager.disableExtensionPipeline();
			runPasses(this.deferred);
			GlStateManager.enableExtensionPipeline();
			attachGBuffers();
			GlStateManager.viewport(0, 0, this.width, this.height);
			this.drawMask = -1;
			GlStateManager.enableDepth();
			GlStateManager.depthMask(true);
			bindWorldTextures();
		}
	}

	/** Before the hand: depthtex2 (the world without the hand). */
	public void beforeHand() {
		blitDepth(this.depth2FBO);
	}

	/** After the hand: put the world's depth back around it (min of the two), so composite passes see both. */
	public void afterHand() {
		if (this.depthMerge == null) return;
		GlStateManager.disableExtensionPipeline();
		EaglercraftGPU.bindGLShaderProgram(this.depthMerge.gl);
		bind(12, this.depth2);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
		this.depthMerge.u.samplers();
		GlStateManager.colorMask(false, false, false, false);
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.depthFunc(GL_LESS);
		GlStateManager.disableBlend();
		DrawUtils.drawStandardQuad2D();
		GlStateManager.depthFunc(GL_LEQUAL);
		GlStateManager.colorMask(true, true, true, true);
		GlStateManager.enableExtensionPipeline();
	}

	private void blitDepth(IFramebufferGL to) {
		_wglBindFramebuffer(_GL_READ_FRAMEBUFFER, this.gbufferFBO);
		_wglBindFramebuffer(_GL_DRAW_FRAMEBUFFER, to);
		_wglBlitFramebuffer(0, 0, this.width, this.height, 0, 0, this.width, this.height, GL_DEPTH_BUFFER_BIT, GL_NEAREST);
		_wglBindFramebuffer(_GL_FRAMEBUFFER, this.gbufferFBO);
	}

	/** After the world: composite passes and the final pass to the screen. */
	/** Test builds: what the last frame looked like at each stage. */
	public static boolean debug;
	public static String debugInfo = "";
	public static int framesDrawn;

	/** Test builds: the translated sources of a world program. */
	public static String debugSource(int prog) {
		if (instance == null) return "";
		String[] s = instance.getShaderSource(0, prog, null);
		return "----VSH\n" + s[0] + "\n----FSH\n" + s[1];
	}
	private int debugDraws;

	private String probe(IFramebufferGL fb) {
		_wglBindFramebuffer(_GL_FRAMEBUFFER, fb);
		net.lax1dude.eaglercraft.internal.buffer.ByteBuffer b = net.lax1dude.eaglercraft.EagRuntime.allocateByteBuffer(4);
		String st = fb == null ? "screen" : Integer.toHexString(_wglCheckFramebufferStatus(_GL_FRAMEBUFFER));
		_wglReadPixels(this.width / 2, this.height / 2, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, b);
		String r = st + " px=" + (b.get(0) & 255) + "," + (b.get(1) & 255) + "," + (b.get(2) & 255) + "," + (b.get(3) & 255) + " err=" + _wglGetError();
		net.lax1dude.eaglercraft.EagRuntime.freeByteBuffer(b);
		return r;
	}

	public void endFrame() {
		GlStateManager.disableExtensionPipeline();
		inFrame = false;
		phase = TEXTURED;
		framesDrawn++;
		String dbg = null;
		if (debug) dbg = "draws=" + this.debugDraws + " gbuf[" + probe(this.gbufferFBO) + "]";
		this.debugDraws = 0;
		runPasses(this.composite);
		// final -> screen
		_wglBindFramebuffer(_GL_FRAMEBUFFER, null);
		GlStateManager.viewport(0, 0, this.width, this.height);
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		GlStateManager.disableBlend();
		GlStateManager.disableCull();
		if (this.finalPass != null) {
			EaglercraftGPU.bindGLShaderProgram(this.finalPass.gl);
			bindPassTextures();
			this.finalPass.u.upload(this.frame);
			DrawUtils.drawStandardQuad2D();
		}
		if (dbg != null) {
			_wglBindFramebuffer(_GL_FRAMEBUFFER, this.compositeFBO);
			dbg += " comp[" + Integer.toHexString(_wglCheckFramebufferStatus(_GL_FRAMEBUFFER)) + "] final=" + (this.finalPass != null) + " screen[" + probe(null) + "] used=" + java.util.Arrays.toString(this.used) + " max=" + this.maxBuffers + " progs=" + java.util.Arrays.toString(this.resolved);
			debugInfo = dbg;
		}
		for (int u = 2; u < 16; u++) bind(u, -1);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.enableCull();
		GlStateManager.viewport(0, 0, this.mc.displayWidth, this.mc.displayHeight);
	}

	private void runPasses(Pass[] passes) {
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		GlStateManager.disableBlend();
		GlStateManager.disableCull();
		GlStateManager.disableAlpha();
		GlStateManager.viewport(0, 0, this.width, this.height);
		for (Pass p : passes) {
			if (p == null) continue;
			int mask = p.p.writeMask();
			_wglBindFramebuffer(_GL_FRAMEBUFFER, this.compositeFBO);
			for (int i = 0; i < this.maxBuffers; i++) {
				int t = (mask & (1 << i)) != 0 && this.used[i] ? this.tex[i][1 - this.cur[i]] : -1;
				_wglFramebufferTexture2D(_GL_FRAMEBUFFER, _GL_COLOR_ATTACHMENT0 + i, GL_TEXTURE_2D, t == -1 ? null : EaglercraftGPU.getNativeTexture(t), 0);
			}
			drawBuffers(mask);
			EaglercraftGPU.bindGLShaderProgram(p.gl);
			bindPassTextures();
			p.u.upload(this.frame);
			DrawUtils.drawStandardQuad2D();
			for (int i = 0; i < 8; i++) {
				if ((mask & (1 << i)) != 0 && this.used[i]) {
					this.cur[i] = 1 - this.cur[i];
					if (this.mipmap[i]) {
						GlStateManager.setActiveTexture(GL_TEXTURE0);
						GlStateManager.bindTexture(this.tex[i][this.cur[i]]);
						_wglGenerateMipmap(GL_TEXTURE_2D);
					}
				}
			}
		}
		attachGBuffers(); // the flipped buffers are what the next frame's world draws into
		GlStateManager.enableAlpha();
	}

	private void bindPassTextures() {
		bind(0, texOf(0));
		bind(1, texOf(1));
		bind(2, texOf(2));
		bind(3, texOf(3));
		bind(7, texOf(4));
		bind(8, texOf(5));
		bind(9, texOf(6));
		bind(10, texOf(7));
		bind(6, this.depth0);
		bind(11, this.depth1);
		bind(12, this.depth2);
		bind(4, this.shadowDepth != -1 ? this.shadowDepth : this.blackTex);
		bind(5, this.shadowDepth != -1 ? this.shadowDepth : this.blackTex);
		bind(13, this.shadowColor0 != -1 ? this.shadowColor0 : this.blackTex);
		bind(14, this.shadowColor1 != -1 ? this.shadowColor1 : this.blackTex);
		bind(15, this.noise);
		GlStateManager.setActiveTexture(GL_TEXTURE0);
	}

	private int texOf(int i) {
		return this.used[i] && this.tex[i][this.cur[i]] != -1 ? this.tex[i][this.cur[i]] : this.blackTex;
	}

	/** Sampler name -> texture unit. */
	static int unitFor(String name, boolean fullscreen) {
		if (name.startsWith("bp_")) name = name.substring(3);
		if (fullscreen) {
			int b = bufferIndex(name);
			if (name.equals("texture")) b = 0;
			if (b >= 0) return b < 4 ? b : b + 3;
			if (name.equals("depthtex0") || name.equals("gdepthtex")) return 6;
			if (name.equals("depthtex1")) return 11;
			if (name.equals("depthtex2")) return 12;
		} else {
			if (name.equals("texture") || name.equals("gtexture") || name.equals("tex")) return 0;
			if (name.equals("lightmap")) return 1;
			if (name.equals("normals")) return 2;
			if (name.equals("specular")) return 3;
			if (name.equals("depthtex1")) return 11;
		}
		if (name.equals("shadow") || name.equals("watershadow") || name.equals("shadowtex0")) return 4;
		if (name.equals("shadowtex1")) return 5;
		if (name.equals("shadowcolor") || name.equals("shadowcolor0")) return 13;
		if (name.equals("shadowcolor1")) return 14;
		if (name.equals("noisetex")) return 15;
		return -1;
	}

	// ------------------------------------------------------------------ IExtPipelineCompiler (the world programs)

	public String[] getShaderSource(int stateCoreBits, int stateExtBits, Object[] userPointer) {
		OFTranslator.Program p = this.progs[Math.min(stateExtBits, this.progs.length - 1)];
		if (p == null) p = this.progs[BUILTIN_LIT];
		return new String[] { OFTranslator.gbuffersVertex(p), OFTranslator.gbuffersFragment(p) };
	}

	public int getExtensionStatesCount() {
		return 5;
	}

	public int getCurrentExtensionStateBits(int stateCoreBits) {
		if (inShadow) return this.resolved[SHADOW] >= 0 ? this.resolved[SHADOW] : BUILTIN_TEXTURED;
		boolean tex = (stateCoreBits & 16) != 0; // texture 2D enabled
		int ph = phase;
		if (ph == SKY) ph = tex ? SKYTEXTURED : SKYBASIC;
		else if (!tex && ph != SKYBASIC) ph = BASIC;
		return this.resolved[ph];
	}

	public int getCoreStateMask(int stateExtBits) {
		return 16 | 32 | 64; // + the attribute bits (always): texture on (the texture matrix is only uploaded then), lightmap on, alpha test
	}

	public void initializeNewShader(IProgramGL compiledProg, int stateCoreBits, int stateExtBits, Object[] userPointer) {
		OFTranslator.Program p = this.progs[Math.min(stateExtBits, this.progs.length - 1)];
		if (p == null) p = this.progs[BUILTIN_LIT];
		EaglercraftGPU.bindGLShaderProgram(compiledProg);
		userPointer[0] = new Uniforms(this, compiledProg, p, false);
	}

	public void updatePipeline(IProgramGL compiledProg, int stateCoreBits, int stateExtBits, Object[] userPointer) {
		Uniforms u = (Uniforms) userPointer[0];
		this.debugDraws++;
		u.upload(this.frame);
		u.perDraw();
		int mask = u.program.writeMask();
		if (mask != this.drawMask) {
			this.drawMask = mask;
			drawBuffers(mask);
		}
	}

	public void destroyPipeline(IProgramGL shaderProgram, int stateCoreBits, int stateExtBits, Object[] userPointer) {
	}

	// ------------------------------------------------------------------ per-frame values

	static final class Frame {
		int serial;
		final Matrix4f mv = new Matrix4f(), mvInv = new Matrix4f(), proj = new Matrix4f(), projInv = new Matrix4f(), prevMv = new Matrix4f(),
				prevProj = new Matrix4f(), shadowProj = new Matrix4f(), shadowProjInv = new Matrix4f(), shadowMV = new Matrix4f(),
				shadowMVInv = new Matrix4f();
		double camX, camY, camZ, prevX, prevY, prevZ;
		float celestialAngle, sunAngle, shadowAngle, rain, wetness, frameTime, frameTimeCounter, aspect, near = 0.05F, far, eyeAltitude,
				centerDepth = 1.0F, nightVision, blindness, screenBrightness;
		int worldTime, worldDay, moonPhase, frameCounter, isEyeInWater, heldItemId, heldLight, heldItemId2, heldLight2, fogMode;
		float eyeBlock, eyeSky, eyeBlockSmooth, eyeSkySmooth;
		final Vector3f sun = new Vector3f(), moon = new Vector3f(), shadowLight = new Vector3f(), up = new Vector3f(), fogColor = new Vector3f(),
				skyColor = new Vector3f();
		long lastNanos;

		void update(OFRenderer r, float pt) {
			this.serial++;
			this.frameCounter = (this.frameCounter + 1) % 720720;
			long now = System.nanoTime();
			this.frameTime = this.lastNanos == 0 ? 0.016F : Math.min(1.0F, (now - this.lastNanos) / 1.0E9F);
			this.lastNanos = now;
			this.frameTimeCounter = ((System.currentTimeMillis() - r.startMillis) % 3600000L) / 1000.0F;
			Minecraft mc = r.mc;
			net.minecraft.world.World w = mc.world;
			Entity e = mc.getRenderViewEntity();
			if (w == null || e == null) return;
			this.prevX = this.camX;
			this.prevY = this.camY;
			this.prevZ = this.camZ;
			this.camX = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
			this.camY = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
			this.camZ = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
			this.eyeAltitude = (float) (this.camY + e.getEyeHeight());
			this.celestialAngle = w.getCelestialAngle(pt);
			this.sunAngle = this.celestialAngle < 0.75F ? this.celestialAngle + 0.25F : this.celestialAngle - 0.75F;
			this.shadowAngle = this.sunAngle <= 0.5F ? this.sunAngle : this.sunAngle - 0.5F;
			this.worldTime = (int) (w.getWorldTime() % 24000L);
			this.worldDay = (int) (w.getWorldTime() / 24000L);
			this.moonPhase = w.getMoonPhase();
			this.rain = w.getRainStrength(pt);
			float half = this.rain > this.wetness ? r.wetnessHalflife : r.drynessHalflife;
			this.wetness += (this.rain - this.wetness) * (1.0F - (float) Math.exp(-this.frameTime * 20.0F / Math.max(1.0F, half) * 0.693F));
			this.aspect = (float) mc.displayWidth / (float) Math.max(1, mc.displayHeight);
			this.far = mc.gameSettings.renderDistanceChunks * 16.0F;
			net.minecraft.block.state.IBlockState in = net.minecraft.client.renderer.ActiveRenderInfo.getBlockStateAtEntityViewpoint(w, e, pt);
			this.isEyeInWater = in.getMaterial() == net.minecraft.block.material.Material.WATER ? 1 : in.getMaterial() == net.minecraft.block.material.Material.LAVA ? 2 : 0;
			BlockPos eye = new BlockPos(this.camX, this.eyeAltitude, this.camZ);
			this.eyeBlock = w.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, eye) * 16.0F;
			this.eyeSky = w.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, eye) * 16.0F;
			float k = 1.0F - (float) Math.exp(-this.frameTime / Math.max(0.01F, r.eyeBrightnessHalflife) * 0.693F);
			this.eyeBlockSmooth += (this.eyeBlock - this.eyeBlockSmooth) * k;
			this.eyeSkySmooth += (this.eyeSky - this.eyeSkySmooth) * k;
			this.nightVision = e instanceof EntityLivingBase && ((EntityLivingBase) e).isPotionActive(net.minecraft.init.MobEffects.NIGHT_VISION) ? 1.0F : 0.0F;
			this.blindness = e instanceof EntityLivingBase && ((EntityLivingBase) e).isPotionActive(net.minecraft.init.MobEffects.BLINDNESS) ? 1.0F : 0.0F;
			this.screenBrightness = mc.gameSettings.gammaSetting;
			this.heldItemId = this.heldLight = this.heldItemId2 = this.heldLight2 = 0;
			if (e instanceof EntityLivingBase) {
				net.minecraft.item.ItemStack a = ((EntityLivingBase) e).getHeldItemMainhand(), b = ((EntityLivingBase) e).getHeldItemOffhand();
				if (!a.func_190926_b()) {
					this.heldItemId = net.minecraft.item.Item.getIdFromItem(a.getItem());
					this.heldLight = lightOf(a);
				}
				if (!b.func_190926_b()) {
					this.heldItemId2 = net.minecraft.item.Item.getIdFromItem(b.getItem());
					this.heldLight2 = lightOf(b);
				}
			}
			net.minecraft.util.math.Vec3d sky = w.getSkyColor(e, pt);
			this.skyColor.set((float) sky.xCoord, (float) sky.yCoord, (float) sky.zCoord);
			// what's under the crosshair, for depth-of-field focusing
			net.minecraft.util.math.RayTraceResult hit = e.rayTrace(this.far, pt);
			float dist = hit != null && hit.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.MISS
					? (float) hit.hitVec.distanceTo(e.getPositionEyes(pt)) : this.far;
			float n = this.near, fr = this.far * 2.0F * MathHelper.SQRT_2;
			float depth = MathHelper.clamp(((fr + n) / (fr - n) - 2.0F * fr * n / ((fr - n) * Math.max(n, dist))) * 0.5F + 0.5F, 0.0F, 1.0F);
			float kc = 1.0F - (float) Math.exp(-this.frameTime / Math.max(0.01F, r.centerDepthHalflife) * 0.693F);
			this.centerDepth += (depth - this.centerDepth) * kc;
		}

		private static int lightOf(net.minecraft.item.ItemStack s) {
			if (s.getItem() instanceof net.minecraft.item.ItemBlock) {
				return ((net.minecraft.item.ItemBlock) s.getItem()).getBlock().getDefaultState().getLightValue();
			}
			return 0;
		}

		void camera(OFRenderer r, float pt) {
			this.prevMv.load(this.mv);
			this.prevProj.load(this.proj);
			this.mv.load(GlStateManager.getModelViewReference());
			this.proj.load(GlStateManager.getProjectionReference());
			Matrix4f.invert(this.mv, this.mvInv);
			Matrix4f.invert(this.proj, this.projInv);
			// sun & moon in view space (as OptiFine: rotate -90 Y, sunPathRotation Z, the sky's angle X)
			Matrix4f m = new Matrix4f(this.mv);
			m.rotate(-90.0F * 0.017453292F, new Vector3f(0.0F, 1.0F, 0.0F));
			m.rotate(r.sunPathRotation * 0.017453292F, new Vector3f(0.0F, 0.0F, 1.0F));
			m.rotate(this.celestialAngle * 360.0F * 0.017453292F, new Vector3f(1.0F, 0.0F, 0.0F));
			Vector4f s = Matrix4f.transform(m, new Vector4f(0.0F, 100.0F, 0.0F, 0.0F), null);
			this.sun.set(s.x, s.y, s.z);
			this.moon.set(-s.x, -s.y, -s.z);
			if (this.sunAngle <= 0.5F) this.shadowLight.set(this.sun);
			else this.shadowLight.set(this.moon);
			Vector4f u = Matrix4f.transform(this.mv, new Vector4f(0.0F, 100.0F, 0.0F, 0.0F), null);
			this.up.set(u.x, u.y, u.z);
		}
	}

	// ------------------------------------------------------------------ uniforms

	static final class Uniforms {
		final OFRenderer r;
		final IProgramGL prog;
		final OFTranslator.Program program;
		final boolean fullscreen;
		final List<Object[]> entries = new ArrayList<Object[]>(); // {name, type, IUniformGL}
		final Map<String, Integer> samplers = new HashMap<String, Integer>();
		final IUniformGL fogColor, fogDensity, fogStart, fogEnd, fogScale, lmMat, tc0, tc1;
		int lastSerial = -1;
		static final FloatBuffer MAT = EagRuntime.allocateFloatBuffer(16);
		static final float[] FOG = new float[9];
		static final Pattern DECL = Pattern.compile("\\buniform\\s+(?:(?:highp|mediump|lowp)\\s+)?(\\w+)\\s+([\\w\\s,]+?)\\s*;");

		Uniforms(OFRenderer r, IProgramGL prog, OFTranslator.Program p, boolean fullscreen) {
			this.r = r;
			this.prog = prog;
			this.program = p;
			this.fullscreen = fullscreen;
			Matcher m = DECL.matcher(p.allText);
			while (m.find()) {
				String type = m.group(1);
				for (String name : m.group(2).split(",")) {
					name = name.trim();
					if (name.isEmpty()) continue;
					String glName = renamed(name);
					IUniformGL loc = _wglGetUniformLocation(prog, glName);
					if (loc == null) continue;
					if (type.startsWith("sampler")) {
						int unit = unitFor(name, fullscreen);
						if (unit >= 0) {
							_wglUniform1i(loc, unit);
							this.samplers.put(glName, Integer.valueOf(unit));
						}
					} else {
						this.entries.add(new Object[] { name, type, loc });
					}
				}
			}
			this.fogColor = _wglGetUniformLocation(prog, "bp_Fog.color");
			this.fogDensity = _wglGetUniformLocation(prog, "bp_Fog.density");
			this.fogStart = _wglGetUniformLocation(prog, "bp_Fog.start");
			this.fogEnd = _wglGetUniformLocation(prog, "bp_Fog.end");
			this.fogScale = _wglGetUniformLocation(prog, "bp_Fog.scale");
			this.lmMat = fullscreen ? null : _wglGetUniformLocation(prog, "bp_lightmapMatrix");
			this.tc0 = fullscreen ? null : _wglGetUniformLocation(prog, "bp_texCoords0");
			this.tc1 = fullscreen ? null : _wglGetUniformLocation(prog, "bp_texCoords1");
		}

		static String renamed(String name) {
			if (name.equals("texture")) return "bp_texture";
			for (String r : OFTranslator.RESERVED) {
				if (r.equals(name)) return "bp_" + name;
			}
			return name;
		}

		/** Re-set the sampler units (the program is bound). */
		void samplers() {
			for (Map.Entry<String, Integer> e : this.samplers.entrySet()) {
				IUniformGL loc = _wglGetUniformLocation(this.prog, e.getKey());
				if (loc != null) _wglUniform1i(loc, e.getValue().intValue());
			}
		}

		/** Per-draw values: fog and the lightmap/texture coordinates set with glMultiTexCoord. */
		void perDraw() {
			if (this.fogColor != null || this.fogStart != null || this.fogDensity != null) {
				GlStateManager.bpFogState(FOG);
				float start = FOG[3], end = FOG[4];
				if (FOG[0] < 0.5F) {
					start = 1.0E7F;
					end = 2.0E7F;
				}
				if (this.fogColor != null) _wglUniform4f(this.fogColor, FOG[5], FOG[6], FOG[7], FOG[8]);
				if (this.fogDensity != null) _wglUniform1f(this.fogDensity, FOG[0] < 0.5F ? 0.0F : FOG[2]);
				if (this.fogStart != null) _wglUniform1f(this.fogStart, start);
				if (this.fogEnd != null) _wglUniform1f(this.fogEnd, end);
				if (this.fogScale != null) _wglUniform1f(this.fogScale, 1.0F / Math.max(0.001F, end - start));
			}
			if (this.lmMat != null) matrix(this.lmMat, GlStateManager.bpTextureMatrix(1));
			if (this.tc0 != null) _wglUniform2f(this.tc0, GlStateManager.getTexCoordX(0), GlStateManager.getTexCoordY(0));
			if (this.tc1 != null) _wglUniform2f(this.tc1, GlStateManager.getTexCoordX(1), GlStateManager.getTexCoordY(1));
		}

		void upload(Frame f) {
			if (this.lastSerial == f.serial) return;
			this.lastSerial = f.serial;
			for (Object[] e : this.entries) set((String) e[0], (String) e[1], (IUniformGL) e[2], f);
			if (this.fullscreen) perDraw();
		}

		private void set(String n, String type, IUniformGL loc, Frame f) {
			switch (n) {
			case "gbufferModelView": matrix(loc, f.mv); return;
			case "gbufferModelViewInverse": matrix(loc, f.mvInv); return;
			case "gbufferProjection": matrix(loc, f.proj); return;
			case "gbufferProjectionInverse": matrix(loc, f.projInv); return;
			case "gbufferPreviousModelView": matrix(loc, f.prevMv); return;
			case "gbufferPreviousProjection": matrix(loc, f.prevProj); return;
			case "shadowProjection": matrix(loc, f.shadowProj); return;
			case "shadowProjectionInverse": matrix(loc, f.shadowProjInv); return;
			case "shadowModelView": matrix(loc, f.shadowMV); return;
			case "shadowModelViewInverse": matrix(loc, f.shadowMVInv); return;
			case "cameraPosition": vec(loc, type, (float) f.camX, (float) f.camY, (float) f.camZ); return;
			case "previousCameraPosition": vec(loc, type, (float) f.prevX, (float) f.prevY, (float) f.prevZ); return;
			case "sunPosition": vec(loc, type, f.sun.x, f.sun.y, f.sun.z); return;
			case "moonPosition": vec(loc, type, f.moon.x, f.moon.y, f.moon.z); return;
			case "shadowLightPosition": vec(loc, type, f.shadowLight.x, f.shadowLight.y, f.shadowLight.z); return;
			case "upPosition": vec(loc, type, f.up.x, f.up.y, f.up.z); return;
			case "fogColor": vec(loc, type, f.fogColor.x, f.fogColor.y, f.fogColor.z); return;
			case "skyColor": vec(loc, type, f.skyColor.x, f.skyColor.y, f.skyColor.z); return;
			case "eyeBrightness": vec2(loc, type, f.eyeBlock, f.eyeSky); return;
			case "eyeBrightnessSmooth": vec2(loc, type, f.eyeBlockSmooth, f.eyeSkySmooth); return;
			case "terrainTextureSize": case "atlasSize": vec2(loc, type, r.mc.getTextureMapBlocks().getWidth(), r.mc.getTextureMapBlocks().getHeight()); return;
			case "entityColor": if (type.equals("vec4")) _wglUniform4f(loc, 0.0F, 0.0F, 0.0F, 0.0F); return;
			default: break;
			}
			float v;
			switch (n) {
			case "worldTime": v = f.worldTime; break;
			case "worldDay": v = f.worldDay; break;
			case "moonPhase": v = f.moonPhase; break;
			case "frameCounter": v = f.frameCounter; break;
			case "frameTime": v = f.frameTime; break;
			case "frameTimeCounter": v = f.frameTimeCounter; break;
			case "sunAngle": v = f.sunAngle; break;
			case "shadowAngle": v = f.shadowAngle; break;
			case "rainStrength": v = f.rain; break;
			case "wetness": v = f.wetness; break;
			case "aspectRatio": v = f.aspect; break;
			case "viewWidth": v = r.width; break;
			case "viewHeight": v = r.height; break;
			case "near": v = f.near; break;
			case "far": v = f.far; break;
			case "eyeAltitude": v = f.eyeAltitude; break;
			case "centerDepthSmooth": v = f.centerDepth; break;
			case "isEyeInWater": v = f.isEyeInWater; break;
			case "nightVision": v = f.nightVision; break;
			case "blindness": v = f.blindness; break;
			case "screenBrightness": v = f.screenBrightness; break;
			case "hideGUI": v = r.mc.gameSettings.hideGUI ? 1 : 0; break;
			case "heldItemId": v = f.heldItemId; break;
			case "heldBlockLightValue": v = f.heldLight; break;
			case "heldItemId2": v = f.heldItemId2; break;
			case "heldBlockLightValue2": v = f.heldLight2; break;
			case "fogMode": v = f.fogMode; break;
			case "entityId": case "blockEntityId": v = -1; break;
			case "terrainIconSize": v = 16; break;
			default: return;
			}
			if (type.equals("int") || type.equals("bool")) _wglUniform1i(loc, (int) v);
			else if (type.equals("float")) _wglUniform1f(loc, v);
		}

		private static void matrix(IUniformGL loc, Matrix4f m) {
			MAT.clear();
			m.store(MAT);
			MAT.flip();
			_wglUniformMatrix4fv(loc, false, MAT);
		}

		private static void vec(IUniformGL loc, String type, float x, float y, float z) {
			if (type.equals("vec3")) _wglUniform3f(loc, x, y, z);
			else if (type.equals("ivec3")) _wglUniform3i(loc, (int) x, (int) y, (int) z);
			else if (type.equals("vec4")) _wglUniform4f(loc, x, y, z, 1.0F);
		}

		private static void vec2(IUniformGL loc, String type, float x, float y) {
			if (type.equals("ivec2")) _wglUniform2i(loc, (int) x, (int) y);
			else if (type.equals("vec2")) _wglUniform2f(loc, x, y);
		}
	}
}
