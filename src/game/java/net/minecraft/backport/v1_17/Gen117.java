package net.minecraft.backport.v1_17;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockStone;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenMinable;

/**
 * 1.17/1.18 underground for 1.12's 0-255 worlds (new chunks only):
 *  - deepslate below y 8, blending into stone up to y 16, with its own ores;
 *  - copper ore, tuff blobs, amethyst geodes;
 *  - dripstone and lush cave patches, glow lichen on cave walls;
 *  - powder snow pockets in snowy places.
 */
public final class Gen117 {

	private Gen117() {
	}

	/** The deepslate version of an ore (not of plain stone), or null. */
	public static IBlockState deepslateOre(IBlockState s) {
		if (s.getBlock() == Blocks.STONE || Backport117.DEEPSLATE == null) return null;
		return deepslateFor(s, null);
	}

	static IBlockState deepslateFor(IBlockState s, EaglercraftRandom rand) {
		Block b = s.getBlock();
		if (b == Blocks.STONE && s.getValue(BlockStone.VARIANT) == BlockStone.EnumType.STONE) return Backport117.DEEPSLATE.getDefaultState();
		Block[] o = Backport117.DEEPSLATE_ORES;
		if (b == Blocks.COAL_ORE) return o[0].getDefaultState();
		if (b == Blocks.IRON_ORE) return o[1].getDefaultState();
		if (b == Backport117.COPPER_ORE) return o[2].getDefaultState();
		if (b == Blocks.GOLD_ORE) return o[3].getDefaultState();
		if (b == Blocks.REDSTONE_ORE || b == Blocks.LIT_REDSTONE_ORE) return o[4].getDefaultState();
		if (b == Blocks.EMERALD_ORE) return o[5].getDefaultState();
		if (b == Blocks.LAPIS_ORE) return o[6].getDefaultState();
		if (b == Blocks.DIAMOND_ORE) return o[7].getDefaultState();
		return null;
	}

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		if (Backport117.DEEPSLATE == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return;
		if (world.getWorldType() == net.minecraft.world.WorldType.FLAT) return; // superflat stays as designed
		BlockPos o = corner.add(8, 0, 8);
		// copper ore (1.18: most common around y 48) and tuff in the deep layer
		WorldGenMinable copper = new WorldGenMinable(Backport117.COPPER_ORE.getDefaultState(), 10, BlockMatcher.forBlock(Blocks.STONE));
		for (int i = 0; i < 6; i++) copper.generate(world, rand, corner.add(rand.nextInt(16), rand.nextInt(48) + rand.nextInt(48), rand.nextInt(16))); // the vein generator adds 8 itself
		WorldGenMinable tuff = new WorldGenMinable(Backport117.TUFF.getDefaultState(), 33, BlockMatcher.forBlock(Blocks.STONE));
		for (int i = 0; i < 2; i++) tuff.generate(world, rand, corner.add(rand.nextInt(16), 1 + rand.nextInt(16), rand.nextInt(16)));
		// deepslate layer
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 1; y < 16; y++) {
					if (y >= 8 && rand.nextInt(8) < y - 7) continue;
					BlockPos p = o.add(x, y, z);
					IBlockState d = deepslateFor(world.getBlockState(p), rand);
					if (d != null) world.setBlockState(p, d, 2);
				}
			}
		}
		if (rand.nextInt(24) == 0) geode(world, rand, o.add(rand.nextInt(16), 6 + rand.nextInt(24), rand.nextInt(16)));
		if (rand.nextInt(2) == 0) dripstone(world, rand, o);
		if (rand.nextInt(4) == 0) lush(world, rand, o);
		for (int i = 0; i < 40; i++) lichen(world, rand, o.add(rand.nextInt(16), 8 + rand.nextInt(50), rand.nextInt(16)));
		if (biome.isSnowyBiome() && rand.nextInt(10) == 0) powderSnow(world, rand, o);
	}

	/** An amethyst geode: smooth basalt shell, calcite, then amethyst (some budding) around a hollow with crystals. */
	static void geode(World world, EaglercraftRandom rand, BlockPos c) {
		int r = 4 + rand.nextInt(2);
		for (int dx = -r - 2; dx <= r + 2; dx++) {
			for (int dy = -r - 2; dy <= r + 2; dy++) {
				for (int dz = -r - 2; dz <= r + 2; dz++) {
					BlockPos p = c.add(dx, dy, dz);
					if (p.getY() < 2) continue;
					double d = Math.sqrt(dx * dx + dy * dy * 1.1D + dz * dz) + rand.nextDouble() * 0.4D;
					if (d > r + 2.2D) continue;
					Material m = world.getBlockState(p).getMaterial();
					if (m == Material.WATER || m == Material.LAVA) return; // don't cut into seas or lava lakes
					IBlockState s;
					if (d > r + 1.2D) s = Backport117.SMOOTH_BASALT.getDefaultState();
					else if (d > r + 0.2D) s = Backport117.CALCITE.getDefaultState();
					else if (d > r - 0.8D) s = (rand.nextFloat() < 0.083F ? Backport117.BUDDING_AMETHYST : Backport117.AMETHYST_BLOCK).getDefaultState();
					else s = Blocks.AIR.getDefaultState();
					world.setBlockState(p, s, 2);
				}
			}
		}
		// crystals on the inside of budding blocks
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					BlockPos p = c.add(dx, dy, dz);
					if (world.getBlockState(p).getBlock() != Backport117.BUDDING_AMETHYST) continue;
					for (EnumFacing f : EnumFacing.values()) {
						if (rand.nextInt(3) == 0 && world.isAirBlock(p.offset(f)))
							world.setBlockState(p.offset(f), Backport117.AMETHYST_BUDS[rand.nextInt(4)].getDefaultState().withProperty(BlockDirectional.FACING, f), 2);
					}
				}
			}
		}
	}

	/** Finds a cave floor (solid below, air at p) near a random spot, or null. */
	static BlockPos caveFloor(World world, EaglercraftRandom rand, BlockPos o, int minY, int maxY) {
		for (int t = 0; t < 48; t++) {
			BlockPos p = o.add(rand.nextInt(16), minY + rand.nextInt(maxY - minY), rand.nextInt(16));
			if (!world.isAirBlock(p) || world.canSeeSky(p)) continue;
			for (int k = 0; k < 8 && world.isAirBlock(p.down()); k++) p = p.down();
			if (world.getBlockState(p.down()).getMaterial() == Material.ROCK && world.isAirBlock(p)) return p;
		}
		return null;
	}

	static boolean stoneLike(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.STONE || b == Blocks.DIRT || b == Blocks.GRAVEL || b == Backport117.DEEPSLATE || b == Backport117.TUFF;
	}

	/** Dripstone cave patch: dripstone blocks on floor and ceiling with stalactites and stalagmites. */
	static void dripstone(World world, EaglercraftRandom rand, BlockPos o) {
		BlockPos c = caveFloor(world, rand, o, 10, 55);
		if (c == null) return;
		for (int i = 0; i < 40; i++) {
			BlockPos p = c.add(rand.nextInt(13) - 6, rand.nextInt(7) - 3, rand.nextInt(13) - 6);
			if (!world.isAirBlock(p)) continue;
			if (stoneLike(world.getBlockState(p.down()))) {
				world.setBlockState(p.down(), Backport117.DRIPSTONE_BLOCK.getDefaultState(), 2);
				column(world, p, EnumFacing.UP, 1 + rand.nextInt(3));
			} else if (stoneLike(world.getBlockState(p.up()))) {
				world.setBlockState(p.up(), Backport117.DRIPSTONE_BLOCK.getDefaultState(), 2);
				column(world, p, EnumFacing.DOWN, 1 + rand.nextInt(4));
			}
		}
	}

	static void column(World world, BlockPos start, EnumFacing dir, int len) {
		Dripstone d = Backport117.POINTED_DRIPSTONE;
		Dripstone.Dir v = dir == EnumFacing.UP ? Dripstone.Dir.UP : Dripstone.Dir.DOWN;
		int n = 0;
		while (n < len && world.isAirBlock(start.offset(dir, n)) && world.isAirBlock(start.offset(dir, n + 1))) n++;
		for (int i = 0; i < n; i++) {
			Dripstone.Thickness t = i == n - 1 ? Dripstone.Thickness.TIP : i == n - 2 ? Dripstone.Thickness.FRUSTUM : i == 0 ? Dripstone.Thickness.BASE : Dripstone.Thickness.MIDDLE;
			world.setBlockState(start.offset(dir, i), d.getDefaultState().withProperty(Dripstone.VERTICAL, v).withProperty(Dripstone.THICKNESS, t), 2);
		}
	}

	/** Lush cave patch: moss floor with azaleas, dripleaves and moss carpet; vines with glow berries, spore blossoms and roots above. */
	static void lush(World world, EaglercraftRandom rand, BlockPos o) {
		BlockPos c = caveFloor(world, rand, o, 12, 55);
		if (c == null) return;
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				if (dx * dx + dz * dz > 36 || rand.nextInt(6) == 0) continue;
				for (int dy = 3; dy >= -3; dy--) {
					BlockPos p = c.add(dx, dy, dz);
					if (!world.isAirBlock(p) || !stoneLike(world.getBlockState(p.down()))) continue;
					world.setBlockState(p.down(), (rand.nextInt(12) == 0 ? Blocks.CLAY : Backport117.MOSS_BLOCK).getDefaultState(), 2);
					float r = rand.nextFloat();
					if (r < 0.05F) world.setBlockState(p, Backport117.AZALEA.getDefaultState(), 2);
					else if (r < 0.08F) world.setBlockState(p, Backport117.FLOWERING_AZALEA.getDefaultState(), 2);
					else if (r < 0.14F) Lush.BigDripleaf.place(world, p, EnumFacing.HORIZONTALS[rand.nextInt(4)], 1 + rand.nextInt(3));
					else if (r < 0.40F) world.setBlockState(p, Backport117.MOSS_CARPET.getDefaultState(), 2);
					else if (r < 0.55F) world.setBlockState(p, Blocks.TALLGRASS.getStateFromMeta(1), 2);
					break;
				}
				// ceiling
				for (int dy = 1; dy <= 10; dy++) {
					BlockPos p = c.add(dx, dy, dz);
					if (world.isAirBlock(p)) continue;
					if (!stoneLike(world.getBlockState(p))) break;
					BlockPos h = p.down();
					float r = rand.nextFloat();
					if (r < 0.12F) {
						int len = 1 + rand.nextInt(6);
						for (int k = 0; k < len && world.isAirBlock(h.down(k)); k++) {
							boolean last = k == len - 1 || !world.isAirBlock(h.down(k + 1));
							world.setBlockState(h.down(k), (last ? Backport117.CAVE_VINES : Backport117.CAVE_VINES_PLANT).getDefaultState()
									.withProperty(Lush.CaveVines.BERRIES, Boolean.valueOf(rand.nextFloat() < 0.11F)), 2);
							if (last) break;
						}
					} else if (r < 0.14F) world.setBlockState(h, Backport117.SPORE_BLOSSOM.getDefaultState(), 2);
					else if (r < 0.2F) world.setBlockState(h, Backport117.HANGING_ROOTS.getDefaultState(), 2);
					else if (r < 0.5F) world.setBlockState(p, Backport117.MOSS_BLOCK.getDefaultState(), 2);
					break;
				}
			}
		}
	}

	/** Glow lichen on a cave wall next to the spot, if there is one. */
	static void lichen(World world, EaglercraftRandom rand, BlockPos p) {
		if (!world.isAirBlock(p) || world.canSeeSky(p)) return;
		int faces = 0;
		for (EnumFacing f : EnumFacing.values()) {
			if (stoneLike(world.getBlockState(p.offset(f))) && rand.nextInt(3) == 0) faces |= 1 << f.getIndex();
		}
		if (faces != 0) world.setBlockState(p, Lush.GlowLichen.state(faces), 2);
	}

	/** Powder snow pockets hidden in snowy ground. */
	static void powderSnow(World world, EaglercraftRandom rand, BlockPos o) {
		BlockPos c = world.getTopSolidOrLiquidBlock(o.add(rand.nextInt(16), 0, rand.nextInt(16)));
		for (int i = 0; i < 12; i++) {
			BlockPos p = world.getTopSolidOrLiquidBlock(c.add(rand.nextInt(5) - 2, 0, rand.nextInt(5) - 2)).down();
			Block b = world.getBlockState(p).getBlock();
			if (b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.SNOW) {
				world.setBlockState(p, Backport117.POWDER_SNOW.getDefaultState(), 2);
				if (world.getBlockState(p.up()).getBlock() == Blocks.SNOW_LAYER) world.setBlockToAir(p.up());
			}
		}
	}

}

