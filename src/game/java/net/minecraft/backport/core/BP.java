package net.minecraft.backport.core;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.v1_13.BlockBPStairs;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDoor;

/**
 * Shortcuts for registering whole families of blocks (stone sets, wood sets) and
 * their items. Blocks registered here get their item automatically when the eras'
 * items are registered (slabs get a slab item, doors a door item, the rest a plain
 * block item); {@link #noItem} opts a block out.
 */
public final class BP {

	private BP() {
	}

	private static final List<Block> PENDING = new ArrayList<Block>();
	private static final java.util.Set<Block> NO_ITEM = new java.util.HashSet<Block>();

	public static <T extends Block> T reg(BackportIds.Range r, int id, String name, T b) {
		b.setUnlocalizedName(name);
		BackportRegistry.block(r, id, name, b);
		PENDING.add(b);
		return b;
	}

	public static <T extends Block> T noItem(T b) {
		NO_ITEM.add(b);
		return b;
	}

	/** Gives every block registered through BP its item (called once, after all eras' items). */
	public static void registerItems() {
		for (Block b : PENDING) {
			if (NO_ITEM.contains(b)) continue;
			if (b instanceof BlockBPSlab) BackportRegistry.itemBlock(b, new ItemBPSlab((BlockBPSlab) b));
			else if (b instanceof BlockBPDoor) {
				ItemDoor d = new ItemDoor(b);
				d.setUnlocalizedName(b.getUnlocalizedName().substring(5));
				((BlockBPDoor) b).item = BackportRegistry.itemBlock(b, d);
			} else BackportRegistry.itemBlock(b);
		}
		PENDING.clear();
	}

	public static BlockSimple simple(BackportIds.Range r, int id, String name, Material m, MapColor c, float hardness, float resistance, SoundType s) {
		return reg(r, id, name, new BlockSimple(m, c, hardness, resistance, s, CreativeTabs.BUILDING_BLOCKS));
	}

	public static net.minecraft.backport.v1_16.BlockPillar pillar(BackportIds.Range r, int id, String name, Material m, MapColor c, float hardness,
			float resistance, SoundType s) {
		return reg(r, id, name, new net.minecraft.backport.v1_16.BlockPillar(m, c, hardness, resistance, s));
	}

	public static BlockBPStairs stairs(BackportIds.Range r, int id, String name, Block base) {
		return reg(r, id, name, new BlockBPStairs(base.getDefaultState()));
	}

	public static BlockBPSlab slab(BackportIds.Range r, int id, String name, Block base) {
		return reg(r, id, name, new BlockBPSlab(base));
	}

	public static BlockBPWall wall(BackportIds.Range r, int id, String name, Block base) {
		return reg(r, id, name, new BlockBPWall(base));
	}

	/**
	 * Base block plus stairs, slab and (optionally) wall on consecutive ids, named
	 * like vanilla: prefix_stairs, prefix_slab, prefix_wall. Returns {stairs, slab, wall-or-null}.
	 */
	public static Block[] set(BackportIds.Range r, int id, String prefix, Block base, boolean wall) {
		Block[] out = new Block[3];
		out[0] = stairs(r, id, prefix + "_stairs", base);
		out[1] = slab(r, id + 1, prefix + "_slab", base);
		if (wall) out[2] = wall(r, id + 2, prefix + "_wall", base);
		return out;
	}

	public static BlockFence fence(BackportIds.Range r, int id, String name, MapColor c) {
		return reg(r, id, name, new BlockFence(Material.WOOD, c) {
			{
				this.setHardness(2.0F);
				this.setResistance(5.0F);
				this.setSoundType(SoundType.WOOD);
			}
		});
	}

	public static BlockFenceGate gate(BackportIds.Range r, int id, String name) {
		return reg(r, id, name, new BlockFenceGate(BlockPlanks.EnumType.OAK) {
			{
				this.setHardness(2.0F);
				this.setResistance(5.0F);
				this.setSoundType(SoundType.WOOD);
			}
		});
	}

	public static BlockBPDoor door(BackportIds.Range r, int id, String name, Material m, float hardness, SoundType s) {
		return reg(r, id, name, new BlockBPDoor(m, hardness, s));
	}

}
