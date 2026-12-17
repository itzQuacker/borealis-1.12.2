package net.minecraft.backport.v1_17.mob;

import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** 1.17 glow squid: a squid that glows in the dark depths and drops glow ink sacs. */
public class EntityGlowSquid extends EntitySquid {

	public EntityGlowSquid(World world) {
		super(world);
	}

	public boolean getCanSpawnHere() {
		BlockPos p = new BlockPos(this);
		return p.getY() < 40 && this.world.getLightFromNeighbors(p) == 0 && this.world.getBlockState(p).getMaterial() == net.minecraft.block.material.Material.WATER;
	}

	protected void dropFewItems(boolean byPlayer, int looting) {
		this.entityDropItem(new net.minecraft.item.ItemStack(net.minecraft.backport.v1_17.Backport117.GLOW_INK_SAC, 1 + this.rand.nextInt(3 + looting)), 0.0F);
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote && this.rand.nextInt(10) == 0) {
			this.world.spawnParticle(EnumParticleTypes.SPELL_MOB, this.posX + (this.rand.nextDouble() - 0.5D) * this.width, this.posY + this.rand.nextDouble() * this.height,
					this.posZ + (this.rand.nextDouble() - 0.5D) * this.width, 0.3D, 1.0D, 0.75D);
		}
	}
}
