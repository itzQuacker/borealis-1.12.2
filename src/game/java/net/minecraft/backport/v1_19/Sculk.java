package net.minecraft.backport.v1_19;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.backport.v1_17.Backport117;
import net.minecraft.backport.v1_17.Lush;
import net.minecraft.backport.v1_19.mob.EntityWarden;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.19 sculk: catalysts soak up the experience of mobs dying nearby and spread sculk,
 * shriekers warn players (and give them Darkness) and after the fourth warning call a warden.
 */
public final class Sculk {

	private Sculk() {
	}

	/** Per player: {warning level 0-4, world time of the last warning}. Levels drop by 1 every 10 minutes. */
	static final Map<EaglercraftUUID, long[]> WARNINGS = new HashMap<EaglercraftUUID, long[]>();

	/** Blocks sculk can grow over. */
	public static boolean replaceable(IBlockState s) {
		Block b = s.getBlock();
		if (b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.GRAVEL || b == Blocks.SAND || b == Blocks.NETHERRACK
				|| b == Blocks.SOUL_SAND || b == Blocks.CLAY || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY || b == Blocks.MYCELIUM
				|| b == Blocks.COBBLESTONE || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.SANDSTONE)
			return true;
		return b == Backport117.DEEPSLATE || b == Backport117.COBBLED_DEEPSLATE || b == Backport117.TUFF || b == Backport117.CALCITE
				|| b == Backport117.SMOOTH_BASALT || b == Backport117.DRIPSTONE_BLOCK || b == Backport117.MOSS_BLOCK || b == Backport117.ROOTED_DIRT
				|| b == Backport119.MUD;
	}

	/**
	 * Called from EntityLivingBase when a mob dies and would drop {@code xp} experience.
	 * Returns how much experience is still dropped (0 when a catalyst took it).
	 */
	public static int absorbXp(EntityLivingBase dead, int xp) {
		World world = dead.world;
		if (world.isRemote || xp <= 0 || Backport119.SCULK_CATALYST == null) return xp;
		BlockPos at = new BlockPos(dead);
		BlockPos catalyst = null;
		double best = 65;
		for (BlockPos p : BlockPos.getAllInBoxMutable(at.add(-8, -8, -8), at.add(8, 8, 8))) {
			if (world.getBlockState(p).getBlock() == Backport119.SCULK_CATALYST) {
				double d = p.distanceSq(at);
				if (d < best) {
					best = d;
					catalyst = new BlockPos(p);
				}
			}
		}
		if (catalyst == null) return xp;
		world.setBlockState(catalyst, Backport119.SCULK_CATALYST.getDefaultState().withProperty(Blocks119.Catalyst.BLOOM, Boolean.TRUE), 3);
		world.scheduleUpdate(catalyst, Backport119.SCULK_CATALYST, 8);
		world.playSound(null, catalyst, SoundEvents.BLOCK_CHORUS_FLOWER_GROW, SoundCategory.BLOCKS, 2.0F, 0.6F + world.rand.nextFloat() * 0.4F);
		spread(world, world.rand, at, xp);
		return 0;
	}

	/** Spends {@code charge} turning blocks around {@code origin} into sculk, with veins on the edges and the odd sensor or shrieker. */
	public static void spread(World world, EaglercraftRandom rand, BlockPos origin, int charge) {
		int tries = charge * 6 + 8;
		int radius = 2 + Math.min(6, charge / 3);
		while (charge > 0 && tries-- > 0) {
			BlockPos p = origin.add(rand.nextInt(radius * 2 + 1) - radius, rand.nextInt(5) - 3, rand.nextInt(radius * 2 + 1) - radius);
			// find the floor under this spot
			for (int i = 0; i < 4 && world.isAirBlock(p); i++) p = p.down();
			IBlockState s = world.getBlockState(p);
			if (!replaceable(s) || !exposed(world, p)) continue;
			world.setBlockState(p, Backport119.SCULK.getDefaultState(), 3);
			charge--;
			BlockPos up = p.up();
			if (world.isAirBlock(up) && charge >= 10 && rand.nextInt(11) == 0) {
				world.setBlockState(up, rand.nextInt(4) == 0 ? Backport119.SCULK_SHRIEKER.getDefaultState()
						: Backport117.SCULK_SENSOR.getDefaultState(), 3);
				charge -= 9;
			}
			// veins on the faces of the blocks around the new sculk
			for (EnumFacing f : EnumFacing.HORIZONTALS) {
				BlockPos side = p.offset(f).up();
				if (rand.nextInt(3) == 0) addVein(world, side, EnumFacing.DOWN);
			}
		}
		// what's left creeps out as veins
		for (int i = 0; i < charge * 2; i++) {
			BlockPos p = origin.add(rand.nextInt(radius * 2 + 3) - radius - 1, rand.nextInt(4) - 2, rand.nextInt(radius * 2 + 3) - radius - 1);
			if (world.isAirBlock(p) || world.getBlockState(p).getBlock() instanceof Blocks119.Vein) {
				for (EnumFacing f : EnumFacing.values()) {
					if (Lush.GlowLichen.faces(world.getBlockState(p)) == 0 && !world.isAirBlock(p)) break;
					if (replaceable(world.getBlockState(p.offset(f))) && rand.nextBoolean()) addVein(world, p, f);
				}
			}
		}
	}

	static boolean exposed(World world, BlockPos p) {
		for (EnumFacing f : EnumFacing.values()) {
			IBlockState s = world.getBlockState(p.offset(f));
			if (s.getMaterial() == Material.AIR || s.getBlock() instanceof Blocks119.Vein) return true;
		}
		return false;
	}

	/** Puts a sculk vein on face {@code f} of the air (or vein) block at {@code p}, if that face has something to cling to. */
	public static void addVein(World world, BlockPos p, EnumFacing f) {
		IBlockState s = world.getBlockState(p);
		int faces = s.getBlock() instanceof Blocks119.Vein ? Lush.GlowLichen.faces(s) : s.getMaterial() == Material.AIR ? 0 : -1;
		if (faces < 0) return;
		BlockPos on = p.offset(f);
		if (!world.getBlockState(on).isFullCube()) return;
		world.setBlockState(p, Lush.GlowLichen.state(Backport119.SCULK_VEIN, faces | 1 << f.getIndex()), 2);
	}

	/** A sculk sensor was set off: if a player (or something a player threw) did it, shriekers within 8 blocks shriek. */
	public static void sensorActivated(World world, BlockPos sensor, Entity cause) {
		EntityPlayer player = null;
		if (cause instanceof EntityPlayer) player = (EntityPlayer) cause;
		else if (cause instanceof net.minecraft.entity.projectile.EntityArrow && ((net.minecraft.entity.projectile.EntityArrow) cause).shootingEntity instanceof EntityPlayer)
			player = (EntityPlayer) ((net.minecraft.entity.projectile.EntityArrow) cause).shootingEntity;
		else if (cause instanceof net.minecraft.entity.projectile.EntityThrowable && ((net.minecraft.entity.projectile.EntityThrowable) cause).getThrower() instanceof EntityPlayer)
			player = (EntityPlayer) ((net.minecraft.entity.projectile.EntityThrowable) cause).getThrower();
		for (BlockPos p : BlockPos.getAllInBoxMutable(sensor.add(-8, -8, -8), sensor.add(8, 8, 8))) {
			if (world.getBlockState(p).getBlock() == Backport119.SCULK_SHRIEKER) {
				if (player != null) shriek(world, new BlockPos(p), player);
			}
		}
		// wardens hear it too
		for (EntityWarden w : world.getEntitiesWithinAABB(EntityWarden.class, new AxisAlignedBB(sensor).expandXyz(16.0D))) {
			if (cause != null) w.hear(cause, 25);
		}
	}

	/** Makes the shrieker at {@code pos} shriek because of {@code player}. */
	public static void shriek(World world, BlockPos pos, EntityPlayer player) {
		IBlockState s = world.getBlockState(pos);
		if (s.getBlock() != Backport119.SCULK_SHRIEKER || ((Boolean) s.getValue(Blocks119.Shrieker.SHRIEKING)).booleanValue()) return;
		if (player.capabilities.isCreativeMode) return;
		world.setBlockState(pos, s.withProperty(Blocks119.Shrieker.SHRIEKING, Boolean.TRUE), 3);
		world.scheduleUpdate(pos, s.getBlock(), 90);
		world.playSound(null, pos, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.BLOCKS, 2.0F, 0.6F);
		if (!((Boolean) s.getValue(Blocks119.Shrieker.CAN_SUMMON)).booleanValue()) return;
		long now = world.getTotalWorldTime();
		long[] w = WARNINGS.get(player.getUniqueID());
		if (w == null) WARNINGS.put(player.getUniqueID(), w = new long[] { 0, -100000 });
		if (now - w[1] < 200) return; // one warning every 10 seconds
		w[0] = Math.max(0, w[0] - (now - w[1]) / 12000L);
		w[0]++;
		w[1] = now;
		// Darkness for everyone nearby
		for (EntityPlayer p : world.getEntitiesWithinAABB(EntityPlayer.class, new AxisAlignedBB(pos).expandXyz(40.0D))) {
			if (!p.capabilities.isCreativeMode) p.addPotionEffect(new PotionEffect(Backport119.DARKNESS, 260, 0, false, false));
		}
		if (w[0] >= 4) {
			if (summonWarden(world, pos)) w[0] = 0;
		} else {
			world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 1.0F,
					0.5F + w[0] * 0.1F);
		}
	}

	static boolean summonWarden(World world, BlockPos near) {
		if (!world.getEntitiesWithinAABB(EntityWarden.class, new AxisAlignedBB(near).expandXyz(48.0D)).isEmpty()) return false;
		for (int i = 0; i < 20; i++) {
			BlockPos p = near.add(world.rand.nextInt(11) - 5, 6, world.rand.nextInt(11) - 5);
			for (int dy = 0; dy < 12; dy++, p = p.down()) {
				if (world.getBlockState(p.down()).isFullCube() && world.isAirBlock(p) && world.isAirBlock(p.up()) && world.isAirBlock(p.up(2))) {
					EntityWarden w = new EntityWarden(world);
					w.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
					w.onInitialSpawn(world.getDifficultyForLocation(p), null);
					w.startEmerging();
					world.spawnEntityInWorld(w);
					return true;
				}
			}
		}
		return false;
	}

	/** Whether this sculk-ish block counts as part of the deep dark (for wardens digging back in). */
	public static boolean isSculk(IBlockState s) {
		Block b = s.getBlock();
		return b == Backport119.SCULK || b == Backport119.SCULK_CATALYST || b instanceof Blocks119.Vein;
	}

	public static List<EntityWarden> wardensNear(World world, BlockPos p, double r) {
		return world.getEntitiesWithinAABB(EntityWarden.class, new AxisAlignedBB(p).expandXyz(r));
	}
}
