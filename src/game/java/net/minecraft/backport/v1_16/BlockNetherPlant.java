package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.16 nether plants: crimson / warped fungus (bone meal on matching nylium
 * grows a huge fungus), crimson / warped roots and nether sprouts.
 */
public class BlockNetherPlant extends BlockBush implements IGrowable {

	public enum Kind {
		FUNGUS, ROOTS, SPROUTS
	}

	private static final AxisAlignedBB FUNGUS_SHAPE = new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.5625D, 0.75D);
	private static final AxisAlignedBB ROOTS_SHAPE = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 0.8125D, 0.875D);
	private static final AxisAlignedBB SPROUTS_SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.1875D, 1.0D);
	final Kind kind;
	final boolean warped;

	public BlockNetherPlant(Kind kind, boolean warped) {
		super();
		this.kind = kind;
		this.warped = warped;
		this.setSoundType(SoundType.PLANT);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	protected boolean canSustainBush(IBlockState state) {
		Block b = state.getBlock();
		return b instanceof BlockNylium || b == Blocks.NETHERRACK || b == Blocks.SOUL_SAND || b == Backport116.SOUL_SOIL || b == Blocks.MYCELIUM
				|| super.canSustainBush(state);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return kind == Kind.FUNGUS ? FUNGUS_SHAPE : kind == Kind.ROOTS ? ROOTS_SHAPE : SPROUTS_SHAPE;
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		if (kind != Kind.FUNGUS) return false;
		Block below = world.getBlockState(pos.down()).getBlock();
		return below instanceof BlockNylium && ((BlockNylium) below).warped == warped;
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return rand.nextFloat() < 0.4F;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		NetherPatches.hugeFungus(world, rand, pos, warped, false);
	}
}
