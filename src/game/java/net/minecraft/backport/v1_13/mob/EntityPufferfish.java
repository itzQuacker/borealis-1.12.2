package net.minecraft.backport.v1_13.mob;

import java.util.List;
import net.minecraft.backport.core.BPWaterMob;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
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
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.13 pufferfish: puffs up (in two steps) when someone comes close, and a puffed-up one poisons whoever touches it. */
public class EntityPufferfish extends BPWaterMob {

	private static final DataParameter<Integer> PUFF = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);
	private int puffTimer, deflateTimer;

	public EntityPufferfish(World world) {
		super(world);
		this.setSize(0.7F, 0.7F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(PUFF, Integer.valueOf(0));
	}

	public int getPuff() {
		return ((Integer) this.dataManager.get(PUFF)).intValue();
	}

	private void setPuff(int p) {
		this.dataManager.set(PUFF, Integer.valueOf(p));
	}

	protected void initEntityAI() {
		this.tasks.addTask(4, new EntityAIWander(this, 1.0D, 20));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(3.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.5D);
	}

	public void onUpdate() {
		if (!this.world.isRemote && this.isEntityAlive() && this.isServerWorld()) {
			boolean threat = false;
			List<EntityLivingBase> near = this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.getEntityBoundingBox().expandXyz(2.0D));
			for (EntityLivingBase e : near) {
				if (e == this || e instanceof EntityPufferfish || e instanceof BPWaterMob) continue;
				if (e instanceof EntityPlayer && (((EntityPlayer) e).capabilities.isCreativeMode || ((EntityPlayer) e).isSpectator())) continue;
				threat = true;
			}
			if (threat) {
				this.deflateTimer = 0;
				if (getPuff() == 0 || ++this.puffTimer > 40) {
					if (getPuff() < 2) {
						setPuff(getPuff() + 1);
						this.playSound(SoundEvents.ENTITY_GUARDIAN_FLOP, 1.0F, 1.6F);
					}
					this.puffTimer = 0;
				}
			} else if (getPuff() > 0 && ++this.deflateTimer > 60) {
				setPuff(getPuff() - 1);
				this.deflateTimer = 0;
			}
			if (getPuff() > 0) {
				for (EntityLivingBase e : this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.getEntityBoundingBox().expandXyz(0.3D))) {
					if (e == this || e instanceof BPWaterMob) continue;
					if (e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isCreativeMode) continue;
					if (e.attackEntityFrom(DamageSource.causeMobDamage(this), 1 + getPuff())) e.addPotionEffect(new PotionEffect(MobEffects.POISON, 60 * getPuff(), 0));
				}
			}
		}
		super.onUpdate();
	}

	protected void dropFewItems(boolean wasRecentlyHit, int looting) {
		this.entityDropItem(new ItemStack(Items.FISH, 1, 3), 0.0F);
	}

	public void writeEntityToNBT(NBTTagCompound c) {
		super.writeEntityToNBT(c);
		c.setInteger("PuffState", getPuff());
	}

	public void readEntityFromNBT(NBTTagCompound c) {
		super.readEntityFromNBT(c);
		setPuff(Math.max(0, Math.min(2, c.getInteger("PuffState"))));
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_GUARDIAN_FLOP;
	}

	public net.minecraft.item.Item bpBucket() {
		return net.minecraft.backport.v1_13.Backport113.PUFFERFISH_BUCKET;
	}
}
