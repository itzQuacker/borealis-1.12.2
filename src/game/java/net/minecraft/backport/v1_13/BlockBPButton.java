package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockButtonWood;
import net.minecraft.block.SoundType;

/** 1.13 buttons for every wood type. */
public class BlockBPButton extends BlockButtonWood {

	public BlockBPButton() {
		super();
		this.setHardness(0.5F);
		this.setSoundType(SoundType.WOOD);
	}
}
