package net.minecraft.backport.v1_16;

import net.minecraft.block.BlockTorch;
import net.minecraft.block.SoundType;

/** 1.16 soul torch: a dimmer (10) blue torch. */
public class BlockSoulTorch extends BlockTorch {

	public BlockSoulTorch() {
		super();
		this.setHardness(0.0F);
		this.setLightLevel(10.0F / 15.0F);
		this.setSoundType(SoundType.WOOD);
	}
}
