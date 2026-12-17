package net.minecraft.backport.v1_16;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Client side of the 1.16 nether biomes: each one has its own fog colour, and the
 * basalt deltas are full of drifting ash. The client doesn't know the world seed
 * (and on servers the zones come from the server), so the zone is read from the
 * blocks around the player, which works in singleplayer and on servers alike.
 */
public final class NetherAmbience {

	private NetherAmbience() {
	}

	/** 1.16 fog colours: nether wastes, crimson forest, warped forest, soul sand valley, basalt deltas. */
	private static final int[] FOG = { 0x330808, 0x330303, 0x1A051A, 0x1B4745, 0x685F70 };
	private static int zone = 0;
	private static float r = 0.2F, g = 0.03F, b = 0.03F;
	private static long lastTick = Long.MIN_VALUE, lastFrame;
	private static World lastWorld;

	public static Vec3d fogColor(Vec3d vanilla) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null || Backport116.BASALT == null) return vanilla;
		long now = Minecraft.getSystemTime();
		if (mc.world != lastWorld) { // new dimension or world: jump straight to the right colour
			lastWorld = mc.world;
			zone = sample(mc.world, new BlockPos(mc.player));
			int c = FOG[zone];
			r = (c >> 16 & 255) / 255.0F;
			g = (c >> 8 & 255) / 255.0F;
			b = (c & 255) / 255.0F;
			lastFrame = now;
		}
		long t = mc.world.getTotalWorldTime();
		if (t != lastTick) {
			lastTick = t;
			if (t % 10L == 0L) zone = sample(mc.world, new BlockPos(mc.player));
			if (zone == 4 && !mc.isGamePaused()) ash(mc);
		}
		float k = 1.0F - (float) Math.exp(-(now - lastFrame) / 1200.0D); // fades over a couple of seconds
		lastFrame = now;
		int c = FOG[zone];
		r += ((c >> 16 & 255) / 255.0F - r) * k;
		g += ((c >> 8 & 255) / 255.0F - g) * k;
		b += ((c & 255) / 255.0F - b) * k;
		return new Vec3d(r, g, b);
	}

	/** The zone whose blocks dominate the area around the player (0 = wastes if none does). */
	private static int sample(World w, BlockPos centre) {
		int[] n = new int[5];
		for (int dx = -8; dx <= 8; dx += 2) {
			for (int dz = -8; dz <= 8; dz += 2) {
				for (int dy = -6; dy <= 4; dy += 2) {
					Block bl = w.getBlockState(centre.add(dx, dy, dz)).getBlock();
					if (bl == Backport116.CRIMSON_NYLIUM || bl == Backport116.CRIMSON_STEM || bl == Blocks.NETHER_WART_BLOCK) n[1]++;
					else if (bl == Backport116.WARPED_NYLIUM || bl == Backport116.WARPED_STEM || bl == Backport116.WARPED_WART_BLOCK) n[2]++;
					else if (bl == Blocks.SOUL_SAND || bl == Backport116.SOUL_SOIL) n[3]++;
					else if (bl == Backport116.BASALT || bl == Backport116.BLACKSTONE) n[4]++;
				}
			}
		}
		int best = 0;
		for (int i = 1; i < 5; i++) if (n[i] > n[best] && n[i] >= 12) best = i;
		return best;
	}

	/** White ash drifting through the air of the basalt deltas. */
	private static void ash(Minecraft mc) {
		net.lax1dude.eaglercraft.EaglercraftRandom rand = mc.world.rand;
		int count = mc.gameSettings.particleSetting == 0 ? 6 : mc.gameSettings.particleSetting == 1 ? 3 : 1;
		for (int i = 0; i < count; i++) {
			double x = mc.player.posX + (rand.nextDouble() - 0.5D) * 24.0D;
			double y = mc.player.posY + (rand.nextDouble() - 0.4D) * 14.0D;
			double z = mc.player.posZ + (rand.nextDouble() - 0.5D) * 24.0D;
			if (!mc.world.isAirBlock(new BlockPos(x, y, z))) continue;
			mc.world.spawnParticle(EnumParticleTypes.TOWN_AURA, x, y, z, (rand.nextDouble() - 0.5D) * 0.02D, -0.01D, (rand.nextDouble() - 0.5D) * 0.02D);
		}
	}
}
