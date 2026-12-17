package borealis.client.module.world;

import java.util.HashSet;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;

/**
 * Watches over you while you're AFK (no keys or mouse for a while): if you
 * start taking damage, run low on food, or another player comes close, it
 * rings an alarm, shows an alert and writes it in chat. It can also leave the
 * server for you when someone shows up.
 */
public class AfkGuard extends Module {

	private final Setting afterSec = addSlider("AFK after (seconds)", 60, 10, 600, true);
	private final Setting damage = addCheck("Alert when you take damage", true);
	private final Setting players = addCheck("Alert when a player comes near", true);
	private final Setting range = addSlider("Player range", 32, 8, 128, true);
	private final Setting friendsToo = addCheck("Friends count too", false);
	private final Setting hunger = addCheck("Alert when food is low", true);
	private final Setting sound = addCheck("Alarm sound", true);
	private final Setting leave = addMode("Leave the server", "Never", "Never", "When a player comes", "When you take damage", "Either");

	private long lastInput = System.currentTimeMillis();
	private float lastYaw, lastPitch, lastHealth = -1;
	private boolean wasAfk, foodWarned;
	private final HashSet<String> seen = new HashSet<String>();
	private int alarmTicks;
	private long lastDamageAlert;

	public AfkGuard() {
		super("AfkGuard", "Alarm when something happens while you're AFK: damage, players nearby, hunger", Category.BAGEL);
	}

	private boolean anyInput() {
		if (mc.currentScreen != null) return true; // typing in chat, using a chest...
		if (mc.player.rotationYaw != lastYaw || mc.player.rotationPitch != lastPitch) return true;
		if (PlayerUtil.isMoving() || mc.gameSettings.keyBindJump.isKeyDown() || mc.gameSettings.keyBindSneak.isKeyDown()) return true;
		return mc.gameSettings.keyBindAttack.isKeyDown() || mc.gameSettings.keyBindUseItem.isKeyDown();
	}

	public boolean isAfk() {
		return wasAfk;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		long now = System.currentTimeMillis();
		if (anyInput()) lastInput = now;
		lastYaw = mc.player.rotationYaw;
		lastPitch = mc.player.rotationPitch;
		boolean afk = now - lastInput >= afterSec.getValDouble() * 1000;
		if (afk && !wasAfk) {
			seen.clear();
			for (EntityPlayer p : mc.world.playerEntities) if (p != mc.player) seen.add(p.getName()); // already here: no alarm
			foodWarned = false;
			Notifications.push("AfkGuard", "You're AFK, watching over you", true);
		} else if (!afk && wasAfk) {
			alarmTicks = 0;
			Notifications.push("AfkGuard", "Welcome back", true);
		}
		wasAfk = afk;
		float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
		boolean hurt = lastHealth >= 0 && hp < lastHealth - 0.01F;
		lastHealth = hp;
		if (!afk) return;

		if (hurt && damage.getValBoolean() && now - lastDamageAlert <= 5000) alarmTicks = 60;
		if (hurt && damage.getValBoolean() && now - lastDamageAlert > 5000) { // one message every 5 s, the alarm keeps going
			lastDamageAlert = now;
			alert("You're taking damage! " + Math.round(mc.player.getHealth()) + " health left");
			if (leave.getValString().equals("When you take damage") || leave.getValString().equals("Either")) leaveServer("you took damage");
		}
		if (players.getValBoolean()) {
			for (EntityPlayer p : mc.world.playerEntities) {
				if (p == mc.player || seen.contains(p.getName())) continue;
				if (!friendsToo.getValBoolean() && Borealis.instance.friends.isFriend(p.getName())) continue;
				if (mc.player.getDistanceToEntity(p) > range.getValDouble()) continue;
				seen.add(p.getName());
				alert(p.getName() + " came near you (" + Math.round(mc.player.getDistanceToEntity(p)) + " blocks)");
				if (leave.getValString().equals("When a player comes") || leave.getValString().equals("Either")) leaveServer(p.getName() + " came near");
			}
		}
		if (hunger.getValBoolean() && !foodWarned && mc.player.getFoodStats().getFoodLevel() <= 6) {
			foodWarned = true;
			alert("Your food is low");
		}
		if (alarmTicks > 0) {
			if (alarmTicks % 10 == 0 && sound.getValBoolean()) ping();
			alarmTicks--;
		}
	}

	private void ping() {
		mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.BLOCK_NOTE_PLING, 1.6F));
	}

	private void alert(String text) {
		PlayerUtil.chat("§c[AFK] §f" + text);
		Notifications.push("AfkGuard", text, false);
		alarmTicks = 60; // three seconds of pings
		if (sound.getValBoolean()) ping();
	}

	private void leaveServer(String why) {
		if (mc.isSingleplayer() || mc.world == null) return; // nothing to leave in your own world
		mc.world.sendQuittingDisconnectingPacket();
		mc.loadWorld((net.minecraft.client.multiplayer.WorldClient) null);
		mc.shutdownIntegratedServer(new net.minecraft.client.gui.GuiMultiplayer(new net.minecraft.client.gui.GuiMainMenu()));
		Notifications.push("AfkGuard", "Left the server: " + why, false);
		setToggled(false);
	}

	@Override
	public void onWorldChange() {
		lastHealth = -1;
		lastInput = System.currentTimeMillis();
		wasAfk = false;
		seen.clear();
	}

	@Override
	public String getInfo() {
		return wasAfk ? "AFK" : null;
	}
}
