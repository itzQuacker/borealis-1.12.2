package net.minecraft.backport.v1_19;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_16.BlockPillar;
import net.minecraft.backport.v1_17.Lush;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** The 1.19 Wild Update blocks that need more than a plain block. */
public final class Blocks119 {

	private Blocks119() {
	}

	/** Mud: you sink in a little, like soul sand, but it doesn't slow you down. */
	public static class Mud extends BlockSimple {
		static final AxisAlignedBB SUNK = new AxisAlignedBB(0, 0, 0, 1, 14 / 16D, 1);

		public Mud() {
			super(Material.GROUND, MapColor.GRAY, 0.5F, 0.5F, SoundType.GROUND, CreativeTabs.BUILDING_BLOCKS);
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return SUNK;
		}

		public boolean isFullCube(IBlockState state) {
			return true;
		}
	}

	/** Mangrove roots: a see-through block of roots you can walk on. */
	public static class Roots extends Block {
		public Roots() {
			super(Material.WOOD, MapColor.BROWN);
			this.setHardness(0.7F);
			this.setSoundType(SoundType.WOOD);
			this.setLightOpacity(1);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT_MIPPED;
		}

		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return world.getBlockState(pos.offset(side)).getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
		}
	}

	/** A block that only drops itself with Silk Touch; otherwise it gives experience (sculk, catalyst, shrieker). */
	public static class XpBlock extends BlockSimple {
		final int xp;

		public XpBlock(Material m, MapColor c, float hardness, SoundType s, int xp) {
			super(m, c, hardness, hardness, s, CreativeTabs.DECORATIONS);
			this.xp = xp;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		protected boolean canSilkHarvest() {
			return true;
		}

		public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
			super.dropBlockAsItemWithChance(world, pos, state, chance, fortune);
			this.dropXpOnBlockBreak(world, pos, this.xp);
		}
	}

	/** Sculk vein: the multiface sculk that creeps over blocks, made like glow lichen but without the glow. */
	public static class Vein extends Lush.GlowLichen {
		public Vein(boolean up, boolean down) {
			super(up, down);
			this.setLightLevel(0.0F);
			this.setSoundType(SoundType.SLIME);
			this.family = Backport119.SCULK_VEIN;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
			return MapColor.BLACK;
		}
	}

	/** Sculk catalyst: blooms and spreads sculk where mobs die nearby (see {@link Sculk}). */
	public static class Catalyst extends XpBlock {
		public static final PropertyBool BLOOM = PropertyBool.create("bloom");

		public Catalyst() {
			super(Material.ROCK, MapColor.BLACK, 3.0F, SoundType.STONE, 5);
			this.setLightLevel(6 / 15.0F);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BLOOM, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BLOOM });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(BLOOM)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(BLOOM, Boolean.valueOf((m & 1) != 0));
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(BLOOM)).booleanValue()) world.setBlockState(pos, state.withProperty(BLOOM, Boolean.FALSE), 3);
		}

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(BLOOM)).booleanValue())
				for (int i = 0; i < 4; i++) world.spawnParticle(EnumParticleTypes.SPELL_MOB, pos.getX() + rand.nextDouble(), pos.getY() + 1.05D,
						pos.getZ() + rand.nextDouble(), 0.05D, 0.6D, 0.6D);
		}
	}

	/** Sculk shrieker: shrieks when a player steps on it or a nearby sculk sensor hears a player (see {@link Sculk}). */
	public static class Shrieker extends XpBlock implements net.minecraft.backport.core.HiddenProps {
		public IProperty<?>[] bpHiddenProps() {
			return new IProperty<?>[] { SHRIEKING };
		}

		public static final PropertyBool SHRIEKING = PropertyBool.create("shrieking"), CAN_SUMMON = PropertyBool.create("can_summon");
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 0.5D, 1);

		public Shrieker() {
			super(Material.CLAY, MapColor.BLACK, 3.0F, SoundType.SLIME, 5);
			this.setDefaultState(this.blockState.getBaseState().withProperty(SHRIEKING, Boolean.FALSE).withProperty(CAN_SUMMON, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { SHRIEKING, CAN_SUMMON });
		}

		public int getMetaFromState(IBlockState s) {
			return (((Boolean) s.getValue(SHRIEKING)).booleanValue() ? 1 : 0) | (((Boolean) s.getValue(CAN_SUMMON)).booleanValue() ? 2 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(SHRIEKING, Boolean.valueOf((m & 1) != 0)).withProperty(CAN_SUMMON, Boolean.valueOf((m & 2) != 0));
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
		}

		public void onEntityWalk(World world, BlockPos pos, Entity e) {
			if (!world.isRemote && e instanceof EntityPlayer && !e.isSneaking() && !((EntityPlayer) e).isSpectator())
				Sculk.shriek(world, pos, (EntityPlayer) e);
		}

		public void onFallenUpon(World world, BlockPos pos, Entity e, float distance) {
			super.onFallenUpon(world, pos, e, distance);
			this.onEntityWalk(world, pos, e);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(SHRIEKING)).booleanValue()) world.setBlockState(pos, state.withProperty(SHRIEKING, Boolean.FALSE), 3);
		}

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (((Boolean) state.getValue(SHRIEKING)).booleanValue())
				world.spawnParticle(EnumParticleTypes.SPELL_MOB, pos.getX() + 0.5D, pos.getY() + 0.6D + rand.nextDouble() * 2, pos.getZ() + 0.5D, 0.1D, 0.6D,
						0.7D);
		}
	}

	/** Reinforced deepslate: found in ancient cities; almost unbreakable and pistons can't move it. */
	public static class Reinforced extends BlockSimple {
		public Reinforced() {
			super(Material.ROCK, MapColor.BLACK, 55.0F, 1200.0F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public EnumPushReaction getMobilityFlag(IBlockState state) {
			return EnumPushReaction.BLOCK;
		}
	}

	/** Froglight: a glowing block a frog makes when it eats a small magma cube. */
	public static class Froglight extends BlockPillar {
		public Froglight(MapColor c) {
			super(Material.GLASS, c, 0.3F, 0.3F, SoundType.WOOD);
			this.setLightLevel(1.0F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}
	}

	/** Frogspawn: floats on still water and hatches 2-6 tadpoles after a few minutes. */
	public static class Frogspawn extends Block {
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 1.5D / 16D, 1);

		public Frogspawn() {
			super(Material.PLANTS, MapColor.WATER);
			this.setSoundType(SoundType.SLIME);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return NULL_AABB;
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

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		static boolean onWater(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down());
			return below.getMaterial() == Material.WATER && ((Integer) below.getValue(BlockLiquid.LEVEL)).intValue() == 0
					&& world.getBlockState(pos).getMaterial() != Material.WATER;
		}

		public boolean canPlaceBlockAt(World world, BlockPos pos) {
			return super.canPlaceBlockAt(world, pos) && onWater(world, pos);
		}

		public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
			if (!world.isRemote) world.scheduleUpdate(pos, this, 3600 + world.rand.nextInt(8400));
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!onWater(world, pos)) world.destroyBlock(pos, false);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (!onWater(world, pos)) {
				world.destroyBlock(pos, false);
				return;
			}
			world.playSound(null, pos, SoundEvents.ENTITY_SLIME_SQUISH, SoundCategory.BLOCKS, 1.0F, 1.0F);
			world.setBlockToAir(pos);
			int n = 2 + rand.nextInt(5);
			for (int i = 0; i < n; i++) {
				net.minecraft.backport.v1_19.mob.EntityTadpole t = new net.minecraft.backport.v1_19.mob.EntityTadpole(world);
				t.setLocationAndAngles(pos.getX() + 0.2D + rand.nextDouble() * 0.6D, pos.getY() - 0.5D, pos.getZ() + 0.2D + rand.nextDouble() * 0.6D,
						rand.nextFloat() * 360.0F, 0.0F);
				world.spawnEntityInWorld(t);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity e) {
			// trampled by anything heavier than a small mob
			if (!world.isRemote && e.width > 0.6F && !(e instanceof net.minecraft.backport.v1_19.mob.EntityFrog)) world.destroyBlock(pos, false);
		}
	}

	/** A mud brick or packed mud block; mud is made by using a water bottle on dirt. */
	public static boolean makeMud(World world, BlockPos pos, EntityPlayer player) {
		IBlockState s = world.getBlockState(pos);
		if (s.getBlock() != Blocks.DIRT || Backport119.MUD == null) return false;
		world.playSound(player, pos, SoundEvents.ITEM_BOTTLE_EMPTY, SoundCategory.BLOCKS, 1.0F, 1.0F);
		if (!world.isRemote) {
			world.setBlockState(pos, Backport119.MUD.getDefaultState(), 3);
			for (int i = 0; i < 5; i++) world.spawnParticle(EnumParticleTypes.WATER_SPLASH, pos.getX() + world.rand.nextDouble(), pos.getY() + 1.0D,
					pos.getZ() + world.rand.nextDouble(), 0, 0, 0);
		}
		return true;
	}
}
