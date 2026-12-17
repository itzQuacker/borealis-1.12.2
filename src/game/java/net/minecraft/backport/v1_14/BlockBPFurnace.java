package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.14 smoker and blast furnace: furnaces that cook twice as fast but only one
 * kind of thing (food / ores and metal). They light up in place instead of
 * swapping blocks like the 1.12 furnace (BlockFurnace.setState calls setLit).
 */
public class BlockBPFurnace extends BlockContainer {

	public static final PropertyBool LIT = PropertyBool.create("lit");
	private final boolean blast;

	public BlockBPFurnace(boolean blast) {
		super(Material.ROCK, MapColor.STONE);
		this.blast = blast;
		this.setHardness(3.5F);
		this.setSoundType(SoundType.STONE);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(LIT, Boolean.FALSE));
	}

	public TileEntity createNewTileEntity(World world, int meta) {
		return blast ? new TileEntityBlastFurnace() : new TileEntitySmoker();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public int getLightValue(IBlockState state) {
		return ((Boolean) state.getValue(LIT)).booleanValue() ? 13 : 0;
	}

	/** Called by BlockFurnace.setState when cooking starts or stops. */
	public void setLit(World world, BlockPos pos, IBlockState state, boolean lit) {
		if (((Boolean) state.getValue(LIT)).booleanValue() != lit) world.setBlockState(pos, state.withProperty(LIT, Boolean.valueOf(lit)), 3);
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
	}

	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX,
			float hitY, float hitZ) {
		if (world.isRemote) return true;
		TileEntity te = world.getTileEntity(pos);
		if (te instanceof TileEntityFurnace) {
			player.displayGUIChest((TileEntityFurnace) te);
			player.addStat(StatList.FURNACE_INTERACTION);
		}
		return true;
	}

	public void breakBlock(World world, BlockPos pos, IBlockState state) {
		TileEntity te = world.getTileEntity(pos);
		if (te instanceof TileEntityFurnace) {
			InventoryHelper.dropInventoryItems(world, pos, (TileEntityFurnace) te);
			world.updateComparatorOutputLevel(pos, this);
		}
		super.breakBlock(world, pos, state);
	}

	public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
		if (!((Boolean) state.getValue(LIT)).booleanValue()) return;
		EnumFacing f = (EnumFacing) state.getValue(BlockHorizontal.FACING);
		double x = pos.getX() + 0.5D + f.getFrontOffsetX() * 0.52D, y = pos.getY() + rand.nextDouble() * 6.0D / 16.0D, z = pos.getZ() + 0.5D + f.getFrontOffsetZ() * 0.52D;
		double side = rand.nextDouble() * 0.6D - 0.3D;
		x += f.getAxis() == EnumFacing.Axis.Z ? side : 0;
		z += f.getAxis() == EnumFacing.Axis.X ? side : 0;
		world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0.0D, 0.0D, 0.0D);
		if (!blast) world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D, 0.0D, 0.0D, 0.0D);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
		return Container.calcRedstone(world.getTileEntity(pos));
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(LIT, Boolean.valueOf((meta & 4) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return ((EnumFacing) state.getValue(BlockHorizontal.FACING)).getHorizontalIndex() | (((Boolean) state.getValue(LIT)).booleanValue() ? 4 : 0);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING, LIT });
	}
}
