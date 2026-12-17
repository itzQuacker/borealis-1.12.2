package borealis.client.module.misc;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.PlayerUtil;

/**
 * Chat macros: up to four messages (or commands), each sent with its own key.
 * Set them with .autotext 1 Good game! (1 to 4).
 */
public class AutoText extends Module implements CommandModule {

	private final Setting[] keys = new Setting[4];
	private final Setting cooldown = addSlider("Seconds between messages", 2, 0, 10, false);
	private final boolean[] wasDown = new boolean[4];
	private long lastSent;

	public AutoText() {
		super("AutoText", "Sends a saved chat message when you press its key (.autotext)", Category.MISC);
		for (int i = 0; i < 4; i++) keys[i] = addBind("Message " + (i + 1) + " key", 0);
	}

	private static String message(int i) {
		return Borealis.instance.extra.get("autotext." + (i + 1));
	}

	@Override
	public void onUpdate() {
		for (int i = 0; i < 4; i++) {
			boolean down = Setting.isDown(keys[i].getKey());
			boolean pressed = down && !wasDown[i];
			wasDown[i] = down;
			if (!pressed || !PlayerUtil.inGame() || mc.currentScreen != null) continue;
			String msg = message(i);
			if (msg == null || msg.isEmpty()) {
				PlayerUtil.chat("No message " + (i + 1) + " yet: type .autotext " + (i + 1) + " <message>");
				continue;
			}
			long now = System.currentTimeMillis();
			if (now - lastSent < cooldown.getValDouble() * 1000) continue;
			lastSent = now;
			mc.player.sendChatMessage(msg);
		}
	}

	@Override
	public String command() {
		return "autotext";
	}

	@Override
	public String usage() {
		return ".autotext <1-4> <message>  |  .autotext list  |  .autotext clear <1-4>";
	}

	@Override
	public void onCommand(String[] args) {
		if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
			for (int i = 0; i < 4; i++) {
				String m = message(i);
				PlayerUtil.chat((i + 1) + ": " + (m == null ? "§7(empty)" : m) + " §7[key: "
						+ Setting.keyName(keys[i].getKey()) + "]");
			}
			return;
		}
		if (args[0].equalsIgnoreCase("clear") && args.length > 1) {
			int n = slot(args[1]);
			if (n < 0) return;
			Borealis.instance.extra.remove("autotext." + (n + 1));
			PlayerUtil.chat("Cleared message " + (n + 1));
			return;
		}
		int n = slot(args[0]);
		if (n < 0) return;
		if (args.length < 2) {
			PlayerUtil.chat(usage());
			return;
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 1; i < args.length; i++) sb.append(i > 1 ? " " : "").append(args[i]);
		Borealis.instance.extra.put("autotext." + (n + 1), sb.toString());
		PlayerUtil.chat("Message " + (n + 1) + " saved. Set its key in the AutoText settings.");
	}

	private int slot(String s) {
		try {
			int n = Integer.parseInt(s) - 1;
			if (n >= 0 && n < 4) return n;
		} catch (NumberFormatException e) {
			// fall through
		}
		PlayerUtil.chat("Use a number from 1 to 4");
		return -1;
	}
}
