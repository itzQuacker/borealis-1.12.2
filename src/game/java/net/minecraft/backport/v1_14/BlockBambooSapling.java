package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.14 bamboo shoot: what the bamboo item plants on soil; it soon sprouts the first stalk. */
public class BlockBambooSapling extends Block implements IGrowable {

	static final AxisAlignedBB SHAPE = new AxisAlignedBB(4 / 16.0D, 0.0D, 4 / 16.0D, 12 / 16.0D, 12 / 16.0D, 12 / 16.0D);

	public BlockBambooSapling() {
		super(Material.PLANTS);
		this.setTickRandomly(true);
		this.setHardness(1.0F);
		this.setSoundType(SoundType.PLANT);
		this.setCreativeTab(null);
	}

	public Block.EnumOffsetType getOffsetType() {
		return Block.EnumOffsetType.XZ;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return SHAPE.func_191194_a(state.func_191059_e(world, pos));
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return NULL_AABB;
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

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		return super.canPlaceBlockAt(world, pos) && BlockBamboo.isSoil(world.getBlockState(pos.down()));
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
		if (!BlockBamboo.isSoil(world.getBlockState(pos.down()))) world.destroyBlock(pos, true);
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (rand.nextInt(3) == 0 && world.isAirBlock(pos.up()) && world.getLightFromNeighbors(pos.up()) >= 9) this.sprout(world, pos);
	}

	private void sprout(World world, BlockPos pos) {
		world.setBlockState(pos.up(), Backport114.BAMBOO.getDefaultState().withProperty(BlockBamboo.LEAVES, BlockBamboo.Leaves.SMALL), 3);
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		return world.isAirBlock(pos.up());
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		this.sprout(world, pos);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(Backport114.BAMBOO);
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(Backport114.BAMBOO);
	}
}
