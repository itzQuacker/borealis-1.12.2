package net.minecraft.backport.v1_17;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BlockBPSlab;
import net.minecraft.backport.v1_13.BlockBPStairs;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.17 copper: blocks slowly oxidize (copper -> exposed -> weathered -> oxidized);
 * honeycomb waxes them so they stop, an axe scrapes off wax or one stage of rust.
 */
public final class Copper {

	private Copper() {
	}

	/** next oxidation stage, the waxed version, and the reverse of both */
	static final Map<Block, Block> NEXT = new HashMap<Block, Block>(), PREV = new HashMap<Block, Block>();
	static final Map<Block, Block> WAX = new HashMap<Block, Block>(), UNWAX = new HashMap<Block, Block>();

	/** Oxidation only (no waxed versions). */
	public static void chain(Block[] stages) {
		for (int i = 0; i + 1 < stages.length; i++) {
			NEXT.put(stages[i], stages[i + 1]);
			PREV.put(stages[i + 1], stages[i]);
		}
	}

	public static void link(Block[] stages, Block[] waxed) {
		for (int i = 0; i < stages.length; i++) {
			if (i + 1 < stages.length) {
				NEXT.put(stages[i], stages[i + 1]);
				PREV.put(stages[i + 1], stages[i]);
			}
			WAX.put(stages[i], waxed[i]);
			UNWAX.put(waxed[i], stages[i]);
		}
	}

	/** Same properties, other block (stairs keep their shape, slabs their type). */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static IBlockState swap(IBlockState from, Block to) {
		IBlockState s = to.getDefaultState();
		for (IProperty p : from.getPropertyNames()) {
			if (s.getPropertyNames().contains(p)) s = s.withProperty(p, from.getValue(p));
		}
		return s;
	}

	public static void age(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		Block next = NEXT.get(state.getBlock());
		if (next != null && rand.nextFloat() < 0.0569F && rand.nextFloat() < 0.6F) set(world, pos, state, next, 3);
	}

	/** Swaps a block for its other copper version; a door changes both halves together. */
	static void set(World world, BlockPos pos, IBlockState s, Block to, int flags) {
		if (s.getBlock() instanceof net.minecraft.block.BlockDoor) {
			boolean upper = s.getValue(net.minecraft.block.BlockDoor.HALF) == net.minecraft.block.BlockDoor.EnumDoorHalf.UPPER;
			BlockPos other = upper ? pos.down() : pos.up();
			IBlockState o = world.getBlockState(other);
			if (o.getBlock() == s.getBlock()) world.setBlockState(other, swap(o, to), 2);
		}
		net.minecraft.tileentity.TileEntity te = world.getTileEntity(pos);
		net.minecraft.nbt.NBTTagCompound keep = null;
		if (te != null) {
			keep = te.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
			if (te instanceof net.minecraft.inventory.IInventory) ((net.minecraft.inventory.IInventory) te).clear(); // so nothing drops
		}
		world.setBlockState(pos, swap(s, to), flags);
		if (keep != null) {
			net.minecraft.tileentity.TileEntity now = world.getTileEntity(pos);
			if (now != null) {
				now.readFromNBT(keep);
				now.markDirty();
			}
		}
	}

	private static void particles(World world, BlockPos pos, EnumParticleTypes type) {
		for (int i = 0; i < 8; i++) {
			world.spawnParticle(type, pos.getX() + world.rand.nextDouble(), pos.getY() + world.rand.nextDouble(), pos.getZ() + world.rand.nextDouble(),
					0.0D, 0.0D, 0.0D);
		}
	}

	/** Honeycomb on copper. Returns true if it waxed something. */
	public static boolean wax(World world, BlockPos pos, EntityPlayer player, ItemStack stack) {
		IBlockState s = world.getBlockState(pos);
		Block w = WAX.get(s.getBlock());
		if (w == null) return false;
		set(world, pos, s, w, 11);
		world.playSound(player, pos, SoundEvents.BLOCK_SLIME_PLACE, SoundCategory.BLOCKS, 1.0F, 1.4F);
		if (world.isRemote) particles(world, pos, EnumParticleTypes.VILLAGER_HAPPY);
		if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
		return true;
	}

	/** Axe on copper: wax comes off first, then one stage of oxidation. */
	public static boolean scrape(World world, BlockPos pos, EntityPlayer player) {
		IBlockState s = world.getBlockState(pos);
		Block b = UNWAX.get(s.getBlock());
		boolean wax = b != null;
		if (b == null) b = PREV.get(s.getBlock());
		if (b == null) return false;
		set(world, pos, s, b, 11);
		world.playSound(player, pos, SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, SoundCategory.BLOCKS, 1.0F, wax ? 1.3F : 0.8F);
		if (world.isRemote) particles(world, pos, wax ? EnumParticleTypes.SNOWBALL : EnumParticleTypes.VILLAGER_HAPPY);
		return true;
	}

	public static final MapColor[] COLORS = { MapColor.ADOBE, MapColor.SILVER, MapColor.CYAN, MapColor.DIAMOND };

	public static class Full extends BlockSimple {
		public Full(int stage) {
			super(Material.IRON, COLORS[stage], 3.0F, 6.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS);
			this.setTickRandomly(true);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			age(world, pos, state, rand);
		}
	}

	public static class Stairs extends BlockBPStairs {
		public Stairs(Block base) {
			super(base.getDefaultState());
			this.setTickRandomly(true);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			super.updateTick(world, pos, state, rand);
			age(world, pos, state, rand);
		}
	}

	public static class Slab extends BlockBPSlab {
		public Slab(Block base) {
			super(base);
			this.setTickRandomly(true);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			age(world, pos, state, rand);
		}
	}
}
