package net.minecraft.util;

import net.minecraft.util.math.MathHelper;
import org.apache.commons.lang3.Validate;

/**
 * Packed array of small integers (block-state palette indices).
 *
 * Borealis optimisation: vanilla stores the bits in a long[], and TeaVM
 * emulates long arithmetic in JavaScript, which made every block lookup slow.
 * This version stores the same bit stream in int[] words (each long = low int
 * + high int), so getAt/setAt are plain int maths. The long[] form is only
 * built when chunk data is sent or received.
 */
public class BitArray {
	/** Bits, 32 per word, least significant first (same stream as the old long[]). */
	private final int[] words;

	/** Number of bits a single entry takes up */
	private final int bitsPerEntry;

	/** Mask for one entry, e.g. 0b11111 for 5 bits. */
	private final int maxEntryValue;

	/** Number of entries in this array. */
	private final int arraySize;

	/** Number of longs in the vanilla representation. */
	private final int longCount;

	public BitArray(int bitsPerEntryIn, int arraySizeIn) {
		Validate.inclusiveBetween(1L, 32L, (long) bitsPerEntryIn);
		this.arraySize = arraySizeIn;
		this.bitsPerEntry = bitsPerEntryIn;
		this.maxEntryValue = bitsPerEntryIn == 32 ? -1 : (1 << bitsPerEntryIn) - 1;
		this.longCount = MathHelper.roundUp(arraySizeIn * bitsPerEntryIn, 64) / 64;
		this.words = new int[this.longCount * 2];
	}

	/**
	 * Sets the entry at the given location to the given value
	 */
	public void setAt(int index, int value) {
		int bit = index * this.bitsPerEntry;
		int w = bit >>> 5;
		int off = bit & 31;
		int v = value & this.maxEntryValue;
		this.words[w] = this.words[w] & ~(this.maxEntryValue << off) | v << off;
		int over = off + this.bitsPerEntry - 32;
		if (over > 0) {
			this.words[w + 1] = this.words[w + 1] & ~((1 << over) - 1) | v >>> (32 - off);
		}
	}

	/**
	 * Gets the entry at the given index
	 */
	public int getAt(int index) {
		int bit = index * this.bitsPerEntry;
		int w = bit >>> 5;
		int off = bit & 31;
		int v = this.words[w] >>> off;
		if (off + this.bitsPerEntry > 32) {
			v |= this.words[w + 1] << (32 - off);
		}
		return v & this.maxEntryValue;
	}

	/**
	 * The data as the vanilla long array (built on demand), for sending packets.
	 */
	public long[] getBackingLongArray() {
		long[] out = new long[this.longCount];
		for (int i = 0; i < this.longCount; i++) {
			out[i] = ((long) this.words[i * 2 + 1] << 32) | (this.words[i * 2] & 0xFFFFFFFFL);
		}
		return out;
	}

	/** Loads data received in the vanilla long array form. */
	public void setFromLongArray(long[] in) {
		int n = Math.min(in.length, this.longCount);
		for (int i = 0; i < n; i++) {
			long l = in[i];
			this.words[i * 2] = (int) l;
			this.words[i * 2 + 1] = (int) (l >>> 32);
		}
	}

	/** Length of the vanilla long array form. */
	public int getLongCount() {
		return this.longCount;
	}

	public int size() {
		return this.arraySize;
	}
}
