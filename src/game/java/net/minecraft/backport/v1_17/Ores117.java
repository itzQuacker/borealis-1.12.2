package net.minecraft.backport.v1_17;

import java.util.function.Supplier;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** 1.17 ores: deepslate ores, copper ore, and the redstone one that lights up when touched. */
public final class Ores117 {

	private Ores117() {
	}

	/** An ore that drops an item (min-max, more with Fortune) and some experience. */
	public static class Ore extends Block {
		final Supplier<Item> drop;
		final int meta, min, max, xpMin, xpMax;

		public Ore(MapColor color, float hardness, Supplier<Item> drop, int meta, int min, int max, int xpMin, int xpMax) {
			super(Material.ROCK, color);
			this.drop = drop;
			this.meta = meta;
			this.min = min;
			this.max = max;
			this.xpMin = xpMin;
			this.xpMax = xpMax;
			this.setHardness(hardness);
			this.setResistance(3.0F);
			this.setSoundType(SoundType.STONE);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return this.drop.get();
		}

		public int damageDropped(IBlockState state) {
			return this.meta;
		}

		public int quantityDropped(EaglercraftRandom random) {
			return this.min + (this.max > this.min ? random.nextInt(this.max - this.min + 1) : 0);
		}

		public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
			int n = this.quantityDropped(random);
			if (fortune > 0) n *= Math.max(1, random.nextInt(fortune + 2));
			return n;
		}

		public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
			super.dropBlockAsItemWithChance(world, pos, state, chance, fortune);
			if (this.xpMax > 0) this.dropXpOnBlockBreak(world, pos, MathHelper.getInt(world.rand, this.xpMin, this.xpMax));
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}
	}

	/** Deepslate redstone ore: glows when hit or walked on, like 1.12's two redstone ore blocks in one. */
	public static class RedstoneOre extends Ore {
		public static final PropertyBool LIT = PropertyBool.create("lit");

		public RedstoneOre(Supplier<Item> drop) {
			super(MapColor.BLACK, 4.5F, drop, 0, 4, 5, 1, 5);
			this.setDefaultState(this.blockState.getBaseState().withProperty(LIT, Boolean.FALSE));
			this.setTickRandomly(true);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { LIT });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(LIT)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(LIT, Boolean.valueOf((m & 1) != 0));
		}

		public int getLightValue(IBlockState state) {
			return ((Boolean) state.getValue(LIT)).booleanValue() ? 9 : 0;
		}

		void light(World world, BlockPos pos) {
			IBlockState s = world.getBlockState(pos);
			if (s.getBlock() == this && !((Boolean) s.getValue(LIT)).booleanValue()) world.setBlockState(pos, s.withProperty(LIT, Boolean.TRUE), 3);
			for (int i = 0; i < 4 && world.isRemote; i++) {
				world.spawnParticle(EnumParticleTypes.REDSTONE, pos.getX() + world.rand.nextDouble(), pos.getY() + world.rand.nextDouble(),
						pos.getZ() + world.rand.nextDouble(), 0.0D, 0.0D, 0.0D);
			}
		}

		public void onBlockClicked(World world, BlockPos pos, EntityPlayer player) {
			this.light(world, pos);
		}

		public void onEntityWalk(World world, BlockPos pos, Entity entity) {
			this.light(world, pos);
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			this.light(world, pos);
			return false;
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(LIT)).booleanValue()) world.setBlockState(pos, state.withProperty(LIT, Boolean.FALSE), 3);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(this);
		}
	}

	/** Infested deepslate: breaks quickly and lets out a silverfish. */
	public static class Infested extends Block {
		public Infested() {
			super(Material.CLAY, MapColor.BLACK);
			this.setHardness(1.5F);
			this.setSoundType(SoundType.STONE);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}

		public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
			if (!world.isRemote && world.getGameRules().getBoolean("doTileDrops")) {
				EntitySilverfish s = new EntitySilverfish(world);
				s.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
				world.spawnEntityInWorld(s);
				s.spawnExplosionParticle();
			}
		}
	}
}
