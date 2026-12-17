package borealis.client.util;

import borealis.client.Borealis;
import borealis.client.module.Module;
import borealis.client.util.WaypointManager.Waypoint;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.Minecraft;

/**
 * Client-side chat commands. Anything starting with "." is handled here and
 * never sent to the server.
 */
public class CommandManager {

	public static final String PREFIX = ".";

	/** @return true if the message was a client command (so do not send it). */
	public boolean handle(String message) {
		if (!message.startsWith(PREFIX) || message.length() == 1) return false;
		String[] args = message.substring(PREFIX.length()).trim().split("\\s+");
		String cmd = args[0].toLowerCase();
		try {
			if (cmd.equals("help")) help();
			else if (cmd.equals("t") || cmd.equals("toggle")) toggle(args);
			else if (cmd.equals("bind")) bind(args);
			else if (cmd.equals("unbind")) unbind(args);
			else if (cmd.equals("friend") || cmd.equals("f")) friend(args);
			else if (cmd.equals("wp") || cmd.equals("waypoint")) waypoint(args);
			else if (cmd.equals("modules")) modules();
			else if (cmd.equals("gallery") || cmd.equals("screenshots")) borealis.client.module.misc.Screenshots.openGallery();
			else if (cmd.equals("logout") || cmd.equals("signout")) borealis.client.ui.GuiFriends.signOutPublic();
			else if (cmd.equals("clips")) borealis.client.module.misc.Clips.openClips();
			else if (cmd.equals("clip") || cmd.equals("record")) borealis.client.module.misc.Clips.INSTANCE.toggleRecording();
			else if (cmd.equals("replays")) borealis.client.module.misc.Replays.command(args);
			else if (cmd.equals("replay")) borealis.client.module.misc.Clips.INSTANCE.replayCommand(args);
			else if (cmd.equals("feed") || cmd.equals("post")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiFriends(null).open("feed");
			else if (cmd.equals("profiles")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiProfiles(null);
			else if (cmd.equals("news") || cmd.equals("changelog")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiChangelog(null);
			else if (cmd.equals("friends") || cmd.equals("fr")) borealis.client.module.misc.Friends.INSTANCE.command(args);
			else if (cmd.equals("bots") || cmd.equals("bot")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiBotMenu(null);
			else if (cmd.equals("hud")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiHudEditor();
			else if (cmd.equals("config") || cmd.equals("cfg")) config(args);
			else if (cmd.equals("binds") || cmd.equals("keys")) Borealis.instance.pendingScreen = new borealis.client.ui.GuiKeybinds(null);
			else if (!moduleCommand(cmd, args)) PlayerUtil.chat("§cUnknown command. Type §f.help");
		} catch (RuntimeException e) {
			PlayerUtil.chat("§cBad arguments. Type §f.help");
		}
		Borealis.instance.config.saveIfChanged(); // commands change things; save now
		return true;
	}

	private void config(String[] a) {
		ConfigManager cm = Borealis.instance.config;
		String sub = a.length > 1 ? a[1].toLowerCase() : "list";
		if (sub.equals("save") && a.length >= 3) {
			PlayerUtil.chat(cm.saveProfile(a[2]) ? "Saved config §f" + a[2] : "§cUse letters and numbers for the name");
		} else if (sub.equals("load") && a.length >= 3) {
			PlayerUtil.chat(cm.loadProfile(a[2]) ? "Loaded config §f" + a[2] : "§cNo config called §f" + a[2]);
		} else if ((sub.equals("delete") || sub.equals("del")) && a.length >= 3) {
			PlayerUtil.chat(cm.deleteProfile(a[2]) ? "Deleted config §f" + a[2] : "§cNo config called §f" + a[2]);
		} else if (sub.equals("download") || sub.equals("backup")) {
			cm.downloadBackup();
			PlayerUtil.chat("Downloading your config backup (.txt). Keep it somewhere safe.");
		} else if (sub.equals("upload") || sub.equals("restore")) {
			cm.startUpload();
			PlayerUtil.chat("Pick your Borealis backup .txt file...");
		} else if (sub.equals("export")) {
			net.minecraft.client.gui.GuiScreen.setClipboardString(cm.serialize(true));
			PlayerUtil.chat("Copied your whole setup to the clipboard. Paste it somewhere safe as a backup.");
		} else if (sub.equals("import")) {
			String text = net.minecraft.client.gui.GuiScreen.getClipboardString();
			if (text == null || !text.contains("|")) {
				PlayerUtil.chat("§cCopy a Borealis config (from §f.config export§c) first");
				return;
			}
			cm.apply(text.replace("\r", ""), true);
			cm.saveIfChanged();
			PlayerUtil.chat("Imported the config from your clipboard");
		} else {
			java.util.List<String> names = cm.profiles();
			PlayerUtil.chat(names.isEmpty() ? "No saved configs yet. §f.config save <name>" : "Configs: §f" + join(names));
			PlayerUtil.chat("§f.config save|load|delete <name>§7, §f.config download§7 / §fupload§7 (file backup), §fexport§7 / §fimport§7 (clipboard)");
		}
	}

	private static String join(java.util.List<String> names) {
		StringBuilder sb = new StringBuilder();
		for (String n : names) sb.append(sb.length() > 0 ? ", " : "").append(n);
		return sb.toString();
	}

	private void help() {
		PlayerUtil.chat("§f.toggle <module> §7- turn a module on/off (.t)");
		PlayerUtil.chat("§f.bind <module> <key> §7- e.g. .bind KillAura R");
		PlayerUtil.chat("§f.unbind <module>");
		PlayerUtil.chat("§f.friend add|del|list <name> §7- aura ignores friends");
		PlayerUtil.chat("§f.wp §7or §fB§7 opens the waypoint menu  §f.wp add <name> [x y z] | del | list | clear");
		PlayerUtil.chat("§f.modules §7- list every module   §f.hud §7- move HUD elements   §f.bots §7- bot menu");
		PlayerUtil.chat("§f.config save|load|delete <name> | export | import §7- config profiles and backups");
		PlayerUtil.chat("§f.friends §7- friends panel (or Y)  §f.friends add <name> | code | key <key>");
		PlayerUtil.chat("§f.friends status <text> §7- your status  §f.friends invite <name> §7- invite to this server");
		PlayerUtil.chat("§f.crack §7- SeedCracker: find the server's seed from structures (§f.crack list§7, §f.crack add§7)");
		PlayerUtil.chat("§f.seed <number> §7- world seed for Xray  §f.seed stats §7- how well predictions match");
		PlayerUtil.chat("§f.clip §7- start / stop recording (F8)  §f.replay §7- save the last few seconds (F9; .replay on / off)  §f.clips §7- your clips  §f.feed §7- posts from friends");
		PlayerUtil.chat("§f.replays §7- watch recorded games (Misc > Replays records them)  §f.replays stop §7- end and save this recording");
		PlayerUtil.chat("§f.gallery §7- screenshots  §f.profiles §7- config profiles  §f.news §7- what's new  §7(J = quick search)");
		for (Module m : Borealis.instance.moduleManager.getModuleList()) {
			if (m instanceof CommandModule) PlayerUtil.chat("§f" + ((CommandModule) m).usage());
		}
		PlayerUtil.chat("§7Right Shift opens the ClickGUI.");
	}

	private Module module(String name) {
		Module m = Borealis.instance.moduleManager.getModule(name);
		if (m == null) PlayerUtil.chat("§cNo module called §f" + name);
		return m;
	}

	private void toggle(String[] a) {
		Module m = module(a[1]);
		if (m == null) return;
		if (m.builtIn) {
			PlayerUtil.chat(m.getName() + " is built in now and always on");
			return;
		}
		boolean before = m.isToggled();
		m.toggle();
		if (m.isToggled() != before) PlayerUtil.chat(m.getName() + (m.isToggled() ? " §aenabled" : " §cdisabled"));
	}

	private void bind(String[] a) {
		Module m = module(a[1]);
		if (m == null) return;
		int key = keyCode(a[2]);
		if (key <= 0) {
			PlayerUtil.chat("§cUnknown key §f" + a[2]);
			return;
		}
		m.setKey(key);
		PlayerUtil.chat(m.getName() + " bound to §f" + Keyboard.getKeyName(key));
	}

	private void unbind(String[] a) {
		Module m = module(a[1]);
		if (m == null) return;
		m.setKey(0);
		PlayerUtil.chat(m.getName() + " unbound");
	}

	private static int keyCode(String name) {
		for (int i = 1; i < 256; i++) {
			String k = Keyboard.getKeyName(i);
			if (k != null && k.equalsIgnoreCase(name)) return i;
		}
		return -1;
	}

	private void friend(String[] a) {
		FriendManager f = Borealis.instance.friends;
		String sub = a[1].toLowerCase();
		if (sub.equals("list")) {
			StringBuilder sb = new StringBuilder();
			for (String name : f.all()) sb.append(sb.length() > 0 ? ", " : "").append(name);
			PlayerUtil.chat("Friends: §f" + (sb.length() == 0 ? "none" : sb.toString()));
		} else if (sub.equals("add")) {
			PlayerUtil.chat(f.add(a[2]) ? "Added §a" + a[2] : a[2] + " is already a friend");
		} else if (sub.equals("del") || sub.equals("remove")) {
			PlayerUtil.chat(f.remove(a[2]) ? "Removed §c" + a[2] : a[2] + " is not a friend");
		} else {
			PlayerUtil.chat("§c.friend add|del|list <name>");
		}
	}

	private void waypoint(String[] a) {
		WaypointManager wm = Borealis.instance.waypoints;
		Minecraft mc = Minecraft.getMinecraft();
		if (a.length < 2 || a[1].equalsIgnoreCase("menu")) { // ".wp" alone opens the waypoint menu
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiWaypoints();
			return;
		}
		String sub = a[1].toLowerCase();
		if (sub.equals("list")) {
			if (wm.all().isEmpty()) PlayerUtil.chat("No waypoints yet. §f.wp add <name>");
			for (Waypoint w : wm.all()) {
				PlayerUtil.chat("§b" + w.name + " §f" + w.x + " " + w.y + " " + w.z + " §7(" + dimName(w.dimension) + ")");
			}
		} else if (sub.equals("add")) {
			int x, y, z;
			if (a.length >= 6) {
				x = Integer.parseInt(a[3]);
				y = Integer.parseInt(a[4]);
				z = Integer.parseInt(a[5]);
			} else {
				x = (int) Math.floor(mc.player.posX);
				y = (int) Math.floor(mc.player.posY);
				z = (int) Math.floor(mc.player.posZ);
			}
			String name = a.length >= 3 ? a[2] : wm.freeName("Waypoint");
			wm.add(new Waypoint(name, x, y, z, mc.player.dimension));
			PlayerUtil.chat("Waypoint §b" + name + "§r set at §f" + x + " " + y + " " + z + " §7(press B to edit)");
		} else if (sub.equals("del") || sub.equals("remove")) {
			PlayerUtil.chat(wm.remove(a[2]) ? "Deleted §b" + a[2] : "No waypoint called " + a[2]);
		} else if (sub.equals("clear")) {
			wm.clear();
			PlayerUtil.chat("All waypoints cleared");
		} else {
			PlayerUtil.chat("§c.wp add <name> [x y z] | del <name> | list | clear");
		}
	}

	private boolean moduleCommand(String cmd, String[] args) {
		for (Module m : Borealis.instance.moduleManager.getModuleList()) {
			if (m instanceof CommandModule && ((CommandModule) m).command().equalsIgnoreCase(cmd)) {
				if (!ServerRules.mayEnable(m)) return true; // Tierfall: not here
				String[] rest = new String[args.length - 1];
				System.arraycopy(args, 1, rest, 0, rest.length);
				((CommandModule) m).onCommand(rest);
				return true;
			}
		}
		return false;
	}

	private static String dimName(int dim) {
		return dim == -1 ? "Nether" : dim == 1 ? "End" : "Overworld";
	}

	private void modules() {
		StringBuilder sb = new StringBuilder();
		for (Module m : Borealis.instance.moduleManager.getMenuModules()) {
			if (sb.length() > 0) sb.append("§7, ");
			sb.append(m.isToggled() ? "§a" : "§f").append(m.getName());
		}
		PlayerUtil.chat(sb.toString());
	}
}
