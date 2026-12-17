package net.minecraft.backport.v1_21_11;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** 1.21.6 Chase the Skies: harnesses (16 colours) and the dried ghast block. */
public final class SkyItems {

	private SkyItems() {
	}

	public static final Item[] HARNESS = new Item[16];
	public static Block DRIED_GHAST;

	/** The harness colour (dye metadata) of a stack, or -1. */
	public static int harnessColor(ItemStack s) {
		for (int i = 0; i < 16; i++) if (HARNESS[i] != null && s.getItem() == HARNESS[i]) return i;
		return -1;
	}

	public static String colorName(int meta) {
		return EnumDyeColor.byMetadata(meta).getName().replace("silver", "light_gray");
	}

	/**
	 * Dried ghast: a shrivelled ghast. Next to water it slowly rehydrates (three stages, about
	 * 20 minutes in all) and then hatches into a ghastling.
	 */
	public static class DriedGhast extends Block {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		public static final PropertyInteger HYDRATION = PropertyInteger.create("hydration", 0, 3);
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.1875D, 0, 0.1875D, 0.8125D, 0.625D, 0.8125D);

		public DriedGhast() {
			super(Material.CLAY, MapColor.GRAY);
			this.setHardness(0.0F);
			this.setSoundType(SoundType.GROUND);
			this.setTickRandomly(true);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(HYDRATION, Integer.valueOf(0)));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING, HYDRATION });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getHorizontalIndex() | ((Integer) s.getValue(HYDRATION)).intValue() << 2;
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(m & 3)).withProperty(HYDRATION, Integer.valueOf(m >> 2 & 3));
		}

		public IBlockState onBlockPlaced(World w, BlockPos p, EnumFacing f, float hx, float hy, float hz, int meta, EntityLivingBase placer) {
			return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
		}

		public boolean isOpaqueCube(IBlockState s) {
			return false;
		}

		public boolean isFullCube(IBlockState s) {
			return false;
		}

		public AxisAlignedBB getBoundingBox(IBlockState s, IBlockAccess w, BlockPos p) {
			return BOX;
		}

		static boolean wet(World w, BlockPos p) {
			for (EnumFacing f : EnumFacing.values()) if (w.getBlockState(p.offset(f)).getMaterial() == Material.WATER) return true;
			return w.isRainingAt(p.up());
		}

		public void updateTick(World w, BlockPos p, IBlockState s, EaglercraftRandom r) {
			if (!wet(w, p) || r.nextInt(3) != 0) return;
			int h = ((Integer) s.getValue(HYDRATION)).intValue();
			if (h < 3) {
				w.setBlockState(p, s.withProperty(HYDRATION, Integer.valueOf(h + 1)), 3);
				w.playSound(null, p, BPSounds.get("block.dried_ghast.transition"), SoundCategory.BLOCKS, 1.0F, 1.0F);
				return;
			}
			w.setBlockToAir(p);
			EntityHappyGhast g = new EntityHappyGhast(w);
			g.setBaby(true);
			g.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, ((EnumFacing) s.getValue(FACING)).getHorizontalAngle(), 0);
			w.spawnEntityInWorld(g);
			w.playSound(null, p, BPSounds.get("entity.ghastling.spawn"), SoundCategory.BLOCKS, 1.0F, 1.0F);
		}

		public void randomDisplayTick(IBlockState s, World w, BlockPos p, EaglercraftRandom r) {
			if (wet(w, p) && r.nextInt(4) == 0)
				w.spawnParticle(net.minecraft.util.EnumParticleTypes.WATER_SPLASH, p.getX() + r.nextDouble(), p.getY() + 0.6D, p.getZ() + r.nextDouble(), 0, 0, 0);
		}
	}
}
