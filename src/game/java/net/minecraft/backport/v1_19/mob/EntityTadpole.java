package net.minecraft.backport.v1_19.mob;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.backport.core.BPWaterMob;
import net.minecraft.backport.v1_19.Backport119;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.19 tadpole: hatches from frogspawn and grows into a frog after 20 minutes (slimeballs speed it up). */
public class EntityTadpole extends BPWaterMob {

	public static final int GROW_TIME = 24000;
	private int age;

	public EntityTadpole(World world) {
		super(world);
		this.setSize(0.4F, 0.3F);
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new EntityAIAvoidEntity<EntityPlayer>(this, EntityPlayer.class, 6.0F, 1.6D, 1.4D));
		this.tasks.addTask(4, new EntityAIWander(this, 1.0D, 20));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(6.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.7D);
	}

	public net.minecraft.item.Item bpBucket() {
		return Backport119.TADPOLE_BUCKET;
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		if (s.getItem() == Items.SLIME_BALL) {
			if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			this.age += GROW_TIME / 10;
			this.world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, this.posX, this.posY + 0.3D, this.posZ, 0, 0, 0);
			return true;
		}
		return super.processInteract(player, hand);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (!this.world.isRemote && ++this.age >= GROW_TIME) growUp();
	}

	void growUp() {
		EntityFrog f = new EntityFrog(this.world);
		f.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
		f.onInitialSpawn(this.world.getDifficultyForLocation(this.getPosition()), null);
		if (this.hasCustomName()) f.setCustomNameTag(this.getCustomNameTag());
		f.enablePersistence();
		this.playSound(BPSounds.get("entity.tadpole.grow_up"), 0.15F, 1.0F);
		this.world.spawnEntityInWorld(f);
		this.setDead();
	}

	protected int maxAirOutOfWater() {
		return 300;
	}

	public boolean getCanSpawnHere() {
		return false; // only hatched from frogspawn
	}

	protected boolean canDespawn() {
		return false;
	}

	public void writeEntityToNBT(NBTTagCompound tag) {
		super.writeEntityToNBT(tag);
		tag.setInteger("Age", this.age);
	}

	public void readEntityFromNBT(NBTTagCompound tag) {
		super.readEntityFromNBT(tag);
		this.age = tag.getInteger("Age");
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return BPSounds.get("entity.tadpole.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.tadpole.death");
	}

	protected float getSoundVolume() {
		return 0.3F;
	}
}
