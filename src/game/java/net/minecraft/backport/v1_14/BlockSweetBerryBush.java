package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.14 sweet berry bush: grows through 4 stages; right-click a ripe bush to pick
 * berries. Walking through it slows you and pricks you (once it has grown a bit).
 */
public class BlockSweetBerryBush extends BlockBush implements IGrowable {

	public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 3);
	public static final DamageSource BUSH = new DamageSource("sweetBerryBush") {
	};
	private static final AxisAlignedBB SMALL = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 0.5D, 0.8125D);
	private static final AxisAlignedBB BIG = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 1.0D, 0.9375D);

	public BlockSweetBerryBush() {
		super();
		this.setDefaultState(this.blockState.getBaseState().withProperty(AGE, Integer.valueOf(0)));
		this.setTickRandomly(true);
		this.setSoundType(SoundType.PLANT);
		this.setCreativeTab(null);
	}

	private static int age(IBlockState s) {
		return ((Integer) s.getValue(AGE)).intValue();
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		super.updateTick(world, pos, state, rand);
		if (world.getBlockState(pos).getBlock() == this && age(state) < 3 && rand.nextInt(5) == 0 && world.getLightFromNeighbors(pos.up()) >= 9) {
			world.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(age(state) + 1)), 2);
		}
	}

	public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
		if (!(entity instanceof EntityLivingBase)) return;
		entity.motionX *= 0.8D;
		entity.motionY *= 0.75D;
		entity.motionZ *= 0.8D;
		if (!world.isRemote && age(state) > 0 && (entity.lastTickPosX != entity.posX || entity.lastTickPosZ != entity.posZ)) {
			double dx = Math.abs(entity.posX - entity.lastTickPosX), dz = Math.abs(entity.posZ - entity.lastTickPosZ);
			if (dx >= 0.003D || dz >= 0.003D) entity.attackEntityFrom(BUSH, 1.0F);
		}
	}

	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX,
			float hitY, float hitZ) {
		int a = age(state);
		if (a < 2) return false;
		if (!world.isRemote) {
			int n = 1 + world.rand.nextInt(2) + (a == 3 ? 1 : 0);
			spawnAsEntity(world, pos, new ItemStack(Backport114.SWEET_BERRIES, n));
			world.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(1)), 2);
		}
		world.playSound(player, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 1.0F, 0.8F + world.rand.nextFloat() * 0.4F);
		return true;
	}

	public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
		int a = age(state);
		if (!world.isRemote && a >= 2) spawnAsEntity(world, pos, new ItemStack(Backport114.SWEET_BERRIES, 1 + world.rand.nextInt(2) + (a == 3 ? 1 : 0)));
	}

	public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
		return new ItemStack(Backport114.SWEET_BERRIES);
	}

	public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
		return age(state) < 3;
	}

	public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		return true;
	}

	public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
		world.setBlockState(pos, state.withProperty(AGE, Integer.valueOf(Math.min(3, age(state) + 1))), 2);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return age(state) == 0 ? SMALL : BIG;
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(AGE, Integer.valueOf(meta & 3));
	}

	public int getMetaFromState(IBlockState state) {
		return age(state);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { AGE });
	}
}
