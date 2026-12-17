package net.minecraft.backport.core;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.v1_13.BlockBPButton;
import net.minecraft.backport.v1_13.BlockBPPressurePlate;
import net.minecraft.backport.v1_13.BlockBPTrapDoor;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_13.Stripping;
import net.minecraft.backport.v1_16.BlockPillar;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A whole wood type (1.19 mangrove, 1.20 cherry, 1.21 pale oak...) on 16 consecutive ids:
 * log, stripped log, wood, stripped wood, planks, stairs, slab, fence, fence gate, door,
 * trapdoor, button, pressure plate, leaves, sapling (the sapling grows {@link #tree}).
 * Pass logName "" for woods without logs (bamboo uses its own block).
 */
public class WoodSet {

	public interface Tree {
		void grow(World world, EaglercraftRandom rand, BlockPos pos);
	}

	public final String name;
	public Block log, strippedLog, wood, strippedWood, planks, stairs, slab, fence, gate, door, trapdoor, button, plate, leaves, sapling;
	public Tree tree;

	public WoodSet(BackportIds.Range r, int id, String name, MapColor color, MapColor barkColor, boolean nether, String logWord, String woodWord,
			String leavesName, String saplingName) {
		this.name = name;
		if (logWord != null) {
			this.log = BP.reg(r, id, name + "_" + logWord, new BlockPillar(Material.WOOD, barkColor, 2.0F, 2.0F, SoundType.WOOD));
			this.strippedLog = BP.reg(r, id + 1, "stripped_" + name + "_" + logWord, new BlockPillar(Material.WOOD, color, 2.0F, 2.0F, SoundType.WOOD));
			this.wood = BP.reg(r, id + 2, name + "_" + woodWord, new BlockPillar(Material.WOOD, barkColor, 2.0F, 2.0F, SoundType.WOOD));
			this.strippedWood = BP.reg(r, id + 3, "stripped_" + name + "_" + woodWord, new BlockPillar(Material.WOOD, color, 2.0F, 2.0F, SoundType.WOOD));
			Stripping.EXTRA.put(this.log, this.strippedLog);
			Stripping.EXTRA.put(this.wood, this.strippedWood);
		}
		this.planks = BP.reg(r, id + 4, name + "_planks", new BlockSimple(Material.WOOD, color, 2.0F, 3.0F, SoundType.WOOD, CreativeTabs.BUILDING_BLOCKS));
		this.stairs = BP.stairs(r, id + 5, name + "_stairs", this.planks);
		this.slab = BP.slab(r, id + 6, name + "_slab", this.planks);
		this.fence = BP.fence(r, id + 7, name + "_fence", color);
		this.gate = BP.gate(r, id + 8, name + "_fence_gate");
		this.door = BP.door(r, id + 9, name + "_door", Material.WOOD, 3.0F, SoundType.WOOD);
		this.trapdoor = BP.reg(r, id + 10, name + "_trapdoor", new BlockBPTrapDoor());
		this.button = BP.reg(r, id + 11, name + "_button", new BlockBPButton());
		this.plate = BP.reg(r, id + 12, name + "_pressure_plate", new BlockBPPressurePlate());
		if (leavesName != null) this.leaves = BP.reg(r, id + 13, leavesName, new Leaves(this));
		if (saplingName != null) this.sapling = BP.reg(r, id + 14, saplingName, new Sapling(this));
	}

	public Block[] all() {
		return new Block[] { log, strippedLog, wood, strippedWood, planks, stairs, slab, fence, gate, door, trapdoor, button, plate, leaves, sapling };
	}

	/** Fire, fuel and the like (call from postInit). */
	public void postInit() {
		for (Block b : new Block[] { log, strippedLog, wood, strippedWood }) if (b != null) Blocks.FIRE.setFireInfo(b, 5, 5);
		for (Block b : new Block[] { planks, stairs, slab, fence, gate }) if (b != null) Blocks.FIRE.setFireInfo(b, 5, 20);
		if (leaves != null) Blocks.FIRE.setFireInfo(leaves, 30, 60);
	}

	/** 300 for wooden things, 100 for buttons and saplings, -1 if not this set. */
	public int burnTime(ItemStack s) {
		Item i = s.getItem();
		if (i == Item.getItemFromBlock(button) || (sapling != null && i == Item.getItemFromBlock(sapling))) return 100;
		for (Block b : new Block[] { log, strippedLog, wood, strippedWood, planks, stairs, fence, gate, trapdoor, plate }) if (b != null && i == Item.getItemFromBlock(b)) return 300;
		if (i == Item.getItemFromBlock(slab)) return 150;
		return -1;
	}

	/** Leaves that don't decay (they are only placed by trees and players) and drop saplings and sticks. */
	public static class Leaves extends Block {
		final WoodSet set;
		/** Cherry leaves drop pink petals that drift down. */
		public boolean petals;

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (this.petals) net.minecraft.backport.v1_20.Blocks120.cherryPetals(world, pos, rand);
		}

		Leaves(WoodSet set) {
			super(Material.LEAVES, MapColor.FOLIAGE);
			this.set = set;
			this.setHardness(0.2F);
			this.setLightOpacity(1);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT_MIPPED;
		}

		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return !(world.getBlockState(pos.offset(side)).getBlock() == this && net.minecraft.client.Minecraft.getMinecraft().gameSettings.bpSeeThroughLeaves == false);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			if (set.sapling != null && rand.nextInt(20) == 0) return Item.getItemFromBlock(set.sapling);
			return rand.nextInt(50) == 0 ? net.minecraft.init.Items.STICK : net.minecraft.init.Items.AIR;
		}

		public void harvestBlock(World world, net.minecraft.entity.player.EntityPlayer player, BlockPos pos, IBlockState state,
				net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (!world.isRemote && tool.getItem() instanceof ItemShears) spawnAsEntity(world, pos, new ItemStack(this));
			else super.harvestBlock(world, player, pos, state, te, tool);
		}
	}

	/** A sapling: grows into the set's tree after a while or with bone meal. */
	public static class Sapling extends BlockBush implements IGrowable {
		final WoodSet set;

		Sapling(WoodSet set) {
			this.set = set;
			this.setTickRandomly(true);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		protected boolean canSustainBush(IBlockState state) {
			Block b = state.getBlock();
			return super.canSustainBush(state) || b == Blocks.CLAY || b instanceof BlockSimple && b.getUnlocalizedName().contains("mud");
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			super.updateTick(world, pos, state, rand);
			if (!world.isRemote && world.getLightFromNeighbors(pos.up()) >= 9 && rand.nextInt(7) == 0) this.grow(world, rand, pos, state);
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return true;
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return rand.nextFloat() < 0.45F;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			if (this.set.tree != null) this.set.tree.grow(world, rand, pos);
		}
	}
}
