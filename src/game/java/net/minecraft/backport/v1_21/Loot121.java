package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.21 trial chamber loot: what trial spawners and vaults hand out, and the gear ominous spawners give their mobs. */
public final class Loot121 {

	private Loot121() {
	}

	static void pop(World w, BlockPos p, ItemStack s) {
		if (s.func_190926_b()) return;
		EntityItem e = new EntityItem(w, p.getX() + 0.5D, p.getY() + 1.1D, p.getZ() + 0.5D, s);
		e.motionX = (w.rand.nextDouble() - 0.5D) * 0.2D;
		e.motionY = 0.3D;
		e.motionZ = (w.rand.nextDouble() - 0.5D) * 0.2D;
		w.spawnEntityInWorld(e);
		w.playSound(null, p, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.8F, 0.8F);
	}

	/** One reward per player who helped beat the wave. */
	public static void ejectSpawnerReward(World w, BlockPos p, boolean ominous) {
		EaglercraftRandom r = w.rand;
		if (r.nextInt(ominous ? 2 : 4) == 0) pop(w, p, new ItemStack(ominous ? Backport121.OMINOUS_TRIAL_KEY : Backport121.TRIAL_KEY));
		int roll = r.nextInt(ominous ? 6 : 8);
		ItemStack s;
		switch (roll) {
		case 0:
			s = new ItemStack(Items.EMERALD, 2 + r.nextInt(3));
			break;
		case 1:
			s = new ItemStack(Items.ARROW, 4 + r.nextInt(5));
			break;
		case 2:
			s = new ItemStack(Items.IRON_INGOT, 1 + r.nextInt(2));
			break;
		case 3:
			s = new ItemStack(Backport121.WIND_CHARGE, 2 + r.nextInt(4));
			break;
		case 4:
			s = ominous ? new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)) : new ItemStack(Items.BREAD, 1 + r.nextInt(3));
			break;
		case 5:
			s = ominous ? Items121.OminousBottle.of(r.nextInt(5)) : new ItemStack(Items.COOKED_CHICKEN, 1 + r.nextInt(3));
			break;
		case 6:
			s = new ItemStack(Items.GOLDEN_CARROT, 1 + r.nextInt(2));
			break;
		default:
			s = new ItemStack(Items.SPECKLED_MELON, 1 + r.nextInt(2));
		}
		pop(w, p, s);
	}

	/** What a vault gives (several of these, one at a time). */
	public static void ejectVaultReward(World w, BlockPos p, boolean ominous) {
		EaglercraftRandom r = w.rand;
		ItemStack s;
		int roll = r.nextInt(100);
		if (!ominous) {
			if (roll < 15) s = new ItemStack(Items.EMERALD, 2 + r.nextInt(3));
			else if (roll < 27) s = new ItemStack(Items.ARROW, 2 + r.nextInt(7));
			else if (roll < 37) s = new ItemStack(Items.IRON_INGOT, 1 + r.nextInt(3));
			else if (roll < 45) s = new ItemStack(Backport121.WIND_CHARGE, 4 + r.nextInt(9));
			else if (roll < 52) s = new ItemStack(Items.DIAMOND, 1 + r.nextInt(2));
			else if (roll < 60) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.BOOK), 20, true);
			else if (roll < 66) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(net.minecraft.backport.v1_14.Backport114.CROSSBOW), 15, true);
			else if (roll < 72) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.IRON_CHESTPLATE), 15, true);
			else if (roll < 77) s = new ItemStack(Items.GOLDEN_APPLE);
			else if (roll < 82) s = new ItemStack(Items.SHIELD);
			else if (roll < 87) s = new ItemStack(net.minecraft.backport.v1_20.Backport120.trim("bolt"));
			else if (roll < 91) s = new ItemStack(Backport121.MUSIC_DISC_PRECIPICE);
			else if (roll < 95) s = new ItemStack(Items.DIAMOND_AXE);
			else s = new ItemStack(Items.EMERALD, 4 + r.nextInt(5));
		} else {
			if (roll < 15) s = new ItemStack(Items.EMERALD, 4 + r.nextInt(7));
			else if (roll < 25) s = new ItemStack(Items.DIAMOND, 2 + r.nextInt(2));
			else if (roll < 33) s = new ItemStack(Backport121.WIND_CHARGE, 8 + r.nextInt(5));
			else if (roll < 43) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.BOOK), 30, true);
			else if (roll < 50) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.DIAMOND_CHESTPLATE), 30, true);
			else if (roll < 57) s = EnchantmentHelper.addRandomEnchantment(r, new ItemStack(Items.DIAMOND_AXE), 30, true);
			else if (roll < 63) s = new ItemStack(net.minecraft.backport.v1_20.Backport120.trim("flow"));
			else if (roll < 69) s = Items121.OminousBottle.of(r.nextInt(5));
			else if (roll < 75) s = new ItemStack(Items.GOLDEN_APPLE, 1 + r.nextInt(2));
			else if (roll < 79) s = new ItemStack(Items.GOLDEN_APPLE, 1, 1);
			else if (roll < 84) s = new ItemStack(Backport121.MUSIC_DISC_CREATOR);
			else if (roll < 88) s = new ItemStack(Item.getItemFromBlock(Backport121.HEAVY_CORE));
			else if (roll < 94) s = new ItemStack(net.minecraft.init.Blocks.EMERALD_BLOCK);
			else s = new ItemStack(net.minecraft.init.Blocks.DIAMOND_BLOCK);
		}
		if (s.func_190926_b()) s = new ItemStack(Items.EMERALD, 2);
		pop(w, p, s);
	}

	/** Mobs from an ominous trial spawner come armed. */
	public static void ominousGear(EntityLiving l, EaglercraftRandom r) {
		Item[][] armour = { { Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS },
				{ Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS },
				{ Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS } };
		Item[] set = armour[r.nextInt(3)];
		EntityEquipmentSlot[] slots = { EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET };
		for (int i = 0; i < 4; i++) if (r.nextBoolean()) l.setItemStackToSlot(slots[i], new ItemStack(set[i]));
		if (!(l instanceof net.minecraft.entity.monster.AbstractSkeleton) && r.nextBoolean())
			l.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(r.nextBoolean() ? Items.IRON_SWORD : Items.STONE_AXE));
	}
}
