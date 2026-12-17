package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.backport.core.Waterlogged;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.13 sea pickles: 1-4 in a block, glowing (light 6, 9, 12, 15) only while
 * under water. Right-click a pickle with another to add it. Unlike kelp they
 * can sit on land too, unlit.
 */
public class BlockSeaPickle extends Block implements Waterlogged {

	public static final PropertyInteger PICKLES = PropertyInteger.create("pickles", 1, 4);
	public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
	private static final AxisAlignedBB[] SHAPES = {
			new AxisAlignedBB(0.375D, 0.0D, 0.375D, 0.625D, 0.375D, 0.625D),
			new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 0.375D, 0.8125D),
			new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.375D, 0.875D),
			new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.4375D, 0.875D) };

	public BlockSeaPickle() {
		super(Material.PLANTS, MapColor.GREEN);
		this.setDefaultState(this.blockState.getBaseState().withProperty(PICKLES, Integer.valueOf(1)).withProperty(WATERLOGGED, Boolean.TRUE).withProperty(BackportWater.SURFACE, Boolean.FALSE));
		this.setSoundType(SoundType.SLIME);
		this.setHardness(0.0F);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.translucent = true;
	}

	public boolean isWaterlogged(IBlockState state) {
		return ((Boolean) state.getValue(WATERLOGGED)).booleanValue();
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
		return BackportWater.withSurface(state, world, pos);
	}

	public int getLightValue(IBlockState state) {
		return isWaterlogged(state) ? 3 + 3 * ((Integer) state.getValue(PICKLES)).intValue() : 0;
	}

	public int getLightOpacity(IBlockState state) {
		return isWaterlogged(state) ? 3 : 0;
	}

	private static boolean floorOk(World world, BlockPos pos) {
		IBlockState below = world.getBlockState(pos.down());
		return below.func_193401_d(world, pos.down(), EnumFacing.UP) == BlockFaceShape.SOLID;
	}

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		IBlockState here = world.getBlockState(pos);
		return floorOk(world, pos) && (here.getMaterial().isReplaceable() || BackportWater.isWaterSource(world, pos));
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta,
			EntityLivingBase placer) {
		return this.getDefaultState().withProperty(WATERLOGGED, Boolean.valueOf(BackportWater.isWaterSource(world, pos)));
	}

	/** Right-click with a sea pickle: one more in this block (up to 4). */
	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing,
			float hitX, float hitY, float hitZ) {
		ItemStack held = player.getHeldItem(hand);
		int n = ((Integer) state.getValue(PICKLES)).intValue();
		if (held.getItem() != net.minecraft.item.Item.getItemFromBlock(this) || n >= 4) return false;
		if (!world.isRemote) {
			world.setBlockState(pos, state.withProperty(PICKLES, Integer.valueOf(n + 1)), 3);
			if (!player.capabilities.isCreativeMode) held.func_190918_g(1);
		}
		world.playSound(player, pos, SoundType.SLIME.getPlaceSound(), net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 1.0F);
		return true;
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!floorOk(world, pos)) {
			this.dropBlockAsItem(world, pos, state, 0);
			world.setBlockState(pos, isWaterlogged(state) ? BackportWater.water() : net.minecraft.init.Blocks.AIR.getDefaultState(), 3);
		}
	}

	public void onBlockDestroyedByPlayer(World world, BlockPos pos, IBlockState state) {
		if (isWaterlogged(state) && world.isAirBlock(pos)) world.setBlockState(pos, BackportWater.water(), 3);
	}

	public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
		if (!world.isRemote) spawnAsEntity(world, pos, new ItemStack(this, ((Integer) state.getValue(PICKLES)).intValue()));
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPES[((Integer) state.getValue(PICKLES)).intValue() - 1];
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
		return BlockRenderLayer.TRANSLUCENT;
	}

	public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return BackportWater.showWaterFace(world, pos, side);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(PICKLES, Integer.valueOf((meta & 3) + 1)).withProperty(WATERLOGGED, Boolean.valueOf((meta & 4) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return (((Integer) state.getValue(PICKLES)).intValue() - 1) | (isWaterlogged(state) ? 4 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { PICKLES, BackportWater.SURFACE, WATERLOGGED });
	}
}
