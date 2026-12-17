package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.13 kelp, the growing top. It grows up one block at a time while there's
 * still water above it (until its age runs out); everything below the top is
 * {@link BlockKelpPlant}. Both drop one kelp.
 */
public class BlockKelp extends BlockWaterPlant {

	/** 1.13 counts to 25; 1.12 metadata holds 0-15. */
	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 15);
	private static final AxisAlignedBB TOP = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5625D, 1.0D);

	public BlockKelp() {
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0)).withProperty(BackportWater.SURFACE, Boolean.FALSE));
		this.setTickRandomly(true);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	static boolean isKelp(Block b) {
		return b instanceof BlockKelp || b instanceof BlockKelpPlant;
	}

	protected boolean canStayOn(World world, BlockPos below, IBlockState belowState) {
		return isKelp(belowState.getBlock()) || super.canStayOn(world, below, belowState);
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, net.minecraft.util.EnumFacing facing, float hitX, float hitY, float hitZ,
			int meta, net.minecraft.entity.EntityLivingBase placer) {
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(world.rand.nextInt(15)));
	}

	public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
		// the kelp under a new top becomes stem
		IBlockState below = world.getBlockState(pos.down());
		if (below.getBlock() instanceof BlockKelp) world.setBlockState(pos.down(), Backport113.KELP_PLANT.getDefaultState(), 2);
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		super.neighborChanged(state, world, pos, blockIn, fromPos);
		if (world.getBlockState(pos).getBlock() == this && isKelp(world.getBlockState(pos.up()).getBlock())) {
			world.setBlockState(pos, Backport113.KELP_PLANT.getDefaultState(), 2);
		}
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		int age = ((Integer) state.getValue(AGE)).intValue();
		if (age < 15 && rand.nextInt(100) < 14 && BackportWater.isWaterSource(world, pos.up())) {
			world.setBlockState(pos.up(), state.withProperty(AGE, Integer.valueOf(age + 1)), 3);
		}
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return TOP;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(Backport113.KELP);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 15));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(AGE)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE, BackportWater.SURFACE });
	}
}
