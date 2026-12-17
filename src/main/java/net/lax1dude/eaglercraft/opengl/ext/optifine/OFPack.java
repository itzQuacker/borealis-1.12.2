package net.lax1dude.eaglercraft.opengl.ext.optifine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import net.lax1dude.eaglercraft.EaglerInputStream;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;

/**
 * Borealis: an OptiFine shader pack (.zip) the player added. Holds the files under its
 * "shaders/" folder, the parsed shaders.properties and block.properties, and the settings
 * OptiFine reads out of the shader sources (buffer formats, shadow map size...).
 */
public final class OFPack {

	public static final String DIR = "shaderpacks";

	public final String name;
	final Map<String, byte[]> files = new HashMap<String, byte[]>();
	public final Map<String, String> props = new LinkedHashMap<String, String>();
	/** block registry name (or numeric id) -> mc_Entity value */
	final Map<String, Integer> blockIds = new HashMap<String, Integer>();

	OFPack(String name) {
		this.name = name;
	}

	// ------------------------------------------------------------------ storage (in the browser's game storage)

	/** Names of the packs the player added. */
	public static List<String> list() {
		List<String> out = new ArrayList<String>();
		VFile2 idx = new VFile2(DIR, "index.txt");
		if (idx.exists()) {
			for (String l : idx.getAllLines()) {
				l = l.trim();
				if (!l.isEmpty() && !out.contains(l) && new VFile2(DIR, fileName(l)).exists()) out.add(l);
			}
		}
		return out;
	}

	private static void saveList(List<String> names) {
		StringBuilder b = new StringBuilder();
		for (String n : names) b.append(n).append('\n');
		new VFile2(DIR, "index.txt").setAllChars(b.toString());
	}

	static String fileName(String name) {
		return name.replaceAll("[^A-Za-z0-9_.\\- ]", "_") + ".zip";
	}

	/** Adds a pack from a .zip the player picked. Returns its name; throws if it isn't a shader pack. */
	public static String importPack(String fileName, byte[] data) throws IOException {
		String name = fileName.replaceAll("(?i)\\.zip$", "").trim();
		if (name.isEmpty()) name = "Shader Pack";
		OFPack test = new OFPack(name);
		test.readZip(data); // throws when there's no shaders/ folder
		new VFile2(DIR, fileName(name)).setAllBytes(data);
		List<String> l = list();
		if (!l.contains(name)) l.add(name);
		saveList(l);
		return name;
	}

	public static void delete(String name) {
		new VFile2(DIR, fileName(name)).delete();
		List<String> l = list();
		l.remove(name);
		saveList(l);
	}

	/** Loads a stored pack. */
	public static OFPack load(String name) throws IOException {
		VFile2 f = new VFile2(DIR, fileName(name));
		if (!f.exists()) throw new IOException("Shader pack \"" + name + "\" is missing");
		OFPack p = new OFPack(name);
		p.readZip(f.getAllBytes());
		p.parse();
		return p;
	}

	// ------------------------------------------------------------------ reading

	private void readZip(byte[] data) throws IOException {
		Map<String, byte[]> all = new HashMap<String, byte[]>();
		String root = null;
		try (ZipInputStream z = new ZipInputStream(new EaglerInputStream(data))) {
			ZipEntry e;
			byte[] buf = new byte[8192];
			while ((e = z.getNextEntry()) != null) {
				if (e.isDirectory()) continue;
				String n = e.getName().replace('\\', '/');
				ByteArrayOutputStream o = new ByteArrayOutputStream();
				int r;
				while ((r = z.read(buf)) > 0) o.write(buf, 0, r);
				all.put(n, o.toByteArray());
				// the pack's "shaders/" folder: where its programs are (it may be inside another folder)
				int i = n.lastIndexOf("shaders/");
				if (i >= 0 && (n.endsWith(".fsh") || n.endsWith(".vsh") || n.endsWith("shaders.properties"))) {
					String cand = n.substring(0, i + 8);
					if (root == null || cand.length() < root.length()) root = cand;
				}
			}
		}
		if (root == null) throw new IOException("This .zip has no \"shaders\" folder, so it isn't an OptiFine shader pack");
		for (Map.Entry<String, byte[]> en : all.entrySet()) {
			if (en.getKey().startsWith(root)) this.files.put(en.getKey().substring(root.length()), en.getValue());
		}
	}

	public String text(String path) {
		byte[] b = this.files.get(path);
		return b == null ? null : new String(b, StandardCharsets.UTF_8);
	}

	public byte[] bytes(String path) {
		return this.files.get(path.startsWith("/") ? path.substring(1) : path);
	}

	private void parse() {
		parseProps(text("shaders.properties"), this.props);
		Map<String, String> blocks = new LinkedHashMap<String, String>();
		parseProps(text("block.properties"), blocks);
		for (Map.Entry<String, String> e : blocks.entrySet()) {
			if (!e.getKey().startsWith("block.")) continue;
			int id;
			try {
				id = Integer.parseInt(e.getKey().substring(6).trim());
			} catch (NumberFormatException ex) {
				continue;
			}
			for (String b : e.getValue().trim().split("\\s+")) {
				if (!b.isEmpty()) this.blockIds.put(b, Integer.valueOf(id));
			}
		}
	}

	static void parseProps(String s, Map<String, String> out) {
		if (s == null) return;
		s = s.replace("\\\r\n", " ").replace("\\\n", " ");
		for (String l : s.split("\n")) {
			l = l.trim();
			if (l.isEmpty() || l.startsWith("#")) continue;
			int i = l.indexOf('=');
			if (i <= 0) continue;
			out.put(l.substring(0, i).trim(), l.substring(i + 1).trim());
		}
	}

	private static final Pattern INCLUDE = Pattern.compile("(?m)^\\s*#\\s*include\\s+[\"<]([^\">]+)[\">]");

	/** A program's source with its #includes pasted in, or null if the pack doesn't have it. */
	public String source(String program, String ext, int dimension) {
		String path = null;
		String[] tries = dimension == 0 ? new String[] { "world0/" + program + ext, program + ext }
				: new String[] { "world" + dimension + "/" + program + ext, program + ext };
		for (String t : tries) {
			if (this.files.containsKey(t)) {
				path = t;
				break;
			}
		}
		if (path == null) return null;
		return expand(path, 0);
	}

	private String expand(String path, int depth) {
		String s = text(path);
		if (s == null) return "// missing include " + path + "\n";
		if (depth > 16) return s;
		String dir = path.contains("/") ? path.substring(0, path.lastIndexOf('/') + 1) : "";
		Matcher m = INCLUDE.matcher(s);
		StringBuffer b = new StringBuffer();
		while (m.find()) {
			String inc = m.group(1);
			String full = inc.startsWith("/") ? inc.substring(1) : normalize(dir + inc);
			m.appendReplacement(b, Matcher.quoteReplacement(expand(full, depth + 1)));
		}
		m.appendTail(b);
		return b.toString();
	}

	private static String normalize(String p) {
		List<String> out = new ArrayList<String>();
		for (String s : p.split("/")) {
			if (s.equals("..")) {
				if (!out.isEmpty()) out.remove(out.size() - 1);
			} else if (!s.equals(".") && !s.isEmpty()) {
				out.add(s);
			}
		}
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < out.size(); i++) {
			if (i > 0) b.append('/');
			b.append(out.get(i));
		}
		return b.toString();
	}

	/** mc_Entity.x for a block: block.properties if it lists it, else its numeric id (as in 1.8). */
	public int blockId(net.minecraft.block.state.IBlockState state) {
		net.minecraft.block.Block b = state.getBlock();
		if (!this.blockIds.isEmpty()) {
			net.minecraft.util.ResourceLocation rl = net.minecraft.block.Block.REGISTRY.getNameForObject(b);
			int raw = net.minecraft.block.Block.getIdFromBlock(b);
			int meta = b.getMetaFromState(state);
			Integer v = null;
			if (rl != null) {
				v = this.blockIds.get(rl.toString() + ":" + meta);
				if (v == null) v = this.blockIds.get(rl.toString());
				if (v == null) v = this.blockIds.get(rl.getResourcePath());
			}
			if (v == null) v = this.blockIds.get(raw + ":" + meta);
			if (v == null) v = this.blockIds.get(String.valueOf(raw));
			if (v != null) return v.intValue();
		}
		return net.minecraft.block.Block.getIdFromBlock(b);
	}
}
