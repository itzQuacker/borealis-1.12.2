package net.minecraft.backport.core;

/**
 * Fixed numeric id ranges for everything the backport adds.
 *
 * Ids are saved in worlds, so a block keeps its number for good: give each new
 * block an explicit id inside its era's range and never renumber or reuse one.
 *
 * Why these numbers:
 *  - blocks 0-255 and items 256-452 and 2256-2267 (the music discs) are vanilla 1.12.2;
 *  - a block's item uses the same number as the block, so block ids must avoid
 *    vanilla item ids too;
 *  - 1000-4095 fits the vanilla 1.12.2 save format (the "Add" nibble) and the
 *    network format, so nothing about real servers or old worlds changes;
 *  - 4096-65535 also works now (saved in the new "Add2" array) but needs
 *    this client to read the world, so it's kept as spare room.
 * Items that aren't blocks go from 5000 up; 1.12.2 item ids go up to 32767.
 * Entities start at 1000 (vanilla 1.12.2 stops at 200).
 */
public final class BackportIds {

	/** An inclusive id range owned by one update. */
	public static final class Range {
		public final String era;
		public final int first, last;

		Range(String era, int first, int last) {
			this.era = era;
			this.first = first;
			this.last = last;
		}

		public boolean contains(int id) {
			return id >= this.first && id <= this.last;
		}

		public String toString() {
			return this.era + " " + this.first + "-" + this.last;
		}
	}

	// ---- blocks (and their items) ----
	public static final Range BLOCKS_1_13 = new Range("1.13", 1000, 1149);
	public static final Range BLOCKS_1_14 = new Range("1.14", 1150, 1299);
	public static final Range BLOCKS_1_15 = new Range("1.15", 1300, 1339);
	public static final Range BLOCKS_1_16 = new Range("1.16", 1340, 1549);
	public static final Range BLOCKS_1_17_1_18 = new Range("1.17/1.18", 1550, 1849);
	public static final Range BLOCKS_1_19 = new Range("1.19", 1850, 1999);
	public static final Range BLOCKS_1_20 = new Range("1.20", 2000, 2199);
	// 2200-2299 left empty: vanilla items 2256-2267 (music discs) live there
	public static final Range BLOCKS_1_21 = new Range("1.21", 2300, 2599);
	public static final Range BLOCKS_1_21_11 = new Range("1.21.11", 2600, 2699);
	public static final Range BLOCKS_26_3 = new Range("26.3", 2700, 2999);

	// ---- items that aren't blocks ----
	public static final Range ITEMS_1_13 = new Range("1.13", 5000, 5199);
	public static final Range ITEMS_1_14 = new Range("1.14", 5200, 5399);
	public static final Range ITEMS_1_15 = new Range("1.15", 5400, 5449);
	public static final Range ITEMS_1_16 = new Range("1.16", 5450, 5699);
	public static final Range ITEMS_1_17_1_18 = new Range("1.17/1.18", 5700, 5899);
	public static final Range ITEMS_1_19 = new Range("1.19", 5900, 6049);
	public static final Range ITEMS_1_20 = new Range("1.20", 6050, 6299);
	public static final Range ITEMS_1_21 = new Range("1.21", 6300, 6599);
	public static final Range ITEMS_1_21_11 = new Range("1.21.11", 6600, 6799);
	public static final Range ITEMS_26_3 = new Range("26.3", 6800, 6999);

	// ---- entities ----
	public static final Range ENTITIES_1_13 = new Range("1.13", 1000, 1019);
	public static final Range ENTITIES_1_14 = new Range("1.14", 1020, 1049);
	public static final Range ENTITIES_1_15 = new Range("1.15", 1050, 1059);
	public static final Range ENTITIES_1_16 = new Range("1.16", 1060, 1089);
	public static final Range ENTITIES_1_17_1_18 = new Range("1.17/1.18", 1090, 1119);
	public static final Range ENTITIES_1_19 = new Range("1.19", 1120, 1149);
	public static final Range ENTITIES_1_20 = new Range("1.20", 1150, 1169);
	public static final Range ENTITIES_1_21 = new Range("1.21", 1170, 1209);
	public static final Range ENTITIES_1_21_11 = new Range("1.21.11", 1210, 1239);
	public static final Range ENTITIES_26_3 = new Range("26.3", 1240, 1269);

	private BackportIds() {
	}

	/** Vanilla 1.12.2 item ids a backport block's item must not take. */
	public static boolean isVanillaItemId(int id) {
		return (id >= 256 && id <= 452) || (id >= 2256 && id <= 2267);
	}
}
