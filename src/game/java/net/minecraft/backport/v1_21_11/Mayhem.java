package net.minecraft.backport.v1_21_11;

import java.util.List;

import com.google.common.collect.Multimap;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 1.21.11 Mounts of Mayhem: spears. */
public final class Mayhem {

	private Mayhem() {
	}

	/** Who each charging spear user has already hit this charge (by entity id). */
	static final java.util.Map<Integer, String> HITS = new java.util.HashMap<Integer, String>();
	static final java.util.Map<Integer, double[]> LAST_POS = new java.util.HashMap<Integer, double[]>();

	public static final String[] SPEAR_TIERS = { "wooden", "stone", "copper", "iron", "golden", "diamond", "netherite" };
	static final Item.ToolMaterial[] MATERIALS = { Item.ToolMaterial.WOOD, Item.ToolMaterial.STONE, Item.ToolMaterial.COPPER, Item.ToolMaterial.IRON, Item.ToolMaterial.GOLD,
			Item.ToolMaterial.DIAMOND, Item.ToolMaterial.NETHERITE };

	/**
	 * Spear: a quick jab with a little extra reach. Hold right-click to level it as a lance:
	 * anything in front of you takes damage that grows with how fast you're moving (sprinting,
	 * riding a horse or flying with elytra), once per target per charge.
	 */
	public static class Spear extends Item {
		final Item.ToolMaterial material;
		final float damage;

		public Spear(Item.ToolMaterial m) {
			this.material = m;
			this.damage = 1.0F + m.getDamageVsEntity();
			this.setMaxStackSize(1);
			this.setMaxDamage(m.getMaxUses());
			this.setCreativeTab(CreativeTabs.COMBAT);
			this.setFull3D();
		}

		public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
			Multimap<String, AttributeModifier> m = super.getItemAttributeModifiers(slot);
			if (slot == EntityEquipmentSlot.MAINHAND) {
				m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getAttributeUnlocalizedName(), new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Weapon modifier", this.damage, 0));
				m.put(SharedMonsterAttributes.ATTACK_SPEED.getAttributeUnlocalizedName(), new AttributeModifier(ATTACK_SPEED_MODIFIER, "Weapon modifier", -1.6D, 0));
			}
			return m;
		}

		public boolean hitEntity(ItemStack s, EntityLivingBase target, EntityLivingBase attacker) {
			s.damageItem(1, attacker);
			return true;
		}

		public int getItemEnchantability() {
			return this.material.getEnchantability();
		}

		public boolean getIsRepairable(ItemStack a, ItemStack b) {
			Item r = this.material.getRepairItem();
			return r != null && b.getItem() == r || super.getIsRepairable(a, b);
		}

		public EnumAction getItemUseAction(ItemStack s) {
			return EnumAction.BOW;
		}

		public int getMaxItemUseDuration(ItemStack s) {
			return 72000;
		}

		public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand hand) {
			p.setActiveHand(hand);
			if (!w.isRemote) HITS.remove(Integer.valueOf(p.getEntityId()));
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, p.getHeldItem(hand));
		}

		/** While charging: hit what's in front, harder the faster you go. */
		public void onUsingTick(ItemStack s, EntityLivingBase user, int left) {
			if (user.world.isRemote || 72000 - left < 8) return;
			Entity mover = user.isRiding() ? user.getLowestRidingEntity() : user;
			// speed from how far the user really moved since last tick: a player's motion fields stay 0 on the
			// server (their client moves them), so they can't be used for players
			Integer key = Integer.valueOf(user.getEntityId());
			double[] last = LAST_POS.get(key);
			long now = user.world.getTotalWorldTime();
			if (LAST_POS.size() > 256) LAST_POS.clear();
			if (last == null || now - (long) last[3] > 3 || now <= (long) last[3]) {
				LAST_POS.put(key, new double[] { mover.posX, mover.posY, mover.posZ, now, 0.0D });
				return;
			}
			double dt = now - (long) last[3], mx = (mover.posX - last[0]) / dt, my = (mover.posY - last[1]) / dt, mz = (mover.posZ - last[2]) / dt;
			// moves reach the server unevenly (0, then two ticks' worth), so use a smoothed speed
			double speed = Math.min(1.2D, last[4] * 0.6D + Math.sqrt(mx * mx + my * my * 0.25D + mz * mz) * 0.4D);
			LAST_POS.put(key, new double[] { mover.posX, mover.posY, mover.posZ, now, speed });
			if (speed < 0.15D) return; // a lance needs speed (sprinting is about 0.28 blocks a tick)
			Vec3d look = user.getLook(1.0F), eye = user.getPositionEyes(1.0F), tip = eye.addVector(look.xCoord * 4.5D, look.yCoord * 4.5D, look.zCoord * 4.5D);
			AxisAlignedBB box = new AxisAlignedBB(eye.xCoord, eye.yCoord, eye.zCoord, tip.xCoord, tip.yCoord, tip.zCoord).expandXyz(0.6D);
			List<EntityLivingBase> hits = user.world.getEntitiesWithinAABB(EntityLivingBase.class, box, e -> e != user && e != mover && !user.isRidingOrBeingRiddenBy(e));
			String done = HITS.containsKey(Integer.valueOf(user.getEntityId())) ? HITS.get(Integer.valueOf(user.getEntityId())) : ",";
			for (EntityLivingBase e : hits) {
				String id = "," + e.getEntityId() + ",";
				if (done.contains(id) || e.getEntityBoundingBox().calculateIntercept(eye, tip) == null && !e.getEntityBoundingBox().intersectsWith(box.contract(0.3D))) continue;
				float dmg = this.damage + (float) (speed * 10.0D * (1.0D + this.material.getDamageVsEntity() * 0.25D));
				DamageSource src = user instanceof EntityPlayer ? DamageSource.causePlayerDamage((EntityPlayer) user) : DamageSource.causeMobDamage(user);
				if (e.attackEntityFrom(src, dmg)) {
					e.knockBack(user, (float) Math.min(2.0D, speed * 2.0D), -look.xCoord, -look.zCoord);
					s.damageItem(1, user);
					user.world.playSound(null, e.posX, e.posY, e.posZ, BPSounds.get("item.spear.hit"), SoundCategory.PLAYERS, 1.0F, 1.0F);
				}
				done += id;
			}
			if (HITS.size() > 256) HITS.clear();
			HITS.put(Integer.valueOf(user.getEntityId()), done);
		}
	}

	// ------------------------------------------------------------------ Lunge (1.21.11)
	public static net.minecraft.enchantment.Enchantment LUNGE;
	static final java.util.Map<Integer, Long> LUNGED = new java.util.HashMap<Integer, Long>();

	public static void registerEnchantments() {
		LUNGE = new net.minecraft.enchantment.Enchantment(net.minecraft.enchantment.Enchantment.Rarity.UNCOMMON, net.minecraft.enchantment.EnumEnchantmentType.BP_SPEAR,
				new EntityEquipmentSlot[] { EntityEquipmentSlot.MAINHAND }) {
			public int getMaxLevel() {
				return 3;
			}

			public int getMinEnchantability(int l) {
				return 5 + (l - 1) * 8;
			}

			public int getMaxEnchantability(int l) {
				return this.getMinEnchantability(l) + 20;
			}
		}.setName("lunge");
		net.minecraft.enchantment.Enchantment.REGISTRY.register(107, new net.minecraft.util.ResourceLocation("lunge"), LUNGE);
	}

	/**
	 * Server side, when a player swings: a spear with Lunge throws them forward
	 * (sent to the client like knockback, so it only happens where this game is the
	 * server). Not in water, while gliding or riding, or when too hungry; costs food.
	 */
	public static void onSwing(net.minecraft.entity.player.EntityPlayerMP p, EnumHand hand) {
		if (LUNGE == null || p.isSpectator()) return;
		ItemStack s = p.getHeldItem(hand);
		if (!(s.getItem() instanceof Spear)) return;
		int lvl = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(LUNGE, s);
		if (lvl <= 0 || p.isInWater() || p.isElytraFlying() || p.isRiding()) return; // as lunge.json
		boolean creative = p.capabilities.isCreativeMode;
		if (!creative && p.getFoodStats().getFoodLevel() < 6) return; // 6 is enough
		long now = p.world.getTotalWorldTime();
		Long last = LUNGED.get(Integer.valueOf(p.getEntityId()));
		if (last != null && now - last.longValue() < 12L && now >= last.longValue()) return;
		LUNGED.put(Integer.valueOf(p.getEntityId()), Long.valueOf(now));
		// lunge.json apply_impulse: 0.458 per level along the look direction, vertical part removed
		Vec3d look = p.getLookVec();
		double v = 0.458D * lvl;
		p.motionX += look.xCoord * v;
		p.motionZ += look.zCoord * v;
		// straight to the player, like knockback: through the entity tracker it went a few ticks
		// later, after the server's own movement had already slowed it twice (a third of the push)
		p.connection.sendPacket(new net.minecraft.network.play.server.SPacketEntityVelocity(p));
		p.velocityChanged = false;
		if (!creative) {
			p.addExhaustion(4.0F * lvl); // 1 hunger per level
			s.damageItem(1, p);
		}
		p.world.playSound(null, p.posX, p.posY, p.posZ, net.minecraft.init.SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.8F, 1.3F);
	}
}
