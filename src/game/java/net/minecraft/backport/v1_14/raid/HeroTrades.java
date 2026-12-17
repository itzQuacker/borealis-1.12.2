package net.minecraft.backport.v1_14.raid;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

/**
 * Hero of the Village (1.14): villagers sell to the hero for less. The hero gets
 * discounted copies of the trades; using a copy also uses up the real trade.
 */
public final class HeroTrades {

	private HeroTrades() {
	}

	static class Discounted extends MerchantRecipe {
		final MerchantRecipe original;

		Discounted(MerchantRecipe original, ItemStack buy1) {
			super(buy1, original.getSecondItemToBuy(), original.getItemToSell(), original.getToolUses(), original.getMaxTradeUses());
			this.original = original;
		}
	}

	public static MerchantRecipeList forPlayer(EntityVillager villager, MerchantRecipeList list, EntityPlayer player) {
		if (list == null || player == null || RaidEffects.HERO_OF_THE_VILLAGE == null) return list;
		PotionEffect hero = player.getActivePotionEffect(RaidEffects.HERO_OF_THE_VILLAGE);
		if (hero == null) return list;
		double cut = 0.3D + 0.0625D * hero.getAmplifier();
		MerchantRecipeList out = new MerchantRecipeList();
		for (MerchantRecipe r : list) {
			ItemStack buy = r.getItemToBuy().copy();
			int price = buy.func_190916_E();
			buy.func_190920_e(Math.max(1, price - Math.max(1, (int) Math.floor(cut * price))));
			out.add(new Discounted(r, buy));
		}
		return out;
	}

	/** Called when a trade is used: the hero's copy counts the use, and so does the villager's real trade. */
	public static MerchantRecipe used(MerchantRecipe recipe) {
		if (recipe instanceof Discounted) {
			recipe.incrementToolUses();
			return ((Discounted) recipe).original;
		}
		return recipe;
	}
}
