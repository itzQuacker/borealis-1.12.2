package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockPackedIce;
import net.minecraft.block.SoundType;

/** 1.13 blue ice: even more slippery than packed ice, and it never melts. */
public class BlockBlueIce extends BlockPackedIce {

	public BlockBlueIce() {
		super();
		this.slipperiness = 0.989F;
		this.setHardness(2.8F);
		this.setSoundType(SoundType.GLASS);
	}
}
