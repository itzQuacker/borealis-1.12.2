package borealis.client.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagString;

/**
 * Maces don't exist in 1.12.2: newer servers send them as a stand-in axe
 * named "Mace" (often keeping the real item id in its data). This spots
 * those so they get the mace texture instead of looking like an axe.
 */
public final class Maces {

	private Maces() {
	}

	public static boolean isMace(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		if (s.hasDisplayName() && isMaceName(s.getDisplayName())) return true;
		NBTTagCompound t = s.getTagCompound();
		return t != null && hasMaceId(t, 0);
	}

	/**
	 * Has the newer-version enchantment {@code id} ("wind_burst", "breach", "density").
	 * They don't exist in 1.12, so the server's version translation keeps them in the
	 * item's data or writes them into its lore ("Wind Burst I"): look for either.
	 */
	public static boolean hasEnchant(ItemStack s, String id) {
		if (InvUtil.isEmpty(s) || s.getTagCompound() == null) return false;
		String t = s.getTagCompound().toString().toLowerCase();
		return t.contains(id) || t.contains(id.replace('_', ' '));
	}

	/** "Mace", "1.21 Mace", "Mace of Doom"... but not words that only contain it, like "Grimace". */
	private static boolean isMaceName(String name) {
		String n = name.replaceAll("§.", "").toLowerCase();
		int i = n.indexOf("mace");
		while (i >= 0) {
			boolean start = i == 0 || !Character.isLetter(n.charAt(i - 1));
			boolean end = i + 4 >= n.length() || !Character.isLetter(n.charAt(i + 4));
			if (start && end) return true;
			i = n.indexOf("mace", i + 1);
		}
		return false;
	}

	/** The original item id ("minecraft:mace") kept anywhere in the stand-in's data. */
	private static boolean hasMaceId(NBTTagCompound t, int depth) {
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagString) {
				if ("minecraft:mace".equals(((NBTTagString) b).getString())) return true;
			} else if (b instanceof NBTTagCompound && depth < 3) {
				if (hasMaceId((NBTTagCompound) b, depth + 1)) return true;
			}
		}
		return false;
	}
}
