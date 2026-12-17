package net.minecraft.backport.v1_13;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

/** 1.13 turtle shell: a helmet that gives 10 seconds of water breathing, counting down once you go under. */
public class ItemTurtleHelmet extends ItemArmor {

	public ItemTurtleHelmet() {
		super(ItemArmor.ArmorMaterial.TURTLE, 0, EntityEquipmentSlot.HEAD);
	}

	public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (world.isRemote || !(entity instanceof EntityLivingBase)) return;
		EntityLivingBase e = (EntityLivingBase) entity;
		if (e.getItemStackFromSlot(EntityEquipmentSlot.HEAD) != stack) return;
		if (!e.isInsideOfMaterial(Material.WATER)) {
			e.addPotionEffect(new PotionEffect(net.minecraft.init.MobEffects.WATER_BREATHING, 200, 0, false, false));
		}
	}
}
