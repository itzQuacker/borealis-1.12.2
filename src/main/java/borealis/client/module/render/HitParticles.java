package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;

/** Extra particles (and an optional sound) when you hit something. Only you see them. */
public class HitParticles extends Module {

	private final Setting type = addMode("Particles", "Crit", "Crit", "Magic crit", "Hearts", "Blood", "Flames", "Sparks", "Smoke", "Notes");
	private final Setting amount = addSlider("Amount", 12, 1, 40, true);
	private final Setting onlyCrits = addCheck("Only on critical hits", false);
	private final Setting players = addCheck("Players only", false);
	private final Setting sound = addMode("Hit sound", "Off", "Off", "Ding", "Click", "Bass", "Glass");

	public HitParticles() {
		super("HitParticles", "Extra particles and sounds when you hit", Category.RENDER);
	}

	@Override
	public void onAttack(Entity t) {
		if (!(t instanceof EntityLivingBase) || mc.world == null) return;
		if (players.getValBoolean() && !(t instanceof net.minecraft.entity.player.EntityPlayer)) return;
		boolean crit = !mc.player.onGround && mc.player.fallDistance > 0 && mc.player.motionY < 0 && !mc.player.isInWater();
		if (onlyCrits.getValBoolean() && !crit) return;
		String m = type.getValString();
		int n = (int) amount.getValDouble();
		for (int i = 0; i < n; i++) {
			double x = t.posX + (Math.random() - 0.5) * t.width * 1.2, y = t.posY + Math.random() * t.height, z = t.posZ + (Math.random() - 0.5) * t.width * 1.2;
			double vx = (Math.random() - 0.5) * 0.4, vy = Math.random() * 0.3, vz = (Math.random() - 0.5) * 0.4;
			if (m.equals("Crit")) mc.world.spawnParticle(EnumParticleTypes.CRIT, x, y, z, vx, vy, vz);
			else if (m.equals("Magic crit")) mc.world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, x, y, z, vx, vy, vz);
			else if (m.equals("Hearts")) mc.world.spawnParticle(EnumParticleTypes.HEART, x, y, z, 0, 0.1, 0);
			else if (m.equals("Blood")) mc.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, x, y, z, vx, vy, vz, Block.getStateId(Blocks.REDSTONE_BLOCK.getDefaultState()));
			else if (m.equals("Flames")) mc.world.spawnParticle(EnumParticleTypes.FLAME, x, y, z, vx * 0.2, vy * 0.2, vz * 0.2);
			else if (m.equals("Sparks")) mc.world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, x, y, z, vx * 0.5, vy * 0.5, vz * 0.5);
			else if (m.equals("Smoke")) mc.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, vx * 0.2, 0.05, vz * 0.2);
			else mc.world.spawnParticle(EnumParticleTypes.NOTE, x, y, z, Math.random(), 0, 0);
		}
		String s = sound.getValString();
		if (s.equals("Ding")) mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5F, 1.6F);
		else if (s.equals("Click")) mc.player.playSound(SoundEvents.UI_BUTTON_CLICK, 0.4F, 1.8F);
		else if (s.equals("Bass")) mc.player.playSound(SoundEvents.BLOCK_NOTE_BASS, 0.7F, 1.0F);
		else if (s.equals("Glass")) mc.player.playSound(SoundEvents.BLOCK_GLASS_BREAK, 0.4F, 1.5F);
	}
}
