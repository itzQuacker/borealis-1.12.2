package net.minecraft.backport.v1_15.mob;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;

/**
 * 1.15 beehive / bee nest contents: up to 3 bees stay inside (saved as NBT, not in
 * the world). Bees come out after a while if it's day and dry; a bee that came
 * home with nectar adds one honey level (0-5).
 */
public class TileEntityBeehive extends TileEntity implements ITickable {

	static final int CAPACITY = 3;

	private static class Resident {
		NBTTagCompound bee;
		int ticks, minTicks;
		boolean nectar;
	}

	private final List<Resident> bees = new ArrayList<Resident>();
	private int honey;

	public int getHoney() {
		return this.honey;
	}

	public void setHoney(int h) {
		this.honey = Math.max(0, Math.min(5, h));
		this.markDirty();
		if (this.world != null) {
			IBlockState s = this.world.getBlockState(this.pos);
			if (s.getBlock() instanceof BlockBeehive) {
				boolean full = this.honey >= 5;
				if (((Boolean) s.getValue(BlockBeehive.FULL)).booleanValue() != full) this.world.setBlockState(this.pos, s.withProperty(BlockBeehive.FULL, Boolean.valueOf(full)), 3);
			}
		}
	}

	public boolean isFull() {
		return this.bees.size() >= CAPACITY;
	}

	public int beeCount() {
		return this.bees.size();
	}

	/** A bee arrives home: it leaves the world and waits inside. */
	public boolean tryEnter(EntityBee bee) {
		if (this.isFull() || this.world == null || this.world.isRemote) return false;
		Resident r = new Resident();
		r.nectar = bee.hasNectar();
		bee.setNectar(false);
		bee.hivePos = this.pos;
		r.bee = new NBTTagCompound();
		bee.writeToNBTOptional(r.bee);
		r.minTicks = r.nectar ? 2400 : 600;
		this.bees.add(r);
		bee.setDead();
		this.world.playSound(null, this.pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.4F, 1.4F);
		this.markDirty();
		return true;
	}

	/** Adds a bee that was never in the world (bee nests in new chunks). */
	public void addNewBee(NBTTagCompound beeNbt) {
		if (this.isFull()) return;
		Resident r = new Resident();
		r.bee = beeNbt;
		r.minTicks = 600;
		this.bees.add(r);
		this.markDirty();
	}

	/** Lets every bee out; angry ones go after the given target. */
	public void releaseAll(EntityLivingBase angryAt) {
		for (int i = this.bees.size() - 1; i >= 0; i--) {
			EntityBee b = release(this.bees.get(i), true);
			if (b != null && angryAt != null) b.angerAt(angryAt);
		}
	}

	private EntityBee release(Resident r, boolean force) {
		EnumFacing f = this.world.getBlockState(this.pos).getBlock() instanceof BlockBeehive
				? (EnumFacing) this.world.getBlockState(this.pos).getValue(BlockBeehive.FACING) : EnumFacing.NORTH;
		BlockPos out = this.pos.offset(f);
		if (!force && !this.world.isAirBlock(out)) return null;
		Entity e = EntityList.createEntityFromNBT(r.bee, this.world);
		if (!(e instanceof EntityBee)) {
			this.bees.remove(r);
			return null;
		}
		EntityBee bee = (EntityBee) e;
		bee.setLocationAndAngles(out.getX() + 0.5D, out.getY() + 0.1D, out.getZ() + 0.5D, f.getHorizontalAngle(), 0.0F);
		bee.hivePos = this.pos;
		bee.stayOut(400);
		this.bees.remove(r);
		this.world.spawnEntityInWorld(bee);
		if (r.nectar) this.setHoney(this.honey + 1);
		this.world.playSound(null, this.pos, SoundEvents.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 0.4F, 1.4F);
		this.markDirty();
		return bee;
	}

	public void update() {
		if (this.world == null || this.world.isRemote) return;
		boolean goOut = this.world.isDaytime() && !this.world.isRaining();
		for (int i = this.bees.size() - 1; i >= 0; i--) {
			Resident r = this.bees.get(i);
			if (++r.ticks > r.minTicks && goOut) release(r, false);
		}
	}

	public void readFromNBT(NBTTagCompound c) {
		super.readFromNBT(c);
		this.bees.clear();
		NBTTagList list = c.getTagList("Bees", 10);
		for (int i = 0; i < list.tagCount(); i++) {
			NBTTagCompound t = list.getCompoundTagAt(i);
			Resident r = new Resident();
			r.bee = t.getCompoundTag("EntityData");
			r.ticks = t.getInteger("TicksInHive");
			r.minTicks = t.getInteger("MinOccupationTicks");
			r.nectar = t.getBoolean("HasNectar");
			this.bees.add(r);
		}
		this.honey = c.getInteger("HoneyLevel");
	}

	public NBTTagCompound writeToNBT(NBTTagCompound c) {
		super.writeToNBT(c);
		NBTTagList list = new NBTTagList();
		for (Resident r : this.bees) {
			NBTTagCompound t = new NBTTagCompound();
			t.setTag("EntityData", r.bee);
			t.setInteger("TicksInHive", r.ticks);
			t.setInteger("MinOccupationTicks", r.minTicks);
			t.setBoolean("HasNectar", r.nectar);
			list.appendTag(t);
		}
		c.setTag("Bees", list);
		c.setInteger("HoneyLevel", this.honey);
		return c;
	}
}
