package borealis.client.module.misc;

import java.util.Iterator;
import java.util.List;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.client.Minecraft;

/**
 * Hides your base location and name for recording/streaming: removes
 * coordinates from the F3 screen and the HUD, and replaces your username
 * everywhere text is drawn. Only affects what YOU see, nothing is sent.
 */
public class StreamerMode extends Module {

	/** Read by the FontRenderer hook, so it must be cheap. */
	public static volatile StreamerMode active;

	private final Setting hideCoords = addCheck("Hide coords", true);
	private final Setting hideName = addCheck("Hide name", true);
	private final Setting alias = addMode("Alias", "You", "You", "Me", "Player", "Streamer", "Steve", "???");
	private final Setting hideF3 = addCheck("Hide the whole F3 screen", false);
	private final Setting hideServer = addCheck("Hide server address in F3", true);

	public StreamerMode() {
		super("StreamerMode", "Hides your coords and name on screen", Category.MISC);
	}

	@Override
	public void onEnable() {
		active = this;
	}

	@Override
	public void onDisable() {
		active = null;
	}

	public boolean hidesCoords() {
		return hideCoords.getValBoolean();
	}

	/** Called for every string the font renderer draws. */
	public static String filter(String text) {
		StreamerMode sm = active;
		if (sm == null || text == null || !sm.hideName.getValBoolean()) return text;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.getSession() == null) return text;
		String name = mc.getSession().getUsername();
		if (name == null || name.isEmpty() || text.indexOf(name) == -1) return text;
		return text.replace(name, sm.alias.getValString());
	}

	/** Strips location lines from the F3 debug list. */
	public static void filterDebug(List<String> lines) {
		StreamerMode sm = active;
		if (sm == null || lines == null) return;
		if (sm.hideF3.getValBoolean()) {
			lines.clear();
			return;
		}
		if (sm.hideServer.getValBoolean()) {
			for (Iterator<String> it = lines.iterator(); it.hasNext();) {
				String s = it.next();
				if (s != null && (s.contains("wss://") || s.contains("ws://") || s.toLowerCase().startsWith("server"))) it.remove();
			}
		}
		if (!sm.hidesCoords()) return;
		for (Iterator<String> it = lines.iterator(); it.hasNext();) {
			String s = it.next();
			if (s == null) continue;
			if (s.startsWith("XYZ") || s.startsWith("Block:") || s.startsWith("Chunk") || s.startsWith("Looking at")
					|| s.startsWith("Biome") || s.startsWith("Facing")) {
				it.remove();
			}
		}
	}
}
