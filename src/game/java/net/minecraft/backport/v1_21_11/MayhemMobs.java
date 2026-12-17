package net.minecraft.backport.v1_21_11;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** 1.21.11 desert mobs: the parched (skeleton) and the camel husk (undead camel ridden by a husk). */
public final class MayhemMobs {

	private MayhemMobs() {
	}

	/** Parched: a dried-out desert skeleton whose arrows give Weakness. Doesn't burn in daylight. */
	public static class Parched extends AbstractSkeleton {
		public Parched(World w) {
			super(w);
		}

		protected void applyEntityAttributes() {
			super.applyEntityAttributes();
			this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0D);
		}

		/** Dried out already: the sun doesn't set it alight (only lava and fire do). */
		public void onLivingUpdate() {
			boolean wasBurning = this.isBurning();
			super.onLivingUpdate();
			if (!wasBurning && this.isBurning() && !this.isInLava() && this.world.isDaytime()) this.extinguish();
		}

		protected EntityArrow func_190726_a(float f) {
			EntityArrow a = super.func_190726_a(f);
			if (a instanceof EntityTippedArrow) ((EntityTippedArrow) a).addEffect(new PotionEffect(MobEffects.WEAKNESS, 200));
			return a;
		}

		protected SoundEvent getAmbientSound() {
			return BPSounds.get("entity.parched.ambient");
		}

		protected SoundEvent getHurtSound(DamageSource s) {
			return BPSounds.get("entity.parched.hurt");
		}

		protected SoundEvent getDeathSound() {
			return BPSounds.get("entity.parched.death");
		}

		protected SoundEvent func_190727_o() {
			return SoundEvents.ENTITY_SKELETON_STEP;
		}
	}

	/** Camel husk: an undead camel that spawns in deserts with a husk (sometimes a parched) on its back. */
	public static class CamelHusk extends net.minecraft.backport.v1_20.mob.EntityCamel {
		public CamelHusk(World w) {
			super(w);
		}

		public boolean isEntityUndead() {
			return true;
		}

		protected void applyEntityAttributes() {
			super.applyEntityAttributes();
			this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(32.0D);
		}

		public net.minecraft.entity.IEntityLivingData onInitialSpawn(net.minecraft.world.DifficultyInstance d, net.minecraft.entity.IEntityLivingData data) {
			data = super.onInitialSpawn(d, data);
			if (!this.world.isRemote) {
				EntityLiving rider = this.rand.nextInt(4) == 0 ? new Parched(this.world)
						: (EntityLiving) net.minecraft.entity.EntityList.createEntityByIDFromName(new net.minecraft.util.ResourceLocation("husk"), this.world);
				if (rider != null) {
					rider.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, 0);
					rider.onInitialSpawn(d, null);
					if (!(rider instanceof Parched) && this.rand.nextInt(2) == 0)
						rider.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(Backport12111.SPEARS[this.rand.nextInt(4)]));
					this.world.spawnEntityInWorld(rider);
					rider.startRiding(this);
				}
			}
			return data;
		}

		protected SoundEvent getAmbientSound() {
			return BPSounds.get("entity.camel_husk.ambient");
		}

		protected SoundEvent getHurtSound(DamageSource s) {
			return BPSounds.get("entity.camel_husk.hurt");
		}

		protected SoundEvent getDeathSound() {
			return BPSounds.get("entity.camel_husk.death");
		}

		public boolean getCanSpawnHere() {
			return this.world.getDifficulty() != net.minecraft.world.EnumDifficulty.PEACEFUL && this.world.canSeeSky(new net.minecraft.util.math.BlockPos(this))
					&& !this.world.isDaytime() && super.getCanSpawnHere();
		}

		protected boolean canDespawn() {
			return !this.isTame();
		}
	}

	/** 1.21.11 zombie horsemen: now and then a zombie spawns under the open sky riding a zombie horse, with an iron spear. */
	public static void maybeHorseman(net.minecraft.entity.monster.EntityZombie z, net.minecraft.world.DifficultyInstance d) {
		if (z.getClass() != net.minecraft.entity.monster.EntityZombie.class || z.isChild() || z.isRiding() || z.world.isRemote) return;
		if (Backport12111.SPEARS[3] == null || z.world.rand.nextFloat() >= 0.03F) return;
		if (!z.world.canSeeSky(new net.minecraft.util.math.BlockPos(z))) return;
		net.minecraft.entity.passive.EntityZombieHorse h = new net.minecraft.entity.passive.EntityZombieHorse(z.world);
		h.setLocationAndAngles(z.posX, z.posY, z.posZ, z.rotationYaw, 0.0F);
		h.onInitialSpawn(d, null);
		h.setGrowingAge(0);
		z.world.spawnEntityInWorld(h);
		z.startRiding(h);
		z.setItemStackToSlot(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(Backport12111.SPEARS[3]));
		z.setDropChance(net.minecraft.inventory.EntityEquipmentSlot.MAINHAND, 0.085F);
	}
}
