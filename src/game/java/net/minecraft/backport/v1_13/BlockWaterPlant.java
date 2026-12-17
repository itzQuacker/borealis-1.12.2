package net.minecraft.backport.v1_13;

import javax.annotation.Nullable;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.backport.core.Waterlogged;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A plant that lives in water (1.13 kelp, seagrass): placed into a still water
 * block on top of a solid floor, counts as water, and turns back into water
 * when it's broken or loses its floor.
 */
public abstract class BlockWaterPlant extends Block implements Waterlogged {

	protected static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8D, 0.875D);

	protected BlockWaterPlant() {
		super(Material.PLANTS, MapColor.WATER);
		this.setHardness(0.0F);
		this.setSoundType(SoundType.PLANT);
		this.setLightOpacity(1); // as dark as the water it replaces (1 per block since 1.13)
		this.translucent = true;
		this.setDefaultState(this.blockState.getBaseState().withProperty(BackportWater.SURFACE, Boolean.FALSE));
	}

	public boolean isWaterlogged(IBlockState state) {
		return true;
	}

	public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
		return BackportWater.withSurface(state, world, pos);
	}

	/** SURFACE is display-only (from getActualState), so nothing is saved. */
	public int getMetaFromState(IBlockState state) {
		return 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState();
	}

	protected net.minecraft.block.state.BlockStateContainer createBlockState() {
		return new net.minecraft.block.state.BlockStateContainer(this, new net.minecraft.block.properties.IProperty[] { BackportWater.SURFACE });
	}

	/** Whether this plant may stand on the given block below it. */
	protected boolean canStayOn(World world, BlockPos below, IBlockState belowState) {
		return belowState.func_193401_d(world, below, EnumFacing.UP) == BlockFaceShape.SOLID
				&& belowState.getMaterial() != Material.ICE && belowState.getBlock() != net.minecraft.init.Blocks.MAGMA;
	}

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		return BackportWater.isWaterSource(world, pos) && canStayOn(world, pos.down(), world.getBlockState(pos.down()));
	}

	public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
		return canStayOn(world, pos.down(), world.getBlockState(pos.down()));
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!canBlockStay(world, pos, state)) {
			this.dropBlockAsItem(world, pos, state, 0);
			world.setBlockState(pos, BackportWater.water(), 3);
		}
	}

	public void onBlockDestroyedByPlayer(World world, BlockPos pos, IBlockState state) {
		if (world.isAirBlock(pos)) world.setBlockState(pos, BackportWater.water(), 3);
	}

	public void onBlockDestroyedByExplosion(World world, BlockPos pos, Explosion explosion) {
		if (world.isAirBlock(pos)) world.setBlockState(pos, BackportWater.water(), 3);
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return NULL_AABB;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return SHAPE;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess world, BlockPos pos) {
		return true;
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
}
