package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.GuiGameOver;

/** Respawns for you, tells you where you died, and can run a command afterwards (like /back). */
public class AutoRespawn extends Module {

	private final Setting deathCoords = addCheck("Print death coords", true);
	private final Setting delay = addSlider("Delay ticks", 0, 0, 60, true);
	private final Setting command = addMode("After respawning", "Nothing", "Nothing", "/back", "/home", "/spawn");
	private final Setting commandDelay = addSlider("Command delay ticks", 20, 0, 100, true);

	private boolean handled;
	private int waited, commandIn = -1;

	public AutoRespawn() {
		super("AutoRespawn", "Respawns instantly and remembers where you died", Category.MISC);
	}

	@Override
	public void onUpdate() {
		if (mc.player == null) return;
		if (commandIn >= 0 && !(mc.currentScreen instanceof GuiGameOver) && --commandIn < 0) {
			mc.player.sendChatMessage(command.getValString());
		}
		if (!(mc.currentScreen instanceof GuiGameOver)) {
			handled = false;
			waited = 0;
			return;
		}
		if (handled) return;
		if (waited++ < (int) delay.getValDouble()) return;
		handled = true;
		if (deathCoords.getValBoolean()) {
			PlayerUtil.chat("§cYou died at §f" + (int) Math.floor(mc.player.posX) + " "
					+ (int) Math.floor(mc.player.posY) + " " + (int) Math.floor(mc.player.posZ));
		}
		mc.player.respawnPlayer();
		mc.displayGuiScreen(null);
		if (!command.getValString().equals("Nothing")) commandIn = (int) commandDelay.getValDouble();
	}
}
