package net.minecraft.backport.core;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A 1.13+ style slab: one block with type=bottom|top|double (the same states as
 * modern blockstate files), instead of 1.12's half/double block pairs.
 */
public class BlockBPSlab extends Block {

	public enum Type implements IStringSerializable {
		BOTTOM, TOP, DOUBLE;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	public static final PropertyEnum<Type> TYPE = PropertyEnum.<Type>create("type", Type.class);
	static final AxisAlignedBB BOTTOM = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);
	static final AxisAlignedBB TOP = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D);

	public BlockBPSlab(Block base) {
		super(base.getDefaultState().getMaterial(), base.getDefaultState().getMapColor(null, null));
		this.setHardness(base.getDefaultState().getBlockHardness(null, null));
		this.setResistance(base.getExplosionResistance(null) * 5.0F / 3.0F);
		this.setSoundType(base.getSoundType());
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(TYPE, Type.BOTTOM));
		this.useNeighborBrightness = true;
		this.setLightOpacity(0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { TYPE });
	}

	public int getMetaFromState(IBlockState s) {
		return ((Type) s.getValue(TYPE)).ordinal();
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(TYPE, Type.values()[Math.min(2, meta)]);
	}

	public static boolean isDouble(IBlockState s) {
		return s.getValue(TYPE) == Type.DOUBLE;
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
		Type t = (Type) state.getValue(TYPE);
		return t == Type.DOUBLE ? FULL_BLOCK_AABB : t == Type.TOP ? TOP : BOTTOM;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return isDouble(state);
	}

	public boolean isFullCube(IBlockState state) {
		return isDouble(state);
	}

	public int getLightOpacity(IBlockState state) {
		return isDouble(state) ? 255 : 0;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		Type t = (Type) state.getValue(TYPE);
		if (t == Type.DOUBLE) return BlockFaceShape.SOLID;
		if (face == EnumFacing.UP && t == Type.TOP) return BlockFaceShape.SOLID;
		if (face == EnumFacing.DOWN && t == Type.BOTTOM) return BlockFaceShape.SOLID;
		return BlockFaceShape.UNDEFINED;
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		boolean top = facing == EnumFacing.DOWN || (facing != EnumFacing.UP && hitY > 0.5F);
		return this.getDefaultState().withProperty(TYPE, top ? Type.TOP : Type.BOTTOM);
	}

	public int quantityDropped(IBlockState state, int fortune, EaglercraftRandom random) {
		return isDouble(state) ? 2 : 1;
	}

	public int damageDropped(IBlockState state) {
		return 0;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return Item.getItemFromBlock(this);
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(this);
	}
}
