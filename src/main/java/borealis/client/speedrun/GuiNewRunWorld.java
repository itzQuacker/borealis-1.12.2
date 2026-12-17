package borealis.client.speedrun;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

/**
 * Shown once the old world has shut down: deletes it when the bot made it itself (never a world
 * of yours), then starts a new survival world with a random seed for the next run.
 */
final class GuiNewRunWorld extends GuiScreen {

	private final String delete;
	private final int number;
	private final WorldType type;
	private boolean started;

	GuiNewRunWorld(String delete, int number, WorldType type) {
		this.delete = delete;
		this.number = number;
		this.type = type == WorldType.MODERN ? WorldType.MODERN : WorldType.DEFAULT; // flat, debug and the rest: a normal world
	}

	@Override
	public void updateScreen() {
		if (started) return;
		started = true;
		if (delete != null) {
			try {
				mc.getSaveLoader().flushCache();
				mc.getSaveLoader().deleteWorldDirectory(delete);
				System.out.println("[Speedrun] deleted the world it gave up on (" + delete + ")");
			} catch (Throwable t) {
				System.out.println("[Speedrun] couldn't delete " + delete + ": " + t);
			}
		}
		String name = "Speedrun " + number;
		String folder = GuiCreateWorld.getUncollidingSaveDirName(mc.getSaveLoader(), SpeedrunBot.BOT_WORLD + number);
		WorldSettings ws = new WorldSettings(new EaglercraftRandom().nextLong(), GameType.SURVIVAL, true, false, type);
		System.out.println("[Speedrun] new world " + folder + " (" + type.getWorldTypeName() + ") seed " + ws.getSeed());
		mc.launchIntegratedServer(folder, name, ws);
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		drawDefaultBackground();
		drawCenteredString(fontRendererObj, "SpeedrunBot: making a new world", width / 2, height / 2 - 4, 0xFFFFFF);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
