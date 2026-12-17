package net.minecraft.backport.v1_21_11;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Renderers for 1.21.6 - 1.21.11: the copper golem, copper chest textures and shelves. */
public final class Renders12111 {

	private Renders12111() {
	}

	static final String[] STAGES = { "", "_exposed", "_weathered", "_oxidized" };
	static final ResourceLocation[] GOLEM = new ResourceLocation[4], GOLEM_EYES = new ResourceLocation[4], CHEST = new ResourceLocation[4],
			CHEST_DOUBLE = new ResourceLocation[4];
	static {
		for (int i = 0; i < 4; i++) {
			GOLEM[i] = new ResourceLocation("textures/entity/copper_golem/copper_golem" + STAGES[i] + ".png");
			GOLEM_EYES[i] = new ResourceLocation("textures/entity/copper_golem/copper_golem_eyes" + (i == 0 ? "" : STAGES[i]) + ".png");
			CHEST[i] = new ResourceLocation("textures/entity/chest/copper" + STAGES[i] + ".png");
			CHEST_DOUBLE[i] = new ResourceLocation("textures/entity/chest/copper" + STAGES[i] + "_double.png");
		}
	}

	/** TileEntityChestRenderer: the texture for a copper chest, or null for other chests. */
	public static ResourceLocation chestTexture(net.minecraft.tileentity.TileEntityChest te, boolean big) {
		if (!(te instanceof CopperAge.ChestTE)) return null;
		int s = ((CopperAge.ChestTE) te).stage();
		return big ? CHEST_DOUBLE[s] : CHEST[s];
	}

	/** Copper golem (64x64): a short copper body, boxy head, two arms and legs. */
	public static class Golem extends ModelBase {
		final ModelRenderer head, body, rightArm, leftArm, rightLeg, leftLeg;

		public Golem() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = new ModelRenderer(this, 0, 15);
			body.addBox(-4, 0, -3, 8, 6, 6);
			body.setRotationPoint(0, 13, 0);
			head = new ModelRenderer(this, 0, 0);
			head.addBox(-4, -5, -5, 8, 5, 10);
			head.setRotationPoint(0, 13, 0);
			rightArm = new ModelRenderer(this, 36, 16);
			rightArm.addBox(-4, -1, -2, 4, 10, 4);
			rightArm.setRotationPoint(-4, 14, 0);
			leftArm = new ModelRenderer(this, 52, 16);
			leftArm.addBox(0, -1, -2, 4, 10, 4);
			leftArm.setRotationPoint(4, 14, 0);
			rightLeg = new ModelRenderer(this, 0, 27);
			rightLeg.addBox(-2, 0, -2, 4, 5, 4);
			rightLeg.setRotationPoint(-2, 19, 0);
			leftLeg = new ModelRenderer(this, 16, 27);
			leftLeg.addBox(-2, 0, -2, 4, 5, 4);
			leftLeg.setRotationPoint(2, 19, 0);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			boolean statue = e instanceof EntityCopperGolem && ((EntityCopperGolem) e).statue();
			if (!statue) {
				head.rotateAngleY = yaw * 0.017453292F;
				head.rotateAngleX = pitch * 0.017453292F * 0.5F;
				float sw = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * amt;
				rightLeg.rotateAngleX = sw;
				leftLeg.rotateAngleX = -sw;
				boolean carrying = e instanceof EntityCopperGolem && !((EntityCopperGolem) e).carried().func_190926_b();
				rightArm.rotateAngleX = carrying ? -1.2F : -sw;
				leftArm.rotateAngleX = carrying ? -1.2F : sw;
			}
			head.render(scale);
			body.render(scale);
			rightArm.render(scale);
			leftArm.render(scale);
			rightLeg.render(scale);
			leftLeg.render(scale);
		}

		/** A statue's pose: 0 standing, 1 running, 2 sitting, 3 star. */
		public void renderPose(int pose, float scale) {
			for (ModelRenderer m : new ModelRenderer[] { head, body, rightArm, leftArm, rightLeg, leftLeg }) {
				m.rotateAngleX = 0.0F;
				m.rotateAngleY = 0.0F;
				m.rotateAngleZ = 0.0F;
			}
			if (pose == 1) {
				rightArm.rotateAngleX = 0.9F;
				leftArm.rotateAngleX = -0.9F;
				rightLeg.rotateAngleX = -0.8F;
				leftLeg.rotateAngleX = 0.8F;
				head.rotateAngleX = 0.15F;
			} else if (pose == 2) {
				rightLeg.rotateAngleX = -1.5707964F;
				leftLeg.rotateAngleX = -1.5707964F;
				rightLeg.rotateAngleY = 0.2F;
				leftLeg.rotateAngleY = -0.2F;
				rightArm.rotateAngleX = -0.5F;
				leftArm.rotateAngleX = -0.5F;
			} else if (pose == 3) {
				rightArm.rotateAngleZ = 2.3F;
				leftArm.rotateAngleZ = -2.3F;
				rightLeg.rotateAngleZ = 0.35F;
				leftLeg.rotateAngleZ = -0.35F;
			}
			head.render(scale);
			body.render(scale);
			rightArm.render(scale);
			leftArm.render(scale);
			rightLeg.render(scale);
			leftLeg.render(scale);
		}
	}

	/** Copper golem statues: the golem model, posed, in its oxidation colour. */
	public static class StatueRenderer extends TileEntitySpecialRenderer<CopperAge.StatueTE> {
		final Golem model = new Golem();

		public void func_192841_a(CopperAge.StatueTE te, double x, double y, double z, float pt, int destroy, float alpha) {
			EnumFacing f = EnumFacing.SOUTH;
			int pose = 0;
			if (te.hasWorldObj()) {
				net.minecraft.block.state.IBlockState s = te.getWorld().getBlockState(te.getPos());
				if (s.getBlock() instanceof CopperAge.Statue) {
					f = (EnumFacing) s.getValue(CopperAge.Statue.FACING);
					pose = ((Integer) s.getValue(CopperAge.Statue.POSE)).intValue();
				}
			}
			this.bindTexture(GOLEM[Math.max(0, Math.min(3, te.stage()))]);
			GlStateManager.pushMatrix();
			GlStateManager.enableRescaleNormal();
			GlStateManager.translate(x + 0.5D, y + (pose == 2 ? 1.5D - 0.3125D : 1.5D), z + 0.5D);
			GlStateManager.rotate(180.0F - f.getHorizontalAngle(), 0, 1, 0);
			GlStateManager.scale(-1.0F, -1.0F, 1.0F);
			model.renderPose(pose, 0.0625F);
			GlStateManager.disableRescaleNormal();
			GlStateManager.popMatrix();
		}
	}

	static final ResourceLocation HAPPY_GHAST = new ResourceLocation("textures/entity/ghast/happy_ghast.png");
	static final ResourceLocation GHASTLING = new ResourceLocation("textures/entity/ghast/happy_ghast_baby.png");
	static final ResourceLocation NAUTILUS = new ResourceLocation("textures/entity/nautilus/nautilus.png");
	static final ResourceLocation ZOMBIE_NAUTILUS = new ResourceLocation("textures/entity/nautilus/zombie_nautilus.png");
	static final ResourceLocation CAMEL_HUSK = new ResourceLocation("textures/entity/camel/camel_husk.png");
	static final ResourceLocation PARCHED = new ResourceLocation("textures/entity/skeleton/parched.png");
	static final ResourceLocation[] HARNESS = new ResourceLocation[16], NAUTILUS_ARMOR = new ResourceLocation[5];
	static {
		for (int i = 0; i < 16; i++) HARNESS[i] = new ResourceLocation("textures/entity/equipment/happy_ghast_body/" + SkyItems.colorName(i) + "_harness.png");
		String[] t = { "copper", "iron", "gold", "diamond", "netherite" };
		for (int i = 0; i < 5; i++) NAUTILUS_ARMOR[i] = new ResourceLocation("textures/entity/equipment/nautilus_body/" + t[i] + ".png");
	}

	/** Happy ghast: the ghast body and tentacles (64x64 texture space). */
	public static class HappyGhast extends ModelBase {
		final ModelRenderer body;
		final ModelRenderer[] tentacles = new ModelRenderer[9];

		public HappyGhast(float grow) {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = new ModelRenderer(this, 0, 0);
			body.addBox(-8, -8, -8, 16, 16, 16, grow);
			body.rotationPointY = 17.6F;
			net.lax1dude.eaglercraft.EaglercraftRandom r = new net.lax1dude.eaglercraft.EaglercraftRandom(1660L);
			for (int i = 0; i < 9; i++) {
				tentacles[i] = new ModelRenderer(this, 0, 0);
				float x = ((i % 3 - (i / 3 % 2) * 0.5F + 0.25F) / 2.0F * 2.0F - 1.0F) * 5.0F, z = ((i / 3) / 2.0F * 2.0F - 1.0F) * 5.0F;
				tentacles[i].addBox(-1, 0, -1, 2, r.nextInt(7) + 8, 2);
				tentacles[i].rotationPointX = x;
				tentacles[i].rotationPointZ = z;
				tentacles[i].rotationPointY = 24.6F;
			}
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			for (int i = 0; i < 9; i++) tentacles[i].rotateAngleX = 0.2F * MathHelper.sin(age * 0.3F + i) + 0.4F;
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.6F, 0.0F);
			body.render(scale);
			for (ModelRenderer t : tentacles) t.render(scale);
			GlStateManager.popMatrix();
		}
	}

	/** Nautilus (128x128): a spiral shell, a head with eyes and a ring of tentacles at the front. */
	public static class Nautilus extends ModelBase {
		final ModelRenderer shell, head, ring;

		public Nautilus(float grow) {
			this.textureWidth = 128;
			this.textureHeight = 128;
			shell = new ModelRenderer(this, 0, 0);
			shell.addBox(-7, -10, -6, 14, 10, 16, grow);
			shell.setRotationPoint(0, 19, 0);
			head = new ModelRenderer(this, 4, 57);
			head.addBox(-5, -4, -10, 10, 8, 10, grow);
			head.setRotationPoint(0, 19, 0);
			ring = new ModelRenderer(this, 54, 54);
			ring.addBox(-12, -12, 0, 24, 24, 0);
			ring.setRotationPoint(0, 19, -10.01F);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			float sway = MathHelper.sin(age * 0.15F) * 0.05F;
			ring.rotateAngleZ = sway;
			head.rotateAngleX = pitch * 0.017453292F * 0.3F;
			shell.render(scale);
			head.render(scale);
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.06F, 0.0F);
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 1.2F, 0.0F);
			ring.render(scale);
			GlStateManager.popMatrix();
		}
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityHappyGhast.class, new RenderLiving<EntityHappyGhast>(rm, new HappyGhast(0.0F), 1.5F) {
			{
				final RenderLiving<EntityHappyGhast> self = this;
				final HappyGhast harness = new HappyGhast(0.5F);
				this.addLayer(new LayerRenderer<EntityHappyGhast>() {
					public void doRenderLayer(EntityHappyGhast e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						if (e.harness() < 0 || e.isChild()) return;
						self.bindTexture(HARNESS[e.harness()]);
						harness.body.render(scale);
					}

					public boolean shouldCombineTextures() {
						return true;
					}
				});
			}

			protected void preRenderCallback(EntityHappyGhast e, float pt) {
				float s = e.isChild() ? 0.95F : 4.0F;
				GlStateManager.scale(s, s, s);
			}

			protected ResourceLocation getEntityTexture(EntityHappyGhast e) {
				return e.isChild() ? HAPPY_GHAST : HAPPY_GHAST;
			}
		});
		rm.bpRegisterRender(EntityNautilus.class, nautilusRenderer(rm, NAUTILUS));
		rm.bpRegisterRender(EntityNautilus.Zombie.class, nautilusRenderer(rm, ZOMBIE_NAUTILUS));
		rm.bpRegisterRender(MayhemMobs.CamelHusk.class, new RenderLiving<MayhemMobs.CamelHusk>(rm, new net.minecraft.backport.v1_20.mob.Renders120.Camel(), 0.7F) {
			protected ResourceLocation getEntityTexture(MayhemMobs.CamelHusk e) {
				return CAMEL_HUSK;
			}
		});
		rm.bpRegisterRender(MayhemMobs.Parched.class, new net.minecraft.client.renderer.entity.RenderSkeleton(rm) {
			protected ResourceLocation getEntityTexture(net.minecraft.entity.monster.AbstractSkeleton e) {
				return PARCHED;
			}
		});
		rm.bpRegisterRender(EntityCopperGolem.class, new RenderLiving<EntityCopperGolem>(rm, new Golem(), 0.3F) {
			{
				final RenderLiving<EntityCopperGolem> self = this;
				this.addLayer(new LayerRenderer<EntityCopperGolem>() { // the item it carries
					public void doRenderLayer(EntityCopperGolem e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						ItemStack s = e.carried();
						if (s.func_190926_b()) return;
						GlStateManager.pushMatrix();
						GlStateManager.translate(0.0F, 1.15F, -0.45F);
						GlStateManager.scale(0.5F, -0.5F, -0.5F);
						Minecraft.getMinecraft().getItemRenderer().renderItem(e, s, ItemCameraTransforms.TransformType.FIXED);
						GlStateManager.popMatrix();
					}

					public boolean shouldCombineTextures() {
						return false;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityCopperGolem e) {
				return GOLEM[e.stage()];
			}
		});
	}

	static RenderLiving<EntityNautilus> nautilusRenderer(RenderManager rm, final ResourceLocation tex) {
		return new RenderLiving<EntityNautilus>(rm, new Nautilus(0.0F), 0.5F) {
			{
				final RenderLiving<EntityNautilus> self = this;
				final Nautilus armor = new Nautilus(0.4F);
				this.addLayer(new LayerRenderer<EntityNautilus>() {
					public void doRenderLayer(EntityNautilus e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						if (e.armorTier() < 0) return;
						self.bindTexture(NAUTILUS_ARMOR[e.armorTier()]);
						armor.shell.render(scale);
					}

					public boolean shouldCombineTextures() {
						return true;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityNautilus e) {
				return tex;
			}
		};
	}

	/** Shelves show their three items standing on the board. */
	public static class ShelfRenderer extends TileEntitySpecialRenderer<CopperAge.ShelfTE> {
		public void func_192841_a(CopperAge.ShelfTE te, double x, double y, double z, float pt, int destroy, float alpha) {
			EnumFacing f = EnumFacing.NORTH;
			if (te.hasWorldObj()) {
				net.minecraft.block.state.IBlockState s = te.getWorld().getBlockState(te.getPos());
				if (s.getBlock() instanceof CopperAge.Shelf) f = (EnumFacing) s.getValue(CopperAge.Shelf.FACING);
			}
			for (int i = 0; i < 3; i++) {
				ItemStack st = te.items[i];
				if (st.func_190926_b()) continue;
				GlStateManager.pushMatrix();
				GlStateManager.translate(x + 0.5D, y + 0.5D, z + 0.5D);
				GlStateManager.rotate(-f.getHorizontalAngle() + 180.0F, 0, 1, 0);
				GlStateManager.translate((i - 1) * 0.3125F, 0.0F, -0.22F);
				GlStateManager.scale(0.375F, 0.375F, 0.375F);
				Minecraft.getMinecraft().getRenderItem().renderItem(st, ItemCameraTransforms.TransformType.FIXED);
				GlStateManager.popMatrix();
			}
		}
	}
}
