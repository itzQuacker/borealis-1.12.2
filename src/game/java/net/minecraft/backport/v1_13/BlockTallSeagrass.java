package net.minecraft.backport.v1_13;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import javax.annotation.Nullable;
import net.minecraft.backport.core.BackportWater;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.13 tall seagrass: two blocks high, grown from seagrass with bone meal. Shears give two seagrass. */
public class BlockTallSeagrass extends BlockWaterPlant {

	public static enum Half implements IStringSerializable {
		UPPER, LOWER;

		public String getName() {
			return this == UPPER ? "upper" : "lower";
		}

		public String toString() {
			return getName();
		}
	}

	public static final PropertyEnum<Half> HALF = PropertyEnum.<Half>create("half", Half.class);
	private static final AxisAlignedBB FULL = new AxisAlignedBB(0.125D, 0.0D, 0.125D, 0.875D, 1.0D, 0.875D);

	public BlockTallSeagrass() {
		this.setDefaultState(this.blockState.getBaseState().withProperty(HALF, Half.LOWER).withProperty(net.minecraft.backport.core.BackportWater.SURFACE, Boolean.FALSE));
	}

	/** Places both halves (bottom at pos); the space must be water sources, or seagrass at pos. */
	public void placeAt(World world, BlockPos pos, int flags) {
		world.setBlockState(pos, this.getDefaultState().withProperty(HALF, Half.LOWER), flags);
		world.setBlockState(pos.up(), this.getDefaultState().withProperty(HALF, Half.UPPER), flags);
	}

	public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
		if (state.getValue(HALF) == Half.UPPER) return world.getBlockState(pos.down()).getBlock() == this;
		return world.getBlockState(pos.up()).getBlock() == this && super.canBlockStay(world, pos, state);
	}

	public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!canBlockStay(world, pos, state)) {
			// only the lower half drops anything, and only with shears, so nothing drops here
			world.setBlockState(pos, BackportWater.water(), 3);
		}
	}


	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Items.AIR;
	}

	public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity te, ItemStack stack) {
		if (!world.isRemote && stack.getItem() == Items.SHEARS) {
			spawnAsEntity(world, pos, new ItemStack(Backport113.SEAGRASS, 2));
		}
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(Backport113.SEAGRASS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return FULL;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(HALF, (meta & 1) == 1 ? Half.UPPER : Half.LOWER);
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(HALF) == Half.UPPER ? 1 : 0;
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { HALF, net.minecraft.backport.core.BackportWater.SURFACE });
	}
}
