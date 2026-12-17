package net.minecraft.backport.v1_20;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.backport.core.BPSounds;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/** 1.20.5 Armored Paws: the armadillo, its scutes and wolf armour. */
public final class Mobs1205 {

	private Mobs1205() {
	}

	public static Item ARMADILLO_SCUTE, WOLF_ARMOR;

	/** Wolf armour: 64 durability; can be dyed like leather. */
	public static class WolfArmor extends Item {
		public WolfArmor() {
			this.addPropertyOverride(new ResourceLocation("dyed"), (stack, world, holder) -> {
				NBTTagCompound d = stack.getSubCompound("display");
				return d != null && d.hasKey("color", 99) ? 1.0F : 0.0F;
			});
			this.setMaxStackSize(1);
			this.setMaxDamage(64);
			this.setCreativeTab(CreativeTabs.COMBAT);
		}
	}

	/**
	 * Armadillo: rolls up into its shell when a player runs at it or it gets hurt (and takes
	 * much less damage rolled up), drops a scute every 5-10 minutes, and gives one when
	 * brushed. Breed with spider eyes.
	 */
	public static class EntityArmadillo extends EntityAnimal {
		private static final DataParameter<Boolean> ROLLED = EntityDataManager.<Boolean>createKey(13, DataSerializers.BOOLEAN);
		int scuteTime, scaredTicks;

		public EntityArmadillo(World world) {
			super(world);
			this.setSize(0.7F, 0.65F);
			this.scuteTime = 6000 + this.rand.nextInt(6000);
		}

		protected void entityInit() {
			super.entityInit();
			this.dataManager.register(ROLLED, Boolean.FALSE);
		}

		public boolean isRolled() {
			return this.dataManager.get(ROLLED).booleanValue();
		}

		protected void initEntityAI() {
			this.tasks.addTask(1, new EntityAIPanic(this, 2.0D));
			this.tasks.addTask(2, new EntityAIMate(this, 1.0D));
			this.tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.SPIDER_EYE, false));
			this.tasks.addTask(4, new EntityAIFollowParent(this, 1.25D));
			this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D));
			this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
			this.tasks.addTask(7, new EntityAILookIdle(this));
		}

		protected void applyEntityAttributes() {
			super.applyEntityAttributes();
			this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0D);
			this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.14D);
		}

		public boolean isBreedingItem(ItemStack s) {
			return s.getItem() == Items.SPIDER_EYE;
		}

		public EntityAgeable createChild(EntityAgeable mate) {
			return new EntityArmadillo(this.world);
		}

		protected boolean isMovementBlocked() {
			return super.isMovementBlocked() || this.isRolled();
		}

		void roll(boolean r) {
			if (r != this.isRolled()) {
				this.dataManager.set(ROLLED, Boolean.valueOf(r));
				this.playSound(BPSounds.get(r ? "entity.armadillo.roll" : "entity.armadillo.unroll_finish"), 1.0F, 1.0F);
			}
		}

		public void onLivingUpdate() {
			super.onLivingUpdate();
			if (this.world.isRemote) return;
			if (--this.scuteTime <= 0) {
				this.entityDropItem(new ItemStack(ARMADILLO_SCUTE), 0.0F);
				this.playSound(BPSounds.get("entity.armadillo.scute_drop"), 1.0F, 1.0F);
				this.scuteTime = 6000 + this.rand.nextInt(6000);
			}
			// a sprinting player (or something undead) close by scares it into its shell
			boolean threat = false;
			for (EntityLivingBase e : this.world.getEntitiesWithinAABB(EntityLivingBase.class, this.getEntityBoundingBox().expandXyz(7.0D))) {
				if (e == this) continue;
				if ((e instanceof EntityPlayer && (e.isSprinting() || e.isRiding()) && !((EntityPlayer) e).isSpectator() && !((EntityPlayer) e).capabilities.isCreativeMode)
						|| e.isEntityUndead()) {
					threat = true;
					break;
				}
			}
			if (threat) this.scaredTicks = 80;
			if (this.scaredTicks > 0) {
				this.scaredTicks--;
				this.roll(true);
				this.getNavigator().clearPathEntity();
			} else this.roll(false);
		}

		public boolean attackEntityFrom(DamageSource src, float amt) {
			if (this.isRolled() && !src.isUnblockable()) amt = Math.max(0, (amt - 1.0F) / 2.0F); // the shell takes most of it
			boolean r = super.attackEntityFrom(src, amt);
			if (r && !this.world.isRemote) this.scaredTicks = 100;
			return r;
		}

		public boolean processInteract(EntityPlayer player, EnumHand hand) {
			ItemStack s = player.getHeldItem(hand);
			if (s.getItem() == Backport120.BRUSH && !this.isChild()) {
				if (!this.world.isRemote) {
					this.entityDropItem(new ItemStack(ARMADILLO_SCUTE), 0.3F);
					this.playSound(BPSounds.get("entity.armadillo.brush"), 1.0F, 1.0F);
					s.damageItem(16, player);
				}
				return true;
			}
			return super.processInteract(player, hand);
		}

		public void writeEntityToNBT(NBTTagCompound t) {
			super.writeEntityToNBT(t);
			t.setInteger("ScuteTime", this.scuteTime);
		}

		public void readEntityFromNBT(NBTTagCompound t) {
			super.readEntityFromNBT(t);
			if (t.hasKey("ScuteTime")) this.scuteTime = t.getInteger("ScuteTime");
		}

		protected SoundEvent getAmbientSound() {
			return BPSounds.get("entity.armadillo.ambient");
		}

		protected SoundEvent getHurtSound(DamageSource s) {
			return BPSounds.get(this.isRolled() ? "entity.armadillo.hurt_reduced" : "entity.armadillo.hurt");
		}

		protected SoundEvent getDeathSound() {
			return BPSounds.get("entity.armadillo.death");
		}
	}

	public static class ArmadilloModel extends ModelBase {
		final ModelRenderer body, head, tail, cube;
		final ModelRenderer[] legs = new ModelRenderer[4];

		public ArmadilloModel() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = new ModelRenderer(this, 0, 20);
			body.addBox(-4, -7, -10, 8, 8, 12, 0.3F);
			body.setTextureOffset(0, 40).addBox(-4, -7, -10, 8, 8, 12);
			body.setRotationPoint(0, 21, 4);
			tail = new ModelRenderer(this, 44, 53);
			tail.addBox(-0.5F, 0, 0, 1, 6, 1);
			tail.setRotationPoint(0, -3, 1);
			tail.rotateAngleX = 0.5061F;
			body.addChild(tail);
			head = new ModelRenderer(this, 43, 15);
			head.addBox(-1.5F, -1, -1, 3, 5, 2);
			head.setRotationPoint(0, -2, -11);
			body.addChild(head);
			ModelRenderer earR = new ModelRenderer(this, 43, 10);
			earR.addBox(-2, -3, 0, 2, 5, 0);
			earR.setRotationPoint(-1, -1, 0);
			earR.rotateAngleZ = -0.3F;
			head.addChild(earR);
			ModelRenderer earL = new ModelRenderer(this, 47, 10);
			earL.addBox(0, -3, 0, 2, 5, 0);
			earL.setRotationPoint(1, -1, 0);
			earL.rotateAngleZ = 0.3F;
			head.addChild(earL);
			int[][] t = { { 51, 31 }, { 42, 31 }, { 51, 43 }, { 42, 43 } };
			float[][] p = { { -2, 21, 4 }, { 2, 21, 4 }, { -2, 21, -4 }, { 2, 21, -4 } };
			for (int i = 0; i < 4; i++) {
				legs[i] = new ModelRenderer(this, t[i][0], t[i][1]);
				legs[i].addBox(-1, 0, -1, 2, 3, 2);
				legs[i].setRotationPoint(p[i][0], p[i][1], p[i][2]);
			}
			cube = new ModelRenderer(this, 0, 0);
			cube.addBox(-5, -10, -6, 10, 10, 10);
			cube.setRotationPoint(0, 24, 0);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			GlStateManager.pushMatrix();
			if (this.isChild) {
				GlStateManager.scale(0.6F, 0.6F, 0.6F);
				GlStateManager.translate(0.0F, 16.0F * scale, 0.0F);
			}
			if (e instanceof EntityArmadillo && ((EntityArmadillo) e).isRolled()) {
				cube.render(scale);
			} else {
				head.rotateAngleX = -0.3927F + pitch * 0.017453292F * 0.3F;
				head.rotateAngleY = yaw * 0.017453292F * 0.3F;
				float w = MathHelper.cos(limbSwing * 1.4F) * 1.2F * amt;
				legs[0].rotateAngleX = legs[3].rotateAngleX = w;
				legs[1].rotateAngleX = legs[2].rotateAngleX = -w;
				body.render(scale);
				for (ModelRenderer l : legs) l.render(scale);
			}
			GlStateManager.popMatrix();
		}
	}

	static final ResourceLocation ARMADILLO_TEX = new ResourceLocation("textures/entity/armadillo/armadillo.png");

	public static void registerRenders(RenderManager rm) {
		rm.bpRegisterRender(EntityArmadillo.class, new RenderLiving<EntityArmadillo>(rm, new ArmadilloModel(), 0.4F) {
			protected ResourceLocation getEntityTexture(EntityArmadillo e) {
				return ARMADILLO_TEX;
			}
		});
	}

	/** Wolf armour + dyes = dyed wolf armour (colours mix like leather). */
	public static class DyeRecipe implements IRecipe {
		ItemStack armor(InventoryCrafting inv) {
			ItemStack a = ItemStack.field_190927_a;
			int dyes = 0;
			for (int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack s = inv.getStackInSlot(i);
				if (s.func_190926_b()) continue;
				if (s.getItem() == WOLF_ARMOR && a.func_190926_b()) a = s;
				else if (s.getItem() == Items.DYE) dyes++;
				else return null;
			}
			return a.func_190926_b() || dyes == 0 ? null : a;
		}

		public boolean matches(InventoryCrafting inv, World w) {
			return armor(inv) != null;
		}

		public ItemStack getCraftingResult(InventoryCrafting inv) {
			ItemStack a = armor(inv);
			if (a == null) return ItemStack.field_190927_a;
			ItemStack out = a.copy();
			int r = 0, g = 0, b = 0, max = 0, n = 0;
			NBTTagCompound d = out.getSubCompound("display");
			if (d != null && d.hasKey("color", 99)) {
				int c = d.getInteger("color");
				r += c >> 16 & 255;
				g += c >> 8 & 255;
				b += c & 255;
				max += Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
				n++;
			}
			for (int i = 0; i < inv.getSizeInventory(); i++) {
				ItemStack s = inv.getStackInSlot(i);
				if (s.getItem() != Items.DYE) continue;
				float[] f = EnumDyeColor.byDyeDamage(s.getMetadata()).func_193349_f();
				int cr = (int) (f[0] * 255), cg = (int) (f[1] * 255), cb = (int) (f[2] * 255);
				r += cr;
				g += cg;
				b += cb;
				max += Math.max(cr, Math.max(cg, cb));
				n++;
			}
			r /= n;
			g /= n;
			b /= n;
			float avgMax = (float) max / n, curMax = Math.max(r, Math.max(g, b));
			if (curMax > 0) {
				r = (int) (r * avgMax / curMax);
				g = (int) (g * avgMax / curMax);
				b = (int) (b * avgMax / curMax);
			}
			out.func_190925_c("display").setInteger("color", (r << 16) + (g << 8) + b);
			return out;
		}

		public boolean func_194133_a(int w, int h) {
			return w * h >= 2;
		}

		public ItemStack getRecipeOutput() {
			return ItemStack.field_190927_a;
		}

		public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
			return NonNullList.<ItemStack>func_191197_a(inv.getSizeInventory(), ItemStack.field_190927_a);
		}

		public boolean func_192399_d() {
			return true;
		}
	}
}
