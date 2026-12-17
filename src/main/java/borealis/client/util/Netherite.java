package borealis.client.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagString;

/**
 * Netherite doesn't exist in 1.12.2: newer servers send netherite swords,
 * tools and armour as stand-ins (usually the diamond ones) named
 * "Netherite ...", often keeping the real item id in the data. This spots
 * those so they get netherite textures, in the inventory and when worn.
 */
public final class Netherite {

	private Netherite() {
	}

	public static boolean isNetherite(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		if (s.hasDisplayName() && s.getDisplayName().replaceAll("§.", "").toLowerCase().contains("netherite")) return true;
		NBTTagCompound t = s.getTagCompound();
		return t != null && hasId(t, 0);
	}

	/** An original item id like "minecraft:netherite_sword" anywhere in the stand-in's data. */
	private static boolean hasId(NBTTagCompound t, int depth) {
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagString) {
				if (((NBTTagString) b).getString().startsWith("minecraft:netherite_")) return true;
			} else if (b instanceof NBTTagCompound && depth < 3) {
				if (hasId((NBTTagCompound) b, depth + 1)) return true;
			}
		}
		return false;
	}
}
