package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/** 1.13 pressure plates for every wood type. */
public class BlockBPPressurePlate extends BlockPressurePlate {

	public BlockBPPressurePlate() {
		super(Material.WOOD, BlockPressurePlate.Sensitivity.EVERYTHING);
		this.setHardness(0.5F);
		this.setSoundType(SoundType.WOOD);
	}
}
