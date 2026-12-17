package net.minecraft.backport.core;

import net.minecraft.block.state.IBlockState;

/**
 * A backport block that can hold water in the same space (1.13 waterlogging):
 * kelp, seagrass, sea pickles in water. While waterlogged it counts as a full
 * water source for swimming, drowning, fog and how the water around it draws.
 */
public interface Waterlogged {

	boolean isWaterlogged(IBlockState state);
}
