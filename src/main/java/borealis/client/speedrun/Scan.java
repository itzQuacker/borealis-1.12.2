package borealis.client.speedrun;

import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * Finds the nearest block of a kind in the chunks the game has loaded. With "Knows the
 * world" off it only counts blocks with air next to them (ones you could have seen).
 */
final class Scan {

	private static final Minecraft mc = Minecraft.getMinecraft();

	interface Want {
		boolean is(IBlockState s, BlockPos p);
	}

	static Want blocks(final Block... bs) {
		return new Want() {
			public boolean is(IBlockState s, BlockPos p) {
				Block b = s.getBlock();
				for (Block x : bs) if (b == x) return true;
				return false;
			}
		};
	}

	static final Want LOGS = new Want() {
		public boolean is(IBlockState s, BlockPos p) {
			return Inv.isLog(s.getBlock());
		}
	};

	/** A still (source) block of lava or water. */
	static Want source(final boolean lava) {
		return new Want() {
			public boolean is(IBlockState s, BlockPos p) {
				Block b = s.getBlock();
				boolean right = lava ? (b == Blocks.LAVA || b == Blocks.FLOWING_LAVA) : (b == Blocks.WATER || b == Blocks.FLOWING_WATER);
				return right && s.getValue(BlockLiquid.LEVEL).intValue() == 0;
			}
		};
	}

	/** Ground over you (rock, dirt, sand...), not just a tree: blocks that count as a roof. */
	private static boolean roof(IBlockState s) {
		net.minecraft.block.material.Material m = s.getMaterial();
		return m.isOpaque() && m != net.minecraft.block.material.Material.WOOD && m != net.minecraft.block.material.Material.LEAVES;
	}

	/** True when there's ground over p (in a cave or a mine), not open sky or only trees. */
	static boolean underground(BlockPos p) {
		if (!mc.world.isBlockLoaded(p, false)) return false;
		int top = mc.world.getHeight(p.getX(), p.getZ());
		for (int y = p.getY() + 2; y < top; y++) {
			if (roof(mc.world.getBlockState(new BlockPos(p.getX(), y, p.getZ())))) return true;
		}
		return false;
	}

	/**
	 * Down in the ground: ground overhead, or well below the ground all round (at the bottom of a
	 * shaft or pit, which has open sky straight up). The lowest of four spots 3 blocks off counts,
	 * so standing low on a hillside isn't "down in the ground".
	 */
	static boolean buried(BlockPos feet) {
		if (underground(feet)) return true;
		int low = groundAround(feet);
		return low > 0 && feet.getY() < low - 3;
	}

	/** The lowest surface height 3 blocks off diagonally (-1 when none is loaded). */
	static int groundAround(BlockPos feet) {
		int low = Integer.MAX_VALUE;
		for (int i = 0; i < 4; i++) {
			int y = surfaceY(feet.getX() + ((i & 1) == 0 ? 3 : -3), feet.getZ() + ((i & 2) == 0 ? 3 : -3));
			if (y > 0) low = Math.min(low, y);
		}
		return low == Integer.MAX_VALUE ? -1 : low;
	}

	/** The height you'd stand at on the surface of a column (on the ground, under any tree), or -1 if not loaded. */
	static int surfaceY(int x, int z) {
		BlockPos c = new BlockPos(x, 0, z);
		if (!mc.world.isBlockLoaded(c, false)) return -1;
		int top = mc.world.getHeight(x, z);
		for (int y = Math.min(top, 255); y > 1; y--) {
			IBlockState s = mc.world.getBlockState(new BlockPos(x, y - 1, z));
			if (roof(s) || s.getMaterial().isLiquid()) return y;
		}
		return -1;
	}

	static boolean exposed(BlockPos p) {
		for (EnumFacing f : EnumFacing._VALUES) {
			if (mc.world.isAirBlock(p.offset(f))) return true;
		}
		return false;
	}

	/** Nearest match within radius (sideways) and minY..maxY, skipping the ones in skip. */
	static BlockPos nearest(Want w, int radius, int minY, int maxY, boolean seenOnly, Set<BlockPos> skip) {
		BlockPos me = Nav.feet();
		minY = Math.max(0, minY);
		maxY = Math.min(255, maxY);
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		BlockPos p = new BlockPos(0, 0, 0);
		int cx0 = (me.getX() - radius) >> 4, cx1 = (me.getX() + radius) >> 4;
		int cz0 = (me.getZ() - radius) >> 4, cz1 = (me.getZ() + radius) >> 4;
		// chunks nearest first: once a chunk's nearest edge is farther than the best match so far,
		// no block in it or any later one can be nearer (a full-height scan of 81 chunks is slow)
		int nc = (cx1 - cx0 + 1) * (cz1 - cz0 + 1), k = 0;
		long[] order = new long[nc];
		for (int cx = cx0; cx <= cx1; cx++) {
			for (int cz = cz0; cz <= cz1; cz++) {
				int ex = edge(me.getX(), cx), ez = edge(me.getZ(), cz);
				long near = (long) ex * ex + (long) ez * ez;
				order[k++] = (near << 24) | ((long) (cx - cx0) << 12) | (cz - cz0);
			}
		}
		java.util.Arrays.sort(order);
		for (int i = 0; i < nc; i++) {
			if ((double) (order[i] >>> 24) >= bd) break;
			int cx = cx0 + (int) ((order[i] >> 12) & 4095), cz = cz0 + (int) (order[i] & 4095);
			Chunk c = mc.world.getChunkProvider().getLoadedChunk(cx, cz);
			if (c == null || c.isEmpty()) continue;
			ExtendedBlockStorage[] secs = c.getBlockStorageArray();
			for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
				if (sy < 0 || sy >= secs.length || secs[sy] == Chunk.NULL_BLOCK_STORAGE || secs[sy].isEmpty()) continue;
				ExtendedBlockStorage sec = secs[sy];
				for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
					for (int x = 0; x < 16; x++) {
						for (int z = 0; z < 16; z++) {
							IBlockState s = sec.get(x, y & 15, z);
							if (s.getBlock() == Blocks.AIR) continue;
							p.setPos((cx << 4) + x, y, (cz << 4) + z);
							if (!w.is(s, p)) continue;
							double dx = p.getX() - me.getX(), dy = p.getY() - me.getY(), dz = p.getZ() - me.getZ();
							if (dx * dx + dz * dz > (double) radius * radius) continue;
							double d = dx * dx + dy * dy * 2 + dz * dz;
							if (d >= bd) continue;
							BlockPos im = new BlockPos(p.getX(), p.getY(), p.getZ());
							if (skip != null && skip.contains(im)) continue;
							if (seenOnly && !exposed(im)) continue;
							bd = d;
							best = im;
						}
					}
				}
			}
		}
		return best;
	}

	/** How far (in blocks, one axis) from v to the nearest block of chunk c along that axis: 0 inside it. */
	private static int edge(int v, int c) {
		int lo = c << 4, hi = lo + 15;
		return v < lo ? lo - v : v > hi ? v - hi : 0;
	}

	/** The distance nearest() ranks by (squared, height counted double: digging down and climbing are slower than walking). */
	static double dist(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX(), dy = a.getY() - b.getY(), dz = a.getZ() - b.getZ();
		return dx * dx + dy * dy * 2 + dz * dz;
	}

	/** Every match within radius (up to max of them), nearest first not guaranteed. */
	static java.util.List<BlockPos> all(Want w, int radius, int minY, int maxY, int max) {
		java.util.List<BlockPos> out = new java.util.ArrayList<BlockPos>();
		BlockPos me = Nav.feet();
		minY = Math.max(0, minY);
		maxY = Math.min(255, maxY);
		BlockPos p = new BlockPos(0, 0, 0);
		int cx0 = (me.getX() - radius) >> 4, cx1 = (me.getX() + radius) >> 4;
		int cz0 = (me.getZ() - radius) >> 4, cz1 = (me.getZ() + radius) >> 4;
		for (int cx = cx0; cx <= cx1; cx++) {
			for (int cz = cz0; cz <= cz1; cz++) {
				Chunk c = mc.world.getChunkProvider().getLoadedChunk(cx, cz);
				if (c == null || c.isEmpty()) continue;
				ExtendedBlockStorage[] secs = c.getBlockStorageArray();
				for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
					if (sy < 0 || sy >= secs.length || secs[sy] == Chunk.NULL_BLOCK_STORAGE || secs[sy].isEmpty()) continue;
					ExtendedBlockStorage sec = secs[sy];
					for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
						for (int x = 0; x < 16; x++) {
							for (int z = 0; z < 16; z++) {
								IBlockState s = sec.get(x, y & 15, z);
								if (s.getBlock() == Blocks.AIR) continue;
								p.setPos((cx << 4) + x, y, (cz << 4) + z);
								if (!w.is(s, p)) continue;
								out.add(new BlockPos(p.getX(), p.getY(), p.getZ()));
								if (out.size() >= max) return out;
							}
						}
					}
				}
			}
		}
		return out;
	}
}
