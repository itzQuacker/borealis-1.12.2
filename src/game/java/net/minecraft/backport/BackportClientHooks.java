package net.minecraft.backport;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;

/** Lists the eras fill in at startup for client-side colouring (kept free of client classes so the server can touch it). */
public final class BackportClientHooks {

	private BackportClientHooks() {
	}

	/** Leaves tinted with the biome's foliage colour (1.19 mangrove leaves...). */
	public static final List<Block> FOLIAGE_TINTED = new ArrayList<Block>();

	/** Tinted with the 1.21.5 dry foliage colour (leaf litter). */
	public static final List<Block> DRY_FOLIAGE_TINTED = new ArrayList<Block>();
}
