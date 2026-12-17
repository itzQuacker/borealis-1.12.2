package borealis.client.module.misc;

import java.util.HashSet;
import java.util.Set;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;

/** Warns you (chat, toast and a sound) when a player comes into render distance, e.g. near your base. */
public class PlayerAlert extends Module {

	private final Setting sound = addCheck("Sound", true);
	private final Setting leaving = addCheck("Tell me when they leave", false);
	private final Setting friends = addCheck("Alert for friends", false);
	private final Setting range = addSlider("Only within blocks (0 = any)", 0, 0, 128, true);
	private final Setting chat = addCheck("Message in chat", true);
	private final Setting popup = addCheck("Popup", true);
	private final Setting coords = addCheck("Show their coords", true);
	private final Setting cooldown = addSlider("Same player again after (s)", 30, 0, 300, true);

	private final java.util.Map<String, Long> lastAlert = new java.util.HashMap<String, Long>();

	private final Set<String> present = new HashSet<String>();
	private long joinedAt;

	public PlayerAlert() {
		super("PlayerAlert", "Alerts you when a player enters render distance", Category.MISC);
	}

	@Override
	public void onWorldChange() {
		present.clear();
		joinedAt = System.currentTimeMillis();
	}

	@Override
	public void onEnable() {
		present.clear();
		joinedAt = System.currentTimeMillis();
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		boolean quiet = System.currentTimeMillis() - joinedAt < 4000; // don't spam everyone already there when you join
		Set<String> now = new HashSet<String>();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player) continue;
			String n = p.getName();
			now.add(n);
			if (present.contains(n) || quiet) continue;
			if (!friends.getValBoolean() && Borealis.instance.friends.isFriend(n)) continue;
			int d = (int) mc.player.getDistanceToEntity(p);
			if (range.getValDouble() > 0 && d > range.getValDouble()) {
				now.remove(n); // not "present" yet: alert when they come closer
				continue;
			}
			Long last = lastAlert.get(n);
			if (last != null && System.currentTimeMillis() - last < cooldown.getValDouble() * 1000) continue;
			lastAlert.put(n, System.currentTimeMillis());
			if (chat.getValBoolean()) {
				PlayerUtil.chat("§e" + n + "§7 entered render distance (§f" + d + "m"
						+ (coords.getValBoolean() ? "§7 at §f" + (int) p.posX + " " + (int) p.posY + " " + (int) p.posZ : "") + "§7)");
			}
			if (popup.getValBoolean()) Notifications.push(n, "entered render distance (" + d + "m)", true);
			if (sound.getValBoolean()) mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_PLING, 1.6F));
		}
		if (leaving.getValBoolean() && !quiet) {
			for (String n : present) {
				if (!now.contains(n)) PlayerUtil.chat("§7" + n + " left render distance");
			}
		}
		present.clear();
		present.addAll(now);
	}
}
