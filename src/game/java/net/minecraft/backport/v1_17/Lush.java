package net.minecraft.backport.v1_17;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.17 lush cave blocks: moss, azalea, rooted dirt, hanging roots, spore blossom, cave vines, dripleaves, glow lichen. */
public final class Lush {

	private Lush() {
	}

	static boolean isSoil(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.FARMLAND || b == Blocks.MYCELIUM || b == Backport117.MOSS_BLOCK
				|| b == Backport117.ROOTED_DIRT || b == Blocks.CLAY;
	}

	/** Thin plants and decorations share these. */
	public static abstract class Plant extends Block {
		Plant(Material m, MapColor c, SoundType s) {
			super(m, c);
			this.setSoundType(s);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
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
			return BlockFaceShape.UNDEFINED;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return NULL_AABB;
		}

		abstract boolean canStay(World world, BlockPos pos);

		public boolean canPlaceBlockAt(World world, BlockPos pos) {
			return super.canPlaceBlockAt(world, pos) && this.canStay(world, pos);
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!this.canStay(world, pos)) world.destroyBlock(pos, true);
		}
	}

	/** Moss block: bone meal spreads moss and plants around it. */
	public static class Moss extends Block implements IGrowable {
		public Moss() {
			super(Material.GRASS, MapColor.GREEN);
			this.setHardness(0.1F);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return world.isAirBlock(pos.up());
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (Math.abs(dx) == 3 && Math.abs(dz) == 3 || rand.nextFloat() > 0.8F) continue;
					for (int dy = 1; dy >= -2; dy--) {
						BlockPos p = pos.add(dx, dy, dz);
						Block b = world.getBlockState(p).getBlock();
						boolean base = b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRASS || b == Backport117.DEEPSLATE || b == Backport117.TUFF;
						if ((base || b == this) && world.isAirBlock(p.up())) {
							world.setBlockState(p, this.getDefaultState(), 2);
							float r = rand.nextFloat();
							IBlockState top = r < 0.04F ? Backport117.FLOWERING_AZALEA.getDefaultState()
									: r < 0.1F ? Backport117.AZALEA.getDefaultState()
											: r < 0.35F ? Backport117.MOSS_CARPET.getDefaultState()
													: r < 0.6F ? Blocks.TALLGRASS.getStateFromMeta(1) : null;
							if (top != null) world.setBlockState(p.up(), top, 2);
							break;
						}
					}
				}
			}
		}
	}

	/** Moss carpet: a thin layer on any block. */
	public static class MossCarpet extends Plant {
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 1 / 16D, 1);

		public MossCarpet() {
			super(Material.CARPET, MapColor.GREEN, SoundType.PLANT);
			this.setHardness(0.1F);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		boolean canStay(World world, BlockPos pos) {
			return !world.isAirBlock(pos.down());
		}
	}

	/** Azalea bushes: bone meal grows an azalea tree (oak trunk, azalea leaves, rooted dirt). */
	public static class Azalea extends Plant implements IGrowable {
		final boolean flowering;
		static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

		public Azalea(boolean flowering) {
			super(Material.PLANTS, MapColor.GREEN, SoundType.PLANT);
			this.flowering = flowering;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		boolean canStay(World world, BlockPos pos) {
			return isSoil(world.getBlockState(pos.down()));
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return world.isAirBlock(pos.up());
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return rand.nextFloat() < 0.45F;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			tree(world, rand, pos);
		}

		/** A small 1.17 azalea tree: bent oak trunk 4-6 tall with a round cap of (some flowering) azalea leaves. */
		public static void tree(World world, EaglercraftRandom rand, BlockPos pos) {
			int h = 4 + rand.nextInt(3);
			for (int y = 1; y <= h + 2; y++) if (!world.isAirBlock(pos.up(y)) && y > 1) return;
			world.setBlockState(pos.down(), Backport117.ROOTED_DIRT.getDefaultState(), 2);
			IBlockState log = Blocks.LOG.getDefaultState();
			BlockPos top = pos;
			for (int y = 0; y < h; y++) {
				world.setBlockState(top, log, 2);
				if (y == h - 2 && rand.nextBoolean()) top = top.offset(EnumFacing.HORIZONTALS[rand.nextInt(4)]);
				top = top.up();
			}
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					for (int dy = -1; dy <= 1; dy++) {
						if (dx * dx + dz * dz + dy * dy * 2 > 6 || rand.nextFloat() < 0.15F) continue;
						BlockPos p = top.add(dx, dy, dz);
						if (world.isAirBlock(p))
							world.setBlockState(p, (rand.nextInt(4) == 0 ? Backport117.FLOWERING_AZALEA_LEAVES : Backport117.AZALEA_LEAVES).getDefaultState(), 2);
					}
				}
			}
		}
	}

	/** Azalea leaves (with or without flowers); they don't decay, and drop a bush now and then. */
	public static class Leaves extends Block {
		final boolean flowering;

		public Leaves(boolean flowering) {
			super(Material.LEAVES, MapColor.FOLIAGE);
			this.flowering = flowering;
			this.setHardness(0.2F);
			this.setLightOpacity(1);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT_MIPPED;
		}

		public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
			return true;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return rand.nextInt(20) == 0 ? Item.getItemFromBlock(this.flowering ? Backport117.FLOWERING_AZALEA : Backport117.AZALEA)
					: rand.nextInt(25) == 0 ? Items.STICK : Items.AIR;
		}

		public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (!world.isRemote && tool.getItem() instanceof ItemShears) spawnAsEntity(world, pos, new ItemStack(this));
			else super.harvestBlock(world, player, pos, state, te, tool);
		}
	}

	/** Rooted dirt: a hoe turns it into dirt and gives hanging roots; bone meal grows roots underneath. */
	public static class RootedDirt extends Block implements IGrowable {
		public RootedDirt() {
			super(Material.GROUND, MapColor.DIRT);
			this.setHardness(0.5F);
			this.setSoundType(SoundType.GROUND);
			this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			ItemStack held = player.getHeldItem(hand);
			if (!(held.getItem() instanceof ItemHoe)) return false;
			world.playSound(player, pos, SoundEvents.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1.0F, 1.0F);
			if (!world.isRemote) {
				world.setBlockState(pos, Blocks.DIRT.getDefaultState(), 11);
				spawnAsEntity(world, pos.offset(facing), new ItemStack(Backport117.HANGING_ROOTS));
				held.damageItem(1, player);
			}
			return true;
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return world.isAirBlock(pos.down());
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			world.setBlockState(pos.down(), Backport117.HANGING_ROOTS.getDefaultState(), 3);
		}
	}

	/** Hanging roots and the spore blossom: they hang from the block above. */
	public static class Hanging extends Plant {
		final boolean blossom;

		public Hanging(boolean blossom) {
			super(Material.PLANTS, blossom ? MapColor.PINK : MapColor.DIRT, SoundType.PLANT);
			this.blossom = blossom;
		}

		boolean canStay(World world, BlockPos pos) {
			BlockPos up = pos.up();
			return world.getBlockState(up).func_193401_d(world, up, EnumFacing.DOWN) == BlockFaceShape.SOLID;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return this.blossom ? new AxisAlignedBB(2 / 16D, 13 / 16D, 2 / 16D, 14 / 16D, 1, 14 / 16D) : new AxisAlignedBB(2 / 16D, 10 / 16D, 2 / 16D, 14 / 16D, 1, 14 / 16D);
		}

		public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (this.blossom || tool.getItem() instanceof ItemShears) super.harvestBlock(world, player, pos, state, te, tool);
		}

		public void randomDisplayTick(IBlockState state, World world, BlockPos pos, EaglercraftRandom rand) {
			if (!this.blossom) return;
			// spores drift down around the blossom
			for (int i = 0; i < 2; i++) {
				world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, pos.getX() + rand.nextDouble() * 10 - 4.5D, pos.getY() - rand.nextDouble() * 8,
						pos.getZ() + rand.nextDouble() * 10 - 4.5D, 0.0D, -0.02D, 0.0D);
			}
		}
	}

	/** Cave vines (head and body): climbable, grow downward, and some carry glowing berries. */
	public static class CaveVines extends Plant implements IGrowable, net.minecraft.backport.core.Climbable {
		public static final PropertyBool BERRIES = PropertyBool.create("berries");
		final boolean head;
		static final AxisAlignedBB BOX = new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, 1, 15 / 16D);

		public CaveVines(boolean head) {
			super(Material.PLANTS, MapColor.GREEN, SoundType.PLANT);
			this.head = head;
			this.setTickRandomly(head);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BERRIES, Boolean.FALSE));
			if (!head) this.setCreativeTab(null);
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BERRIES });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Boolean) s.getValue(BERRIES)).booleanValue() ? 1 : 0;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(BERRIES, Boolean.valueOf((m & 1) != 0));
		}

		public int getLightValue(IBlockState state) {
			return ((Boolean) state.getValue(BERRIES)).booleanValue() ? 14 : 0;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		boolean canStay(World world, BlockPos pos) {
			BlockPos up = pos.up();
			IBlockState s = world.getBlockState(up);
			return s.getBlock() instanceof CaveVines || s.func_193401_d(world, up, EnumFacing.DOWN) == BlockFaceShape.SOLID;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!this.canStay(world, pos)) {
				world.destroyBlock(pos, true);
				return;
			}
			// a head with vines growing below it becomes body; a body with nothing below becomes a head
			boolean below = world.getBlockState(pos.down()).getBlock() instanceof CaveVines;
			if (this.head && below) world.setBlockState(pos, Backport117.CAVE_VINES_PLANT.getDefaultState().withProperty(BERRIES, state.getValue(BERRIES)), 2);
			else if (!this.head && !below) world.setBlockState(pos, Backport117.CAVE_VINES.getDefaultState().withProperty(BERRIES, state.getValue(BERRIES)), 2);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (this.head && rand.nextFloat() < 0.1F && world.isAirBlock(pos.down())) {
				int len = 0;
				while (len < 26 && world.getBlockState(pos.up(len + 1)).getBlock() instanceof CaveVines) len++;
				if (len < 25) {
					world.setBlockState(pos.down(), this.getDefaultState().withProperty(BERRIES, Boolean.valueOf(rand.nextFloat() < 0.11F)), 2);
				}
			}
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			if (!((Boolean) state.getValue(BERRIES)).booleanValue()) return false;
			if (!world.isRemote) {
				spawnAsEntity(world, pos, new ItemStack(Backport117.GLOW_BERRIES));
				world.setBlockState(pos, state.withProperty(BERRIES, Boolean.FALSE), 2);
			}
			world.playSound(player, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 1.0F, 0.8F + world.rand.nextFloat() * 0.4F);
			return true;
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return !((Boolean) state.getValue(BERRIES)).booleanValue();
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			world.setBlockState(pos, state.withProperty(BERRIES, Boolean.TRUE), 2);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ((Boolean) state.getValue(BERRIES)).booleanValue() ? Backport117.GLOW_BERRIES : Items.AIR;
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(Backport117.GLOW_BERRIES);
		}
	}

	public enum Tilt implements IStringSerializable {
		NONE, UNSTABLE, PARTIAL, FULL;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	/** Big dripleaf: a leaf you can stand on, until it tips over under you. */
	public static class BigDripleaf extends Plant implements IGrowable {
		public static final PropertyEnum<Tilt> TILT = PropertyEnum.<Tilt>create("tilt", Tilt.class);
		static final AxisAlignedBB LEAF = new AxisAlignedBB(0, 11 / 16D, 0, 1, 15 / 16D, 1);
		static final AxisAlignedBB PARTIAL = new AxisAlignedBB(0, 11 / 16D, 0, 1, 13 / 16D, 1);

		public BigDripleaf() {
			super(Material.PLANTS, MapColor.GREEN, SoundType.PLANT);
			this.setHardness(0.1F);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(TILT, Tilt.NONE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING, TILT });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(BlockHorizontal.FACING)).getHorizontalIndex() | ((Tilt) s.getValue(TILT)).ordinal() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(m & 3)).withProperty(TILT, Tilt.values()[m >> 2 & 3]);
		}

		public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
		}

		boolean canStay(World world, BlockPos pos) {
			IBlockState s = world.getBlockState(pos.down());
			return s.getBlock() == Backport117.BIG_DRIPLEAF_STEM || s.getBlock() == this || isSoil(s);
		}

		public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
			IBlockState below = world.getBlockState(pos.down());
			if (below.getBlock() == this) // stacking: the one below turns into stem
				world.setBlockState(pos.down(), Backport117.BIG_DRIPLEAF_STEM.getDefaultState().withProperty(BlockHorizontal.FACING, below.getValue(BlockHorizontal.FACING)), 2);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return LEAF;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			Tilt t = (Tilt) state.getValue(TILT);
			return t == Tilt.FULL ? NULL_AABB : t == Tilt.PARTIAL ? PARTIAL : LEAF;
		}

		public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity e) {
			if (!world.isRemote && state.getValue(TILT) == Tilt.NONE && e.posY >= pos.getY() + 11 / 16D && !world.isBlockPowered(pos)) {
				world.setBlockState(pos, state.withProperty(TILT, Tilt.UNSTABLE), 2);
				world.scheduleUpdate(pos, this, 10);
			}
		}

		public void onEntityWalk(World world, BlockPos pos, Entity e) {
			this.onEntityCollidedWithBlock(world, pos, world.getBlockState(pos), e);
		}

		public void updateTick(World world, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
			if (world.isBlockPowered(pos)) {
				world.setBlockState(pos, state.withProperty(TILT, Tilt.NONE), 2);
				return;
			}
			Tilt t = (Tilt) state.getValue(TILT);
			if (t == Tilt.UNSTABLE) {
				world.setBlockState(pos, state.withProperty(TILT, Tilt.PARTIAL), 2);
				world.scheduleUpdate(pos, this, 10);
			} else if (t == Tilt.PARTIAL) {
				world.setBlockState(pos, state.withProperty(TILT, Tilt.FULL), 2);
				world.playSound(null, pos, SoundEvents.BLOCK_GRASS_BREAK, SoundCategory.BLOCKS, 1.0F, 0.8F);
				world.scheduleUpdate(pos, this, 100);
			} else if (t == Tilt.FULL) {
				world.setBlockState(pos, state.withProperty(TILT, Tilt.NONE), 2);
			}
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return world.isAirBlock(pos.up());
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			EnumFacing f = (EnumFacing) state.getValue(BlockHorizontal.FACING);
			world.setBlockState(pos, Backport117.BIG_DRIPLEAF_STEM.getDefaultState().withProperty(BlockHorizontal.FACING, f), 2);
			world.setBlockState(pos.up(), state.withProperty(TILT, Tilt.NONE), 2);
		}

		/** A dripleaf of the given height (stems plus a leaf on top), if there's room. */
		static void place(World world, BlockPos pos, EnumFacing f, int height) {
			for (int i = 0; i < height; i++) if (i > 0 && !world.isAirBlock(pos.up(i))) height = i;
			for (int i = 0; i < height - 1; i++)
				world.setBlockState(pos.up(i), Backport117.BIG_DRIPLEAF_STEM.getDefaultState().withProperty(BlockHorizontal.FACING, f), 2);
			world.setBlockState(pos.up(height - 1), Backport117.BIG_DRIPLEAF.getDefaultState().withProperty(BlockHorizontal.FACING, f), 2);
		}
	}

	/** The stem under a big dripleaf; bone meal grows the dripleaf taller. */
	public static class Stem extends Plant implements IGrowable {
		public Stem() {
			super(Material.PLANTS, MapColor.GREEN, SoundType.PLANT);
			this.setHardness(0.1F);
			this.setCreativeTab(null);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(BlockHorizontal.FACING)).getHorizontalIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(m & 3));
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return new AxisAlignedBB(5 / 16D, 0, 5 / 16D, 11 / 16D, 1, 11 / 16D);
		}

		boolean canStay(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down()), above = world.getBlockState(pos.up());
			return (below.getBlock() == this || isSoil(below)) && (above.getBlock() == this || above.getBlock() == Backport117.BIG_DRIPLEAF);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Item.getItemFromBlock(Backport117.BIG_DRIPLEAF);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(Backport117.BIG_DRIPLEAF);
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			BlockPos p = pos.up();
			while (world.getBlockState(p).getBlock() == this) p = p.up();
			return world.isAirBlock(p.up());
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			BlockPos p = pos.up();
			while (world.getBlockState(p).getBlock() == this) p = p.up();
			IBlockState leaf = world.getBlockState(p);
			if (leaf.getBlock() instanceof BigDripleaf) ((BigDripleaf) leaf.getBlock()).grow(world, rand, p, leaf);
		}
	}

	public enum Half implements IStringSerializable {
		UPPER, LOWER;

		public String getName() {
			return this.name().toLowerCase();
		}
	}

	/** Small dripleaf: two blocks tall; bone meal turns it into a big dripleaf. */
	public static class SmallDripleaf extends Plant implements IGrowable {
		public static final PropertyEnum<Half> HALF = PropertyEnum.<Half>create("half", Half.class);

		public SmallDripleaf() {
			super(Material.PLANTS, MapColor.GREEN, SoundType.PLANT);
			this.setDefaultState(this.blockState.getBaseState().withProperty(BlockHorizontal.FACING, EnumFacing.NORTH).withProperty(HALF, Half.LOWER));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { BlockHorizontal.FACING, HALF });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(BlockHorizontal.FACING)).getHorizontalIndex() | (s.getValue(HALF) == Half.UPPER ? 4 : 0);
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.getHorizontal(m & 3)).withProperty(HALF, (m & 4) != 0 ? Half.UPPER : Half.LOWER);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return new AxisAlignedBB(2 / 16D, 0, 2 / 16D, 14 / 16D, state.getValue(HALF) == Half.UPPER ? 13 / 16D : 1, 14 / 16D);
		}

		boolean canStay(World world, BlockPos pos) {
			IBlockState s = world.getBlockState(pos);
			if (s.getBlock() == this && s.getValue(HALF) == Half.UPPER) return world.getBlockState(pos.down()).getBlock() == this;
			IBlockState below = world.getBlockState(pos.down());
			return below.getBlock() == Blocks.CLAY || below.getBlock() == Backport117.MOSS_BLOCK || isSoil(below);
		}

		public boolean canPlaceBlockAt(World world, BlockPos pos) {
			IBlockState below = world.getBlockState(pos.down());
			return world.isAirBlock(pos) && world.isAirBlock(pos.up()) && (below.getBlock() == Blocks.CLAY || below.getBlock() == Backport117.MOSS_BLOCK || isSoil(below));
		}

		public IBlockState onBlockPlaced(World world, BlockPos pos, EnumFacing facing, float x, float y, float z, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(BlockHorizontal.FACING, placer.getHorizontalFacing().getOpposite());
		}

		public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
			world.setBlockState(pos.up(), state.withProperty(HALF, Half.UPPER), 2);
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			boolean ok = state.getValue(HALF) == Half.UPPER ? world.getBlockState(pos.down()).getBlock() == this
					: world.getBlockState(pos.up()).getBlock() == this && this.canStay(world, pos);
			if (!ok) world.setBlockToAir(pos);
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (!world.isRemote && tool.getItem() instanceof ItemShears) spawnAsEntity(world, pos, new ItemStack(this));
		}

		public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
			return true;
		}

		public boolean canUseBonemeal(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			return true;
		}

		public void grow(World world, EaglercraftRandom rand, BlockPos pos, IBlockState state) {
			BlockPos base = state.getValue(HALF) == Half.UPPER ? pos.down() : pos;
			EnumFacing f = (EnumFacing) state.getValue(BlockHorizontal.FACING);
			world.setBlockToAir(base.up());
			world.setBlockToAir(base);
			BigDripleaf.place(world, base, f, 2 + rand.nextInt(4));
		}
	}

	/**
	 * Glow lichen: grows on any combination of the 6 faces of a block space. 1.12 blocks
	 * have only 16 states, so it is 4 blocks (up/down each on or off) with north/east/south/west.
	 */
	public static class GlowLichen extends Plant {
		public static final PropertyBool NORTH = PropertyBool.create("north"), EAST = PropertyBool.create("east"), SOUTH = PropertyBool.create("south"),
				WEST = PropertyBool.create("west");
		public final boolean up, down;
		/** The 4 blocks of this multiface family (glow lichen, or 1.19 sculk vein), indexed (up ? 1 : 0) | (down ? 2 : 0). */
		public Block[] family = Backport117.GLOW_LICHEN;

		public GlowLichen(boolean up, boolean down) {
			super(Material.VINE, MapColor.GRAY, SoundType.PLANT);
			this.up = up;
			this.down = down;
			this.setHardness(0.2F);
			this.setLightLevel(7 / 15.0F);
			if (up || down) this.setCreativeTab(null);
			this.setDefaultState(this.blockState.getBaseState().withProperty(NORTH, Boolean.FALSE).withProperty(EAST, Boolean.FALSE)
					.withProperty(SOUTH, Boolean.FALSE).withProperty(WEST, Boolean.FALSE));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { NORTH, EAST, SOUTH, WEST });
		}

		public int getMetaFromState(IBlockState s) {
			int m = 0;
			if (((Boolean) s.getValue(NORTH)).booleanValue()) m |= 1;
			if (((Boolean) s.getValue(EAST)).booleanValue()) m |= 2;
			if (((Boolean) s.getValue(SOUTH)).booleanValue()) m |= 4;
			if (((Boolean) s.getValue(WEST)).booleanValue()) m |= 8;
			return m;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(NORTH, Boolean.valueOf((m & 1) != 0)).withProperty(EAST, Boolean.valueOf((m & 2) != 0))
					.withProperty(SOUTH, Boolean.valueOf((m & 4) != 0)).withProperty(WEST, Boolean.valueOf((m & 8) != 0));
		}

		/** Which faces this state covers, as a 6-bit set indexed by EnumFacing.getIndex(). */
		public static int faces(IBlockState s) {
			if (!(s.getBlock() instanceof GlowLichen)) return 0;
			GlowLichen g = (GlowLichen) s.getBlock();
			int f = 0;
			if (g.down) f |= 1 << EnumFacing.DOWN.getIndex();
			if (g.up) f |= 1 << EnumFacing.UP.getIndex();
			if (((Boolean) s.getValue(NORTH)).booleanValue()) f |= 1 << EnumFacing.NORTH.getIndex();
			if (((Boolean) s.getValue(SOUTH)).booleanValue()) f |= 1 << EnumFacing.SOUTH.getIndex();
			if (((Boolean) s.getValue(WEST)).booleanValue()) f |= 1 << EnumFacing.WEST.getIndex();
			if (((Boolean) s.getValue(EAST)).booleanValue()) f |= 1 << EnumFacing.EAST.getIndex();
			return f;
		}

		/** The glow lichen state for a set of faces (0 = air). */
		public static IBlockState state(int f) {
			return state(Backport117.GLOW_LICHEN, f);
		}

		/** The state of a multiface family for a set of faces (0 = air). */
		public static IBlockState state(Block[] family, int f) {
			if (f == 0) return Blocks.AIR.getDefaultState();
			boolean u = (f & 1 << EnumFacing.UP.getIndex()) != 0, d = (f & 1 << EnumFacing.DOWN.getIndex()) != 0;
			Block b = family[(u ? 1 : 0) | (d ? 2 : 0)];
			return b.getDefaultState().withProperty(NORTH, Boolean.valueOf((f & 1 << EnumFacing.NORTH.getIndex()) != 0))
					.withProperty(EAST, Boolean.valueOf((f & 1 << EnumFacing.EAST.getIndex()) != 0))
					.withProperty(SOUTH, Boolean.valueOf((f & 1 << EnumFacing.SOUTH.getIndex()) != 0))
					.withProperty(WEST, Boolean.valueOf((f & 1 << EnumFacing.WEST.getIndex()) != 0));
		}

		static boolean canAttach(IBlockAccess world, BlockPos pos, EnumFacing face) {
			BlockPos p = pos.offset(face);
			return world.getBlockState(p).func_193401_d(world, p, face.getOpposite()) == BlockFaceShape.SOLID;
		}

		boolean canStay(World world, BlockPos pos) {
			return true;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			int f = faces(state), keep = 0;
			for (EnumFacing e : EnumFacing.values()) if ((f & 1 << e.getIndex()) != 0 && canAttach(world, pos, e)) keep |= 1 << e.getIndex();
			if (keep != f) world.setBlockState(pos, state(this.family, keep), 3);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			int f = faces(state);
			double t = 1 / 16D;
			double x0 = 1, y0 = 1, z0 = 1, x1 = 0, y1 = 0, z1 = 0;
			for (EnumFacing e : EnumFacing.values()) {
				if ((f & 1 << e.getIndex()) == 0) continue;
				AxisAlignedBB b = e == EnumFacing.DOWN ? new AxisAlignedBB(0, 0, 0, 1, t, 1) : e == EnumFacing.UP ? new AxisAlignedBB(0, 1 - t, 0, 1, 1, 1)
						: e == EnumFacing.NORTH ? new AxisAlignedBB(0, 0, 0, 1, 1, t) : e == EnumFacing.SOUTH ? new AxisAlignedBB(0, 0, 1 - t, 1, 1, 1)
								: e == EnumFacing.WEST ? new AxisAlignedBB(0, 0, 0, t, 1, 1) : new AxisAlignedBB(1 - t, 0, 0, 1, 1, 1);
				x0 = Math.min(x0, b.minX);
				y0 = Math.min(y0, b.minY);
				z0 = Math.min(z0, b.minZ);
				x1 = Math.max(x1, b.maxX);
				y1 = Math.max(y1, b.maxY);
				z1 = Math.max(z1, b.maxZ);
			}
			return f == 0 ? FULL_BLOCK_AABB : new AxisAlignedBB(x0, y0, z0, x1, y1, z1);
		}

		public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
			return true;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return Items.AIR;
		}

		public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (!world.isRemote && tool.getItem() instanceof ItemShears)
				spawnAsEntity(world, pos, new ItemStack(this.family[0], Integer.bitCount(faces(state))));
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(this.family[0]);
		}
	}

	/** Places glow lichen on the face you click, adding to lichen already in that space. */
	public static class LichenItem extends net.minecraft.item.ItemBlock {
		public LichenItem(Block b) {
			super(b);
		}

		public net.minecraft.util.EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing, float x,
				float y, float z) {
			ItemStack stack = player.getHeldItem(hand);
			BlockPos target = pos.offset(facing);
			EnumFacing face = facing.getOpposite();
			IBlockState s = world.getBlockState(target);
			if (!(s.getBlock() instanceof GlowLichen && ((GlowLichen) s.getBlock()).family == ((GlowLichen) this.block).family) && !s.getBlock().isReplaceable(world, target))
				return net.minecraft.util.EnumActionResult.FAIL;
			if (!GlowLichen.canAttach(world, target, face)) return net.minecraft.util.EnumActionResult.FAIL;
			int f = s.getBlock() instanceof GlowLichen && ((GlowLichen) s.getBlock()).family == ((GlowLichen) this.block).family ? GlowLichen.faces(s) : 0;
			if ((f & 1 << face.getIndex()) != 0) return net.minecraft.util.EnumActionResult.FAIL;
			if (!world.isRemote) {
				world.setBlockState(target, GlowLichen.state(((GlowLichen) this.block).family, f | 1 << face.getIndex()), 11);
				if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
			}
			world.playSound(player, target, SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS, 1.0F, 0.8F);
			return net.minecraft.util.EnumActionResult.SUCCESS;
		}
	}
}
