package net.minecraft.backport.v1_16;

import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemPickaxe;

/** 1.12 keeps the pickaxe and axe constructors protected; these open them for netherite. */
public final class NetheriteTools {

	private NetheriteTools() {
	}

	public static class Pickaxe extends ItemPickaxe {
		public Pickaxe() {
			super(Item.ToolMaterial.NETHERITE);
		}
	}

	public static class Axe extends ItemAxe {
		public Axe() {
			super(Item.ToolMaterial.NETHERITE);
		}
	}
}
