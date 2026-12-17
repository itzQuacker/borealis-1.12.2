package net.minecraft.backport.v1_16;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/** A block placed along an axis: 1.16 nether stems and hyphae, basalt. */
public class BlockPillar extends BlockRotatedPillar {

	public BlockPillar(Material material, MapColor color, float hardness, float resistance, SoundType sound) {
		super(material, color);
		this.setHardness(hardness);
		this.setResistance(resistance);
		this.setSoundType(sound);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}
}
