package borealis.client.module.world;

import java.util.ArrayList;
import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.PlayerUtil;

/**
 * A menu of buttons for the server commands you use all the time (/ah, /sell,
 * /home, /kit...), opened with one key. Add, change and remove buttons in the
 * menu itself or with .cmds.
 */
public class CommandShortcuts extends Module implements CommandModule {

	public static CommandShortcuts INSTANCE;
	private static final String KEY = "cmds.list";
	private static final String[][] DEFAULTS = { { "Auction", "/ah" }, { "Sell", "/sell" }, { "Home", "/home" }, { "Shop", "/shop" },
			{ "Spawn", "/spawn" }, { "Kit", "/kit" }, { "Balance", "/bal" }, { "Shards", "/shards" } };

	private final Setting key = addBind("Menu key", net.lax1dude.eaglercraft.KeyboardConstants.KEY_K);
	public final Setting closeAfter = addCheck("Close after a click", true);
	public final Setting confirm = addCheck("Say what was sent in chat", false);

	private boolean wasDown;

	public CommandShortcuts() {
		super("CommandShortcuts", "A button menu for server commands like /ah, /sell, /home and /kit (K)", Category.BAGEL);
		INSTANCE = this;
	}

	/** The buttons: {label, command}. */
	public static List<String[]> list() {
		List<String[]> out = new ArrayList<String[]>();
		String s = Borealis.instance.extra.get(KEY);
		if (s == null) {
			for (String[] d : DEFAULTS) out.add(new String[] { d[0], d[1] });
			return out;
		}
		for (String part : s.split("\u001e")) {
			int i = part.indexOf('\u001f');
			if (i > 0) out.add(new String[] { part.substring(0, i), part.substring(i + 1) });
		}
		return out;
	}

	public static void save(List<String[]> l) {
		StringBuilder sb = new StringBuilder();
		for (String[] e : l) {
			if (sb.length() > 0) sb.append('\u001e');
			sb.append(e[0].replace('\u001e', ' ').replace('\u001f', ' ')).append('\u001f').append(e[1].replace('\u001e', ' '));
		}
		Borealis.instance.extra.put(KEY, sb.toString());
	}

	public static void run(String command) {
		if (!PlayerUtil.inGame() || command == null || command.trim().isEmpty()) return;
		String c = command.trim();
		if (!c.startsWith("/")) c = "/" + c;
		mc.player.sendChatMessage(c);
		if (INSTANCE != null && INSTANCE.confirm.getValBoolean()) PlayerUtil.chat("§7Sent §f" + c);
	}

	@Override
	public void onTickAlways() {
		boolean down = Setting.isDown(key.getKey());
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (pressed && isToggled() && PlayerUtil.inGame() && mc.currentScreen == null) {
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiShortcuts();
		}
	}

	@Override
	public void onEnable() {
		if (mc.player != null) PlayerUtil.chat("Press " + Setting.keyName(key.getKey()) + " for your command menu");
	}

	@Override
	public String command() {
		return "cmds";
	}

	@Override
	public String usage() {
		return ".cmds  |  .cmds add <label> <command>  |  .cmds remove <n>  |  .cmds list  |  .cmds reset";
	}

	@Override
	public void onCommand(String[] args) {
		List<String[]> l = list();
		if (args.length == 0) {
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiShortcuts();
			return;
		}
		String sub = args[0].toLowerCase();
		if (sub.equals("list")) {
			for (int i = 0; i < l.size(); i++) PlayerUtil.chat((i + 1) + ". " + l.get(i)[0] + " §7" + l.get(i)[1]);
		} else if (sub.equals("add") && args.length >= 3) {
			StringBuilder c = new StringBuilder();
			for (int i = 2; i < args.length; i++) c.append(i > 2 ? " " : "").append(args[i]);
			l.add(new String[] { args[1], c.toString() });
			save(l);
			PlayerUtil.chat("Added " + args[1]);
		} else if (sub.equals("remove") && args.length >= 2) {
			try {
				String[] gone = l.remove(Integer.parseInt(args[1]) - 1);
				save(l);
				PlayerUtil.chat("Removed " + gone[0]);
			} catch (RuntimeException e) {
				PlayerUtil.chat("Use a number from .cmds list");
			}
		} else if (sub.equals("reset")) {
			Borealis.instance.extra.remove(KEY);
			PlayerUtil.chat("Back to the default buttons");
		} else {
			PlayerUtil.chat(usage());
		}
	}
}
