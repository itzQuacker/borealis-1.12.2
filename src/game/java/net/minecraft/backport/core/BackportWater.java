package net.minecraft.backport.core;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Waterlogging for 1.12: the small set of checks the game makes about "is this
 * water" now also say yes for a waterlogged backport block. Each check is one
 * line in the vanilla class (see docs/backport/README.md).
 */
public final class BackportWater {

	private BackportWater() {
	}

	/**
	 * Display-only state of a waterlogged block: true when there's no water above it, so
	 * its water box stops at the height of a water surface instead of the full block.
	 */
	public static final net.minecraft.block.properties.PropertyBool SURFACE = net.minecraft.block.properties.PropertyBool.create("surface");

	/** The state with SURFACE filled in from the block above (call from getActualState). */
	public static IBlockState withSurface(IBlockState s, IBlockAccess world, BlockPos pos) {
		return s.withProperty(SURFACE, Boolean.FALSE); // the chunk renderer now draws real water in waterlogged blocks
	}

	public static boolean isWaterlogged(IBlockState s) {
		return s.getBlock() instanceof Waterlogged && ((Waterlogged) s.getBlock()).isWaterlogged(s);
	}

	/** The material the game should see: WATER for a waterlogged block. */
	public static Material material(IBlockState s) {
		return isWaterlogged(s) ? Material.WATER : s.getMaterial();
	}

	/** Water level (0 = source) for real water, 0 for a waterlogged block. */
	public static int level(IBlockState s) {
		return isWaterlogged(s) ? 0 : ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue();
	}

	/** Water or a waterlogged block. */
	public static boolean isWater(IBlockState s) {
		return s.getMaterial() == Material.WATER || isWaterlogged(s);
	}

	/** A still water block (a source) at pos: where a waterlogged plant may be placed. */
	public static boolean isWaterSource(World world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		if (isWaterlogged(s)) return false;
		return s.getMaterial() == Material.WATER && s.getBlock() instanceof BlockLiquid && ((Integer) s.getValue(BlockLiquid.LEVEL)).intValue() == 0;
	}

	/** For a waterlogged block's water box: hide faces next to water or solid blocks. */
	public static boolean showWaterFace(IBlockAccess world, BlockPos pos, EnumFacing side) {
		IBlockState n = world.getBlockState(pos.offset(side));
		if (isWater(n)) return false;
		return !n.isOpaqueCube();
	}

	/** What a waterlogged block leaves behind when it goes. */
	public static IBlockState water() {
		return Blocks.WATER.getDefaultState();
	}
}
