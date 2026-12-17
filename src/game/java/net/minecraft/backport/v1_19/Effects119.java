package net.minecraft.backport.v1_19;

import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** 1.19: the Darkness effect (id 33) and the Swift Sneak enchantment (id 103). */
public final class Effects119 {

	public static Potion DARKNESS;
	public static Enchantment SWIFT_SNEAK;

	private Effects119() {
	}

	static class Dark extends Potion {
		Dark() {
			super(true, 2696993);
			this.setPotionName("effect.darkness");
			this.bpIcon = new ResourceLocation("textures/mob_effect/darkness.png");
		}

		public boolean isReady(int duration, int amplifier) {
			return false;
		}
	}

	public static void registerEffects() {
		DARKNESS = new Dark();
		Potion.REGISTRY.register(33, new ResourceLocation("darkness"), DARKNESS);
		Backport119.DARKNESS = DARKNESS;
	}

	public static void registerEnchantments() {
		SWIFT_SNEAK = new Enchantment(Enchantment.Rarity.VERY_RARE, EnumEnchantmentType.ARMOR_LEGS, new EntityEquipmentSlot[] { EntityEquipmentSlot.LEGS }) {
			{
				this.setName("swiftSneak");
			}

			public int getMaxLevel() {
				return 3;
			}

			public int getMinEnchantability(int level) {
				return level * 25;
			}

			public int getMaxEnchantability(int level) {
				return this.getMinEnchantability(level) + 50;
			}

			/** Only found in ancient city chests. */
			public boolean isTreasureEnchantment() {
				return true;
			}
		};
		Enchantment.REGISTRY.register(103, new ResourceLocation("swift_sneak"), SWIFT_SNEAK);
	}

	/** How much of normal speed you keep while sneaking: 30%, plus 15% per level of Swift Sneak. */
	public static double sneakSpeed() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || SWIFT_SNEAK == null) return 0.3D;
		int lvl = EnchantmentHelper.getMaxEnchantmentLevel(SWIFT_SNEAK, mc.player);
		return Math.min(1.0D, 0.3D + 0.15D * lvl);
	}

	/** 0..1: how dark Darkness makes things right now (it fades in and out, and pulses). */
	public static float darkness(Entity e, float partialTicks) {
		if (DARKNESS == null || !(e instanceof EntityLivingBase)) return 0.0F;
		PotionEffect p = ((EntityLivingBase) e).getActivePotionEffect(DARKNESS);
		if (p == null) return 0.0F;
		int left = p.getDuration();
		float fade = Math.min(1.0F, left / 20.0F);
		float t = e.ticksExisted + partialTicks;
		float dp = (float) net.minecraft.client.gui.BPOptions.get(net.minecraft.client.gui.BPOptions.DARKNESS_PULSING).get(); // accessibility: Darkness Pulsing
		float pulse = 1.0F - dp * 0.45F * (1.0F - MathHelper.cos(t * (float) Math.PI / 40.0F));
		return MathHelper.clamp(fade * pulse, 0.0F, 1.0F);
	}
}
