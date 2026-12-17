package net.minecraft.backport.v1_21;

import javax.annotation.Nullable;

import net.minecraft.backport.core.BPProjectile;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

/**
 * 1.21 wind charge: bursts on whatever it hits, flinging everything near it away
 * (including you, if you're close: aim at your feet to launch yourself, and you take
 * no fall damage from the height it gave you). It opens or closes doors, trapdoors and
 * gates and flips buttons and levers, but breaks no blocks. Breezes shoot a weaker one.
 */
public class EntityWindCharge extends EntityThrowable implements BPProjectile {

	public boolean fromBreeze;

	public EntityWindCharge(World world) {
		super(world);
		this.setSize(0.3125F, 0.3125F);
	}

	public EntityWindCharge(World world, EntityLivingBase thrower) {
		super(world, thrower);
		this.setSize(0.3125F, 0.3125F);
		this.fromBreeze = thrower instanceof EntityBreeze;
	}

	protected float getGravityVelocity() {
		return 0.0F; // flies straight
	}

	public void onUpdate() {
		super.onUpdate();
		if (this.world.isRemote) this.world.spawnParticle(EnumParticleTypes.CLOUD, this.posX, this.posY, this.posZ, 0, 0, 0);
		if (!this.world.isRemote && this.ticksExisted > 200) this.setDead();
	}

	protected void onImpact(RayTraceResult r) {
		if (this.world.isRemote) return;
		if (r.entityHit != null && r.entityHit == this.getThrower()) return;
		if (r.entityHit instanceof EntityWindCharge) return;
		if (r.entityHit != null) r.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, this.getThrower()), 1.0F);
		double x = r.hitVec.xCoord, y = r.hitVec.yCoord, z = r.hitVec.zCoord;
		burst(this.world, x, y, z, this.getThrower(), this.fromBreeze ? 2.0F : 2.4F);
		this.setDead();
	}

	/** The wind burst: pushes entities in {@code radius} away and toggles nearby doors, gates, trapdoors, buttons and levers. */
	public static void burst(World w, double x, double y, double z, @Nullable Entity thrower, float radius) {
		w.playSound(null, x, y, z, BPSounds.get("entity.wind_charge.wind_burst"), SoundCategory.NEUTRAL, 1.0F, 0.9F + w.rand.nextFloat() * 0.2F);
		if (w instanceof net.minecraft.world.WorldServer)
			((net.minecraft.world.WorldServer) w).spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, x, y, z, 1, 0, 0, 0, 0.0D);
		for (Entity e : w.getEntitiesWithinAABBExcludingEntity(null, new AxisAlignedBB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius))) {
			if (e instanceof EntityWindCharge || (e instanceof EntityPlayer && ((EntityPlayer) e).capabilities.isFlying)) continue;
			double dx = e.posX - x, dy = e.posY + e.height * 0.5D - y, dz = e.posZ - z;
			double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d > radius) continue;
			double f = (1.0D - d / radius) * (e == thrower ? 1.6D : 1.1D);
			if (d < 1.0E-4D) dy = 1;
			else {
				dx /= d;
				dy /= d;
				dz /= d;
			}
			e.motionX += dx * f;
			e.motionY += Math.max(0.3D, dy * f + 0.3D);
			e.motionZ += dz * f;
			e.fallDistance = 0; // the launch doesn't count toward fall damage
			e.velocityChanged = true;
		}
		BlockPos c = new BlockPos(x, y, z);
		for (BlockPos p : BlockPos.getAllInBoxMutable(c.add(-1, -1, -1), c.add(1, 1, 1))) toggle(w, new BlockPos(p));
	}

	static void toggle(World w, BlockPos p) {
		IBlockState s = w.getBlockState(p);
		Block b = s.getBlock();
		if (b instanceof BlockDoor && b != net.minecraft.init.Blocks.IRON_DOOR) {
			BlockPos lower = s.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER ? p : p.down();
			IBlockState l = w.getBlockState(lower);
			if (l.getBlock() == b) w.setBlockState(lower, l.cycleProperty(BlockDoor.OPEN), 10);
		} else if (b instanceof BlockTrapDoor && b != net.minecraft.init.Blocks.IRON_TRAPDOOR) {
			w.setBlockState(p, s.cycleProperty(BlockTrapDoor.OPEN), 2);
		} else if (b instanceof BlockFenceGate) {
			w.setBlockState(p, s.cycleProperty(BlockFenceGate.OPEN), 10);
		} else if (b instanceof BlockButton || b instanceof BlockLever) {
			b.onBlockActivated(w, p, s, null, net.minecraft.util.EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
		}
	}
}
