package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/** 1.13 trapdoors for every wood type (1.12 only had oak). */
public class BlockBPTrapDoor extends BlockTrapDoor {

	public BlockBPTrapDoor() {
		super(Material.WOOD);
		this.setHardness(3.0F);
		this.setSoundType(SoundType.WOOD);
		this.disableStats();
	}
}
