package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Skips fake players (server NPCs, anticheat test bots) when combat modules
 * pick a target. A "player" counts as a bot if it isn't in the tab list,
 * has a name no real account could have, or shows up with no ping.
 */
public class AntiBot extends Module {

	public static AntiBot INSTANCE;

	private final Setting tab = addCheck("Not in tab list", true);
	private final Setting names = addCheck("Invalid name", true);
	private final Setting ping = addCheck("No ping", false);
	private final Setting invisible = addCheck("Invisible with no armour", false);

	public AntiBot() {
		super("AntiBot", "Combat modules ignore fake players and NPCs", Category.COMBAT);
		INSTANCE = this;
	}

	private static boolean validName(String n) {
		if (n == null || n.length() < 3 || n.length() > 16) return false;
		for (int i = 0; i < n.length(); i++) {
			char c = n.charAt(i);
			if (!(c == '_' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) return false;
		}
		return true;
	}

	public static boolean isBot(Entity e) {
		AntiBot m = INSTANCE;
		if (m == null || !m.isToggled() || !(e instanceof EntityPlayer) || e == mc.player || mc.getConnection() == null) return false;
		EntityPlayer p = (EntityPlayer) e;
		NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(p.getUniqueID());
		if (m.tab.getValBoolean() && info == null) return true;
		if (m.names.getValBoolean() && !validName(p.getName())) return true;
		if (m.ping.getValBoolean() && info != null && info.getResponseTime() <= 0) return true;
		if (m.invisible.getValBoolean() && p.isInvisible()) {
			boolean armour = false;
			for (net.minecraft.item.ItemStack s : p.getArmorInventoryList()) if (!s.func_190926_b()) armour = true;
			if (!armour) return true;
		}
		return false;
	}
}
