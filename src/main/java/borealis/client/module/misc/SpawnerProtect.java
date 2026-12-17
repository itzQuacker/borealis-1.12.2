package borealis.client.module.misc;

import java.util.HashMap;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.util.BlockUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.BlockPos;

/**
 * Guards your spawners: when a player who isn't on your friend list comes
 * within range it warns you (chat, toast, sound) and can mine the spawners
 * in reach (use a Silk Touch pickaxe) and/or disconnect you.
 */
public class SpawnerProtect extends Module {

	private final Setting radius = addSlider("Radius", 24, 6, 96, true);
	private final Setting breakSpawners = addCheck("Mine spawners", false);
	private final Setting disconnect = addCheck("Disconnect", false);
	private final Setting sound = addCheck("Sound", true);

	private final Map<String, Long> warned = new HashMap<String, Long>();
	private boolean threat;

	public SpawnerProtect() {
		super("SpawnerProtect", "Warns, mines spawners or leaves when strangers come near", Category.BAGEL);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		EntityPlayer intruder = null;
		double r2 = radius.getValDouble() * radius.getValDouble();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || Borealis.instance.friends.isFriend(p.getName())) continue;
			if (mc.player.getDistanceSqToEntity(p) <= r2) {
				intruder = p;
				break;
			}
		}
		threat = intruder != null;
		if (!threat) {
			BlockUtil.stopMining();
			return;
		}

		Long t = warned.get(intruder.getName());
		if (t == null || System.currentTimeMillis() - t > 30000L) {
			warned.put(intruder.getName(), System.currentTimeMillis());
			int dist = (int) Math.sqrt(mc.player.getDistanceSqToEntity(intruder));
			PlayerUtil.chat("§c§lWARNING §f" + intruder.getName() + " §cis " + dist + " blocks from your spawners!");
			Notifications.push("SpawnerProtect", intruder.getName() + " nearby", false);
			if (sound.getValBoolean()) mc.player.playSound(SoundEvents.BLOCK_NOTE_PLING, 1.0F, 1.0F);
		}

		if (disconnect.getValBoolean()) {
			leave(intruder.getName());
			return;
		}
		if (breakSpawners.getValBoolean() && mc.currentScreen == null) {
			BlockPos target = null;
			double best = Double.MAX_VALUE;
			for (TileEntity te : mc.world.loadedTileEntityList) {
				if (!(te instanceof TileEntityMobSpawner) || !BlockUtil.inReach(te.getPos())) continue;
				double d = BlockUtil.distSqToCenter(te.getPos());
				if (d < best) {
					best = d;
					target = te.getPos();
				}
			}
			if (target != null) BlockUtil.mine(target);
		}
	}

	private void leave(String who) {
		boolean singleplayer = mc.isIntegratedServerRunning();
		mc.world.sendQuittingDisconnectingPacket();
		mc.loadWorld((WorldClient) null);
		if (singleplayer) mc.shutdownIntegratedServer(new GuiMainMenu());
		else mc.shutdownIntegratedServer(new GuiMultiplayer(new GuiMainMenu()));
		System.out.println("[Borealis] SpawnerProtect disconnected because " + who + " came close");
		setToggled(false);
	}

	@Override
	public void onDisable() {
		BlockUtil.stopMining();
	}

	@Override
	public String getInfo() {
		return threat ? "THREAT" : null;
	}
}
