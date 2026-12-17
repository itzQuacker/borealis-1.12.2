package net.minecraft.backport.v1_14;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;

/** The 1.14 crossbow enchantments (registered from Enchantment.registerEnchantments as ids 100-102). */
public final class CrossbowEnchantments {

	public static Enchantment QUICK_CHARGE, MULTISHOT, PIERCING;

	private CrossbowEnchantments() {
	}

	public static void register() {
		EntityEquipmentSlot[] hands = { EntityEquipmentSlot.MAINHAND, EntityEquipmentSlot.OFFHAND };
		QUICK_CHARGE = new Ench(Enchantment.Rarity.UNCOMMON, hands, "quick_charge", 3, 12, 20, 50);
		MULTISHOT = new Ench(Enchantment.Rarity.RARE, hands, "multishot", 1, 20, 0, 50);
		PIERCING = new Ench(Enchantment.Rarity.COMMON, hands, "piercing", 4, 1, 10, 50);
		Enchantment.REGISTRY.register(100, new ResourceLocation("quick_charge"), QUICK_CHARGE);
		Enchantment.REGISTRY.register(101, new ResourceLocation("multishot"), MULTISHOT);
		Enchantment.REGISTRY.register(102, new ResourceLocation("piercing"), PIERCING);
	}

	static class Ench extends Enchantment {
		private final int max, base, perLevel, range;

		Ench(Enchantment.Rarity rarity, EntityEquipmentSlot[] slots, String name, int max, int base, int perLevel, int range) {
			super(rarity, EnumEnchantmentType.CROSSBOW, slots);
			this.setName(name);
			this.max = max;
			this.base = base;
			this.perLevel = perLevel;
			this.range = range;
		}

		public int getMaxLevel() {
			return this.max;
		}

		public int getMinEnchantability(int level) {
			return this.base + (level - 1) * this.perLevel;
		}

		public int getMaxEnchantability(int level) {
			return this == PIERCING ? 50 : this.getMinEnchantability(level) + this.range;
		}

		/** Multishot and Piercing don't go together. */
		protected boolean canApplyTogether(Enchantment other) {
			if ((this == MULTISHOT && other == PIERCING) || (this == PIERCING && other == MULTISHOT)) return false;
			return super.canApplyTogether(other);
		}
	}
}
