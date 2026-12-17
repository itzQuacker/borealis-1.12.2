package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.21.5 Spring to Life: warm and cold cows, pigs and chickens (and blue / brown eggs),
 * leaf litter, bushes, firefly bushes, wildflowers, cactus flowers and dry grass.
 */
public final class Spring {

	private Spring() {
	}

	public static final int TEMPERATE = 0, WARM = 1, COLD = 2;
	public static final String[] NAMES = { "temperate", "warm", "cold" };

	/** The farm animal variant for a spot: warm in hot biomes, cold in snowy and chilly ones. */
	public static int variantAt(World w, BlockPos p) {
		Biome b = w.getBiome(p);
		if (w.provider.getDimensionType() == net.minecraft.world.DimensionType.NETHER) return WARM;
		if (w.provider.getDimensionType() == net.minecraft.world.DimensionType.THE_END) return COLD;
		float t = b.getFloatTemperature(p);
		if (t >= 0.95F) return WARM;
		if (t <= 0.25F || b.isSnowyBiome()) return COLD;
		return TEMPERATE;
	}

	public static Item eggFor(int variant) {
		return variant == WARM && Backport121.BROWN_EGG != null ? Backport121.BROWN_EGG : variant == COLD && Backport121.BLUE_EGG != null ? Backport121.BLUE_EGG : Items.EGG;
	}

	/** Blue (cold) and brown (warm) eggs: thrown, they hatch chickens of that variant. */
	public static class ColoredEgg extends ItemEgg {
		final int variant;

		public ColoredEgg(int variant) {
			this.variant = variant;
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			ItemStack s = player.getHeldItem(hand);
			if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_EGG_THROW, SoundCategory.PLAYERS, 0.5F, 0.4F / (itemRand.nextFloat() * 0.4F + 0.8F));
			if (!world.isRemote) {
				EntityEgg egg = new EntityEgg(world, player);
				egg.bpVariant = this.variant;
				egg.setHeadingFromThrower(player, player.rotationPitch, player.rotationYaw, 0.0F, 1.5F, 1.0F);
				world.spawnEntityInWorld(egg);
			}
			player.addStat(StatList.getObjectUseStats(this));
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
		}
	}

	// ------------------------------------------------------------------ plants

	/** Leaf litter / wildflowers: up to four pieces on one block (like pink petals). */
	public static class Litter extends net.minecraft.backport.v1_20.Blocks120.PinkPetals {
		final boolean leaves;

		public Litter(boolean leaves) {
			this.leaves = leaves;
			if (leaves) this.setSoundType(SoundType.PLANT);
		}

		protected boolean canSustainBush(IBlockState s) {
			Block b = s.getBlock();
			return super.canSustainBush(s) || b == Blocks.MYCELIUM || b == Blocks.STONE || b == Blocks.GRAVEL || b == Blocks.SAND
					|| b == Backport121.PALE_MOSS_BLOCK || b == net.minecraft.backport.v1_17.Backport117.MOSS_BLOCK;
		}
	}

	/** Bush / firefly bush / dry grass: a plant on grass, dirt (and sand for dry grass). */
	public static class Plant extends BlockBush implements IGrowable {
		final int kind; // 0 bush, 1 firefly bush, 2 short dry grass, 3 tall dry grass
		static final AxisAlignedBB SHORT = new AxisAlignedBB(0.125D, 0, 0.125D, 0.875D, 0.625D, 0.875D);

		public Plant(int kind) {
			super(Material.VINE);
			this.kind = kind;
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			if (kind == 1) this.setLightLevel(2 / 15.0F);
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return kind == 2 ? SHORT : FULL_BLOCK_AABB;
		}

		protected boolean canSustainBush(IBlockState s) {
			Block b = s.getBlock();
			return super.canSustainBush(s) || (kind >= 2 && (b == Blocks.SAND || b == Blocks.HARDENED_CLAY || b == Blocks.STAINED_HARDENED_CLAY || b == Blocks.RED_SANDSTONE));
		}

		public boolean isReplaceable(IBlockAccess w, BlockPos p) {
			return kind >= 2;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public Item getItemDropped(IBlockState s, EaglercraftRandom r, int f) {
			return kind >= 2 ? null : Item.getItemFromBlock(this);
		}

		public void harvestBlock(World w, EntityPlayer p, BlockPos pos, IBlockState s, net.minecraft.tileentity.TileEntity te, ItemStack tool) {
			if (kind >= 2 && !w.isRemote && tool.getItem() == Items.SHEARS) spawnAsEntity(w, pos, new ItemStack(this));
			else super.harvestBlock(w, p, pos, s, te, tool);
		}

		/** Fireflies glow around firefly bushes at night; dry grass rustles in the desert. */
		public void randomDisplayTick(IBlockState s, World w, BlockPos p, EaglercraftRandom r) {
			if (kind == 1 && (!w.isDaytime() || w.getLight(p) < 9) && r.nextInt(3) == 0)
				w.spawnParticle(EnumParticleTypes.END_ROD, p.getX() + r.nextDouble() * 2 - 0.5D, p.getY() + 0.5D + r.nextDouble() * 1.5D,
						p.getZ() + r.nextDouble() * 2 - 0.5D, 0, 0.005D, 0);
			if (kind >= 2 && r.nextInt(150) == 0) w.playSound(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, BPSounds.get("block.dry_grass.ambient"), SoundCategory.AMBIENT, 0.2F, 1.0F, false);
		}

		public boolean canGrow(World w, BlockPos p, IBlockState s, boolean client) {
			return kind != 3;
		}

		public boolean canUseBonemeal(World w, EaglercraftRandom r, BlockPos p, IBlockState s) {
			return true;
		}

		public void grow(World w, EaglercraftRandom r, BlockPos p, IBlockState s) {
			if (kind == 2) w.setBlockState(p, Backport121.TALL_DRY_GRASS.getDefaultState(), 3);
			else for (int i = 0; i < 6; i++) { // bushes spread to a nearby spot
				BlockPos q = p.add(r.nextInt(3) - 1, 0, r.nextInt(3) - 1);
				if (w.isAirBlock(q) && this.canBlockStay(w, q, this.getDefaultState())) {
					w.setBlockState(q, this.getDefaultState(), 3);
					return;
				}
			}
		}
	}

	/** Cactus flower: sits on top of a cactus (grows there now and then); bees love it. */
	public static class CactusFlower extends BlockBush {
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.0625D, 0, 0.0625D, 0.9375D, 0.75D, 0.9375D);

		public CactusFlower() {
			super(Material.PLANTS);
			this.setSoundType(SoundType.PLANT);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		protected boolean canSustainBush(IBlockState s) {
			return s.getBlock() == Blocks.CACTUS || s.getBlock() == Blocks.FARMLAND || s.isFullCube();
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return BOX;
		}
	}

	/** Cactus random tick: a full-height cactus sometimes grows a flower on top instead. */
	public static boolean cactusFlower(World w, BlockPos top, EaglercraftRandom r) {
		if (Backport121.CACTUS_FLOWER == null || r.nextInt(10) != 0 || !w.isAirBlock(top.up())) return false;
		w.setBlockState(top.up(), Backport121.CACTUS_FLOWER.getDefaultState(), 3);
		return true;
	}

	// ------------------------------------------------------------------ world generation (new chunks)

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		if (Backport121.LEAF_LITTER == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return;
		BlockPos o = corner.add(8, 0, 8);
		int id = Biome.getIdForBiome(biome);
		boolean forest = biome instanceof net.minecraft.world.biome.BiomeForest;
		boolean dryland = biome instanceof net.minecraft.world.biome.BiomeDesert || biome instanceof net.minecraft.world.biome.BiomeMesa;
		boolean plains = biome instanceof net.minecraft.world.biome.BiomePlains || biome instanceof net.minecraft.world.biome.BiomeSavanna;
		if (forest) {
			// leaf litter under the trees (most in dark and birch forests), wildflowers in birch forests and meadows
			int n = id == 29 || id == 157 || id == 27 || id == 28 ? 10 : 4;
			for (int i = 0; i < n; i++) place(world, rand, o, Backport121.LEAF_LITTER, true);
			if (id == 27 || id == 28 || id == 155 || id == 156) for (int i = 0; i < 6; i++) place(world, rand, o, Backport121.WILDFLOWERS, true);
			for (int i = 0; i < 2; i++) place(world, rand, o, Backport121.BUSH, false);
		}
		if (plains || biome instanceof net.minecraft.world.biome.BiomeHills) {
			if (rand.nextInt(3) == 0) for (int i = 0; i < 4; i++) place(world, rand, o, Backport121.WILDFLOWERS, true);
			if (rand.nextInt(2) == 0) place(world, rand, o, Backport121.BUSH, false);
		}
		if (biome instanceof net.minecraft.world.biome.BiomeSwamp || biome instanceof net.minecraft.world.biome.BiomeRiver) {
			if (rand.nextInt(2) == 0) place(world, rand, o, Backport121.FIREFLY_BUSH, false);
		}
		if (dryland) {
			for (int i = 0; i < 5; i++) place(world, rand, o, rand.nextInt(4) == 0 ? Backport121.TALL_DRY_GRASS : Backport121.SHORT_DRY_GRASS, false);
			for (int i = 0; i < 6; i++) { // flowers on some cacti
				BlockPos p = world.getHeight(o.add(rand.nextInt(16), 0, rand.nextInt(16)));
				if (world.getBlockState(p.down()).getBlock() == Blocks.CACTUS && rand.nextInt(4) == 0) world.setBlockState(p, Backport121.CACTUS_FLOWER.getDefaultState(), 2);
			}
		}
	}

	static void place(World world, EaglercraftRandom rand, BlockPos o, Block b, boolean pieces) {
		BlockPos p = world.getHeight(o.add(rand.nextInt(16), 0, rand.nextInt(16)));
		if (!world.isAirBlock(p) || !((BlockBush) b).canBlockStay(world, p, b.getDefaultState())) return;
		IBlockState s = b.getDefaultState();
		if (pieces) s = s.withProperty(net.minecraft.backport.v1_20.Blocks120.PinkPetals.FACING, net.minecraft.util.EnumFacing.getHorizontal(rand.nextInt(4)))
				.withProperty(net.minecraft.backport.v1_20.Blocks120.PinkPetals.AMOUNT, Integer.valueOf(1 + rand.nextInt(4)));
		world.setBlockState(p, s, 2);
	}

	public static boolean isLiving(EntityLivingBase e) {
		return e != null;
	}
}
