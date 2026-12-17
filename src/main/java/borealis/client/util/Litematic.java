package borealis.client.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.common.base.Optional;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLongArray;
import net.minecraft.util.math.BlockPos;

/**
 * Reader for Litematica ".litematic" schematics: gzip-compressed NBT with one
 * or more regions, each holding a block-state palette and a bit-packed array
 * of palette indices (entries may straddle two longs).
 *
 * Palette entries are resolved to 1.12 blocks by registry name + properties.
 * Names that do not exist in 1.12 (e.g. "minecraft:oak_planks" from 1.13+)
 * are counted in {@link #unknownNames} and skipped.
 */
public final class Litematic {

	public static final class Region {
		public final BlockPos min; // relative to the schematic origin
		public final int sx, sy, sz;
		final IBlockState[] palette;
		final long[] bits;
		final int bitsPerEntry;
		final long mask;

		Region(BlockPos min, int sx, int sy, int sz, IBlockState[] palette, long[] bits) {
			this.min = min;
			this.sx = sx;
			this.sy = sy;
			this.sz = sz;
			this.palette = palette;
			this.bits = bits;
			this.bitsPerEntry = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, palette.length - 1)));
			this.mask = (1L << bitsPerEntry) - 1L;
		}

		/** Target state at local coords, or null for air / unknown blocks. */
		public IBlockState get(int x, int y, int z) {
			long index = ((long) y * sz + z) * sx + x;
			long start = index * bitsPerEntry;
			int a = (int) (start >> 6), b = (int) ((index + 1L) * bitsPerEntry - 1L >> 6);
			int off = (int) (start & 63);
			if (a >= bits.length) return null;
			long v;
			if (a == b || b >= bits.length) v = bits[a] >>> off & mask;
			else v = (bits[a] >>> off | bits[b] << (64 - off)) & mask;
			int id = (int) v;
			return id >= 0 && id < palette.length ? palette[id] : null;
		}
	}

	public final String name;
	public final List<Region> regions = new ArrayList<Region>();
	public final Map<String, Integer> unknownNames = new HashMap<String, Integer>();
	public int minX, minY, minZ, maxX, maxY, maxZ; // bounds relative to origin
	public int totalBlocks;

	private Litematic(String name) {
		this.name = name;
	}

	public static Litematic read(String fileName, byte[] data) throws IOException {
		NBTTagCompound root = CompressedStreamTools.readCompressed(new ByteArrayInputStream(data));
		Litematic l = new Litematic(fileName);
		NBTTagCompound regions = root.getCompoundTag("Regions");
		boolean first = true;
		for (String key : regions.getKeySet()) {
			NBTTagCompound r = regions.getCompoundTag(key);
			NBTTagCompound pos = r.getCompoundTag("Position"), size = r.getCompoundTag("Size");
			int px = pos.getInteger("x"), py = pos.getInteger("y"), pz = pos.getInteger("z");
			int sx = size.getInteger("x"), sy = size.getInteger("y"), sz = size.getInteger("z");
			// negative sizes extend toward lower coordinates
			int minX = sx < 0 ? px + sx + 1 : px, minY = sy < 0 ? py + sy + 1 : py, minZ = sz < 0 ? pz + sz + 1 : pz;
			sx = Math.abs(sx);
			sy = Math.abs(sy);
			sz = Math.abs(sz);
			if (sx == 0 || sy == 0 || sz == 0) continue;

			NBTTagList pal = r.getTagList("BlockStatePalette", 10);
			IBlockState[] palette = new IBlockState[pal.tagCount()];
			for (int i = 0; i < palette.length; i++) palette[i] = l.resolve(pal.getCompoundTagAt(i));

			NBTBase states = r.getTag("BlockStates");
			if (!(states instanceof NBTTagLongArray)) continue;
			Region region = new Region(new BlockPos(minX, minY, minZ), sx, sy, sz, palette,
					((NBTTagLongArray) states).getLongArray());
			l.regions.add(region);

			if (first) {
				l.minX = minX; l.minY = minY; l.minZ = minZ;
				l.maxX = minX + sx - 1; l.maxY = minY + sy - 1; l.maxZ = minZ + sz - 1;
				first = false;
			} else {
				l.minX = Math.min(l.minX, minX); l.minY = Math.min(l.minY, minY); l.minZ = Math.min(l.minZ, minZ);
				l.maxX = Math.max(l.maxX, minX + sx - 1); l.maxY = Math.max(l.maxY, minY + sy - 1);
				l.maxZ = Math.max(l.maxZ, minZ + sz - 1);
			}
			for (int y = 0; y < sy; y++)
				for (int z = 0; z < sz; z++)
					for (int x = 0; x < sx; x++)
						if (region.get(x, y, z) != null) l.totalBlocks++;
		}
		return l;
	}

	/** Target state at a position relative to the origin (null = nothing to place). */
	public IBlockState get(int rx, int ry, int rz) {
		for (Region r : regions) {
			int x = rx - r.min.getX(), y = ry - r.min.getY(), z = rz - r.min.getZ();
			if (x >= 0 && y >= 0 && z >= 0 && x < r.sx && y < r.sy && z < r.sz) {
				IBlockState s = r.get(x, y, z);
				if (s != null) return s;
			}
		}
		return null;
	}

	private IBlockState resolve(NBTTagCompound entry) {
		String name = entry.getString("Name");
		if (name.endsWith(":air") || name.endsWith("_air") || name.equals("air")) return null;
		NBTTagCompound props = entry.getCompoundTag("Properties");
		Map<String, String> p = new HashMap<String, String>();
		for (String key : props.getKeySet()) p.put(key, props.getString(key));
		// newer names (oak_planks, white_wool...) are translated to their 1.12 blocks
		IBlockState state = LegacyBlocks.translate(name, p);
		if (state == null) {
			Integer n = unknownNames.get(name);
			unknownNames.put(name, n == null ? 1 : n + 1);
		}
		return state;
	}

	private static <T extends Comparable<T>> IBlockState with(IBlockState s, IProperty<T> prop, String value) {
		Optional<T> v = prop.parseValue(value);
		return v.isPresent() ? s.withProperty(prop, v.get()) : s;
	}
}
