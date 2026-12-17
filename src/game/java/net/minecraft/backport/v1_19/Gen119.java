package net.minecraft.backport.v1_19;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.core.BlockBPSlab;
import net.minecraft.backport.v1_16.Backport116;
import net.minecraft.backport.v1_17.Backport117;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.19 generation for 1.12's 0-255 worlds (new chunks only):
 *  - mangrove swamps: about half of all swamp land gets mud and mangrove trees with arching roots;
 *  - the deep dark: some regions get sculk over their cave floors (with sensors, shriekers and catalysts) between y 5 and 40;
 *  - ancient cities: a huge dark cavern at the bottom of some deep dark regions with a reinforced deepslate
 *    portal, deepslate huts with loot, soul lanterns and sculk everywhere.
 * Everything is worked out from the world seed, so a structure larger than a chunk is painted one chunk at a time.
 */
public final class Gen119 {

	private Gen119() {
	}

	static final int CELL = 192;

	static long hash(long seed, long a, long b, long c) {
		long h = seed ^ 0x9E3779B97F4A7C15L;
		h = (h ^ a * 0xBF58476D1CE4E5B9L) * 0x94D049BB133111EBL;
		h = (h ^ b * 0xC2B2AE3D27D4EB4FL) * 0x165667B19E3779F9L;
		h = (h ^ c * 0x27D4EB2F165667C5L) * 0x9E3779B97F4A7C15L;
		return h ^ (h >>> 31);
	}

	static int floorDiv(int a, int b) {
		return a >= 0 ? a / b : -((-a + b - 1) / b);
	}

	static int rnd(long seed, int x, int y, int z, int n) {
		return (int) ((hash(seed, x, y, z) >>> 1) % n);
	}

	// ------------------------------------------------------------------ mangrove swamps
	/** Swamps are split into 128-block patches; about half of them are mangrove swamps. */
	public static boolean isMangroveSwamp(World world, BlockPos pos) {
		Biome b = world.getBiome(pos);
		if (b == net.minecraft.world.biome.BiomeModern.MANGROVE_SWAMP) return true;
		if (!(b instanceof net.minecraft.world.biome.BiomeSwamp) || net.minecraft.world.biome.BiomeModern.isModern(world)) return false;
		return rnd(world.getSeed(), pos.getX() >> 7, 7, pos.getZ() >> 7, 2) == 0;
	}

	static boolean soil(IBlockState s) {
		Block b = s.getBlock();
		return b == Blocks.GRASS || b == Blocks.DIRT || b == Blocks.CLAY || b == Blocks.SAND || b == Blocks.GRAVEL || b == Backport119.MUD;
	}

	static void mangroveSwamp(World world, EaglercraftRandom rand, BlockPos o) {
		int sea = world.getSeaLevel();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				BlockPos top = world.getTopSolidOrLiquidBlock(o.add(x, 0, z));
				// the floor: first non-water block going down
				BlockPos p = top.down();
				while (p.getY() > sea - 8 && world.getBlockState(p).getMaterial() == Material.WATER) p = p.down();
				if (p.getY() > sea + 2) continue; // only the low, wet ground
				for (int d = 0; d < 3; d++) {
					BlockPos q = p.down(d);
					if (soil(world.getBlockState(q)) && (d == 0 || rand.nextInt(2) == 0)) world.setBlockState(q, Backport119.MUD.getDefaultState(), 2);
				}
			}
		}
		int trees = 2 + rand.nextInt(4);
		for (int i = 0; i < trees; i++) {
			BlockPos top = world.getTopSolidOrLiquidBlock(o.add(2 + rand.nextInt(12), 0, 2 + rand.nextInt(12)));
			BlockPos p = top;
			while (p.getY() > sea - 4 && world.getBlockState(p.down()).getMaterial() == Material.WATER) p = p.down();
			if (top.getY() - p.getY() > 3 || !soil(world.getBlockState(p.down()))) continue;
			mangroveTree(world, rand, p);
		}
	}

	static boolean canReplace(World world, BlockPos p) {
		IBlockState s = world.getBlockState(p);
		Material m = s.getMaterial();
		return m == Material.AIR || m == Material.WATER || m == Material.LEAVES || m == Material.PLANTS || m == Material.VINE || s.getBlock().isReplaceable(world, p);
	}

	/** A mangrove: a trunk lifted on arching roots that reach down into the mud or water, and a wide canopy with vines. */
	public static void mangroveTree(World world, EaglercraftRandom rand, BlockPos base) {
		WoodSetRef w = WoodSetRef.MANGROVE;
		if (w.log == null) return;
		int raise = 1 + rand.nextInt(3), h = 4 + rand.nextInt(4);
		BlockPos trunk0 = base.up(raise);
		for (int y = 0; y < h; y++) if (canReplace(world, trunk0.up(y)) || world.getBlockState(trunk0.up(y)).getBlock() == Backport119.MANGROVE_PROPAGULE)
			world.setBlockState(trunk0.up(y), w.log.getDefaultState(), 2);
		// a column of roots under the trunk, and roots arching out
		for (int y = 0; y < raise; y++) placeRoot(world, base.up(y));
		int roots = 3 + rand.nextInt(4);
		for (int r = 0; r < roots; r++) {
			EnumFacing f = EnumFacing.HORIZONTALS[rand.nextInt(4)];
			EnumFacing side = rand.nextBoolean() ? f.rotateY() : null;
			BlockPos p = trunk0.up(rand.nextInt(2));
			for (int step = 0; step < 10; step++) {
				p = step % 2 == 0 ? p.offset(f) : p.down();
				if (side != null && step == 3) p = p.offset(side);
				if (!canReplace(world, p) && world.getBlockState(p).getBlock() != Backport119.MUD) break;
				placeRoot(world, p);
				if (step > 1 && !canReplace(world, p.down())) {
					if (world.getBlockState(p.down()).getBlock() == Backport119.MUD) world.setBlockState(p.down(), Backport119.MUDDY_MANGROVE_ROOTS.getDefaultState(), 2);
					break;
				}
			}
		}
		// canopy
		BlockPos top = trunk0.up(h - 1);
		if (rand.nextBoolean()) { // a second, bent top
			BlockPos b = top.offset(EnumFacing.HORIZONTALS[rand.nextInt(4)]).up();
			if (canReplace(world, b)) {
				world.setBlockState(b, w.log.getDefaultState(), 2);
				top = b;
			}
		}
		for (int dy = -2; dy <= 1; dy++) {
			int r = dy >= 0 ? 2 : 3;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (dx * dx + dz * dz > r * r + 1 || (Math.abs(dx) == r && Math.abs(dz) == r)) continue;
					if (dx * dx + dz * dz >= r * r && rand.nextInt(3) == 0) continue;
					BlockPos p = top.add(dx, dy, dz);
					if (world.isAirBlock(p) || world.getBlockState(p).getMaterial() == Material.LEAVES) {
						world.setBlockState(p, w.leaves.getDefaultState(), 2);
						if (dy == -2 && rand.nextInt(4) == 0) vines(world, rand, p.down(), dx, dz);
					}
				}
			}
		}
	}

	static void placeRoot(World world, BlockPos p) {
		Block b = world.getBlockState(p).getBlock();
		world.setBlockState(p, (b == Backport119.MUD ? Backport119.MUDDY_MANGROVE_ROOTS : Backport119.MANGROVE_ROOTS).getDefaultState(), 2);
	}

	static void vines(World world, EaglercraftRandom rand, BlockPos p, int dx, int dz) {
		// vines cling to the leaf block next to them
		EnumFacing toward = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? EnumFacing.WEST : EnumFacing.EAST) : (dz > 0 ? EnumFacing.NORTH : EnumFacing.SOUTH);
		BlockPos v = p.offset(toward.getOpposite());
		int len = 1 + rand.nextInt(3);
		for (int i = 0; i < len && world.isAirBlock(v); i++, v = v.down()) {
			world.setBlockState(v, Blocks.VINE.getDefaultState().withProperty(BlockVine.getPropertyFor(toward), Boolean.TRUE), 2);
		}
	}

	/** The wood set fields (set by Backport119 once registered). */
	static final class WoodSetRef {
		static final WoodSetRef MANGROVE = new WoodSetRef();
		Block log, leaves;
	}

	// ------------------------------------------------------------------ deep dark
	/** Every 192x192 region has a 1 in 4 chance to be deep dark (not under oceans). */
	public static boolean isDeepDark(World world, int x, int z) {
		int cx = floorDiv(x, CELL), cz = floorDiv(z, CELL);
		return rnd(world.getSeed(), cx, 19, cz, 4) == 0;
	}

	/** The ancient city of region cell (cx, cz) before the biome check, or null: {centerX, floorY, centerZ}. */
	public static int[] cityCenter(long seed, int cx, int cz) {
		if (rnd(seed, cx, 19, cz, 4) != 0 || rnd(seed, cx, 23, cz, 2) != 0) return null;
		return new int[] { cx * CELL + CELL / 2 - 16 + rnd(seed, cx, 29, cz, 33), 7, cz * CELL + CELL / 2 - 16 + rnd(seed, cx, 31, cz, 33) };
	}

	/** The ancient city of the deep dark region containing (x, z), or null (none under oceans and rivers). */
	static int[] city(World world, int x, int z) {
		int[] c = cityCenter(world.getSeed(), floorDiv(x, CELL), floorDiv(z, CELL));
		if (c == null) return null;
		Biome b = world.getBiomeProvider().getBiome(new BlockPos(c[0], 64, c[2]), null);
		if (b == null || b instanceof net.minecraft.world.biome.BiomeOcean || b instanceof net.minecraft.world.biome.BiomeRiver) return null;
		return c;
	}

	/** Is this inside (or right around) an ancient city's cavern? */
	public static boolean insideCity(World world, BlockPos p) {
		if (p.getY() > 7 + CITY_H + 8 || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return false;
		int[] c = cityCenter(world.getSeed(), floorDiv(p.getX(), CELL), floorDiv(p.getZ(), CELL));
		if (c == null) return false;
		int dx = p.getX() - c[0], dz = p.getZ() - c[2];
		return dx * dx + dz * dz < (CITY_R + 10) * (CITY_R + 10);
	}

	/** For tools: is (x, z) in a mangrove-swamp patch (if it's a swamp)? */
	public static boolean mangrovePatch(long seed, int x, int z) {
		return rnd(seed, x >> 7, 7, z >> 7, 2) == 0;
	}

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		if (Backport119.MUD == null || world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD) return;
		if (world.getWorldType() == net.minecraft.world.WorldType.FLAT) return;
		BlockPos o = corner.add(8, 0, 8);
		if (biome instanceof net.minecraft.world.biome.BiomeSwamp && isMangroveSwamp(world, o.add(8, 0, 8))) mangroveSwamp(world, rand, o);
		if (isDeepDark(world, o.getX() + 8, o.getZ() + 8)) {
			int[] c = city(world, o.getX() + 8, o.getZ() + 8);
			if (c != null) paintCity(world, o, c);
			caveSculk(world, rand, o);
		}
	}

	/** Sculk over the cave floors of a deep dark chunk. */
	static void caveSculk(World world, EaglercraftRandom rand, BlockPos o) {
		long seed = world.getSeed();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				for (int y = 5; y < 40; y++) {
					BlockPos p = o.add(x, y, z);
					if (!world.isAirBlock(p)) continue;
					BlockPos below = p.down();
					IBlockState s = world.getBlockState(below);
					if (!Sculk.replaceable(s)) continue;
					// blotchy: 4x4 patches are either mostly sculk or mostly bare
					int patch = rnd(seed, (o.getX() + x) >> 2, y >> 2, (o.getZ() + z) >> 2, 100);
					if (patch > 65 || rand.nextInt(100) > 80) continue;
					world.setBlockState(below, Backport119.SCULK.getDefaultState(), 2);
					int r = rand.nextInt(600);
					if (r < 6) world.setBlockState(p, Backport117.SCULK_SENSOR.getDefaultState(), 2);
					else if (r < 9) world.setBlockState(p, Backport119.SCULK_SHRIEKER.getDefaultState().withProperty(Blocks119.Shrieker.CAN_SUMMON, Boolean.TRUE), 2);
					else if (r < 10) world.setBlockState(below, Backport119.SCULK_CATALYST.getDefaultState(), 2);
					else if (r < 60) {
						for (EnumFacing f : EnumFacing.HORIZONTALS) if (Sculk.replaceable(world.getBlockState(p.offset(f)))) Sculk.addVein(world, p, f);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ ancient city
	static final int CITY_R = 40, CITY_H = 20;

	/** Paints the part of the ancient city at {@code c} that lies in the 16x16 area starting at {@code o}. */
	static void paintCity(World world, BlockPos o, int[] c) {
		int cx = c[0], base = c[1], cz = c[2];
		if (o.getX() + 15 < cx - CITY_R - 8 || o.getX() > cx + CITY_R + 8 || o.getZ() + 15 < cz - CITY_R - 8 || o.getZ() > cz + CITY_R + 8) return;
		long seed = world.getSeed();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int wx = o.getX() + x, wz = o.getZ() + z, dx = wx - cx, dz = wz - cz;
				double e = (dx * dx + dz * dz) / (double) (CITY_R * CITY_R) + rnd(seed, wx, 3, wz, 100) / 1500.0D;
				if (e > 1.0D) {
					// a ring of rock around the cavern so cave lava and water can't pour in
					if (e < 1.35D) for (int y = base - 1; y <= base + CITY_H + 3; y++) sealLiquid(world, wx, y, wz);
					continue;
				}
				int top = base + 6 + (int) ((CITY_H - 6) * Math.sqrt(1.0D - e));
				for (int y = top + 1; y <= top + 4; y++) sealLiquid(world, wx, y, wz);
				for (int y = base; y <= top; y++) set(world, wx, y, wz, null); // the cavern
				set(world, wx, base - 1, wz, floor(seed, wx, wz, dx, dz));
				for (int y = base; y <= top; y++) {
					IBlockState s = cityBlock(seed, dx, y - base, dz, wx, y, wz);
					if (s != null) set(world, wx, y, wz, s);
				}
				// the cavern's ceiling hangs with sculk veins
				if (rnd(seed, wx, 5, wz, 6) == 0) {
					BlockPos p = new BlockPos(wx, top, wz);
					if (world.isAirBlock(p) && world.getBlockState(p.up()).isFullCube()) Sculk.addVein(world, p, EnumFacing.UP);
				}
			}
		}
		// loot chests (placed after the blocks so their tile entities stay)
		for (int[] h : HUTS) {
			int wx = cx + h[0] + 2 * h[2], wz = cz + h[1] + 2 * h[3];
			if (wx >= o.getX() && wx < o.getX() + 16 && wz >= o.getZ() && wz < o.getZ() + 16) chest(world, new BlockPos(wx, base + 1, wz), seed ^ (wx * 31L + wz));
		}
	}

	static void sealLiquid(World world, int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		if (world.getBlockState(p).getMaterial().isLiquid()) world.setBlockState(p, Backport117.COBBLED_DEEPSLATE.getDefaultState(), 2);
	}

	static void set(World world, int x, int y, int z, IBlockState s) {
		BlockPos p = new BlockPos(x, y, z);
		if (s == null) {
			if (!world.isAirBlock(p) && world.getBlockState(p).getBlock() != Blocks.BEDROCK) world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
		} else world.setBlockState(p, s, 2);
	}

	static IBlockState floor(long seed, int wx, int wz, int dx, int dz) {
		boolean path = Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || (Math.abs(dx) % 10 <= 1 && Math.abs(dz) < 32) || (Math.abs(dz) % 10 <= 1 && Math.abs(dx) < 32);
		int r = rnd(seed, wx, 1, wz, 100);
		if (path) return block(r < 15 ? "cracked_deepslate_tiles" : "deepslate_tiles");
		if (r < 45) return Backport119.SCULK.getDefaultState();
		if (r < 60) return block("cobbled_deepslate");
		return Backport117.DEEPSLATE.getDefaultState();
	}

	/** Huts: {centre dx, centre dz, door dx step, door dz step} (the door faces the middle; the chest is two blocks in from it). */
	static final int[][] HUTS = { { -22, -18, 1, 1 }, { 22, -18, -1, 1 }, { -22, 18, 1, -1 }, { 22, 18, -1, -1 }, { 0, -30, 0, 1 }, { 0, 30, 0, -1 },
			{ -32, 0, 1, 0 }, { 32, 0, -1, 0 } };

	static IBlockState block(String name) {
		Block b = Block.getBlockFromName(name);
		return (b != null ? b : Blocks.STONE).getDefaultState();
	}

	/** The city at offset (dx, dy above the floor, dz), or null for open air. */
	static IBlockState cityBlock(long seed, int dx, int dy, int dz, int wx, int wy, int wz) {
		int adx = Math.abs(dx);
		// the portal: a deepslate frame shaped like a warden's head, with a reinforced deepslate rim around its opening
		if (dz >= -1 && dz <= 1) {
			if (adx <= 12 && dy <= 15) {
				boolean opening = adx <= 7 && dy >= 1 && dy <= 10;
				boolean rim = !opening && adx <= 8 && dy <= 11 && dz == 0;
				if (opening) return null;
				if (rim) return Backport119.REINFORCED_DEEPSLATE.getDefaultState();
				if (dy == 15 && adx > 9) return null;
				return block(rnd(seed, wx, wy, wz, 6) == 0 ? "cracked_deepslate_bricks" : "deepslate_bricks");
			}
			// the "horns"
			if (adx >= 10 && adx <= 12 && dy > 15 && dy <= 18) return block("polished_deepslate");
		}
		// a raised platform in front of and behind the portal
		if (adx <= 14 && Math.abs(dz) <= 6 && dy == 0) return block("deepslate_tiles");
		if (adx <= 14 && Math.abs(dz) <= 6 && dy == 1 && (adx == 14 || Math.abs(dz) == 6) && rnd(seed, wx, wy, wz, 3) == 0)
			return Backport116.SOUL_LANTERN != null ? Backport116.SOUL_LANTERN.getDefaultState() : null;
		// huts
		for (int[] h : HUTS) {
			int hx = dx - h[0], hz = dz - h[1];
			if (Math.abs(hx) > 3 || Math.abs(hz) > 3) continue;
			boolean wall = Math.abs(hx) == 3 || Math.abs(hz) == 3;
			boolean door = (h[2] != 0 && hx == 3 * h[2] && hz == 0) || (h[2] == 0 && hz == 3 * h[3] && hx == 0);
			if (dy == 0) return block("polished_deepslate");
			if (dy <= 3 && wall && !(door && dy <= 2)) return block(rnd(seed, wx, wy, wz, 5) == 0 ? "cracked_deepslate_bricks" : "deepslate_bricks");
			if (dy == 4) {
				Block slab = Block.getBlockFromName("deepslate_tile_slab");
				return slab != null ? slab.getDefaultState().withProperty(BlockBPSlab.TYPE, BlockBPSlab.Type.BOTTOM) : block("deepslate_tiles");
			}
			if (dy == 1 && !wall && Math.abs(hx) == 2 && Math.abs(hz) == 2 && rnd(seed, wx, wy, wz, 2) == 0)
				return Backport117.CANDLES[8 + 1] != null ? Backport117.CANDLES[8 + 1].getDefaultState() : null; // gray candles
			if (dy == 1 && !wall && hx == 0 && hz == 0) return Backport117.SCULK_SENSOR.getDefaultState();
			return null;
		}
		// pillars along the main paths, with soul lanterns on top
		if ((adx % 10 == 5) && (Math.abs(dz) % 10 == 5) && adx < 30 && Math.abs(dz) < 30 && !(adx <= 14 && Math.abs(dz) <= 6)) {
			if (dy <= 3) return block("deepslate_brick_wall");
			if (dy == 4) return Backport116.SOUL_LANTERN != null ? Backport116.SOUL_LANTERN.getDefaultState() : null;
		}
		// sculk growth on the floor of the city
		if (dy == 0 && adx > 2 && Math.abs(dz) > 2) {
			int r = rnd(seed, wx, wy, wz, 400);
			if (r < 3) return Backport117.SCULK_SENSOR.getDefaultState();
			if (r < 5) return Backport119.SCULK_SHRIEKER.getDefaultState().withProperty(Blocks119.Shrieker.CAN_SUMMON, Boolean.TRUE);
		}
		return null;
	}

	static void chest(World world, BlockPos p, long seed) {
		world.setBlockState(p, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.NORTH), 2);
		TileEntity te = world.getTileEntity(p);
		if (!(te instanceof TileEntityChest)) return;
		TileEntityChest c = (TileEntityChest) te;
		EaglercraftRandom r = new EaglercraftRandom(seed);
		int n = 5 + r.nextInt(6);
		for (int i = 0; i < n; i++) c.setInventorySlotContents(r.nextInt(27), loot(r));
	}

	/** Ancient city chest loot. */
	static ItemStack loot(EaglercraftRandom r) {
		int w = r.nextInt(100);
		if (w < 10) return new ItemStack(Backport119.ECHO_SHARD, 1 + r.nextInt(3));
		if (w < 16) return new ItemStack(Backport119.DISC_FRAGMENT_5, 1 + r.nextInt(3));
		if (w < 22) {
			ItemStack b = new ItemStack(Items.ENCHANTED_BOOK);
			ItemEnchantedBook.addEnchantment(b, new EnchantmentData(Effects119.SWIFT_SNEAK, 1 + r.nextInt(3)));
			return b;
		}
		if (w < 30) return new ItemStack(Backport119.SCULK, 4 + r.nextInt(7));
		if (w < 34) return new ItemStack(Backport117.SCULK_SENSOR, 1 + r.nextInt(3));
		if (w < 37) return new ItemStack(Backport119.SCULK_CATALYST, 1 + r.nextInt(2));
		if (w < 43) return new ItemStack(Backport117.CANDLES[0], 1 + r.nextInt(4));
		if (w < 49) return new ItemStack(Backport117.AMETHYST_SHARD, 1 + r.nextInt(15));
		if (w < 55) return new ItemStack(Items.BONE, 1 + r.nextInt(15));
		if (w < 60) return new ItemStack(Items.EXPERIENCE_BOTTLE, 1 + r.nextInt(3));
		if (w < 65) return new ItemStack(Backport117.GLOW_BERRIES, 1 + r.nextInt(15));
		if (w < 69) return new ItemStack(Items.NAME_TAG);
		if (w < 73) return new ItemStack(Items.LEAD);
		if (w < 76) return new ItemStack(Items.SADDLE);
		if (w < 79) return new ItemStack(Items.RECORD_13);
		if (w < 82) return new ItemStack(Items.RECORD_CAT);
		if (w < 86) return net.minecraft.enchantment.EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.DIAMOND_LEGGINGS), 30, true);
		if (w < 89) return net.minecraft.enchantment.EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.DIAMOND_HOE), 30, true);
		if (w < 92) return new ItemStack(Items.COMPASS);
		if (w < 95) return new ItemStack(Items.IRON_LEGGINGS);
		if (w < 98) return new ItemStack(Items.GOLDEN_APPLE, 1 + r.nextInt(2));
		return new ItemStack(Items.GOLDEN_APPLE, 1, 1);
	}

	static Item item(String name) {
		return Item.getByNameOrId(name);
	}
}
