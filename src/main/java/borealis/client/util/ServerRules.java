package borealis.client.util;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import borealis.client.Borealis;
import borealis.client.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Tierfall rules: on Tierfall only looks-only modules run (HUD, crosshair, animations,
 * hit colour...), plus toggle sprint / sneak, the menu, friends chat and the FPS savers.
 * Everything else (all of Combat and Bagel SMP, ESP, Xray, FullBright...) is switched off
 * when you join and can't be switched on there; it comes back on when you leave.
 */
public final class ServerRules {

	/** Modules that may run on Tierfall. */
	private static final Set<String> ALLOWED = new HashSet<String>(Arrays.asList(
			// how things look
			"ClickGUI", "HUD", "Crosshair", "BlockOutline", "Animations", "HitColor", "EnchantGlow", "HitParticles", "ItemPhysics",
			"JumpCircles", "Trails", "TotemAnimation", "Ambience", "NoHurtCam", "NoDynamicFOV", "Zoom", "ChunkBorders",
			"FullBright", "FreeLook", "Nametags", "Cosmetics", "HitboxView",
			// toggle sprint and toggle crouch
			"ToggleSprintSneak", "AutoJumpReset", // AutoJumpReset: allowed by Tierfall's owner
			// FPS and memory (no effect on the game)
			"FPSBoost", "Culling", "DynamicFPS", "MemoryFix", "SmoothFPS",
			// not gameplay
			"Screenshots", "StreamerMode", "Friends", "AutoLogin"));

	private static final String KEY = "tierfall.restore";
	private static boolean was;

	private ServerRules() {
	}

	public static boolean isTierfall(String address) {
		if (address == null) return false;
		String h = address.trim().toLowerCase();
		int i = h.indexOf("://");
		if (i >= 0) h = h.substring(i + 3);
		int end = h.length();
		for (char c : new char[] { '/', ':' }) {
			int j = h.indexOf(c);
			if (j >= 0 && j < end) end = j;
		}
		h = h.substring(0, end);
		return h.equals("tierfall.net") || h.endsWith(".tierfall.net");
	}

	/** Playing on Tierfall right now. */
	public static boolean restricted() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc == null || mc.world == null || mc.isSingleplayer()) return false;
		ServerData d = mc.getCurrentServerData();
		return d != null && isTierfall(d.serverIP);
	}

	/** Was on Tierfall at the last tick (cheap, for code that runs every frame). */
	public static boolean active() {
		return was;
	}

	public static boolean allowed(Module m) {
		return ALLOWED.contains(m.getName());
	}

	/** Module.setToggled: false = don't switch this on here (says so in chat). */
	public static boolean mayEnable(Module m) {
		if (allowed(m) || !restricted()) return true;
		PlayerUtil.chat("§c" + m.getName() + " isn't allowed on Tierfall §7(only looks-only mods and toggle sprint / sneak)");
		return false;
	}

	/** Every tick: switch blocked modules off on Tierfall, and back on afterwards. */
	public static void tick() {
		Borealis c = Borealis.instance;
		if (c == null) return;
		boolean now = restricted();
		if (now) {
			StringBuilder off = new StringBuilder();
			for (Module m : c.moduleManager.getModuleList()) {
				if (m.isToggled() && !allowed(m) && !m.builtIn) {
					m.setToggled(false);
					off.append(off.length() > 0 ? "," : "").append(m.getName());
				}
			}
			if (off.length() > 0) {
				String old = c.extra.get(KEY);
				c.extra.put(KEY, old == null || old.isEmpty() ? off.toString() : old + "," + off);
				if (!was) PlayerUtil.chat("§6Tierfall: §7only looks-only mods are on here. " + off.toString().split(",").length + " other mods are paused until you leave.");
			}
		} else if (c.extra.containsKey(KEY)) { // left Tierfall (or restarted): switch them back on
			String list = c.extra.remove(KEY);
			for (String n : list.split(",")) {
				Module m = n.isEmpty() ? null : c.moduleManager.getModule(n);
				if (m != null) m.setToggled(true);
			}
		}
		was = now;
	}
}
