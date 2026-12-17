package net.minecraft.backport.v1_17;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.17 amethyst: blocks that chime, budding amethyst that grows buds, buds and clusters, tinted glass. */
public final class Amethyst {

	private Amethyst() {
	}

	public static class Block_ extends Block {
		public Block_(float hardness) {
			super(Material.GLASS, MapColor.PURPLE);
			this.setHardness(hardness);
			this.setSoundType(SoundType.GLASS);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, net.minecraft.entity.Entity e) {
		}
	}

	/** Grows small -> medium -> large buds -> cluster on its open faces. Can't be picked up. */
	public static class Budding extends Block_ {
		public Budding() {
			super(1.5F);
			this.setTickRandomly(true);
		}

		public int quantityDropped(EaglercraftRandom random) {
			return 0;
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (rand.nextInt(5) != 0) return;
			EnumFacing f = EnumFacing.values()[rand.nextInt(6)];
			BlockPos p = pos.offset(f);
			IBlockState s = world.getBlockState(p);
			Block next = null;
			if (world.isAirBlock(p)) next = Backport117.AMETHYST_BUDS[0];
			else if (s.getBlock() instanceof Bud && s.getValue(BlockDirectional.FACING) == f) {
				int stage = ((Bud) s.getBlock()).stage;
				if (stage < 3) next = Backport117.AMETHYST_BUDS[stage + 1];
			}
			if (next != null) world.setBlockState(p, next.getDefaultState().withProperty(BlockDirectional.FACING, f), 3);
		}
	}

	/** A bud (stage 0-2) or cluster (stage 3), attached to the block behind it. */
	public static class Bud extends BlockDirectional {
		public final int stage;
		final AxisAlignedBB[] boxes;

		public Bud(int stage) {
			super(Material.GLASS);
			this.stage = stage;
			int h = new int[] { 3, 4, 5, 7 }[stage], o = new int[] { 4, 3, 3, 3 }[stage];
			double a = o / 16.0D, b = 1.0D - a, t = h / 16.0D;
			this.boxes = new AxisAlignedBB[] { new AxisAlignedBB(a, 1.0D - t, a, b, 1.0D, b), new AxisAlignedBB(a, 0.0D, a, b, t, b),
					new AxisAlignedBB(a, a, 1.0D - t, b, b, 1.0D), new AxisAlignedBB(a, a, 0.0D, b, b, t), new AxisAlignedBB(1.0D - t, a, a, 1.0D, b, b),
					new AxisAlignedBB(0.0D, a, a, t, b, b) };
			this.setHardness(1.5F);
			this.setSoundType(SoundType.GLASS);
			this.setLightLevel(new int[] { 1, 2, 4, 5 }[stage] / 15.0F);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getFront(m & 7));
		}

		public IBlockState withRotation(IBlockState s, Rotation r) {
			return s.withProperty(FACING, r.rotate((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState withMirror(IBlockState s, Mirror m) {
			return s.withRotation(m.toRotation((EnumFacing) s.getValue(FACING)));
		}

		public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, facing);
		}

		public boolean canPlaceBlockOnSide(World world, BlockPos pos, EnumFacing side) {
			BlockPos behind = pos.offset(side.getOpposite());
			return world.getBlockState(behind).func_193401_d(world, behind, side) == BlockFaceShape.SOLID;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			EnumFacing f = (EnumFacing) state.getValue(FACING);
			BlockPos behind = pos.offset(f.getOpposite());
			if (world.getBlockState(behind).func_193401_d(world, behind, f) != BlockFaceShape.SOLID) world.destroyBlock(pos, true);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return this.boxes[((EnumFacing) state.getValue(FACING)).getIndex()];
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return this.getBoundingBox(state, world, pos);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		/** Only a full cluster drops shards: 4 with a pickaxe (more with Fortune), 2 otherwise. */
		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return this.stage == 3 ? Backport117.AMETHYST_SHARD : Item.getItemFromBlock(net.minecraft.init.Blocks.AIR);
		}

		public int quantityDropped(EaglercraftRandom random) {
			return this.stage == 3 ? 4 : 0;
		}

		public int quantityDroppedWithBonus(int fortune, EaglercraftRandom random) {
			return this.stage == 3 ? 4 * Math.max(1, random.nextInt(fortune + 2)) : 0;
		}

		public void harvestBlock(World world, net.minecraft.entity.player.EntityPlayer player, BlockPos pos, IBlockState state,
				net.minecraft.tileentity.TileEntity te, net.minecraft.item.ItemStack tool) {
			if (this.stage == 3 && !(tool.getItem() instanceof ItemPickaxe) && !world.isRemote
					&& net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(net.minecraft.init.Enchantments.SILK_TOUCH, tool) == 0) {
				spawnAsEntity(world, pos, new net.minecraft.item.ItemStack(Backport117.AMETHYST_SHARD, 2));
				return;
			}
			super.harvestBlock(world, player, pos, state, te, tool);
		}

		protected boolean canSilkHarvest() {
			return true;
		}
	}

	/** Tinted glass: see-through, but blocks light. */
	public static class Tinted extends Block {
		public Tinted() {
			super(Material.GLASS, MapColor.GRAY);
			this.setHardness(0.3F);
			this.setSoundType(SoundType.GLASS);
			this.setLightOpacity(15);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return true;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.TRANSLUCENT;
		}

		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return world.getBlockState(pos.offset(side)).getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
		}
	}

	/** Arrows and projectiles make amethyst chime. */
	static void chime(World world, BlockPos pos) {
		world.playSound(null, pos, SoundEvents.BLOCK_NOTE_CHIME, SoundCategory.BLOCKS, 1.0F, 0.5F + world.rand.nextFloat() * 1.2F);
	}

}
