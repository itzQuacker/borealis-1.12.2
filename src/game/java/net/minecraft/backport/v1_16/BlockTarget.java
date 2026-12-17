package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.16 target block: an arrow that hits it gives out redstone power, stronger the nearer the bullseye (1-15, for one second). */
public class BlockTarget extends Block {

	public static final PropertyInteger POWER = PropertyInteger.create("power", 0, 15);

	public BlockTarget() {
		super(Material.GRASS, MapColor.QUARTZ);
		this.setHardness(0.5F);
		this.setSoundType(SoundType.PLANT);
		this.setCreativeTab(CreativeTabs.REDSTONE);
		this.setDefaultState(this.blockState.getBaseState().withProperty(POWER, Integer.valueOf(0)));
	}

	public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
		if (world.isRemote || !(entity instanceof EntityArrow)) return;
		double dx = entity.posX - (pos.getX() + 0.5D), dy = entity.posY - (pos.getY() + 0.5D), dz = entity.posZ - (pos.getZ() + 0.5D);
		double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
		// distance from the centre of the face that was hit
		double off = ax >= ay && ax >= az ? Math.max(ay, az) : ay >= az ? Math.max(ax, az) : Math.max(ax, ay);
		int power = Math.max(1, Math.min(15, (int) Math.ceil(15.0D * (0.5D - Math.min(0.5D, off)) / 0.5D)));
		world.setBlockState(pos, state.withProperty(POWER, Integer.valueOf(power)), 3);
		world.scheduleUpdate(pos, this, 20);
	}

	public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		if (((Integer) state.getValue(POWER)).intValue() != 0) world.setBlockState(pos, state.withProperty(POWER, Integer.valueOf(0)), 3);
	}

	public boolean canProvidePower(IBlockState state) {
		return true;
	}

	public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
		return ((Integer) state.getValue(POWER)).intValue();
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(POWER, Integer.valueOf(meta & 15));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(POWER)).intValue();
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { POWER });
	}
}
