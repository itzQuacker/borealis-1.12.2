package borealis.client.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * Crossbows don't exist in 1.12.2: newer servers send them as a stand-in
 * (a bow named like "1.14 Crossbow", keeping the crossbow's data). This
 * spots those so they get crossbow textures: pulling back, and loaded
 * with an arrow or a firework.
 */
public final class Crossbows {

	private Crossbows() {
	}

	public static boolean isCrossbow(ItemStack s) {
		if (InvUtil.isEmpty(s)) return false;
		if (s.hasDisplayName() && s.getDisplayName().toLowerCase().contains("crossbow")) return true;
		NBTTagCompound t = s.getTagCompound();
		return t != null && find(t, "ChargedProjectiles", 0) != null;
	}

	/** 0 = not loaded, 0.5 = loaded with an arrow, 1 = loaded with a firework. */
	public static float charge(ItemStack s) {
		NBTTagCompound t = s.getTagCompound();
		if (t == null) return 0;
		NBTTagCompound owner = owner(t, "Charged", 0);
		NBTBase projectiles = find(t, "ChargedProjectiles", 0);
		boolean loaded = owner != null && owner.getBoolean("Charged");
		if (projectiles instanceof NBTTagList && ((NBTTagList) projectiles).tagCount() > 0) {
			loaded = true;
			NBTBase first = ((NBTTagList) projectiles).get(0);
			if (first instanceof NBTTagCompound && ((NBTTagCompound) first).getString("id").contains("firework")) return 1.0F;
		}
		return loaded ? 0.5F : 0;
	}

	/** The compound (anywhere in the item data) that holds {@code key}, or null. */
	private static NBTTagCompound owner(NBTTagCompound t, String key, int depth) {
		if (t.hasKey(key)) return t;
		if (depth >= 3) return null;
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagCompound) {
				NBTTagCompound r = owner((NBTTagCompound) b, key, depth + 1);
				if (r != null) return r;
			}
		}
		return null;
	}

	/** Finds a tag anywhere in the item data (stand-ins sometimes tuck the original away). */
	private static NBTBase find(NBTTagCompound t, String key, int depth) {
		if (t.hasKey(key)) return t.getTag(key);
		if (depth >= 3) return null;
		for (String k : t.getKeySet()) {
			NBTBase b = t.getTag(k);
			if (b instanceof NBTTagCompound) {
				NBTBase r = find((NBTTagCompound) b, key, depth + 1);
				if (r != null) return r;
			}
		}
		return null;
	}
}
