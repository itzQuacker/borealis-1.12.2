package borealis.client.util;

import borealis.client.Borealis;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.WaypointManager.Waypoint;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.client.Minecraft;

/**
 * Saves modules, keybinds, settings, friends and waypoints to the same
 * browser storage Eaglercraft uses for worlds. One line per entry:
 *
 * <pre>
 * M|module|on|key|shownInList
 * S|module|setting|value
 * F|name
 * W|name|x|y|z|dimension|color|visible|world|type|beam
 * X|key|value          (module data, value may contain "|")
 * </pre>
 */
public class ConfigManager {

	private static final String SEP = "|";

	private String lastSaved;

	private VFile2 file() {
		return new VFile2(Minecraft.mcDataDir, "borealis.txt");
	}

	/** The settings file's name before v1.42.4; read once so old saves carry over. */
	private VFile2 oldFile() {
		return new VFile2(Minecraft.mcDataDir, "baseclient.txt");
	}

	public void load() {
		String text;
		try {
			text = file().getAllChars();
			if (text == null) text = oldFile().getAllChars();
		} catch (Throwable t) {
			System.err.println("[Borealis] Could not read config: " + t);
			return;
		}
		if (text == null) return;
		apply(text, true);
		lastSaved = serialize(true);
	}

	/**
	 * Applies config lines. With {@code personal} false (profiles), friends and
	 * waypoints are left alone so switching profiles never loses them.
	 */
	/**
	 * Extra data that belongs to you rather than to a config: your friends (identity, keys, chats),
	 * which config is current, seeds you found, and so on. It is never saved into, loaded from or
	 * shared with a config, so sending one to a friend can't leak it and loading one can't wipe it.
	 */
	private static final String[] PERSONAL = { "cfg.", "friends.", "acct.", "crack.", "xray.seed.", "sus.", "news.", "perf.", "builder.", "wardrobe" };

	public static boolean personalKey(String key) {
		for (String p : PERSONAL) if (key.startsWith(p)) return true;
		return false;
	}

	/** Only the lines a config holds: modules, settings and non-personal module data. */
	public static String configOnly(String text) {
		StringBuilder sb = new StringBuilder();
		for (String line : text.replace("\r", "").split("\n")) {
			boolean x = line.startsWith("X|");
			if (line.startsWith("M|") || line.startsWith("S|") || (x && !personalKey(line.substring(2)))) sb.append(line).append('\n');
		}
		return sb.toString();
	}

	public void apply(String text, boolean personal) {
		Borealis c = Borealis.instance;
		for (String line : text.split("\n")) {
			String[] p = line.trim().split("\\|", -1);
			try {
				if (p[0].equals("X") && p.length >= 3) {
					String[] kv = line.trim().split("\\|", 3);
					if (!personal && personalKey(kv[1])) continue; // a profile never touches your friends, chats or which config is current
					c.extra.put(kv[1], kv[2]);
				} else if (p[0].equals("M") && p.length >= 4) {
					Module m = c.moduleManager.getModule(p[1]);
					if (m == null) continue;
					m.setKey(Integer.parseInt(p[3]));
					// a config never turns the menu or your Friends panel off
					boolean keep = m.getName().equals("ClickGUI") || (!personal && m.getName().equals("Friends"));
					if (!keep && !m.builtIn) m.setToggled(Boolean.parseBoolean(p[2]));
					if (p.length >= 5) m.visible = Boolean.parseBoolean(p[4]);
				} else if (p[0].equals("S") && p.length >= 4) {
					Module m = c.moduleManager.getModule(p[1]);
					if (m == null) continue;
					Setting s = findSetting(m, p[2]);
					if (s == null) continue;
					if (s.isCheck()) s.setValBoolean(Boolean.parseBoolean(p[3]));
					else if (s.isSlider()) s.setValDouble(Math.max(s.getMin(), Math.min(s.getMax(), Double.parseDouble(p[3]))));
					else if (s.isCombo() && s.getOptions().contains(p[3])) s.setValString(p[3]);
					else if (s.isColor()) s.decodeColor(p[3]);
					else if (s.isBind()) {
						int k = Setting.parseKey(p[3]);
						if (k != Integer.MIN_VALUE) s.setKey(k);
					}
				} else if (!personal && (p[0].equals("F") || p[0].equals("W"))) {
					continue;
				} else if (p[0].equals("F") && p.length >= 2) {
					c.friends.add(p[1]);
				} else if (p[0].equals("W") && p.length >= 6) {
					Waypoint w = new Waypoint(p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]),
							Integer.parseInt(p[4]), Integer.parseInt(p[5]));
					if (p.length >= 10) { // newer format; older lines get defaults
						w.color = (int) Long.parseLong(p[6]);
						w.visible = Boolean.parseBoolean(p[7]);
						w.world = p[8];
						w.type = p[9];
					}
					if (p.length >= 11) w.beam = Boolean.parseBoolean(p[10]);
					c.waypoints.load(w);
				}
			} catch (RuntimeException e) {
				System.err.println("[Borealis] Skipping bad config line: " + line);
			}
		}
		for (Module m : c.moduleManager.getModuleList()) m.onConfigLoaded();
	}

	/** Cheap to call often: only writes when something actually changed. */
	public void saveIfChanged() {
		String now = serialize(true);
		if (now.equals(lastSaved)) return;
		try {
			file().setAllChars(now);
			lastSaved = now;
		} catch (Throwable t) {
			System.err.println("[Borealis] Could not save config: " + t);
		}
	}

	/** Everything as text; {@code personal} adds friends and waypoints. */
	public String serialize(boolean personal) {
		Borealis c = Borealis.instance;
		StringBuilder sb = new StringBuilder();
		for (Module m : c.moduleManager.getModuleList()) {
			if (m.getName().equals("ClickGUI")) continue; // never re-open the menu on load
			sb.append("M").append(SEP).append(m.getName()).append(SEP).append(m.isToggled()).append(SEP)
					.append(m.getKey()).append(SEP).append(m.visible).append('\n');
		}
		for (Setting s : c.settingsManager.getSettings()) {
			String v = s.isColor() ? s.encodeColor() : s.isCheck() ? String.valueOf(s.getValBoolean())
					: s.isSlider() ? String.valueOf(s.getValDouble()) : s.isBind() ? String.valueOf(s.getKey()) : s.getValString();
			sb.append("S").append(SEP).append(s.getParentMod().getName()).append(SEP).append(s.getName()).append(SEP)
					.append(v).append('\n');
		}
		for (java.util.Map.Entry<String, String> e : c.extra.entrySet()) {
			if (!personal && personalKey(e.getKey())) continue;
			sb.append("X").append(SEP).append(e.getKey()).append(SEP).append(e.getValue().replace('\n', ' ')).append('\n');
		}
		if (!personal) return sb.toString();
		for (String f : c.friends.all()) {
			sb.append("F").append(SEP).append(f).append('\n');
		}
		for (Waypoint w : c.waypoints.everything()) {
			sb.append("W").append(SEP).append(w.name.replace("|", "")).append(SEP).append(w.x).append(SEP).append(w.y)
					.append(SEP).append(w.z).append(SEP).append(w.dimension).append(SEP).append(w.color & 0xFFFFFFFFL)
					.append(SEP).append(w.visible).append(SEP).append(w.world.replace("|", "")).append(SEP).append(w.type)
					.append(SEP).append(w.beam).append('\n');
		}
		return sb.toString();
	}

	// ---- named profiles ("PvP", "Mining"...) ---------------------------------------------

	private static VFile2 profile(String name) {
		return new VFile2(Minecraft.mcDataDir, "borealis-configs", clean(name) + ".txt");
	}

	private static String clean(String name) {
		return name.toLowerCase().replaceAll("[^a-z0-9_-]", "");
	}

	public boolean saveProfile(String name) {
		if (clean(name).isEmpty()) return false;
		profile(name).setAllChars(serialize(false));
		setCurrent(name);
		return true;
	}

	public boolean loadProfile(String name) {
		VFile2 f = profile(name);
		if (!f.exists()) return false;
		apply(f.getAllChars(), false);
		setCurrent(name);
		saveIfChanged();
		return true;
	}

	public boolean deleteProfile(String name) {
		VFile2 f = profile(name);
		if (!f.exists()) return false;
		setHotkey(name, 0);
		if (name.equalsIgnoreCase(current())) Borealis.instance.extra.remove("cfg.current");
		return f.delete();
	}

	// ---- the config you're on, and config hotkeys ----------------------------------------------------

	/** The config last loaded or saved, or "" if none. */
	public String current() {
		String c = Borealis.instance.extra.get("cfg.current");
		return c == null ? "" : c;
	}

	public void setCurrent(String name) {
		Borealis.instance.extra.put("cfg.current", clean(name));
	}

	/** The key that loads this config, or 0. */
	public int hotkey(String name) {
		String v = Borealis.instance.extra.get("cfg.key." + clean(name));
		try {
			return v == null ? 0 : Integer.parseInt(v);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public void setHotkey(String name, int key) {
		if (key == 0) Borealis.instance.extra.remove("cfg.key." + clean(name));
		else Borealis.instance.extra.put("cfg.key." + clean(name), String.valueOf(key));
	}

	private final java.util.Set<Integer> hotkeysDown = new java.util.HashSet<Integer>();

	/** Every tick in a world: a config hotkey that was just pressed loads its config. */
	public void pollHotkeys() {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		java.util.Map<String, String> extra = Borealis.instance.extra;
		java.util.List<String> keys = new java.util.ArrayList<String>();
		for (String k : extra.keySet()) if (k.startsWith("cfg.key.")) keys.add(k);
		for (String k : keys) {
			int key;
			try {
				key = Integer.parseInt(extra.get(k));
			} catch (NumberFormatException e) {
				continue;
			}
			boolean down = mc.currentScreen == null && key != 0 && Setting.isDown(key);
			if (down && hotkeysDown.add(key)) {
				String name = k.substring("cfg.key.".length());
				if (loadProfile(name)) borealis.client.ui.Notifications.push("Config", "Loaded " + name, true);
			} else if (!down) {
				hotkeysDown.remove(key);
			}
		}
	}

	/** Downloads one config as a .txt file to share. */
	public void exportProfile(String name) {
		VFile2 f = profile(name);
		if (!f.exists()) return;
		net.lax1dude.eaglercraft.EagRuntime.downloadFileWithName("borealis-config-" + clean(name) + ".txt",
				configOnly(f.getAllChars()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	private boolean awaitingImport;

	/** Opens the file picker to add a shared config; picked up by {@link #pollImport}. */
	public void startImport() {
		awaitingImport = true;
		net.lax1dude.eaglercraft.EagRuntime.displayFileChooser("text/plain", "txt");
	}

	/** Call every frame: null while waiting, else a message. Adds the file as a new config named after it. */
	public String pollImport() {
		if (!awaitingImport || !net.lax1dude.eaglercraft.EagRuntime.fileChooserHasResult()) return null;
		awaitingImport = false;
		net.lax1dude.eaglercraft.internal.FileChooserResult r = net.lax1dude.eaglercraft.EagRuntime.getFileChooserResult();
		net.lax1dude.eaglercraft.EagRuntime.clearFileChooserResult();
		if (r == null || r.fileData == null) return "No file chosen";
		String text = new String(r.fileData, java.nio.charset.StandardCharsets.UTF_8);
		String name = addConfigText(r.fileName.toLowerCase().replace(".txt", "").replace("borealis-config-", ""), text);
		return name == null ? "That file isn't a Borealis config" : "Added config " + name;
	}

	/** A saved config's text (to send to a friend), or null. */
	public String profileText(String name) {
		VFile2 f = profile(name);
		return f.exists() ? configOnly(f.getAllChars()) : null;
	}

	/**
	 * Saves config text someone shared as a new config (a free name based on {@code name});
	 * returns the name it was saved as, or null if it isn't a Borealis config.
	 */
	public String addConfigText(String name, String text) {
		if (text == null) return null;
		text = text.replace("\r", "");
		if (!(text.startsWith("M|") || text.contains("\nM|") || text.contains("\nS|"))) return null;
		String base = clean(name == null ? "" : name);
		if (base.isEmpty()) base = "shared";
		name = base;
		for (int i = 2; profile(name).exists(); i++) name = base + i;
		// keep only the parts a config holds (no friends, chats or waypoints from someone else)
		profile(name).setAllChars(configOnly(text));
		return name;
	}

	public java.util.List<String> profiles() {
		java.util.List<String> out = new java.util.ArrayList<String>();
		for (String n : new VFile2(Minecraft.mcDataDir, "borealis-configs").listFilenames(false)) {
			String base = VFile2.getNameFromPath(n);
			if (base.endsWith(".txt")) out.add(base.substring(0, base.length() - 4));
		}
		return out;
	}

	// ---- backup to / from a file on your computer ----------------------------------------------

	private boolean awaitingUpload;

	/** Downloads your whole setup as a .txt file (friends and waypoints included). */
	public void downloadBackup() {
		java.util.Calendar c = java.util.Calendar.getInstance();
		String name = "borealis-config-" + c.get(java.util.Calendar.YEAR) + "-" + (c.get(java.util.Calendar.MONTH) + 1) + "-"
				+ c.get(java.util.Calendar.DAY_OF_MONTH) + ".txt";
		net.lax1dude.eaglercraft.EagRuntime.downloadFileWithName(name,
				serialize(true).getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	/** Opens the file picker to load a backup; the result is picked up by {@link #pollUpload}. */
	public void startUpload() {
		awaitingUpload = true;
		net.lax1dude.eaglercraft.EagRuntime.displayFileChooser("text/plain", "txt");
	}

	/** Call every tick: null while waiting, otherwise a message for the user. */
	public String pollUpload() {
		if (!awaitingUpload || !net.lax1dude.eaglercraft.EagRuntime.fileChooserHasResult()) return null;
		awaitingUpload = false;
		net.lax1dude.eaglercraft.internal.FileChooserResult r = net.lax1dude.eaglercraft.EagRuntime.getFileChooserResult();
		net.lax1dude.eaglercraft.EagRuntime.clearFileChooserResult();
		if (r == null || r.fileData == null) return "\u00a77No file chosen";
		String text = new String(r.fileData, java.nio.charset.StandardCharsets.UTF_8);
		if (!text.contains("|") || !(text.startsWith("M|") || text.contains("\nM|") || text.contains("\nS|"))) {
			return "\u00a7cThat file isn't a Borealis config backup";
		}
		apply(text.replace("\r", ""), true);
		saveIfChanged();
		return "\u00a7aLoaded config from \u00a7f" + r.fileName;
	}

	/** Writes now, even if the regular timer hasn't come round yet. */
	public void saveNow() {
		saveIfChanged();
	}

	private static Setting findSetting(Module m, String name) {
		for (Setting s : Borealis.instance.settingsManager.getSettings()) {
			if (s.getParentMod() == m && s.getName().equalsIgnoreCase(name)) return s;
		}
		return null;
	}
}
