package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.14 bamboo: grows a block at a time up to 12-16 tall, thickens after the first
 * couple of blocks, and keeps its leaves at the top. Breaking a piece breaks
 * everything above it. The bamboo item plants a shoot on soil (see {@link BlockBambooSapling}).
 */
public class BlockBamboo extends Block implements IGrowable {

	public enum Leaves implements IStringSerializable {
		NONE, SMALL, LARGE;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 1);
	public static final PropertyEnum<Leaves> LEAVES = PropertyEnum.<Leaves>create("leaves", Leaves.class);
	public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 1);
	static final AxisAlignedBB SHAPE = new AxisAlignedBB(5 / 16.0D, 0.0D, 5 / 16.0D, 11 / 16.0D, 1.0D, 11 / 16.0D);
	static final AxisAlignedBB SHAPE_LEAVES = new AxisAlignedBB(3 / 16.0D, 0.0D, 3 / 16.0D, 13 / 16.0D, 1.0D, 13 / 16.0D);
	static final AxisAlignedBB COLLISION = new AxisAlignedBB(6.5D / 16.0D, 0.0D, 6.5D / 16.0D, 9.5D / 16.0D, 1.0D, 9.5D / 16.0D);

	public BlockBamboo() {
		super(Material.WOOD, MapColor.FOLIAGE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0)).withProperty(LEAVES, Leaves.NONE).withProperty(STAGE,
				Integer.valueOf(0)));
		this.setTickRandomly(true);
		this.setHardness(1.0F);
		this.setSoundType(SoundType.WOOD);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE, LEAVES, STAGE });
	}

	public int getMetaFromState(IBlockState s) {
		return ((Integer) s.getValue(AGE)).intValue() | ((Leaves) s.getValue(LEAVES)).ordinal() << 1 | ((Integer) s.getValue(STAGE)).intValue() << 3;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 1)).withProperty(LEAVES, Leaves.values()[Math.min(2, meta >> 1 & 3)])
				.withProperty(STAGE, Integer.valueOf(meta >> 3 & 1));
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return (state.getValue(LEAVES) == Leaves.LARGE ? SHAPE_LEAVES : SHAPE).func_191194_a(state.func_191059_e(world, pos));
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return COLLISION.func_191194_a(state.func_191059_e(world, pos));
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}

	/** Soil a bamboo shoot can be planted in. */
	static boolean isSoil(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.SAND || b == Blocks.GRAVEL || b == Blocks.MYCELIUM;
	}

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		IBlockState below = world.getBlockState(pos.down());
		return world.getBlockState(pos).getBlock().isReplaceable(world, pos)
				&& (below.getBlock() == this || below.getBlock() == Backport114.BAMBOO_SAPLING || isSoil(below));
	}

	/** Placing the bamboo item: a shoot on soil, a stalk on bamboo. */
	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		IBlockState below = world.getBlockState(pos.down());
		if (isSoil(below)) return Backport114.BAMBOO_SAPLING.getDefaultState();
		if (below.getBlock() == this) {
			int age = ((Integer) below.getValue(AGE)).intValue();
			return this.getDefaultState().withProperty(AGE, Integer.valueOf(age));
		}
		return this.getDefaultState();
	}

	private boolean canStay(World world, BlockPos pos) {
		IBlockState below = world.getBlockState(pos.down());
		return below.getBlock() == this || below.getBlock() == Backport114.BAMBOO_SAPLING || isSoil(below);
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
		if (!this.canStay(world, pos)) world.scheduleUpdate(pos, this, 1);
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (!this.canStay(world, pos)) {
			world.destroyBlock(pos, true);
			return;
		}
		if (((Integer) state.getValue(STAGE)).intValue() == 0 && rand.nextInt(3) == 0 && world.isAirBlock(pos.up())
				&& world.getLightFromNeighbors(pos.up()) >= 9) {
			int height = this.heightBelow(world, pos) + 1;
			if (height < 16) this.grow(world, pos, state, rand, height);
		}
	}

	private int heightBelow(World world, BlockPos pos) {
		int n = 0;
		while (n < 16 && world.getBlockState(pos.down(n + 1)).getBlock() == this) n++;
		return n;
	}

	private int heightAbove(World world, BlockPos pos) {
		int n = 0;
		while (n < 16 && world.getBlockState(pos.up(n + 1)).getBlock() == this) n++;
		return n;
	}

	/** Adds a block on top of the stalk whose top is {@code top}, which already has {@code height} blocks. */
	void grow(World world, BlockPos top, IBlockState state, EaglercraftRandom rand, int height) {
		IBlockState below = world.getBlockState(top.down());
		int age = ((Integer) state.getValue(AGE)).intValue() == 1 || below.getBlock() == this ? 1 : 0;
		int stage = (height >= 11 && rand.nextFloat() < 0.25F) || height == 15 ? 1 : 0;
		// leaves move up with the top: new top large, the old top small, the one under it bare
		Leaves topLeaves = height >= 1 ? Leaves.LARGE : Leaves.SMALL;
		world.setBlockState(top.up(), this.getDefaultState().withProperty(AGE, Integer.valueOf(age)).withProperty(LEAVES, topLeaves)
				.withProperty(STAGE, Integer.valueOf(stage)), 3);
		world.setBlockState(top, state.withProperty(LEAVES, Leaves.SMALL), 3);
		if (below.getBlock() == this && below.getValue(LEAVES) != Leaves.NONE) world.setBlockState(top.down(), below.withProperty(LEAVES, Leaves.NONE), 3);
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		int above = this.heightAbove(world, pos);
		IBlockState top = world.getBlockState(pos.up(above));
		return world.isAirBlock(pos.up(above + 1)) && ((Integer) top.getValue(STAGE)).intValue() == 0;
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		int above = this.heightAbove(world, pos);
		int below = this.heightBelow(world, pos);
		int total = above + below + 1;
		int add = 1 + rand.nextInt(2);
		BlockPos top = pos.up(above);
		for (int i = 0; i < add; i++) {
			IBlockState t = world.getBlockState(top);
			if (t.getBlock() != this || ((Integer) t.getValue(STAGE)).intValue() == 1 || total >= 16 || !world.isAirBlock(top.up())) return;
			this.grow(world, top, t, rand, total);
			top = top.up();
			total++;
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}
}
