package borealis.client.module.misc;

import java.util.List;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.GuiUtil;
import borealis.client.util.PlayerUtil;

/**
 * Logs you in automatically on servers that ask for /login. Save your
 * password once per server with ".login set <password>" (it's kept only in
 * this browser and never shown in chat), and it types /login for you when
 * the server asks (or a few seconds after joining).
 */
public class AutoLogin extends Module implements CommandModule {

	private final Setting delay = addSlider("Delay (seconds)", 1.0, 0.2, 5.0, false);
	private final Setting waitForPrompt = addCheck("Wait for the login message", true);
	private final Setting fallback = addSlider("Send anyway after (seconds)", 6, 2, 30, true);
	private final Setting register = addCheck("Also /register if asked", false);

	private long joinedAt, sendAt;
	private boolean sent, prompted, registerAsked, stopped;

	public AutoLogin() {
		super("AutoLogin", "Types /login <password> for you on servers that ask", Category.MISC);
	}

	public String command() {
		return "login";
	}

	public String usage() {
		return ".login set <password> | set <server> <password> | clear | list | now";
	}

	private static String server() {
		net.minecraft.client.multiplayer.ServerData d = net.minecraft.client.Minecraft.getMinecraft().getCurrentServerData();
		return d == null ? null : d.serverIP.toLowerCase();
	}

	private static String key(String server) {
		return "login." + server.replace("|", "");
	}

	private static String password(String server) {
		return server == null ? null : Borealis.instance.extra.get(key(server));
	}

	public void onCommand(String[] a) {
		forgetTypedPassword();
		String sub = a.length > 0 ? a[0].toLowerCase() : "list";
		if (sub.equals("set") && a.length >= 2) {
			String srv = a.length >= 3 ? a[1].toLowerCase() : server();
			String pw = a.length >= 3 ? a[2] : a[1];
			if (srv == null) {
				PlayerUtil.chat("§cJoin the server first, or use §f.login set <server> <password>");
				return;
			}
			Borealis.instance.extra.put(key(srv), pw);
			PlayerUtil.chat("Saved your login for §f" + srv + "§7 (" + mask(pw) + "). It's kept only in this browser.");
			if (!isToggled()) setToggled(true);
		} else if (sub.equals("clear")) {
			String srv = a.length >= 2 ? a[1].toLowerCase() : server();
			if (srv != null) Borealis.instance.extra.remove(key(srv));
			PlayerUtil.chat("Forgot the login for §f" + srv);
		} else if (sub.equals("now")) {
			send();
		} else {
			int n = 0;
			for (String k : Borealis.instance.extra.keySet()) {
				if (!k.startsWith("login.")) continue;
				PlayerUtil.chat("§f" + k.substring(6) + "§7: " + mask(Borealis.instance.extra.get(k)));
				n++;
			}
			if (n == 0) PlayerUtil.chat("No saved logins. Join a server and type §f.login set <password>");
		}
	}

	private static String mask(String pw) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < pw.length(); i++) sb.append('*');
		return sb.toString();
	}

	/** Takes the ".login set ..." line out of the chat history so the password can't be scrolled back to. */
	private void forgetTypedPassword() {
		if (mc.ingameGUI == null) return;
		List<String> sent = mc.ingameGUI.getChatGUI().getSentMessages();
		for (int i = sent.size() - 1; i >= 0 && i >= sent.size() - 3; i--) {
			if (sent.get(i).toLowerCase().startsWith(".login")) sent.remove(i);
		}
	}

	@Override
	public void onWorldChange() {
		joinedAt = System.currentTimeMillis();
		sent = prompted = registerAsked = stopped = false;
		sendAt = 0;
	}

	@Override
	public void onChatReceived(String text) {
		if (sent || stopped) return;
		String l = GuiUtil.strip(text).toLowerCase();
		if (l.contains("wrong password") || l.contains("incorrect password")) {
			stopped = true;
			PlayerUtil.chat("§cThe saved password was wrong. Update it with §f.login set <password>");
			return;
		}
		if (l.contains("/register") && register.getValBoolean()) {
			registerAsked = true;
			sendAt = System.currentTimeMillis() + (long) (delay.getValDouble() * 1000);
		} else if (l.contains("/login") || l.contains("please login") || l.contains("please log in") || l.contains("log in with")) {
			prompted = true;
			sendAt = System.currentTimeMillis() + (long) (delay.getValDouble() * 1000);
		}
	}

	@Override
	public void onUpdate() {
		if (sent || stopped || mc.player == null || password(server()) == null) return;
		long now = System.currentTimeMillis();
		boolean due = sendAt > 0 && now >= sendAt;
		boolean late = (!waitForPrompt.getValBoolean() && now - joinedAt > delay.getValDouble() * 1000)
				|| (!prompted && !registerAsked && now - joinedAt > fallback.getValDouble() * 1000);
		if (due || late) send();
	}

	private void send() {
		String pw = password(server());
		if (pw == null || mc.player == null) {
			PlayerUtil.chat("§cNo saved password for this server. §f.login set <password>");
			return;
		}
		sent = true;
		mc.player.sendChatMessage(registerAsked ? "/register " + pw + " " + pw : "/login " + pw);
	}

	@Override
	public String getInfo() {
		return password(server()) != null ? "saved" : null;
	}
}
