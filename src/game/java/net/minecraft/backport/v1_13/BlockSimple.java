package net.minecraft.backport.v1_13;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/** A plain full block (dried kelp block and other simple cubes). */
public class BlockSimple extends Block {

	public BlockSimple(Material material, MapColor color, float hardness, float resistance, SoundType sound, CreativeTabs tab) {
		super(material, color);
		this.setHardness(hardness);
		this.setResistance(resistance);
		this.setSoundType(sound);
		this.setCreativeTab(tab);
	}

	/** Makes the block glow (0-15). */
	public BlockSimple light(int level) {
		this.setLightLevel(level / 15.0F);
		return this;
	}
}
