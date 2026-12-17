package net.minecraft.backport.v1_14;

import net.minecraft.backport.v1_14.mob.EntityCat;
import net.minecraft.backport.v1_14.mob.EntityPillager;
import net.minecraft.backport.v1_14.mob.EntityWanderingTrader;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.Village;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

/**
 * The 1.14 special spawners that aren't plain biome spawns: village cats,
 * the wandering trader (with two llamas) and pillager patrols.
 */
final class MobSpawners114 {

	private MobSpawners114() {
	}

	private static int traderChance = 25;

	static void tick(WorldServer world) {
		if (world.provider.getDimensionType() != DimensionType.OVERWORLD || world.playerEntities.isEmpty()) return;
		if (!world.getGameRules().getBoolean("doMobSpawning")) return;
		long t = world.getTotalWorldTime();
		if (t % 1200L == 0L) cats(world);
		if (t % 24000L == 12000L) trader(world);
		if (t % 12000L == 6000L) patrol(world);
	}

	private static EntityPlayer randomPlayer(WorldServer world) {
		EntityPlayer p = world.playerEntities.get(world.rand.nextInt(world.playerEntities.size()));
		return p.isSpectator() ? null : p;
	}

	/** A walkable surface spot within [min, max] blocks of the centre, or null. */
	private static BlockPos ground(WorldServer world, BlockPos centre, int min, int max) {
		for (int i = 0; i < 10; i++) {
			double a = world.rand.nextDouble() * Math.PI * 2.0D;
			int d = min + world.rand.nextInt(max - min + 1);
			BlockPos p = world.getTopSolidOrLiquidBlock(centre.add((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d)));
			if (!world.isBlockLoaded(p)) continue;
			if (world.getBlockState(p.down()).isFullCube() && world.isAirBlock(p) && world.isAirBlock(p.up()) && !world.getBlockState(p.down()).getMaterial().isLiquid()) return p;
		}
		return null;
	}

	private static void place(WorldServer world, EntityLiving e, BlockPos p) {
		e.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
		e.onInitialSpawn(world.getDifficultyForLocation(p), null);
		world.spawnEntityInWorld(e);
	}

	/** Cats move into villages (1.14 cat spawner): a spot 8-32 blocks from a player, inside a village, up to 5 cats around it. */
	private static void cats(WorldServer world) {
		EntityPlayer pl = randomPlayer(world);
		if (pl == null) return;
		BlockPos p = ground(world, new BlockPos(pl), 8, 32);
		if (p == null) return;
		Village v = world.getVillageCollection().getNearestVillage(p, 0);
		if (v == null || v.getNumVillageDoors() < 4) return;
		if (world.getEntitiesWithinAABB(EntityCat.class, new AxisAlignedBB(p).expandXyz(48.0D)).size() >= 5) return;
		place(world, new EntityCat(world), p);
	}

	/** Once a day there's a growing chance (25%, 50%, 75%) the wandering trader turns up. */
	private static void trader(WorldServer world) {
		if (!world.getEntities(EntityWanderingTrader.class, e -> e.isEntityAlive()).isEmpty()) return;
		if (world.rand.nextInt(100) >= traderChance) {
			traderChance = Math.min(75, traderChance + 25);
			return;
		}
		traderChance = 25;
		EntityPlayer pl = randomPlayer(world);
		if (pl == null) return;
		BlockPos centre = new BlockPos(pl);
		Village v = world.getVillageCollection().getNearestVillage(centre, 48);
		BlockPos p = ground(world, v != null ? v.getCenter() : centre, v != null ? 0 : 16, v != null ? 10 : 48);
		if (p == null) return;
		EntityWanderingTrader tr = new EntityWanderingTrader(world);
		place(world, tr, p);
		tr.setDespawnDelay(48000);
		for (int i = 0; i < 2; i++) {
			BlockPos lp = ground(world, p, 1, 4);
			if (lp == null) continue;
			EntityLlama l = new EntityLlama(world);
			place(world, l, lp);
			l.setLeashedToEntity(tr, true);
		}
	}

	/** From day 5, patrols of 1-5 pillagers (led by a banner captain) roam outside villages. */
	private static void patrol(WorldServer world) {
		if (world.getDifficulty() == EnumDifficulty.PEACEFUL || world.getWorldTime() / 24000L < 5L) return; // 1.14 counts days on the day clock
		if (world.rand.nextInt(5) != 0 || !world.isDaytime()) return;
		EntityPlayer pl = randomPlayer(world);
		if (pl == null) return;
		BlockPos centre = new BlockPos(pl);
		if (world.getVillageCollection().getNearestVillage(centre, 48) != null) return;
		if (world.getBiome(centre) instanceof net.minecraft.world.biome.BiomeMushroomIsland) return;
		BlockPos p = ground(world, centre, 24, 48);
		if (p == null) return;
		int n = 1 + (int) Math.ceil(world.getDifficultyForLocation(p).getAdditionalDifficulty()) + world.rand.nextInt(2);
		for (int i = 0; i < Math.min(5, n); i++) {
			BlockPos q = i == 0 ? p : ground(world, p, 1, 3);
			if (q == null) continue;
			EntityPillager pg = new EntityPillager(world);
			place(world, pg, q);
			if (i == 0) pg.makeCaptain();
			pg.enablePersistence();
		}
	}
}
