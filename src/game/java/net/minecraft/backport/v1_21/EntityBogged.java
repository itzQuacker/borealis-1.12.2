package net.minecraft.backport.v1_21;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.21 bogged: a mossy swamp skeleton that shoots poison arrows. Shear it for mushrooms. */
public class EntityBogged extends AbstractSkeleton {

	private static final DataParameter<Boolean> SHEARED = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);

	public EntityBogged(World world) {
		super(world);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(SHEARED, Boolean.FALSE);
	}

	public boolean isSheared() {
		return this.dataManager.get(SHEARED).booleanValue();
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0D);
	}

	protected EntityArrow func_190726_a(float f) {
		EntityArrow a = super.func_190726_a(f);
		if (a instanceof EntityTippedArrow) ((EntityTippedArrow) a).addEffect(new PotionEffect(MobEffects.POISON, 80));
		return a;
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (s.getItem() == Items.SHEARS && !this.isSheared() && this.isEntityAlive()) {
			if (!this.world.isRemote) {
				this.dataManager.set(SHEARED, Boolean.TRUE);
				this.entityDropItem(new ItemStack(this.rand.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM), 1.0F);
				this.entityDropItem(new ItemStack(this.rand.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM), 1.0F);
				s.damageItem(1, player);
			}
			this.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 1.0F, 1.0F);
			return true;
		}
		return super.processInteract(player, hand);
	}

	public void writeEntityToNBT(NBTTagCompound t) {
		super.writeEntityToNBT(t);
		t.setBoolean("sheared", this.isSheared());
	}

	public void readEntityFromNBT(NBTTagCompound t) {
		super.readEntityFromNBT(t);
		this.dataManager.set(SHEARED, Boolean.valueOf(t.getBoolean("sheared")));
	}

	protected void dropFewItems(boolean hit, int looting) {
		int n = this.rand.nextInt(3 + looting);
		if (n > 0) this.entityDropItem(new ItemStack(Items.BONE, n), 0.0F);
		n = this.rand.nextInt(3 + looting);
		if (n > 0) this.entityDropItem(new ItemStack(Items.ARROW, n), 0.0F);
		if (hit && this.rand.nextFloat() < 0.5F + 0.05F * looting) {
			ItemStack a = new ItemStack(Items.TIPPED_ARROW);
			net.minecraft.potion.PotionUtils.addPotionToItemStack(a, net.minecraft.init.PotionTypes.POISON);
			this.entityDropItem(a, 0.0F);
		}
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.bogged.ambient");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get("entity.bogged.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.bogged.death");
	}

	protected SoundEvent func_190727_o() {
		return SoundEvents.ENTITY_SKELETON_STEP;
	}
}
