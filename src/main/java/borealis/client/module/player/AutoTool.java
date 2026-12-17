package borealis.client.module.player;

import java.util.Collection;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceResult;

/** Switches to the fastest tool in your hotbar for the block you're mining (and back afterwards). */
public class AutoTool extends Module {

	private final Setting switchBack = addCheck("Switch back after", true);
	private final Setting backDelay = addSlider("Switch back delay (ticks)", 5, 0, 40, true);
	private final Setting saveTools = addCheck("Don't use almost-broken tools", true);
	private final Setting minDurability = addSlider("Keep durability above", 10, 1, 100, true);
	private final Setting weapon = addCheck("Best weapon when attacking", false);

	private int prevSlot = -1, idle;

	public AutoTool() {
		super("AutoTool", "Picks the best tool for the block you mine", Category.PLAYER);
	}

	private boolean usable(ItemStack s) {
		if (!saveTools.getValBoolean() || !s.isItemStackDamageable()) return true;
		return s.getMaxDamage() - s.getItemDamage() > minDurability.getValDouble();
	}

	private static float speed(ItemStack s, IBlockState st) {
		if (InvUtil.isEmpty(s)) return 1;
		float v = s.getStrVsBlock(st);
		int eff = EnchantmentHelper.getEnchantmentLevel(Enchantments.EFFICIENCY, s);
		if (v > 1 && eff > 0) v += eff * eff + 1;
		return v;
	}

	@Override
	public void onUpdate() {
		if (mc.player == null || mc.currentScreen != null) return;
		RayTraceResult r = mc.objectMouseOver;
		boolean mining = mc.gameSettings.keyBindAttack.isKeyDown() && r != null && r.typeOfHit == RayTraceResult.Type.BLOCK;
		if (mining) {
			idle = 0;
			IBlockState st = mc.world.getBlockState(r.getBlockPos());
			int cur = mc.player.inventory.currentItem, best = cur;
			float bestSpeed = speed(mc.player.inventory.getStackInSlot(cur), st);
			for (int i = 0; i < 9; i++) {
				ItemStack s = mc.player.inventory.getStackInSlot(i);
				if (InvUtil.isEmpty(s) || !usable(s)) continue;
				float v = speed(s, st);
				if (v > bestSpeed + 0.01F) {
					bestSpeed = v;
					best = i;
				}
			}
			if (best != cur) {
				if (prevSlot < 0) prevSlot = cur;
				mc.player.inventory.currentItem = best;
			}
		} else if (prevSlot >= 0) {
			if (!switchBack.getValBoolean()) {
				prevSlot = -1;
			} else if (++idle > backDelay.getValDouble()) {
				mc.player.inventory.currentItem = prevSlot;
				prevSlot = -1;
			}
		}
	}

	private static double damage(ItemStack s) {
		if (InvUtil.isEmpty(s)) return 1;
		double d = 1;
		Collection<AttributeModifier> mods = s.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(SharedMonsterAttributes.ATTACK_DAMAGE.getAttributeUnlocalizedName());
		for (AttributeModifier m : mods) d += m.getAmount();
		d += EnchantmentHelper.getEnchantmentLevel(Enchantments.SHARPNESS, s) * 0.5 + 0.5;
		return d;
	}

	@Override
	public void onAttack(Entity target) {
		if (!weapon.getValBoolean() || !(target instanceof EntityLivingBase)) return;
		int cur = mc.player.inventory.currentItem, best = cur;
		double bestDmg = damage(mc.player.inventory.getStackInSlot(cur));
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			double d = damage(s);
			if (d > bestDmg + 0.01 && usable(s)) {
				bestDmg = d;
				best = i;
			}
		}
		if (best != cur) {
			if (prevSlot < 0) prevSlot = cur;
			idle = 0;
			mc.player.inventory.currentItem = best;
		}
	}
}
