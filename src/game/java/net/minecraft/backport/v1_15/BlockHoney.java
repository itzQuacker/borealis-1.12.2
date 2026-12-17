package net.minecraft.backport.v1_15;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.15 honey block: sticky. Walking on it is slow and you can only jump half as
 * high; sliding down its side is slow and breaks your fall; landing on it takes
 * 80% less fall damage. Pistons pull it along like slime.
 */
public class BlockHoney extends Block {

	/** A hair smaller than a full block, so things touching the sides or top count as touching it. */
	private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.9375D, 0.9375D);

	public BlockHoney() {
		super(Material.CLAY, MapColor.ADOBE);
		this.setHardness(0.0F);
		this.setSoundType(SoundType.SLIME);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.translucent = true;
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		return COLLISION;
	}

	public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
		boolean onTop = entity.posY >= pos.getY() + 0.9375D - 1.0E-4D;
		if (onTop) {
			entity.motionX *= 0.4D;
			entity.motionZ *= 0.4D;
		} else if (!entity.onGround && entity.motionY < -0.08D) {
			// sliding down the side
			entity.motionY = -0.05D;
			entity.fallDistance = 0.0F;
		}
	}

	public void onFallenUpon(World world, BlockPos pos, Entity entity, float fallDistance) {
		entity.fall(fallDistance * 0.2F, 1.0F);
	}

	public boolean bpIsSticky() {
		return true;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.TRANSLUCENT;
	}
}
