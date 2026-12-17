package net.minecraft.backport.v1_14;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/** 1.16 chain: a thin iron chain on any axis; lanterns hang from it. */
public class BlockChain extends BlockRotatedPillar {

	private static final AxisAlignedBB Y = new AxisAlignedBB(0.40625D, 0.0D, 0.40625D, 0.59375D, 1.0D, 0.59375D);
	private static final AxisAlignedBB X = new AxisAlignedBB(0.0D, 0.40625D, 0.40625D, 1.0D, 0.59375D, 0.59375D);
	private static final AxisAlignedBB Z = new AxisAlignedBB(0.40625D, 0.40625D, 0.0D, 0.59375D, 0.59375D, 1.0D);

	public BlockChain() {
		super(Material.IRON, MapColor.AIR);
		this.setHardness(5.0F);
		this.setResistance(2.0F);
		this.setSoundType(SoundType.METAL);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		EnumFacing.Axis a = (EnumFacing.Axis) state.getValue(AXIS);
		return a == EnumFacing.Axis.X ? X : a == EnumFacing.Axis.Z ? Z : Y;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return face.getAxis() == state.getValue(AXIS) ? BlockFaceShape.CENTER_SMALL : BlockFaceShape.UNDEFINED;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
	}
}
