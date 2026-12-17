package net.minecraft.backport.v1_13;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/** 1.13 stripped logs, bark-on-all-sides wood and stripped wood: a log you can place on any axis. */
public class BlockBPWood extends BlockRotatedPillar {

	/** The 1.12 planks variant (0 oak ... 5 dark oak) this wood belongs to. */
	public final int planks;

	public BlockBPWood(MapColor color, int planks) {
		super(Material.WOOD, color);
		this.planks = planks;
		this.setHardness(2.0F);
		this.setSoundType(SoundType.WOOD);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}
}
