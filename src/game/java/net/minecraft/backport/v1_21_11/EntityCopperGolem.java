package net.minecraft.backport.v1_21_11;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.21.9 copper golem: made by putting a carved pumpkin on a copper block. It takes items
 * out of nearby copper chests and carries them to an ordinary chest that already holds
 * that item (or an empty one). It oxidizes over time and moves slower; fully oxidized it
 * stands still like a statue. Honeycomb waxes it, an axe scrapes it, lightning cleans it.
 */
public class EntityCopperGolem extends EntityGolem {

	private static final DataParameter<Integer> STAGE = EntityDataManager.<Integer>createKey(12, DataSerializers.VARINT);
	private static final DataParameter<Boolean> WAXED = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
	private static final DataParameter<ItemStack> CARRIED = EntityDataManager.<ItemStack>createKey(14, DataSerializers.OPTIONAL_ITEM_STACK);
	int ageTicks;

	public EntityCopperGolem(World w) {
		super(w);
		this.setSize(0.49F, 0.98F);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(STAGE, Integer.valueOf(0));
		this.dataManager.register(WAXED, Boolean.FALSE);
		this.dataManager.register(CARRIED, ItemStack.field_190927_a);
	}

	public int stage() {
		return this.dataManager.get(STAGE).intValue();
	}

	public boolean waxed() {
		return this.dataManager.get(WAXED).booleanValue();
	}

	public ItemStack carried() {
		return this.dataManager.get(CARRIED);
	}

	void setCarried(ItemStack s) {
		this.dataManager.set(CARRIED, s);
	}

	public void setStage(int s) {
		this.dataManager.set(STAGE, Integer.valueOf(Math.max(0, Math.min(3, s))));
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D - 0.03D * this.stage());
	}

	public boolean statue() {
		return this.stage() == 3;
	}

	protected void initEntityAI() {
		this.tasks.addTask(1, new Sort(this));
		this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 0.8D));
		this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
		this.tasks.addTask(8, new EntityAILookIdle(this));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
	}

	protected boolean isMovementBlocked() {
		return super.isMovementBlocked() || this.statue();
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();
		if (this.world.isRemote || this.waxed()) return;
		if (this.statue()) { // 1.21.9: a fully oxidized golem becomes a statue after a while
			if (++this.ageTicks > 1200 + this.rand.nextInt(1200)) this.becomeStatue();
			return;
		}
		if (++this.ageTicks > 6000 + this.rand.nextInt(6000)) { // oxidizes every 5-10 minutes
			this.ageTicks = 0;
			this.setStage(this.stage() + 1);
		}
	}

	void becomeStatue() {
		net.minecraft.util.math.BlockPos p = new net.minecraft.util.math.BlockPos(this);
		if (!this.world.isAirBlock(p) && !this.world.getBlockState(p).getBlock().isReplaceable(this.world, p)) return;
		net.minecraft.block.Block b = Backport12111.STATUES[3];
		if (b == null) return;
		if (!this.carried().func_190926_b()) this.entityDropItem(this.carried(), 0.5F);
		this.world.setBlockState(p, b.getDefaultState().withProperty(CopperAge.Statue.FACING, net.minecraft.util.EnumFacing.fromAngle(this.rotationYaw))
				.withProperty(CopperAge.Statue.POSE, Integer.valueOf(this.rand.nextInt(4))), 3);
		this.setDead();
	}

	protected boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		Object honeycomb = net.minecraft.backport.v1_15.Backport115.HONEYCOMB;
		if (s.getItem() == honeycomb && !this.waxed()) {
			if (!this.world.isRemote) {
				this.dataManager.set(WAXED, Boolean.TRUE);
				if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			}
			this.spawnParts(EnumParticleTypes.VILLAGER_HAPPY);
			return true;
		}
		if (s.getItem() instanceof ItemAxe && (this.waxed() || this.stage() > 0)) {
			if (!this.world.isRemote) {
				if (this.waxed()) this.dataManager.set(WAXED, Boolean.FALSE);
				else this.setStage(this.stage() - 1);
				s.damageItem(1, player);
			}
			this.spawnParts(EnumParticleTypes.SNOWBALL);
			return true;
		}
		if (s.func_190926_b() && !this.carried().func_190926_b() && !this.world.isRemote) { // take what it carries
			player.setHeldItem(hand, this.carried());
			this.setCarried(ItemStack.field_190927_a);
			return true;
		}
		return super.processInteract(player, hand);
	}

	void spawnParts(EnumParticleTypes t) {
		for (int i = 0; i < 7; i++)
			this.world.spawnParticle(t, this.posX + (this.rand.nextDouble() - 0.5D) * 0.6D, this.posY + this.rand.nextDouble(), this.posZ + (this.rand.nextDouble() - 0.5D) * 0.6D, 0, 0, 0);
	}

	public void onStruckByLightning(EntityLightningBolt bolt) {
		if (!this.world.isRemote) {
			this.setStage(0);
			this.dataManager.set(WAXED, Boolean.FALSE);
		}
	}

	protected void dropFewItems(boolean hit, int looting) {
		this.entityDropItem(new ItemStack(net.minecraft.init.Blocks.PUMPKIN), 0.0F);
		if (!this.carried().func_190926_b()) this.entityDropItem(this.carried(), 0.0F);
	}

	public void writeEntityToNBT(NBTTagCompound t) {
		super.writeEntityToNBT(t);
		t.setInteger("weather_state", this.stage());
		t.setBoolean("waxed", this.waxed());
		if (!this.carried().func_190926_b()) t.setTag("carried", this.carried().writeToNBT(new NBTTagCompound()));
	}

	public void readEntityFromNBT(NBTTagCompound t) {
		super.readEntityFromNBT(t);
		this.setStage(t.getInteger("weather_state"));
		this.dataManager.set(WAXED, Boolean.valueOf(t.getBoolean("waxed")));
		if (t.hasKey("carried")) this.setCarried(new ItemStack(t.getCompoundTag("carried")));
	}

	protected SoundEvent getAmbientSound() {
		return BPSounds.get("entity.copper_golem.step");
	}

	protected SoundEvent getHurtSound(DamageSource s) {
		return BPSounds.get("entity.copper_golem.hurt");
	}

	protected SoundEvent getDeathSound() {
		return BPSounds.get("entity.copper_golem.death");
	}

	// ------------------------------------------------------------------ item sorting

	static IInventory chestAt(World w, BlockPos p) {
		TileEntity te = w.getTileEntity(p);
		return te instanceof TileEntityChest ? (IInventory) te : null;
	}

	/** Walk to a copper chest, take a stack, walk to a matching chest, put it in. */
	static class Sort extends EntityAIBase {
		final EntityCopperGolem g;
		BlockPos target;
		int cooldown, stuck;

		Sort(EntityCopperGolem g) {
			this.g = g;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			if (this.g.statue() || --this.cooldown > 0) return false;
			this.cooldown = 40;
			this.target = this.g.carried().func_190926_b() ? this.findSource() : this.findDest(this.g.carried());
			return this.target != null;
		}

		public boolean continueExecuting() {
			return this.target != null && !this.g.statue() && this.stuck < 200;
		}

		public void startExecuting() {
			this.stuck = 0;
			this.g.getNavigator().tryMoveToXYZ(this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D, 1.0D);
		}

		public void resetTask() {
			this.target = null;
		}

		public void updateTask() {
			this.stuck++;
			if (this.g.getDistanceSqToCenter(this.target) > 4.0D) {
				if (this.g.getNavigator().noPath()) this.g.getNavigator().tryMoveToXYZ(this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D, 1.0D);
				return;
			}
			IInventory inv = chestAt(this.g.world, this.target);
			if (inv != null) {
				if (this.g.carried().func_190926_b()) {
					for (int i = 0; i < inv.getSizeInventory(); i++) {
						ItemStack s = inv.getStackInSlot(i);
						if (s.func_190926_b()) continue;
						this.g.setCarried(inv.decrStackSize(i, 16));
						this.g.playSound(BPSounds.get("entity.copper_golem.item_get"), 1.0F, 1.0F);
						break;
					}
				} else {
					ItemStack left = put(inv, this.g.carried());
					this.g.setCarried(left);
					this.g.playSound(BPSounds.get(left.func_190926_b() ? "entity.copper_golem.item_drop" : "entity.copper_golem.item_no_drop"), 1.0F, 1.0F);
				}
				inv.markDirty();
			}
			this.g.swingArm(EnumHand.MAIN_HAND);
			this.target = null;
		}

		BlockPos findSource() {
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.getAllInBoxMutable(this.g.getPosition().add(-16, -4, -16), this.g.getPosition().add(16, 4, 16))) {
				if (!(this.g.world.getBlockState(p).getBlock() instanceof CopperAge.Chest)) continue;
				IInventory inv = chestAt(this.g.world, p);
				if (inv == null || inv.func_191420_l()) continue;
				double d = p.distanceSq(this.g.getPosition());
				if (d < bd) {
					bd = d;
					best = new BlockPos(p);
				}
			}
			return best;
		}

		BlockPos findDest(ItemStack carrying) {
			BlockPos same = null, empty = null;
			for (BlockPos p : BlockPos.getAllInBoxMutable(this.g.getPosition().add(-16, -4, -16), this.g.getPosition().add(16, 4, 16))) {
				if (this.g.world.getBlockState(p).getBlock() instanceof CopperAge.Chest) continue;
				IInventory inv = chestAt(this.g.world, p);
				if (inv == null) continue;
				boolean has = false, room = false;
				for (int i = 0; i < inv.getSizeInventory(); i++) {
					ItemStack s = inv.getStackInSlot(i);
					if (s.func_190926_b()) room = true;
					else if (s.getItem() == carrying.getItem() && s.getMetadata() == carrying.getMetadata()) {
						has = true;
						if (s.func_190916_E() < s.getMaxStackSize()) room = true;
					}
				}
				if (has && room && same == null) same = new BlockPos(p);
				if (inv.func_191420_l() && empty == null) empty = new BlockPos(p);
			}
			if (same == null && empty == null) { // nowhere to go: put it back in a copper chest
				BlockPos src = this.findSource();
				return src != null ? src : null;
			}
			return same != null ? same : empty;
		}

		static ItemStack put(IInventory inv, ItemStack s) {
			s = s.copy();
			for (int i = 0; i < inv.getSizeInventory() && !s.func_190926_b(); i++) {
				ItemStack t = inv.getStackInSlot(i);
				if (!t.func_190926_b() && t.getItem() == s.getItem() && t.getMetadata() == s.getMetadata() && ItemStack.areItemStackTagsEqual(t, s)) {
					int n = Math.min(s.func_190916_E(), t.getMaxStackSize() - t.func_190916_E());
					t.func_190917_f(n);
					s.func_190918_g(n);
				}
			}
			for (int i = 0; i < inv.getSizeInventory() && !s.func_190926_b(); i++) {
				if (inv.getStackInSlot(i).func_190926_b()) {
					inv.setInventorySlotContents(i, s);
					s = ItemStack.field_190927_a;
				}
			}
			return s;
		}
	}

	/** BlockPumpkin hook: a carved pumpkin placed on a copper block makes a copper golem. */
	public static boolean trySpawn(World w, BlockPos pumpkin) {
		net.minecraft.block.Block below = w.getBlockState(pumpkin.down()).getBlock();
		net.minecraft.block.Block copper = net.minecraft.block.Block.getBlockFromName("copper_block");
		int stage = -1;
		String[] names = { "copper_block", "exposed_copper", "weathered_copper", "oxidized_copper" };
		for (int i = 0; i < 4; i++) {
			net.minecraft.block.Block b = net.minecraft.block.Block.getBlockFromName(names[i]);
			net.minecraft.block.Block wb = net.minecraft.block.Block.getBlockFromName("waxed_" + names[i]);
			if (b != null && (below == b || below == wb)) stage = i;
		}
		if (stage < 0 || copper == null) return false;
		if (w.isRemote) return true;
		w.setBlockToAir(pumpkin);
		w.setBlockToAir(pumpkin.down());
		EntityCopperGolem g = new EntityCopperGolem(w);
		g.setLocationAndAngles(pumpkin.getX() + 0.5D, pumpkin.getY() - 1, pumpkin.getZ() + 0.5D, 0, 0);
		g.setStage(stage);
		w.spawnEntityInWorld(g);
		g.playSound(BPSounds.get("entity.copper_golem.spawn"), 1.0F, 1.0F);
		return true;
	}

	public boolean canDespawn() {
		return false;
	}

	public static boolean isLiving(EntityCreature c) {
		return c != null;
	}
}
