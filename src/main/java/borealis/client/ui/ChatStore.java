package borealis.client.ui;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.text.TextComponentString;

/**
 * Chat history that survives leaving a server and reloading the page: the last 100
 * chat lines and the last 100 messages you sent (up/down arrows) are kept and saved
 * to borealis-chat.txt. Turned off with ClickGUI's "Keep chat history".
 */
public final class ChatStore {

	private ChatStore() {
	}

	static final int MAX = 100;
	static final String DIVIDER = "§8§m          §r §7Earlier chat §8§m          ";
	static final List<String> received = new ArrayList<String>(); // oldest first, formatted text
	static boolean loaded, dirty, restoring;
	static long lastSave;

	public static boolean on() {
		if (borealis.client.Variant.vanilla()) return false;
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null || g.keepChat.getValBoolean();
	}

	private static VFile2 file() {
		return new VFile2(Minecraft.mcDataDir, "borealis-chat.txt");
	}

	/** First use: put the saved chat and sent messages back. */
	public static void ensureLoaded(GuiNewChat chat) {
		if (loaded) return;
		loaded = true;
		if (!on()) return;
		try {
			VFile2 f = file();
			if (!f.exists()) return;
			List<String> sent = chat.getSentMessages();
			List<String> lines = new ArrayList<String>();
			for (String l : f.getAllChars().split("\n")) {
				if (l.length() < 2) continue;
				String v = l.substring(2).replace("\\n", "\n").replace("\\\\", "\\");
				if (l.charAt(0) == 'S') sent.add(v);
				else if (l.charAt(0) == 'R') lines.add(v);
			}
			while (sent.size() > MAX) sent.remove(0);
			if (!lines.isEmpty()) {
				restoring = true;
				for (String l : lines) chat.bpAddOld(new TextComponentString(l));
				if (!DIVIDER.equals(lines.get(lines.size() - 1))) chat.bpAddOld(new TextComponentString(DIVIDER));
				restoring = false;
				received.addAll(lines);
			}
		} catch (Throwable t) {
			restoring = false;
		}
	}

	/** A new chat line (not a restored one). */
	public static void received(String formatted) {
		if (restoring || !on()) return;
		received.add(formatted);
		while (received.size() > MAX) received.remove(0);
		dirty = true;
	}

	public static void sent() {
		if (on()) dirty = true;
	}

	/** Going back to the title or server list: keep the chat (with a divider) instead of clearing it. */
	public static boolean keepOnLeave(GuiNewChat chat) {
		if (!on()) return false;
		ensureLoaded(chat);
		if (!received.isEmpty() && !DIVIDER.equals(received.get(received.size() - 1))) {
			restoring = true;
			chat.bpAddOld(new TextComponentString(DIVIDER));
			restoring = false;
			received.add(DIVIDER);
			dirty = true;
		}
		save(chat);
		return true;
	}

	/** Called every frame from the chat: saves at most every 10 seconds. */
	public static void tick(GuiNewChat chat) {
		if (dirty && System.currentTimeMillis() - lastSave > 10000L) save(chat);
	}

	static void save(GuiNewChat chat) {
		if (!on()) return;
		dirty = false;
		lastSave = System.currentTimeMillis();
		StringBuilder b = new StringBuilder();
		List<String> sent = chat.getSentMessages();
		for (int i = Math.max(0, sent.size() - MAX); i < sent.size(); i++) b.append("S ").append(esc(sent.get(i))).append('\n');
		for (String r : received) b.append("R ").append(esc(r)).append('\n');
		try {
			file().setAllChars(b.toString());
		} catch (Throwable t) {
		}
	}

	private static String esc(String s) {
		return s.replace("\\", "\\\\").replace("\n", "\\n");
	}
}
