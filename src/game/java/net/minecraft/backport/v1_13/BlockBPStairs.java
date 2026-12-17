package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;

/** Stairs made from any block state (1.13 prismarine stairs and later ones). */
public class BlockBPStairs extends BlockStairs {

	public BlockBPStairs(IBlockState modelState) {
		super(modelState);
		this.useNeighborBrightness = true;
	}
}
