package borealis.client.module.world;

import java.util.HashSet;
import java.util.Set;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;

/** Finds villagers (traders), highlights them and announces new ones with their job. */
public class TraderFinder extends Module {

	public static final String[] JOBS = { "Farmer", "Librarian", "Priest", "Blacksmith", "Butcher", "Nitwit" };

	private final Setting job = addMode("Profession", "Any", "Any", "Farmer", "Librarian", "Priest", "Blacksmith", "Butcher", "Nitwit");
	private final Setting alerts = addCheck("Chat alerts", true);
	private final Setting tracers = addCheck("Tracers", true);
	private final Setting labels = addCheck("Labels", true);
	private final Setting babies = addCheck("Include babies", true);
	private final Setting range = addSlider("Only within blocks (0 = any)", 0, 0, 256, true);
	private final Setting sound = addCheck("Sound on find", false);
	private final Setting colour = addMode("Colour", "Green", "Green", "Yellow", "Aqua", "Pink", "Custom");
	private final Setting customColour = addColor("Custom colour", 0x55FF55);

	private final Set<Integer> seen = new HashSet<Integer>();
	private int count;

	public TraderFinder() {
		super("TraderFinder", "Finds and highlights villager traders", Category.BAGEL);
	}

	public static String jobName(EntityVillager v) {
		int p = v.getProfession();
		return p >= 0 && p < JOBS.length ? JOBS[p] : "Villager";
	}

	private boolean matches(EntityVillager v) {
		if (!babies.getValBoolean() && v.isChild()) return false;
		if (range.getValDouble() > 0 && mc.player != null && mc.player.getDistanceToEntity(v) > range.getValDouble()) return false;
		return job.getValString().equals("Any") || job.getValString().equals(jobName(v));
	}

	private int color() {
		switch (colour.getValString()) {
		case "Custom": return customColour.color();
		case "Yellow": return 0xFFFFD84A;
		case "Aqua": return 0xFF4AE3FF;
		case "Pink": return 0xFFFF6AD5;
		default: return 0xFF55FF55;
		}
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		count = 0;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityVillager) || !matches((EntityVillager) e)) continue;
			count++;
			if (seen.add(e.getEntityId())) { // new one
				if (sound.getValBoolean()) {
					mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(
							net.minecraft.init.SoundEvents.ENTITY_VILLAGER_YES, 1.0F));
				}
				if (alerts.getValBoolean()) {
					PlayerUtil.chat("§aTrader: §f" + jobName((EntityVillager) e) + (((EntityVillager) e).isChild() ? " (baby)" : "")
							+ " §7at §f" + (int) e.posX + " " + (int) e.posY + " " + (int) e.posZ);
				}
			}
		}
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame()) return;
		RenderUtil.begin3D(1.5F, pt);
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityVillager) || !matches((EntityVillager) e)) continue;
			double[] p = RenderUtil.interp(e, pt);
			int c = color();
			RenderUtil.box(RenderUtil.interpBox(e, pt), c, true);
			if (labels.getValBoolean()) RenderUtil.label(jobName((EntityVillager) e), p[0], p[1] + e.height + 0.6, p[2]);
			if (tracers.getValBoolean()) RenderUtil.tracer(p[0], p[1] + e.height / 2, p[2], c);
		}
		RenderUtil.end3D();
	}

	@Override
	public void onWorldChange() {
		seen.clear();
	}

	@Override
	public String getInfo() {
		return String.valueOf(count);
	}
}
