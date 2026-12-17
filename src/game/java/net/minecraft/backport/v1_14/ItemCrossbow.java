package net.minecraft.backport.v1_14;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * 1.14 crossbow. Hold use to pull it back, let go once it's fully drawn and it
 * stays loaded (with an arrow, or a firework rocket from your off hand) until you
 * shoot. Quick Charge, Multishot and Piercing work like 1.14. Saved in the 1.14
 * format ("Charged", "ChargedProjectiles"), so it stays loaded across reloads.
 */
public class ItemCrossbow extends Item {

	public ItemCrossbow() {
		this.setMaxStackSize(1);
		this.setMaxDamage(326);
		this.setCreativeTab(CreativeTabs.COMBAT);
		this.addPropertyOverride(new ResourceLocation("pull"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, World world, EntityLivingBase e) {
				if (e == null || e.getActiveItemStack() != stack || isCharged(stack)) return 0.0F;
				return (float) (stack.getMaxItemUseDuration() - e.getItemInUseCount()) / (float) chargeTime(stack);
			}
		});
		this.addPropertyOverride(new ResourceLocation("pulling"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, World world, EntityLivingBase e) {
				return e != null && e.isHandActive() && e.getActiveItemStack() == stack && !isCharged(stack) ? 1.0F : 0.0F;
			}
		});
		this.addPropertyOverride(new ResourceLocation("charged"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, World world, EntityLivingBase e) {
				return isCharged(stack) ? 1.0F : 0.0F;
			}
		});
		this.addPropertyOverride(new ResourceLocation("firework"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, World world, EntityLivingBase e) {
				return isCharged(stack) && hasFirework(stack) ? 1.0F : 0.0F;
			}
		});
	}

	/** Ticks to pull it back: 25, minus 5 per level of Quick Charge. */
	public static int chargeTime(ItemStack stack) {
		int q = CrossbowEnchantments.QUICK_CHARGE == null ? 0 : EnchantmentHelper.getEnchantmentLevel(CrossbowEnchantments.QUICK_CHARGE, stack);
		return q >= 5 ? 0 : 25 - 5 * q;
	}

	public static boolean isCharged(ItemStack stack) {
		NBTTagCompound t = stack.getTagCompound();
		return t != null && t.getBoolean("Charged");
	}

	static boolean hasFirework(ItemStack stack) {
		NBTTagCompound t = stack.getTagCompound();
		if (t == null) return false;
		NBTTagList l = t.getTagList("ChargedProjectiles", 10);
		for (int i = 0; i < l.tagCount(); i++) if (new ItemStack(l.getCompoundTagAt(i)).getItem() == Items.FIREWORKS) return true;
		return false;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 72000;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.BOW; // the first-person pull-back animation
	}

	public int getItemEnchantability() {
		return 1;
	}

	public boolean isFull3D() {
		return true;
	}

	/** What the shooter would load: a firework rocket in either hand first, then an arrow. */
	static ItemStack findAmmo(EntityLivingBase shooter) {
		for (EnumHand h : EnumHand.values()) {
			ItemStack s = shooter.getHeldItem(h);
			if (s.getItem() == Items.FIREWORKS) return s;
		}
		for (EnumHand h : EnumHand.values()) {
			ItemStack s = shooter.getHeldItem(h);
			if (s.getItem() instanceof ItemArrow) return s;
		}
		if (shooter instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) shooter;
			for (int i = 0; i < p.inventory.getSizeInventory(); ++i) {
				ItemStack s = p.inventory.getStackInSlot(i);
				if (s.getItem() instanceof ItemArrow) return s;
			}
			if (p.capabilities.isCreativeMode) return new ItemStack(Items.ARROW);
			return ItemStack.field_190927_a;
		}
		return new ItemStack(Items.ARROW); // mobs never run out
	}

	public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);
		if (isCharged(stack)) {
			fire(world, player, hand, stack, hasFirework(stack) ? 1.6F : 3.15F, 1.0F);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
		}
		if (!findAmmo(player).func_190926_b()) {
			player.setActiveHand(hand);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
		}
		return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
	}

	public void onPlayerStoppedUsing(ItemStack stack, World world, EntityLivingBase entity, int timeLeft) {
		int used = this.getMaxItemUseDuration(stack) - timeLeft;
		if (used >= chargeTime(stack) && !isCharged(stack) && load(entity, stack)) {
			world.playSound(null, entity.posX, entity.posY, entity.posZ, SoundEvents.BLOCK_TRIPWIRE_CLICK_ON, SoundCategory.PLAYERS, 1.0F,
					1.0F / (itemRand.nextFloat() * 0.5F + 1.0F) + 0.2F);
		}
	}

	/** Takes ammo (one per shot, three copies with Multishot) and marks the crossbow loaded. */
	static boolean load(EntityLivingBase shooter, ItemStack crossbow) {
		ItemStack ammo = findAmmo(shooter);
		if (ammo.func_190926_b()) return false;
		boolean free = shooter instanceof EntityPlayer ? ((EntityPlayer) shooter).capabilities.isCreativeMode : true;
		boolean multi = CrossbowEnchantments.MULTISHOT != null && EnchantmentHelper.getEnchantmentLevel(CrossbowEnchantments.MULTISHOT, crossbow) > 0;
		NBTTagList list = new NBTTagList();
		ItemStack one = ammo.copy();
		one.func_190920_e(1);
		for (int i = 0; i < (multi ? 3 : 1); i++) list.appendTag(one.writeToNBT(new NBTTagCompound()));
		boolean infinite = free || (ammo.getItem() == Items.ARROW && EnchantmentHelper.getEnchantmentLevel(Enchantments.INFINITY, crossbow) > 0);
		if (!infinite) {
			ammo.func_190918_g(1);
			if (ammo.func_190926_b() && shooter instanceof EntityPlayer) ((EntityPlayer) shooter).inventory.deleteStack(ammo);
		}
		if (!crossbow.hasTagCompound()) crossbow.setTagCompound(new NBTTagCompound());
		crossbow.getTagCompound().setTag("ChargedProjectiles", list);
		crossbow.getTagCompound().setBoolean("Charged", true);
		return true;
	}

	/** Shoots whatever is loaded. Side shots of a Multishot volley go 10 degrees left and right. */
	public static void fire(World world, EntityLivingBase shooter, EnumHand hand, ItemStack crossbow, float velocity, float inaccuracy) {
		NBTTagCompound tag = crossbow.getTagCompound();
		if (tag == null) return;
		NBTTagList list = tag.getTagList("ChargedProjectiles", 10);
		tag.removeTag("ChargedProjectiles");
		tag.setBoolean("Charged", false);
		if (world.isRemote) return;
		float[] angles = { 0.0F, -10.0F, 10.0F };
		int pierce = CrossbowEnchantments.PIERCING == null ? 0 : EnchantmentHelper.getEnchantmentLevel(CrossbowEnchantments.PIERCING, crossbow);
		boolean creative = shooter instanceof EntityPlayer && ((EntityPlayer) shooter).capabilities.isCreativeMode;
		for (int i = 0; i < list.tagCount() && i < 3; i++) {
			ItemStack ammo = new ItemStack(list.getCompoundTagAt(i));
			Vec3d dir = direction(shooter, angles[i]);
			if (ammo.getItem() == Items.FIREWORKS) {
				EntityFireworkRocket rocket = new EntityFireworkRocket(world, shooter.posX, shooter.posY + shooter.getEyeHeight() - 0.15D, shooter.posZ, ammo);
				rocket.bpShootStraight(shooter, dir.xCoord * velocity, dir.yCoord * velocity, dir.zCoord * velocity);
				world.spawnEntityInWorld(rocket);
			} else {
				ItemArrow item = ammo.getItem() instanceof ItemArrow ? (ItemArrow) ammo.getItem() : (ItemArrow) Items.ARROW;
				EntityArrow arrow = item.createArrow(world, ammo, shooter);
				if (shooter instanceof EntityPlayer) arrow.setIsCritical(true);
				arrow.bpPierce = pierce;
				if (creative || i > 0) arrow.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
				arrow.setThrowableHeading(dir.xCoord, dir.yCoord, dir.zCoord, velocity, inaccuracy);
				world.spawnEntityInWorld(arrow);
			}
			world.playSound(null, shooter.posX, shooter.posY, shooter.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1.0F,
					(i == 0 ? 1.0F : i == 1 ? 0.89F : 1.11F) * (1.0F / (itemRand.nextFloat() * 0.4F + 1.2F) + 0.5F));
		}
		crossbow.damageItem(list.tagCount() > 1 ? 3 : 1, shooter);
		if (shooter instanceof EntityPlayer) ((EntityPlayer) shooter).addStat(StatList.getObjectUseStats(crossbow.getItem()));
	}

	private static Vec3d direction(EntityLivingBase e, float yawOffset) {
		float yaw = (e.rotationYaw + yawOffset) * 0.017453292F, pitch = e.rotationPitch * 0.017453292F;
		return new Vec3d(-MathHelper.sin(yaw) * MathHelper.cos(pitch), -MathHelper.sin(pitch), MathHelper.cos(yaw) * MathHelper.cos(pitch));
	}

}
