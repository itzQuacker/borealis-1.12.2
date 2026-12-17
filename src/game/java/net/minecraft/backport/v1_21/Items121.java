package net.minecraft.backport.v1_21;

import java.util.List;

import javax.annotation.Nullable;

import com.google.common.collect.Multimap;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/** 1.21 items with behaviour: mace, wind charge, ominous bottle. */
public final class Items121 {

	private Items121() {
	}

	/**
	 * Mace: 6 damage; hit something while falling more than 1.5 blocks for a smash attack
	 * that adds 4 damage per block for the first 3 blocks, 2 per block for the next 5 and 1
	 * after that (Density adds 0.5 per block per level), cancels your fall damage, and knocks
	 * back everything around the target. Wind Burst launches you up again afterwards.
	 */
	public static class Mace extends Item {
		public Mace() {
			this.setMaxStackSize(1);
			this.setMaxDamage(500);
			this.setCreativeTab(CreativeTabs.COMBAT);
		}

		public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
			Multimap<String, AttributeModifier> m = super.getItemAttributeModifiers(slot);
			if (slot == EntityEquipmentSlot.MAINHAND) {
				m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getAttributeUnlocalizedName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", 5.0D, 0));
				m.put(SharedMonsterAttributes.ATTACK_SPEED.getAttributeUnlocalizedName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -3.4D, 0));
			}
			return m;
		}

		public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
			stack.damageItem(1, attacker);
			return true;
		}

		public boolean getIsRepairable(ItemStack a, ItemStack b) {
			return b.getItem() == Backport121.BREEZE_ROD;
		}

		public int getItemEnchantability() {
			return 15;
		}
	}

	public static float smashBonus(EntityPlayer p, Entity target, boolean charged) {
		ItemStack s = p.getHeldItemMainhand();
		if (Backport121.MACE == null || s.getItem() != Backport121.MACE || p.fallDistance <= 1.5F || p.isElytraFlying()) return 0.0F;
		float d = p.fallDistance, bonus;
		if (d <= 3.0F) bonus = 4.0F * d;
		else if (d <= 8.0F) bonus = 12.0F + 2.0F * (d - 3.0F);
		else bonus = 22.0F + (d - 8.0F);
		if (Effects121.DENSITY != null) bonus += 0.5F * EnchantmentHelper.getEnchantmentLevel(Effects121.DENSITY, s) * d;
		if (Effects121.BREACH != null && target instanceof EntityLivingBase) // Breach: armour protects less
			bonus += 0.15F * EnchantmentHelper.getEnchantmentLevel(Effects121.BREACH, s) * ((EntityLivingBase) target).getTotalArmorValue();
		return bonus;
	}

	public static void afterSmash(EntityPlayer p, Entity target) {
		World w = p.world;
		ItemStack s = p.getHeldItemMainhand();
		boolean heavy = p.fallDistance > 5.0F;
		w.playSound(null, target.posX, target.posY, target.posZ, BPSounds.get(heavy ? "item.mace.smash_ground_heavy" : "item.mace.smash_ground"),
				SoundCategory.PLAYERS, 1.0F, 1.0F);
		// everything near the target is knocked back
		for (EntityLivingBase e : w.getEntitiesWithinAABB(EntityLivingBase.class, target.getEntityBoundingBox().expandXyz(3.5D), e -> e != p && e != target)) {
			double dx = e.posX - target.posX, dz = e.posZ - target.posZ, dist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
			double k = (3.5D - dist) * 0.7D * (1.0D - e.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).getAttributeValue());
			if (k <= 0) continue;
			e.motionX += dx / dist * k;
			e.motionY += 0.7D * k / 2.45D;
			e.motionZ += dz / dist * k;
			e.velocityChanged = true;
		}
		p.fallDistance = 0;
		p.motionY = 0.01D;
		int burst = Effects121.WIND_BURST == null ? 0 : EnchantmentHelper.getEnchantmentLevel(Effects121.WIND_BURST, s);
		if (burst > 0) {
			p.motionY = 0.7D + 0.35D * burst;
			EntityWindCharge.burst(w, p.posX, p.posY, p.posZ, null, 2.0F);
		}
		p.velocityChanged = true;
		if (p instanceof EntityPlayerMP) ((EntityPlayerMP) p).connection.sendPacket(new net.minecraft.network.play.server.SPacketEntityVelocity(p));
	}

	/** Wind charge: throw it (half a second cooldown). */
	public static class WindCharge extends Item {
		public WindCharge() {
			this.setCreativeTab(CreativeTabs.COMBAT);
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			ItemStack s = player.getHeldItem(hand);
			world.playSound(null, player.posX, player.posY, player.posZ, BPSounds.get("entity.wind_charge.throw"), SoundCategory.NEUTRAL, 0.5F, 0.6F);
			player.getCooldownTracker().setCooldown(this, 10);
			if (!world.isRemote) {
				EntityWindCharge c = new EntityWindCharge(world, player);
				c.setHeadingFromThrower(player, player.rotationPitch, player.rotationYaw, 0.0F, 1.5F, 1.0F);
				world.spawnEntityInWorld(c);
			}
			if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
		}
	}

	/** Ominous bottle: drink it for Bad Omen (level I-V from the bottle). */
	public static class OminousBottle extends Item {
		public OminousBottle() {
			this.setCreativeTab(CreativeTabs.BREWING);
		}

		static int level(ItemStack s) {
			return s.hasTagCompound() ? Math.max(0, Math.min(4, s.getTagCompound().getInteger("ominous_bottle_amplifier"))) : 0;
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			player.setActiveHand(hand);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
		}

		public EnumAction getItemUseAction(ItemStack s) {
			return EnumAction.DRINK;
		}

		public int getMaxItemUseDuration(ItemStack s) {
			return 32;
		}

		public ItemStack onItemUseFinish(ItemStack s, World world, EntityLivingBase e) {
			if (!world.isRemote && Effects121.BAD_OMEN() != null) e.addPotionEffect(new PotionEffect(Effects121.BAD_OMEN(), 120000, level(s), false, true));
			world.playSound(null, e.posX, e.posY, e.posZ, BPSounds.get("item.ominous_bottle.dispose"), SoundCategory.PLAYERS, 1.0F, 1.0F);
			if (!(e instanceof EntityPlayer) || !((EntityPlayer) e).capabilities.isCreativeMode) s.func_190918_g(1);
			return s;
		}

		public void addInformation(ItemStack s, @Nullable World world, List<String> tip, ITooltipFlag flag) {
			tip.add(TextFormatting.BLUE + "Bad Omen " + new String[] { "I", "II", "III", "IV", "V" }[level(s)] + " (100:00)");
		}

		public static ItemStack of(int amplifier) {
			ItemStack s = new ItemStack(Backport121.OMINOUS_BOTTLE);
			s.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
			s.getTagCompound().setInteger("ominous_bottle_amplifier", amplifier);
			return s;
		}
	}

	static AxisAlignedBB around(Entity e, double r) {
		return e.getEntityBoundingBox().expandXyz(r);
	}
}
