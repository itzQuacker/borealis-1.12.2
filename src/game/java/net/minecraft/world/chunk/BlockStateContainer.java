package net.minecraft.world.chunk;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.BitArray;
import net.minecraft.util.math.MathHelper;

public class BlockStateContainer implements IBlockStatePaletteResizer {
	private static final IBlockStatePalette REGISTRY_BASED_PALETTE = new BlockStatePaletteRegistry();
	protected static final IBlockState AIR_BLOCK_STATE = Blocks.AIR.getDefaultState();
	protected BitArray storage;
	protected IBlockStatePalette palette;
	private int bits;

	public BlockStateContainer() {
		this.setBits(4);
	}

	private static int getIndex(int x, int y, int z) {
		return y << 8 | z << 4 | x;
	}

	private void setBits(int bitsIn) {
		if (bitsIn != this.bits) {
			this.bits = bitsIn;

			if (this.bits <= 4) {
				this.bits = 4;
				this.palette = new BlockStatePaletteLinear(this.bits, this);
			} else if (this.bits <= 8) {
				this.palette = new BlockStatePaletteHashMap(this.bits, this);
			} else {
				this.palette = REGISTRY_BASED_PALETTE;
				this.bits = registryBits();
			}

			this.palette.idFor(AIR_BLOCK_STATE);
			this.storage = new BitArray(this.bits, 4096);
		}
	}

	/**
	 * Backport: bits per block in the global palette. At least vanilla's 13, and
	 * enough for the largest state id (block ids above 255 need more).
	 */
	private static int registryBits() {
		return Math.max(13, MathHelper.log2DeBruijn(Block.BLOCK_STATE_IDS.valueBound()));
	}

	/** Backport: use the global palette with exactly the width the sender used. */
	private void setRegistryBitsExact(int bitsIn) {
		this.bits = bitsIn;
		this.palette = REGISTRY_BASED_PALETTE;
		this.storage = new BitArray(bitsIn, 4096);
	}

	public int onResize(int p_186008_1_, IBlockState state) {
		BitArray bitarray = this.storage;
		IBlockStatePalette iblockstatepalette = this.palette;
		this.setBits(p_186008_1_);

		for (int i = 0; i < bitarray.size(); ++i) {
			IBlockState iblockstate = iblockstatepalette.getBlockState(bitarray.getAt(i));

			if (iblockstate != null) {
				this.set(i, iblockstate);
			}
		}

		return this.palette.idFor(state);
	}

	public void set(int x, int y, int z, IBlockState state) {
		this.set(getIndex(x, y, z), state);
	}

	protected void set(int index, IBlockState state) {
		int i = this.palette.idFor(state);
		this.storage.setAt(index, i);
	}

	/**
	 * Borealis: the block states this section can contain, or null when it uses the
	 * global palette (then it could be anything). Lets scanners skip whole sections.
	 */
	public IBlockState[] bcPaletteStates() {
		if (this.palette instanceof BlockStatePaletteLinear) return ((BlockStatePaletteLinear) this.palette).bcStates();
		if (this.palette instanceof BlockStatePaletteHashMap) return ((BlockStatePaletteHashMap) this.palette).bcStates();
		return null;
	}

	public IBlockState get(int x, int y, int z) {
		return this.get(getIndex(x, y, z));
	}

	protected IBlockState get(int index) {
		IBlockState iblockstate = this.palette.getBlockState(this.storage.getAt(index));
		return iblockstate == null ? AIR_BLOCK_STATE : iblockstate;
	}

	public void read(PacketBuffer buf) {
		int i = buf.readByte();

		if (i > 8) {
			// Backport: trust the sender's width (a vanilla server always sends 13) instead of
			// recomputing it from our own, bigger block list, or the chunk would decode wrong
			if (this.bits != i || this.palette != REGISTRY_BASED_PALETTE) this.setRegistryBitsExact(i);
		} else if (this.bits != i) {
			this.setBits(i);
		}

		this.palette.read(buf);
		// Borealis: BitArray keeps int words; convert from the network's long form
		this.storage.setFromLongArray(buf.readLongArray(new long[this.storage.getLongCount()]));
	}

	public void write(PacketBuffer buf) {
		buf.writeByte(this.bits);
		this.palette.write(buf);
		buf.writeLongArray(this.storage.getBackingLongArray());
	}

	@Nullable
	public NibbleArray getDataForNBT(byte[] p_186017_1_, NibbleArray p_186017_2_) {
		NibbleArray nibblearray = null;

		for (int i = 0; i < 4096; ++i) {
			int j = Block.BLOCK_STATE_IDS.get(this.get(i));
			int k = i & 15;
			int l = i >> 8 & 15;
			int i1 = i >> 4 & 15;

			if ((j >> 12 & 15) != 0) {
				if (nibblearray == null) {
					nibblearray = new NibbleArray();
				}

				nibblearray.set(k, l, i1, j >> 12 & 15);
			}

			p_186017_1_[i] = (byte) (j >> 4 & 255);
			p_186017_2_.set(k, l, i1, j & 15);
		}

		return nibblearray;
	}

	/**
	 * Backport: block id bits 12-15 (ids 4096-65535) for the "Add2" save array, or null
	 * when every block in this section has an id below 4096 (the vanilla case).
	 */
	@Nullable
	public NibbleArray getAdd2ForNBT() {
		NibbleArray add2 = null;
		for (int i = 0; i < 4096; ++i) {
			int j = Block.BLOCK_STATE_IDS.get(this.get(i));
			if ((j >> 16 & 15) != 0) {
				if (add2 == null) add2 = new NibbleArray();
				add2.set(i & 15, i >> 8 & 15, i >> 4 & 15, j >> 16 & 15);
			}
		}
		return add2;
	}

	public void setDataFromNBT(byte[] p_186019_1_, NibbleArray p_186019_2_, @Nullable NibbleArray p_186019_3_) {
		this.setDataFromNBT(p_186019_1_, p_186019_2_, p_186019_3_, null);
	}

	public void setDataFromNBT(byte[] p_186019_1_, NibbleArray p_186019_2_, @Nullable NibbleArray p_186019_3_, @Nullable NibbleArray add2) {
		for (int i = 0; i < 4096; ++i) {
			int j = i & 15;
			int k = i >> 8 & 15;
			int l = i >> 4 & 15;
			int i1 = p_186019_3_ == null ? 0 : p_186019_3_.get(j, k, l);
			int i2 = add2 == null ? 0 : add2.get(j, k, l);
			int j1 = i2 << 16 | i1 << 12 | (p_186019_1_[i] & 255) << 4 | p_186019_2_.get(j, k, l);
			IBlockState st = Block.BLOCK_STATE_IDS.getByValue(j1);
			this.set(i, st == null ? AIR_BLOCK_STATE : st); // unknown id (e.g. a removed block): air
		}
	}

	public int getSerializedSize() {
		return 1 + this.palette.getSerializedState() + PacketBuffer.getVarIntSize(this.storage.size())
				+ this.storage.getLongCount() * 8;
	}
}
