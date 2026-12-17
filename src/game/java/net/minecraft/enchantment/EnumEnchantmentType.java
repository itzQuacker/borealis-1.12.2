package net.minecraft.enchantment;

import net.minecraft.block.BlockPumpkin;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemElytra;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemSkull;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

public enum EnumEnchantmentType {
	BP_MACE { // Backport (1.21)
		public boolean canEnchantItem(Item itemIn) {
			return itemIn != null && itemIn == net.minecraft.backport.v1_21.Backport121.MACE;
		}
	},
	BP_SPEAR { // Borealis (1.21.11)
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof net.minecraft.backport.v1_21_11.Mayhem.Spear;
		}
	},
	CROSSBOW { // Backport (1.14)
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof net.minecraft.backport.v1_14.ItemCrossbow;
		}
	},
	ALL {
		public boolean canEnchantItem(Item itemIn) {
			for (EnumEnchantmentType enumenchantmenttype : EnumEnchantmentType.values()) {
				if (enumenchantmenttype != EnumEnchantmentType.ALL && enumenchantmenttype.canEnchantItem(itemIn)) {
					return true;
				}
			}

			return false;
		}
	},
	ARMOR {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemArmor;
		}
	},
	ARMOR_FEET {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemArmor && ((ItemArmor) itemIn).armorType == EntityEquipmentSlot.FEET;
		}
	},
	ARMOR_LEGS {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemArmor && ((ItemArmor) itemIn).armorType == EntityEquipmentSlot.LEGS;
		}
	},
	ARMOR_CHEST {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemArmor && ((ItemArmor) itemIn).armorType == EntityEquipmentSlot.CHEST;
		}
	},
	ARMOR_HEAD {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemArmor && ((ItemArmor) itemIn).armorType == EntityEquipmentSlot.HEAD;
		}
	},
	WEAPON {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemSword;
		}
	},
	DIGGER {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemTool;
		}
	},
	FISHING_ROD {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemFishingRod;
		}
	},
	BREAKABLE {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn.isDamageable();
		}
	},
	BOW {
		public boolean canEnchantItem(Item itemIn) {
			return itemIn instanceof ItemBow;
		}
	},
	WEARABLE {
		public boolean canEnchantItem(Item itemIn) {
			boolean flag = itemIn instanceof ItemBlock && ((ItemBlock) itemIn).getBlock() instanceof BlockPumpkin;
			return itemIn instanceof ItemArmor || itemIn instanceof ItemElytra || itemIn instanceof ItemSkull || flag;
		}
	};

	private EnumEnchantmentType() {
	}

	/**
	 * Return true if the item passed can be enchanted by a enchantment of this
	 * type.
	 */
	public abstract boolean canEnchantItem(Item itemIn);
}
