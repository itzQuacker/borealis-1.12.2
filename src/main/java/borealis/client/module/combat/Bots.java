package borealis.client.module.combat;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;

/** Opens the bot menu (sword PvP practice bots and AutoPlay). Not a real toggle. Also: .bots */
public class Bots extends Module {

	public Bots() {
		super("Bots", "Opens the bot menu: practice bots to fight, and AutoPlay to fight them for you (singleplayer)", Category.COMBAT);
	}

	@Override
	public void onEnable() {
		resetToggleSilently();
		if (mc.currentScreen != null) {
			// clicked in the menu: open over it (a queued screen only opens once no screen is open)
			mc.displayGuiScreen(new borealis.client.ui.GuiBotMenu(mc.currentScreen));
		} else {
			Borealis.instance.pendingScreen = new borealis.client.ui.GuiBotMenu(null);
		}
	}

	@Override
	public void onTickAlways() {
		BotArena.tick();
	}
}
