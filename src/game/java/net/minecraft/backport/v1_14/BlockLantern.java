package net.minecraft.backport.v1_14;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.14 lantern (and the 1.16 soul lantern): stands on a block, or hangs under one when placed on a ceiling. */
public class BlockLantern extends Block {

	public static final PropertyBool HANGING = PropertyBool.create("hanging");
	private static final AxisAlignedBB STANDING = new AxisAlignedBB(0.3125D, 0.0D, 0.3125D, 0.6875D, 0.5625D, 0.6875D);
	private static final AxisAlignedBB HANGING_BOX = new AxisAlignedBB(0.3125D, 0.0625D, 0.3125D, 0.6875D, 0.625D, 0.6875D);

	public BlockLantern(int light) {
		super(Material.IRON, MapColor.IRON);
		this.setHardness(3.5F);
		this.setSoundType(SoundType.METAL);
		this.setLightLevel(light / 15.0F);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(HANGING, Boolean.FALSE));
	}

	private static boolean supports(World world, BlockPos pos, EnumFacing face) {
		IBlockState s = world.getBlockState(pos);
		return s.func_193401_d(world, pos, face) != BlockFaceShape.UNDEFINED || s.getBlock() instanceof BlockChain;
	}

	private boolean canStay(World world, BlockPos pos, boolean hanging) {
		return hanging ? supports(world, pos.up(), EnumFacing.DOWN) : supports(world, pos.down(), EnumFacing.UP);
	}

	public boolean canPlaceBlockAt(World world, BlockPos pos) {
		return super.canPlaceBlockAt(world, pos) && (canStay(world, pos, false) || canStay(world, pos, true));
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		boolean hang = facing == EnumFacing.DOWN ? canStay(world, pos, true) : !canStay(world, pos, false);
		return this.getDefaultState().withProperty(HANGING, Boolean.valueOf(hang));
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!canStay(world, pos, ((Boolean) state.getValue(HANGING)).booleanValue())) {
			this.dropBlockAsItem(world, pos, state, 0);
			world.setBlockToAir(pos);
		}
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return ((Boolean) state.getValue(HANGING)).booleanValue() ? HANGING_BOX : STANDING;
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

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HANGING, Boolean.valueOf((meta & 1) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Boolean) state.getValue(HANGING)).booleanValue() ? 1 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HANGING });
	}
}
