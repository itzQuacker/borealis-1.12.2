package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.14 campfire (and the 1.16 soul campfire): a light source that sends up
 * smoke and burns whoever walks on it. A shovel puts it out; flint and steel
 * lights it again. Drops charcoal (soul campfire: soul soil).
 */
public class BlockCampfire extends Block {

	public static final PropertyBool LIT = PropertyBool.create("lit");
	private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.4375D, 1.0D);
	private final boolean soul;

	public BlockCampfire(boolean soul) {
		super(Material.WOOD, MapColor.OBSIDIAN);
		this.soul = soul;
		this.setHardness(2.0F);
		this.setSoundType(SoundType.WOOD);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(LIT, Boolean.TRUE));
	}

	public int getLightValue(IBlockState state) {
		return ((Boolean) state.getValue(LIT)).booleanValue() ? (soul ? 10 : 15) : 0;
	}

	public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
	}

	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX,
			float hitY, float hitZ) {
		ItemStack held = player.getHeldItem(hand);
		boolean lit = ((Boolean) state.getValue(LIT)).booleanValue();
		if (lit && held.getItem() instanceof ItemSpade) {
			world.playSound(player, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1.0F, 1.0F);
			if (!world.isRemote) {
				world.setBlockState(pos, state.withProperty(LIT, Boolean.FALSE), 11);
				held.damageItem(1, player);
			}
			return true;
		}
		if (!lit && held.getItem() == Items.FLINT_AND_STEEL) {
			world.playSound(player, pos, SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0F, world.rand.nextFloat() * 0.4F + 0.8F);
			if (!world.isRemote) {
				world.setBlockState(pos, state.withProperty(LIT, Boolean.TRUE), 11);
				held.damageItem(1, player);
			}
			return true;
		}
		return false;
	}

	public void onEntityWalk(World world, BlockPos pos, Entity entity) {
		IBlockState state = world.getBlockState(pos);
		if (!world.isRemote && state.getBlock() == this && ((Boolean) state.getValue(LIT)).booleanValue() && !entity.isImmuneToFire()
				&& entity instanceof EntityLivingBase) {
			entity.attackEntityFrom(DamageSource.inFire, soul ? 2.0F : 1.0F);
		}
		super.onEntityWalk(world, pos, entity);
	}

	public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
		if (!((Boolean) state.getValue(LIT)).booleanValue()) return;
		if (rand.nextInt(10) == 0) {
			world.playSound((double) pos.getX() + 0.5D, (double) pos.getY() + 0.5D, (double) pos.getZ() + 0.5D, SoundEvents.BLOCK_FIRE_AMBIENT,
					SoundCategory.BLOCKS, 0.5F + rand.nextFloat(), rand.nextFloat() * 0.7F + 0.6F, false);
		}
		for (int i = 0; i < 2; i++) {
			world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, pos.getX() + 0.35D + rand.nextDouble() * 0.3D, pos.getY() + 0.5D,
					pos.getZ() + 0.35D + rand.nextDouble() * 0.3D, 0.0D, 0.07D, 0.0D);
		}
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return soul ? Item.getItemFromBlock(net.minecraft.backport.v1_16.Backport116.SOUL_SOIL) : Items.COAL;
	}

	public int damageDropped(IBlockState state) {
		return soul ? 0 : 1; // charcoal
	}

	public int quantityDropped(EaglercraftRandom random) {
		return soul ? 1 : 2;
	}

	protected boolean canSilkHarvest() {
		return true;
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

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.CUTOUT;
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
