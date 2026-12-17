package net.minecraft.backport.v1_15.mob;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.15 beehive (crafted) and bee nest (found on trees). Once full of honey:
 * shears give 3 honeycomb, a glass bottle gives a honey bottle. Unless a lit
 * campfire smokes it from below, the bees inside come out angry.
 */
public class BlockBeehive extends BlockContainer {

	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyBool FULL = PropertyBool.create("full");

	public BlockBeehive(boolean nest) {
		super(Material.WOOD, nest ? MapColor.YELLOW : MapColor.WOOD);
		this.setHardness(nest ? 0.3F : 0.6F);
		this.setSoundType(SoundType.WOOD);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(FULL, Boolean.FALSE));
	}

	public TileEntity createNewTileEntity(World world, int meta) {
		return new TileEntityBeehive();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
	}

	/** A lit campfire within 5 blocks below calms the bees. */
	static boolean smoked(World world, BlockPos pos) {
		for (int i = 1; i <= 5; i++) {
			IBlockState s = world.getBlockState(pos.down(i));
			if (s.getBlock() instanceof net.minecraft.backport.v1_14.BlockCampfire) return ((Boolean) s.getValue(net.minecraft.backport.v1_14.BlockCampfire.LIT)).booleanValue();
			if (s.getMaterial().blocksMovement()) return false;
		}
		return false;
	}

	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX,
			float hitY, float hitZ) {
		TileEntity te = world.getTileEntity(pos);
		if (!(te instanceof TileEntityBeehive)) return false;
		TileEntityBeehive hive = (TileEntityBeehive) te;
		ItemStack held = player.getHeldItem(hand);
		if (hive.getHoney() < 5) return false;
		boolean took = false;
		if (held.getItem() == Items.SHEARS) {
			if (!world.isRemote) {
				spawnAsEntity(world, pos, new ItemStack(net.minecraft.backport.v1_15.Backport115.HONEYCOMB, 3));
				held.damageItem(1, player);
			}
			world.playSound(player, pos, SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.BLOCKS, 1.0F, 1.0F);
			took = true;
		} else if (held.getItem() == Items.GLASS_BOTTLE) {
			if (!world.isRemote) {
				if (!player.capabilities.isCreativeMode) held.func_190918_g(1);
				ItemStack honey = new ItemStack(net.minecraft.backport.v1_15.Backport115.HONEY_BOTTLE);
				if (!player.inventory.addItemStackToInventory(honey)) player.dropItem(honey, false);
			}
			world.playSound(player, pos, SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.BLOCKS, 1.0F, 1.0F);
			took = true;
		}
		if (took && !world.isRemote) {
			hive.setHoney(0);
			if (!smoked(world, pos)) hive.releaseAll(player);
		}
		return took;
	}

	public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
		TileEntity te = world.getTileEntity(pos);
		if (!world.isRemote && te instanceof TileEntityBeehive && !player.capabilities.isCreativeMode) {
			((TileEntityBeehive) te).releaseAll(smoked(world, pos) ? null : player);
		}
		super.onBlockHarvested(world, pos, state, player);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
		TileEntity te = world.getTileEntity(pos);
		return te instanceof TileEntityBeehive ? ((TileEntityBeehive) te).getHoney() : 0;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(FULL, Boolean.valueOf((meta & 4) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(FACING)).getHorizontalIndex() | (((Boolean) state.getValue(FULL)).booleanValue() ? 4 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, FULL });
	}
}
