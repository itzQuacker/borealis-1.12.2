package net.lax1dude.eaglercraft.opengl.ext.optifine;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.lax1dude.eaglercraft.internal.IProgramGL;
import net.lax1dude.eaglercraft.internal.IShaderGL;
import net.lax1dude.eaglercraft.opengl.GLSLHeader;

/**
 * Borealis: turns an OptiFine (1.8 era, desktop GLSL 1.20/1.30 "compatibility") shader program
 * into WebGL 2 GLSL ES 3.00. The pack's code is kept as is where possible; OptiFine's built-ins
 * (gl_Vertex, gl_ModelViewMatrix, gl_FragData, texture2D, shadow2D...) are mapped onto what this
 * client provides, and the usual desktop-only habits that WebGL refuses (int literals in float
 * maths, globals initialised from uniforms, redefined built-in functions...) are fixed by
 * compiling and reading the compiler's errors.
 */
public final class OFTranslator {

	private OFTranslator() {
	}

	/** A translated program: a vertex and a fragment shader body. */
	public static final class Program {
		public final String name;
		public final boolean fullscreen;
		final List<String> vsh = new ArrayList<String>();
		final List<String> fsh = new ArrayList<String>();
		final List<String[]> vshHoist = new ArrayList<String[]>(), fshHoist = new ArrayList<String[]>();
		final List<String[]> attribGlobals = new ArrayList<String[]>(); // {type, name} of mc_Entity & co
		boolean usesFrontColor, usesTexCoord, usesFogCoord;
		/** which gl_FragData indices the fragment shader writes */
		final Set<Integer> outputs = new LinkedHashSet<Integer>();
		/** for gl_FragData[i]: the colour buffer (colortex) it goes to */
		public int[] drawBuffers = new int[] { 0 };
		/** the names in the sources (to know which uniforms to look up) */
		public String allText = "";
		public String error;

		Program(String name, boolean fullscreen) {
			this.name = name;
			this.fullscreen = fullscreen;
		}

		/** Which colour buffers this program writes (bit per colortex). */
		public int writeMask() {
			int m = 0;
			for (int i : this.outputs) {
				if (i < this.drawBuffers.length) m |= 1 << this.drawBuffers[i];
			}
			return m;
		}
	}

	static final String[] RESERVED = { "sample", "common", "partition", "active", "asm", "class", "union", "enum", "typedef", "template", "this",
			"goto", "inline", "noinline", "public", "static", "extern", "external", "interface", "long", "short", "double", "half", "fixed",
			"unsigned", "superp", "input", "output", "filter", "sizeof", "cast", "namespace", "using", "resource", "patch", "subroutine",
			"coherent", "restrict", "readonly", "writeonly", "buffer", "shared", "precise", "image2D", "hvec2", "hvec3", "hvec4", "fvec2",
			"fvec3", "fvec4" };

	private static final Pattern DRAWBUFFERS = Pattern.compile("/\\*\\s*DRAWBUFFERS\\s*:\\s*([0-9]+)\\s*\\*/");
	private static final Pattern RENDERTARGETS = Pattern.compile("/\\*\\s*RENDERTARGETS\\s*:\\s*([0-9][0-9,\\s]*)\\*/");
	private static final Pattern ATTRIB_GLOBAL = Pattern
			.compile("(?m)^\\s*(?:attribute|in)\\s+(?:(?:highp|mediump|lowp)\\s+)?(\\w+)\\s+(mc_Entity|mc_midTexCoord|at_tangent|at_midBlock)\\s*;");
	private static final Pattern UNIFORM_INIT = Pattern.compile("(?m)^(\\s*uniform\\s+[^;=]+?)\\s*=\\s*[^;]+;");
	private static final Pattern FRAGDATA = Pattern.compile("\\bgl_FragData\\s*\\[\\s*([0-7])\\s*\\]");
	private static final Pattern ERROR = Pattern.compile("ERROR:\\s*\\d+:(\\d+):\\s*(.*)");
	private static final Pattern INT_LITERAL = Pattern.compile("(?<![\\w.])(\\d+)(?![\\w.])");

	/** Strip comments (keeping the line breaks so line numbers stay right). */
	static String stripComments(String s) {
		StringBuilder b = new StringBuilder(s.length());
		int n = s.length();
		for (int i = 0; i < n; i++) {
			char c = s.charAt(i);
			if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
				while (i < n && s.charAt(i) != '\n') i++;
				if (i < n) b.append('\n');
			} else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
				i += 2;
				while (i < n && !(s.charAt(i) == '*' && i + 1 < n && s.charAt(i + 1) == '/')) {
					if (s.charAt(i) == '\n') b.append('\n');
					i++;
				}
				i++;
				b.append(' ');
			} else {
				b.append(c);
			}
		}
		return b.toString();
	}

	private static String common(String s) {
		s = s.replaceAll("(?m)^\\s*#\\s*(version|extension)\\b.*$", "");
		for (String r : RESERVED) s = s.replaceAll("\\b" + r + "\\b", "bp_" + r);
		s = s.replaceAll("\\btexture\\b(?!\\s*\\()", "bp_texture"); // a sampler called "texture" (most packs) vs the GLSL 3 function
		s = s.replaceAll("\\btexture2DLod\\s*\\(", "textureLod(");
		s = s.replaceAll("\\btexture2DGradARB\\s*\\(", "textureGrad(");
		s = s.replaceAll("\\btexture2DGrad\\s*\\(", "textureGrad(");
		s = s.replaceAll("\\btexture2DProj\\s*\\(", "textureProj(");
		s = s.replaceAll("\\btexture2D\\s*\\(", "texture(");
		s = s.replaceAll("\\btexture3D\\s*\\(", "texture(");
		s = s.replaceAll("\\btextureCube\\s*\\(", "texture(");
		s = s.replaceAll("\\btexelFetch2D\\s*\\(", "texelFetch(");
		s = s.replaceAll("\\bshadow2DLod\\s*\\(", "bp_shadow2DLod(");
		s = s.replaceAll("\\bshadow2D\\s*\\(", "bp_shadow2D(");
		s = s.replaceAll("\\bsampler2DShadow\\b", "sampler2D");
		s = s.replaceAll("\\bgl_FogFragCoord\\b", "bp_FogFragCoord");
		s = s.replaceAll("\\bgl_TexCoord\\b", "bp_TexCoord");
		s = s.replaceAll("\\bgl_Fog\\b", "bp_Fog");
		s = UNIFORM_INIT.matcher(s).replaceAll("$1;");
		s = s.replaceAll("\\bvoid\\s+main\\s*\\(\\s*(void)?\\s*\\)", "void bp_pack_main()");
		return s;
	}

	/** Translates one OptiFine program. {@code vsrc}/{@code fsrc} are the sources with #includes already in. */
	public static Program translate(String name, String vsrc, String fsrc, boolean fullscreen) {
		Program p = new Program(name, fullscreen);
		// DRAWBUFFERS / RENDERTARGETS (in a comment, so before stripping)
		int[] db = null;
		Matcher m = RENDERTARGETS.matcher(fsrc);
		if (m.find()) {
			String[] parts = m.group(1).trim().split("[,\\s]+");
			db = new int[parts.length];
			for (int i = 0; i < parts.length; i++) db[i] = Math.min(7, Math.max(0, Integer.parseInt(parts[i])));
		} else {
			m = DRAWBUFFERS.matcher(fsrc);
			if (m.find()) {
				String d = m.group(1);
				db = new int[d.length()];
				for (int i = 0; i < d.length(); i++) db[i] = Math.min(7, d.charAt(i) - '0');
			}
		}
		String v = stripComments(vsrc), f = stripComments(fsrc);
		p.allText = v + "\n" + f;
		p.usesFrontColor = v.contains("gl_FrontColor") || v.contains("gl_BackColor") || f.contains("gl_Color");
		p.usesTexCoord = v.contains("gl_TexCoord") || f.contains("gl_TexCoord");
		p.usesFogCoord = v.contains("gl_FogFragCoord") || f.contains("gl_FogFragCoord");

		// ---- vertex
		m = ATTRIB_GLOBAL.matcher(v);
		StringBuffer sb = new StringBuffer();
		while (m.find()) {
			p.attribGlobals.add(new String[] { m.group(1), m.group(2) });
			m.appendReplacement(sb, m.group(1) + " " + m.group(2) + ";");
		}
		m.appendTail(sb);
		v = common(sb.toString());
		v = v.replaceAll("\\battribute\\b", "in").replaceAll("\\bvarying\\b", "out");
		v = v.replaceAll("\\bgl_ModelViewProjectionMatrixInverse\\b", "inverse(bp_ModelViewProjectionMatrix)");
		v = v.replaceAll("\\bgl_ModelViewProjectionMatrix\\b", "bp_ModelViewProjectionMatrix");
		v = v.replaceAll("\\bgl_ModelViewMatrixInverse\\b", "inverse(bp_ModelViewMatrix)");
		v = v.replaceAll("\\bgl_ProjectionMatrixInverse\\b", "inverse(bp_ProjectionMatrix)");
		v = v.replaceAll("\\bgl_ModelViewMatrix\\b", "bp_ModelViewMatrix");
		v = v.replaceAll("\\bgl_ProjectionMatrix\\b", "bp_ProjectionMatrix");
		v = v.replaceAll("\\bgl_NormalMatrix\\b", "bp_NormalMatrix");
		v = v.replaceAll("\\bgl_TextureMatrix\\b", "bp_TextureMatrix");
		v = v.replaceAll("\\bgl_Vertex\\b", "bp_Vertex");
		v = v.replaceAll("\\bgl_Color\\b", "bp_Color");
		v = v.replaceAll("\\bgl_Normal\\b", "bp_Normal");
		v = v.replaceAll("\\bgl_MultiTexCoord([0-7])\\b", "bp_MultiTexCoord$1");
		v = v.replaceAll("\\bgl_(Front|Back)(Secondary)?Color\\b", "bp_FrontColor");
		v = v.replaceAll("\\bftransform\\s*\\(\\s*\\)", "bp_ftransform()");
		split(v, p.vsh);

		// ---- fragment
		f = common(f);
		f = f.replaceAll("\\bvarying\\b", "in");
		f = f.replaceAll("\\bgl_Color\\b", "bp_FrontColor");
		f = f.replaceAll("\\bgl_FragColor\\b", "gl_FragData[0]");
		m = FRAGDATA.matcher(f);
		while (m.find()) p.outputs.add(Integer.valueOf(m.group(1)));
		f = FRAGDATA.matcher(f).replaceAll("bp_FragData_$1");
		split(f, p.fsh);
		if (p.outputs.isEmpty()) p.outputs.add(0);
		int max = 0;
		for (int i : p.outputs) max = Math.max(max, i);
		if (db == null) {
			db = new int[max + 1];
			for (int i = 0; i <= max; i++) db[i] = i;
		} else if (db.length <= max) { // writes more outputs than listed: the rest go nowhere
			int[] d2 = new int[max + 1];
			for (int i = 0; i <= max; i++) d2[i] = i < db.length ? db[i] : -1;
			db = d2;
		}
		p.drawBuffers = db;
		return p;
	}

	private static void split(String s, List<String> out) {
		out.clear();
		String[] l = s.split("\n", -1);
		for (String x : l) out.add(x);
	}

	private static String join(List<String> l) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < l.size(); i++) b.append(l.get(i)).append('\n');
		return b.toString();
	}

	// ------------------------------------------------------------------ wrappers

	static final String COMMON_HEAD = "precision highp float;\nprecision highp int;\nprecision highp sampler2D;\n"
			+ "struct bp_FogParameters { vec4 color; float density; float start; float end; float scale; };\n"
			+ "uniform bp_FogParameters bp_Fog;\n"
			+ "#define MC_VERSION 10809\n#define MC_GL_VERSION 210\n#define MC_GLSL_VERSION 120\n#define MC_OS_UNKNOWN\n#define MC_GL_VENDOR_OTHER\n#define MC_GL_RENDERER_OTHER\n"
			+ "#define MC_RENDER_QUALITY 1.0\n#define MC_SHADOW_QUALITY 1.0\n#define MC_HAND_DEPTH 0.125\n";

	private static String varyings(Program p, boolean vertex) {
		String io = vertex ? "out" : "in";
		StringBuilder b = new StringBuilder();
		if (p.usesFrontColor) b.append(io).append(" vec4 bp_FrontColor;\n");
		if (p.usesTexCoord) b.append(io).append(" vec4 bp_TexCoord[4];\n");
		if (p.usesFogCoord) b.append(io).append(" float bp_FogFragCoord;\n");
		return b.toString();
	}

	private static String hoistFn(List<String[]> hoist) {
		StringBuilder b = new StringBuilder("void bp_init_globals() {\n");
		for (String[] h : hoist) b.append("\t").append(h[0]).append(" = ").append(h[1]).append(";\n");
		return b.append("}\n").toString();
	}

	/** Vertex shader for the world (gbuffers/shadow): fed by the client's vertex formats. */
	public static String gbuffersVertex(Program p) {
		StringBuilder b = new StringBuilder(COMMON_HEAD);
		b.append("EAGLER_IN_AUTO(vec3, a_position3f)\n");
		b.append("#ifdef COMPILE_TEXTURE_ATTRIB\nEAGLER_IN_AUTO(vec2, a_texture2f)\n#endif\n");
		b.append("#ifdef COMPILE_COLOR_ATTRIB\nEAGLER_IN_AUTO(vec4, a_color4f)\n#endif\n");
		b.append("#ifdef COMPILE_NORMAL_ATTRIB\nEAGLER_IN_AUTO(vec4, a_normal4f)\n#endif\n");
		b.append("#ifdef COMPILE_LIGHTMAP_ATTRIB\nEAGLER_IN_AUTO(vec2, a_lightmap2f)\n#endif\n");
		b.append("uniform mat4 u_modelviewMat4f;\nuniform mat4 u_projectionMat4f;\nuniform mat4 u_modelviewProjMat4f;\n");
		b.append("uniform mat4 u_textureMat4f01;\nuniform vec4 u_color4f;\n");
		b.append("uniform mat4 bp_lightmapMatrix;\nuniform vec2 bp_texCoords0;\nuniform vec2 bp_texCoords1;\n");
		b.append("#define bp_Vertex vec4(a_position3f, 1.0)\n");
		b.append("#ifdef COMPILE_COLOR_ATTRIB\n#define bp_Color (a_color4f * u_color4f)\n#else\n#define bp_Color u_color4f\n#endif\n");
		b.append("#ifdef COMPILE_NORMAL_ATTRIB\n#define bp_Normal normalize(a_normal4f.xyz)\n#else\n#define bp_Normal vec3(0.0, 0.0, 1.0)\n#endif\n");
		b.append("#ifdef COMPILE_TEXTURE_ATTRIB\n#define bp_MultiTexCoord0 vec4(a_texture2f, 0.0, 1.0)\n#else\n#define bp_MultiTexCoord0 vec4(bp_texCoords0, 0.0, 1.0)\n#endif\n");
		b.append("#ifdef COMPILE_LIGHTMAP_ATTRIB\n#define bp_MultiTexCoord1 vec4(a_lightmap2f, 0.0, 1.0)\n#else\n#define bp_MultiTexCoord1 vec4(bp_texCoords1, 0.0, 1.0)\n#endif\n");
		for (int i = 2; i < 8; i++) b.append("#define bp_MultiTexCoord").append(i).append(" vec4(0.0, 0.0, 0.0, 1.0)\n");
		b.append("#define bp_ModelViewMatrix u_modelviewMat4f\n#define bp_ProjectionMatrix u_projectionMat4f\n");
		b.append("#define bp_ModelViewProjectionMatrix u_modelviewProjMat4f\n#define bp_NormalMatrix mat3(u_modelviewMat4f)\n");
		b.append("#define bp_ftransform() (u_modelviewProjMat4f * vec4(a_position3f, 1.0))\n");
		b.append("mat4 bp_TextureMatrix[8];\n");
		b.append(varyings(p, true));
		b.append("#line 1\n").append(join(p.vsh));
		b.append(hoistFn(p.vshHoist));
		b.append("void main() {\n");
		b.append("#ifdef COMPILE_TEXTURE_ATTRIB\n\tbp_TextureMatrix[0] = u_textureMat4f01;\n#else\n\tbp_TextureMatrix[0] = mat4(1.0);\n#endif\n");
		b.append("\tbp_TextureMatrix[1] = bp_lightmapMatrix;\n");
		b.append("\tfor (int i = 2; i < 8; ++i) bp_TextureMatrix[i] = mat4(1.0);\n");
		if (p.usesFrontColor) b.append("\tbp_FrontColor = bp_Color;\n");
		if (p.usesTexCoord) b.append("\tfor (int i = 0; i < 4; ++i) bp_TexCoord[i] = vec4(0.0);\n");
		if (!p.attribGlobals.isEmpty()) {
			b.append("#ifdef COMPILE_NORMAL_ATTRIB\n\tfloat bp_id = floor(a_normal4f.w * 127.0 + 0.5);\n\tif (bp_id < 0.0) bp_id += 256.0;\n#else\n\tfloat bp_id = 0.0;\n#endif\n");
			for (String[] a : p.attribGlobals) {
				String val;
				if (a[1].equals("mc_Entity")) val = "vec4(bp_id, -1.0, 0.0, 0.0)";
				else if (a[1].equals("mc_midTexCoord")) val = "bp_MultiTexCoord0";
				else if (a[1].equals("at_tangent")) val = "vec4(1.0, 0.0, 0.0, 1.0)";
				else val = "vec4(0.0)";
				b.append("\t").append(a[1]).append(" = ").append(cast(a[0], val)).append(";\n");
			}
		}
		b.append("\tbp_init_globals();\n\tbp_pack_main();\n}\n");
		return b.toString();
	}

	private static String cast(String type, String vec4) {
		if (type.equals("float")) return "(" + vec4 + ").x";
		if (type.equals("vec2")) return "(" + vec4 + ").xy";
		if (type.equals("vec3")) return "(" + vec4 + ").xyz";
		if (type.equals("int")) return "int((" + vec4 + ").x)";
		if (type.equals("ivec2")) return "ivec2((" + vec4 + ").xy)";
		if (type.equals("ivec4")) return "ivec4(" + vec4 + ")";
		return vec4;
	}

	private static String fragHead(Program p) {
		StringBuilder b = new StringBuilder(COMMON_HEAD);
		b.append("vec4 bp_shadow2D(sampler2D s, vec3 c) { return vec4(step(c.z, texture(s, c.xy).r)); }\n");
		b.append("vec4 bp_shadow2DLod(sampler2D s, vec3 c, float l) { return vec4(step(c.z, textureLod(s, c.xy, l).r)); }\n");
		b.append(varyings(p, false));
		for (int i : p.outputs) {
			int target = i < p.drawBuffers.length ? p.drawBuffers[i] : -1;
			if (target >= 0) b.append("layout(location = ").append(target).append(") out vec4 bp_FragData_").append(i).append(";\n");
			else b.append("vec4 bp_FragData_").append(i).append(";\n");
		}
		return b.toString();
	}

	public static String gbuffersFragment(Program p) {
		StringBuilder b = new StringBuilder(fragHead(p));
		b.append("#ifdef COMPILE_ENABLE_ALPHA_TEST\nuniform float u_alphaTestRef1f;\n#endif\n");
		b.append("#line 1\n").append(join(p.fsh));
		b.append(hoistFn(p.fshHoist));
		b.append("void main() {\n\tbp_init_globals();\n\tbp_pack_main();\n");
		if (p.outputs.contains(0)) b.append("#ifdef COMPILE_ENABLE_ALPHA_TEST\n\tif (bp_FragData_0.a < u_alphaTestRef1f) discard;\n#endif\n");
		b.append("}\n");
		return b.toString();
	}

	/** Composite/final/deferred: a quad over the screen (OptiFine's 0..1 ortho quad). */
	public static String fullscreenVertex(Program p) {
		StringBuilder b = new StringBuilder(COMMON_HEAD);
		b.append("layout(location = 0) in vec2 bp_quadPos;\n");
		b.append("#define bp_Vertex vec4(bp_quadPos * 0.5 + 0.5, 0.0, 1.0)\n#define bp_Color vec4(1.0)\n#define bp_Normal vec3(0.0, 0.0, 1.0)\n");
		b.append("#define bp_MultiTexCoord0 vec4(bp_quadPos * 0.5 + 0.5, 0.0, 1.0)\n");
		for (int i = 1; i < 8; i++) b.append("#define bp_MultiTexCoord").append(i).append(" vec4(0.0, 0.0, 0.0, 1.0)\n");
		b.append("#define bp_ModelViewMatrix mat4(1.0)\n#define bp_ProjectionMatrix mat4(2.0, 0.0, 0.0, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0, 0.0, -2.0, 0.0, -1.0, -1.0, -1.0, 1.0)\n");
		b.append("#define bp_ModelViewProjectionMatrix bp_ProjectionMatrix\n#define bp_NormalMatrix mat3(1.0)\n");
		b.append("#define bp_ftransform() vec4(bp_quadPos, 0.0, 1.0)\n");
		b.append("mat4 bp_TextureMatrix[8];\n");
		b.append(varyings(p, true));
		for (String[] a : p.attribGlobals) b.append(a[0]).append(' ').append(a[1]).append(";\n");
		b.append("#line 1\n").append(join(p.vsh));
		b.append(hoistFn(p.vshHoist));
		b.append("void main() {\n\tfor (int i = 0; i < 8; ++i) bp_TextureMatrix[i] = mat4(1.0);\n");
		if (p.usesFrontColor) b.append("\tbp_FrontColor = vec4(1.0);\n");
		if (p.usesTexCoord) b.append("\tfor (int i = 0; i < 4; ++i) bp_TexCoord[i] = vec4(0.0);\n");
		b.append("\tbp_init_globals();\n\tbp_pack_main();\n}\n");
		return b.toString();
	}

	public static String fullscreenFragment(Program p) {
		StringBuilder b = new StringBuilder(fragHead(p));
		b.append("#line 1\n").append(join(p.fsh));
		b.append(hoistFn(p.fshHoist));
		b.append("void main() {\n\tbp_init_globals();\n\tbp_pack_main();\n}\n");
		return b.toString();
	}

	// ------------------------------------------------------------------ compile & fix

	/** The macros the world pipeline adds (a state with everything on), for test compiles. */
	static final String TEST_MACROS = "#define COMPILE_TEXTURE_ATTRIB\n#define COMPILE_COLOR_ATTRIB\n#define COMPILE_NORMAL_ATTRIB\n"
			+ "#define COMPILE_LIGHTMAP_ATTRIB\n#define COMPILE_ENABLE_ALPHA_TEST\nprecision lowp int;\nprecision highp float;\nprecision highp sampler2D;\n";

	private static String fullSource(Program p, boolean vertex) {
		if (p.fullscreen) {
			return vertex ? GLSLHeader.getVertexHeaderCompat(fullscreenVertex(p), "precision highp float;")
					: GLSLHeader.getFragmentHeaderCompat(fullscreenFragment(p), "precision highp float;");
		}
		return vertex ? GLSLHeader.getVertexHeaderCompat(gbuffersVertex(p), TEST_MACROS)
				: GLSLHeader.getFragmentHeaderCompat(gbuffersFragment(p), TEST_MACROS);
	}

	/** Compiles a shader; null when it compiled, else the info log. */
	static String tryCompile(String src, boolean vertex) {
		IShaderGL sh = _wglCreateShader(vertex ? GL_VERTEX_SHADER : GL_FRAGMENT_SHADER);
		_wglShaderSource(sh, src);
		_wglCompileShader(sh);
		String log = null;
		if (_wglGetShaderi(sh, GL_COMPILE_STATUS) != GL_TRUE) {
			log = _wglGetShaderInfoLog(sh);
			if (log == null) log = "unknown compile error";
		}
		_wglDeleteShader(sh);
		return log;
	}

	/** Translate-and-fix until both shaders compile (and, for quad programs, link). False with p.error set if not. */
	public static boolean fix(Program p) {
		for (int stage = 0; stage < 2; stage++) {
			boolean vertex = stage == 0;
			List<String> lines = vertex ? p.vsh : p.fsh;
			List<String[]> hoist = vertex ? p.vshHoist : p.fshHoist;
			int[] tries = new int[lines.size() + 2];
			for (int attempt = 0; attempt < 60; attempt++) {
				String log = tryCompile(fullSource(p, vertex), vertex);
				if (log == null) break;
				if (!applyFix(lines, hoist, log, tries)) {
					p.error = (vertex ? p.name + ".vsh: " : p.name + ".fsh: ") + firstError(log, lines);
					return false;
				}
			}
		}
		return true;
	}

	static String firstError(String log, List<String> lines) {
		for (String l : log.split("\n")) {
			Matcher m = ERROR.matcher(l);
			if (m.find()) {
				int ln = Integer.parseInt(m.group(1));
				String src = ln >= 1 && ln <= lines.size() ? "  (" + lines.get(ln - 1).trim() + ")" : "";
				return "line " + ln + ": " + m.group(2).trim() + src;
			}
		}
		return log.trim();
	}

	private static final Pattern QUOTED = Pattern.compile("'([A-Za-z_]\\w*)'");

	/** One fix for the first error the compiler reported. */
	static boolean applyFix(List<String> lines, List<String[]> hoist, String log, int[] tries) {
		for (String l : log.split("\n")) {
			Matcher m = ERROR.matcher(l);
			if (!m.find()) continue;
			int ln = Integer.parseInt(m.group(1));
			String msg = m.group(2);
			if (ln < 1 || ln > lines.size()) return false; // in our own wrapper: nothing to fix there
			int idx = ln - 1;
			if (idx < tries.length && ++tries[idx] > 4) return false;
			String line = lines.get(idx);
			String lower = msg.toLowerCase();
			// a built-in function the pack defines itself (desktop GLSL 1.20 had no round(), etc.)
			if (lower.contains("redefin") || lower.contains("redeclar") || lower.contains("built-in") || lower.contains("cannot redefine")) {
				Matcher q = QUOTED.matcher(msg);
				if (q.find()) {
					String name = q.group(1);
					for (int i = 0; i < lines.size(); i++) lines.set(i, lines.get(i).replaceAll("\\b" + name + "\\b", "bp_fn_" + name));
					return true;
				}
			}
			// global initialised from a uniform: move the assignment to the start of main
			if (lower.contains("global") && (lower.contains("initializ") || lower.contains("constant"))) {
				Matcher d = Pattern.compile("^(\\s*)(?:const\\s+)?((?:(?:highp|mediump|lowp)\\s+)?\\w+)\\s+(\\w+)\\s*=\\s*(.+);\\s*$").matcher(line);
				if (d.find()) {
					lines.set(idx, d.group(1) + d.group(2) + " " + d.group(3) + ";");
					hoist.add(new String[] { d.group(3), d.group(4) });
					return true;
				}
			}
			if (line.matches(".*\\bconst\\b.*") && (lower.contains("constant") || lower.contains("const"))) {
				lines.set(idx, line.replaceFirst("\\bconst\\s+", ""));
				return true;
			}
			// float into an int variable
			if (lower.contains("cannot convert") && lower.matches(".*float.*' to '.*int.*")) {
				String fixed = line.replaceFirst("(\\bint\\s+\\w+\\s*=\\s*)([^;]+);", "$1int($2);");
				if (!fixed.equals(line)) {
					lines.set(idx, fixed);
					return true;
				}
			}
			// float % float
			if (msg.contains("'%'")) {
				String fixed = line.replaceAll("([\\w.\\[\\]]+)\\s*%\\s*([\\w.]+)", "mod(float($1), float($2))");
				if (!fixed.equals(line)) {
					lines.set(idx, fixed);
					return true;
				}
			}
			// int variables (frameCounter, worldTime, heldItemId...) used with floats: desktop GLSL converts them
			if ((lower.contains("wrong operand types") || lower.contains("cannot convert") || lower.contains("no matching overloaded function")
					|| lower.contains("not matching type")) && lower.contains("int")) {
				String fixed = intVarsToFloats(line, intVars(lines));
				if (!fixed.equals(line)) {
					lines.set(idx, fixed);
					return true;
				}
			}
			// int literals where floats are wanted (desktop GLSL converts them, GLSL ES doesn't)
			if (lower.contains("int") || lower.contains("no matching overloaded function") || lower.contains("not matching type")
					|| lower.contains("wrong operand types") || lower.contains("cannot convert")) {
				String fixed = intsToFloats(line);
				if (!fixed.equals(line)) {
					lines.set(idx, fixed);
					return true;
				}
			}
			return false;
		}
		return false;
	}

	private static final Pattern INT_DECL = Pattern.compile("\\b(int|ivec[234])\\s+(\\w+(?:\\s*(?:=[^,;]*)?\\s*,\\s*\\w+)*)");

	/** Names declared as int / ivecN anywhere in the source -> their float type. */
	static Map<String, String> intVars(List<String> lines) {
		Map<String, String> out = new HashMap<String, String>();
		for (String l : lines) {
			Matcher m = INT_DECL.matcher(l);
			while (m.find()) {
				String ft = m.group(1).equals("int") ? "float" : "vec" + m.group(1).charAt(4);
				for (String part : m.group(2).split(",")) {
					String n = part.trim().split("[\\s=]")[0];
					if (n.matches("[A-Za-z_]\\w*") && !n.equals("main")) out.put(n, ft);
				}
			}
		}
		return out;
	}

	/** Wraps int variables in float(...) on a line, except in [] / for headers / int(...) casts and int declarations. */
	static String intVarsToFloats(String line, Map<String, String> vars) {
		if (vars.isEmpty() || line.trim().startsWith("#")) return line;
		if (line.matches("^\\s*(const\\s+)?(int|ivec[234])\\s+\\w+.*")) return line;
		boolean[] skip = skipMask(line);
		StringBuilder b = new StringBuilder();
		Matcher m = Pattern.compile("(?<![\\w.])([A-Za-z_]\\w*)\\b(?!\\s*[(\\[])").matcher(line);
		int last = 0;
		while (m.find()) {
			String ft = vars.get(m.group(1));
			if (ft == null || skip[m.start()]) continue;
			// already converted, or the left side of an assignment
			String before = line.substring(0, m.start()).replaceAll("\\s+$", "");
			if (before.endsWith(ft + "(") || before.matches("(?s).*\\b(int|ivec[234])") || before.endsWith(",") && line.matches("^\\s*(?:\\w+\\s+)*(int|ivec[234])\\s.*")) continue; // converted already, or being declared
			String after = line.substring(m.end()).trim();
			if (after.matches("^([-+*/]?=(?!=)|\\+\\+|--).*") ) continue;
			b.append(line, last, m.start()).append(ft).append('(').append(m.group(1)).append(')');
			last = m.end();
		}
		b.append(line.substring(last));
		return b.toString();
	}

	/** Parts of a line where ints must stay ints: inside [], for(...) headers and int(...) casts. */
	static boolean[] skipMask(String line) {
		boolean[] skip = new boolean[line.length() + 1];
		int depth = 0;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '[') depth++;
			if (depth > 0) skip[i] = true;
			if (c == ']') depth = Math.max(0, depth - 1);
		}
		for (String re : new String[] { "\\bfor\\s*\\(", "\\b(?:int|ivec[234])\\s*\\(" }) {
			Matcher fm = Pattern.compile(re).matcher(line);
			while (fm.find()) {
				int par = 0;
				for (int i = fm.end() - 1; i < line.length(); i++) {
					char c = line.charAt(i);
					if (c == '(') par++;
					if (c == ')') par--;
					skip[i] = true;
					if (par == 0) break;
				}
			}
		}
		return skip;
	}

	/** 2 -> 2.0 on a line, except inside [] and for(...) headers and #directives. */
	static String intsToFloats(String line) {
		if (line.trim().startsWith("#")) return line;
		boolean[] skip = new boolean[line.length() + 1];
		int depth = 0;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '[') depth++;
			if (depth > 0) skip[i] = true;
			if (c == ']') depth = Math.max(0, depth - 1);
		}
		Matcher fm = Pattern.compile("\\bfor\\s*\\(").matcher(line);
		while (fm.find()) {
			int par = 0;
			for (int i = fm.end() - 1; i < line.length(); i++) {
				char c = line.charAt(i);
				if (c == '(') par++;
				if (c == ')') par--;
				skip[i] = true;
				if (par == 0) break;
			}
		}
		Matcher im = Pattern.compile("\\b(?:int|ivec[234])\\s*\\(").matcher(line);
		while (im.find()) { // int(...) casts keep their ints
			int par = 0;
			for (int i = im.end() - 1; i < line.length(); i++) {
				char c = line.charAt(i);
				if (c == '(') par++;
				if (c == ')') par--;
				skip[i] = true;
				if (par == 0) break;
			}
		}
		if (line.matches("^\\s*(const\\s+)?(int|ivec[234])\\s+\\w+.*")) return line;
		StringBuilder b = new StringBuilder();
		Matcher m = INT_LITERAL.matcher(line);
		int last = 0;
		while (m.find()) {
			b.append(line, last, m.end());
			if (!skip[m.start()]) b.append(".0");
			last = m.end();
		}
		b.append(line.substring(last));
		return b.toString();
	}

	/** Compiles and links a quad program; null on failure. */
	public static IProgramGL link(String vsh, String fsh, StringBuilder err) {
		IShaderGL v = _wglCreateShader(GL_VERTEX_SHADER);
		_wglShaderSource(v, GLSLHeader.getVertexHeaderCompat(vsh, "precision highp float;"));
		_wglCompileShader(v);
		if (_wglGetShaderi(v, GL_COMPILE_STATUS) != GL_TRUE) {
			err.append(_wglGetShaderInfoLog(v));
			_wglDeleteShader(v);
			return null;
		}
		IShaderGL f = _wglCreateShader(GL_FRAGMENT_SHADER);
		_wglShaderSource(f, GLSLHeader.getFragmentHeaderCompat(fsh, "precision highp float;"));
		_wglCompileShader(f);
		if (_wglGetShaderi(f, GL_COMPILE_STATUS) != GL_TRUE) {
			err.append(_wglGetShaderInfoLog(f));
			_wglDeleteShader(v);
			_wglDeleteShader(f);
			return null;
		}
		IProgramGL prog = _wglCreateProgram();
		_wglAttachShader(prog, v);
		_wglAttachShader(prog, f);
		_wglLinkProgram(prog);
		_wglDetachShader(prog, v);
		_wglDetachShader(prog, f);
		_wglDeleteShader(v);
		_wglDeleteShader(f);
		if (_wglGetProgrami(prog, GL_LINK_STATUS) != GL_TRUE) {
			err.append(_wglGetProgramInfoLog(prog));
			_wglDeleteProgram(prog);
			return null;
		}
		return prog;
	}
}
