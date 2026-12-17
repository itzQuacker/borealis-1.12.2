package net.minecraft.backport.v1_17;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.util.DamageSource;

/** 1.17 freezing in powder snow: 1 damage every 2 seconds once fully frozen; skeletons turn into strays. */
public final class Freezing {

	private Freezing() {
	}

	public static final DamageSource FREEZE = new DamageSource("freeze") {
		{
			this.setDamageBypassesArmor();
		}
	};

	static boolean immune(Entity e) {
		if (e instanceof EntityStray || e instanceof EntitySnowman || e instanceof EntityPolarBear) return true;
		if (e instanceof EntityPlayer && (((EntityPlayer) e).capabilities.isCreativeMode || ((EntityPlayer) e).isSpectator())) return true;
		if (e instanceof EntityLivingBase) { // any piece of leather armour keeps you from freezing
			for (EntityEquipmentSlot s : new EntityEquipmentSlot[] { EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS,
					EntityEquipmentSlot.FEET }) {
				net.minecraft.item.Item i = ((EntityLivingBase) e).getItemStackFromSlot(s).getItem();
				if (i instanceof ItemArmor && ((ItemArmor) i).getArmorMaterial() == ItemArmor.ArmorMaterial.LEATHER) return true;
			}
		}
		return false;
	}

	public static void frozen(Entity e) {
		if (!(e instanceof EntityLivingBase) || immune(e)) return;
		if (e.ticksExisted % 40 == 0) e.attackEntityFrom(FREEZE, e instanceof EntitySnowman ? 5.0F : 1.0F);
		if (e instanceof EntitySkeleton && ++e.bpFrozenLong > 300) {
			EntityStray s = new EntityStray(e.world);
			s.copyLocationAndAnglesFrom(e);
			s.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ((EntitySkeleton) e).getHeldItemMainhand());
			e.world.spawnEntityInWorld(s);
			e.setDead();
		}
	}

}
