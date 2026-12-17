package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSkeleton;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Renderers for the breeze, bogged and wind charges. */
public final class Renders121 {

	private Renders121() {
	}

	static final ResourceLocation BREEZE = new ResourceLocation("textures/entity/breeze/breeze.png");
	static final ResourceLocation BREEZE_WIND = new ResourceLocation("textures/entity/breeze/breeze_wind.png");
	static final ResourceLocation BOGGED = new ResourceLocation("textures/entity/skeleton/bogged.png");
	static final ResourceLocation BOGGED_OVERLAY = new ResourceLocation("textures/entity/skeleton/bogged_overlay.png");

	/** Breeze head and its three spinning rods (1.21 boxes). */
	public static class Breeze extends ModelBase {
		final ModelRenderer body, head, rods;

		public Breeze() {
			this.textureWidth = 32;
			this.textureHeight = 32;
			body = new ModelRenderer(this, 0, 0);
			rods = new ModelRenderer(this, 0, 0);
			rods.setRotationPoint(0, 8, 0);
			body.addChild(rods);
			float[][] pr = { { 2.5981F, -3, 1.5F, -2.7489F, -1.0472F, 3.1416F }, { -2.5981F, -3, 1.5F, -2.7489F, 1.0472F, 3.1416F }, { 0, -3, -3, 0.3927F, 0, 0 } };
			for (float[] p : pr) {
				ModelRenderer r = new ModelRenderer(this, 0, 17);
				r.addBox(-1, 0, -3, 2, 8, 2);
				r.setRotationPoint(p[0], p[1], p[2]);
				r.rotateAngleX = p[3];
				r.rotateAngleY = p[4];
				r.rotateAngleZ = p[5];
				rods.addChild(r);
			}
			head = new ModelRenderer(this, 4, 24);
			head.addBox(-5, -5, -4.2F, 10, 3, 4);
			head.setTextureOffset(0, 0).addBox(-4, -8, -4, 8, 8, 8);
			head.setRotationPoint(0, 4, 0);
			body.addChild(head);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			head.rotateAngleY = yaw * 0.017453292F;
			head.rotateAngleX = pitch * 0.017453292F;
			rods.rotateAngleY = age * 0.2F;
			body.offsetY = MathHelper.sin(age * 0.1F) * 0.05F;
			body.render(scale);
		}
	}

	/** The breeze's whirlwind lower body: three stacked spinning rings of wind. */
	public static class Wind extends ModelBase {
		final ModelRenderer bottom, mid, top;

		public Wind() {
			this.textureWidth = 128;
			this.textureHeight = 128;
			bottom = new ModelRenderer(this, 1, 83);
			bottom.addBox(-2.5F, -7, -2.5F, 5, 7, 5);
			bottom.setRotationPoint(0, 24, 0);
			mid = new ModelRenderer(this, 74, 28);
			mid.addBox(-6, -6, -6, 12, 6, 12);
			mid.setTextureOffset(78, 32).addBox(-4, -6, -4, 8, 6, 8);
			mid.setTextureOffset(49, 71).addBox(-2.5F, -6, -2.5F, 5, 6, 5);
			mid.setRotationPoint(0, -7, 0);
			bottom.addChild(mid);
			top = new ModelRenderer(this, 0, 0);
			top.addBox(-9, -8, -9, 18, 8, 18);
			top.setTextureOffset(6, 6).addBox(-6, -8, -6, 12, 8, 12);
			top.setTextureOffset(105, 57).addBox(-2.5F, -8, -2.5F, 5, 8, 5);
			top.setRotationPoint(0, -6, 0);
			mid.addChild(top);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			bottom.rotateAngleY = age * 0.4F;
			mid.rotateAngleY = age * 0.3F;
			top.rotateAngleY = age * 0.25F;
			bottom.render(scale);
		}
	}

	static final ResourceLocation CREAKING = new ResourceLocation("textures/entity/creaking/creaking.png");
	static final ResourceLocation CREAKING_EYES = new ResourceLocation("textures/entity/creaking/creaking_eyes.png");

	static ModelRenderer part(ModelBase m, float x, float y, float z) {
		ModelRenderer r = new ModelRenderer(m);
		r.setRotationPoint(x, y, z);
		return r;
	}

	/** The 1.21.4 creaking: a tall, thin tree-bark figure (64x64 texture). */
	public static class Creaking extends ModelBase {
		final ModelRenderer root, upper, head, body, rightArm, leftArm, leftLeg, rightLeg;

		public Creaking() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			root = part(this, 0, 24, 0);
			upper = part(this, -1, -19, 0);
			root.addChild(upper);
			head = part(this, -3, -11, 0);
			head.setTextureOffset(0, 0).addBox(-3, -10, -3, 6, 10, 6);
			head.setTextureOffset(28, 31).addBox(-3, -13, -3, 6, 3, 6);
			head.setTextureOffset(12, 40).addBox(3, -13, 0, 9, 14, 0);
			head.setTextureOffset(34, 12).addBox(-12, -14, 0, 9, 14, 0);
			upper.addChild(head);
			body = part(this, 0, -7, 1);
			body.setTextureOffset(0, 16).addBox(0, -3, -3, 6, 13, 5);
			body.setTextureOffset(24, 0).addBox(-6, -4, -3, 6, 7, 5);
			upper.addChild(body);
			rightArm = part(this, -7, -9.5F, 1.5F);
			rightArm.setTextureOffset(22, 13).addBox(-2, -1.5F, -1.5F, 3, 21, 3);
			rightArm.setTextureOffset(46, 0).addBox(-2, 19.5F, -1.5F, 3, 4, 3);
			upper.addChild(rightArm);
			leftArm = part(this, 6, -9, 0.5F);
			leftArm.setTextureOffset(30, 40).addBox(0, -1, -1.5F, 3, 16, 3);
			leftArm.setTextureOffset(52, 12).addBox(0, -5, -1.5F, 3, 4, 3);
			leftArm.setTextureOffset(52, 19).addBox(0, 15, -1.5F, 3, 4, 3);
			upper.addChild(leftArm);
			leftLeg = part(this, 1.5F, -16, 0.5F);
			leftLeg.setTextureOffset(42, 40).addBox(-1.5F, 0, -1.5F, 3, 16, 3);
			leftLeg.setTextureOffset(45, 55).addBox(-1.5F, 15.7F, -4.5F, 5, 0, 9);
			root.addChild(leftLeg);
			rightLeg = part(this, -1, -17.5F, 0.5F);
			rightLeg.setTextureOffset(0, 34).addBox(-3, -1.5F, -1.5F, 3, 19, 3);
			rightLeg.setTextureOffset(45, 46).addBox(-5, 17.2F, -4.5F, 5, 0, 9);
			rightLeg.setTextureOffset(12, 34).addBox(-3, -4.5F, -1.5F, 3, 3, 3);
			root.addChild(rightLeg);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			boolean frozen = e instanceof EntityCreaking && ((EntityCreaking) e).isFrozen();
			if (!frozen) {
				head.rotateAngleY = yaw * 0.017453292F;
				head.rotateAngleX = pitch * 0.017453292F;
				float sw = MathHelper.cos(limbSwing * 0.6662F) * 1.2F * amt;
				leftLeg.rotateAngleX = sw;
				rightLeg.rotateAngleX = -sw;
				leftArm.rotateAngleX = -sw * 0.8F;
				rightArm.rotateAngleX = sw * 0.8F;
				upper.rotateAngleZ = MathHelper.sin(age * 0.05F) * 0.03F;
			}
			root.render(scale);
		}
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityCreaking.class, new RenderLiving<EntityCreaking>(rm, new Creaking(), 0.6F) {
			{
				final RenderLiving<EntityCreaking> self = this;
				this.addLayer(new LayerRenderer<EntityCreaking>() {
					public void doRenderLayer(EntityCreaking e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						if (e.isFrozen()) return; // its eyes go dark while you look at it
						self.bindTexture(CREAKING_EYES);
						GlStateManager.enableBlend();
						GlStateManager.blendFunc(1, 1);
						GlStateManager.depthMask(!e.isInvisible());
						OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
						GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
						self.getMainModel().render(e, limbSwing, amt, age, yaw, pitch, scale);
						GlStateManager.depthMask(true);
						GlStateManager.disableBlend();
						GlStateManager.blendFunc(770, 771);
					}

					public boolean shouldCombineTextures() {
						return false;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityCreaking e) {
				return CREAKING;
			}
		});
		rm.bpRegisterRender(EntityBreeze.class, new RenderLiving<EntityBreeze>(rm, new Breeze(), 0.5F) {
			{
				final Wind wind = new Wind();
				this.addLayer(new LayerRenderer<EntityBreeze>() {
					public void doRenderLayer(EntityBreeze e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						bindTexture(BREEZE_WIND);
						GlStateManager.enableBlend();
						GlStateManager.blendFunc(770, 771);
						GlStateManager.depthMask(false);
						OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
						GlStateManager.matrixMode(5890);
						GlStateManager.loadIdentity();
						GlStateManager.translate(0.0F, age * 0.02F % 1.0F, 0.0F); // the wind texture scrolls
						GlStateManager.matrixMode(5888);
						GlStateManager.color(1.0F, 1.0F, 1.0F, 0.8F);
						wind.render(e, limbSwing, amt, age, yaw, pitch, scale);
						GlStateManager.matrixMode(5890);
						GlStateManager.loadIdentity();
						GlStateManager.matrixMode(5888);
						GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
						GlStateManager.depthMask(true);
						GlStateManager.disableBlend();
					}

					public boolean shouldCombineTextures() {
						return false;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityBreeze e) {
				return BREEZE;
			}
		});
		rm.bpRegisterRender(EntityBogged.class, new RenderSkeleton(rm) {
			{
				final RenderSkeleton self = this;
				final ModelSkeleton overlay = new ModelSkeleton(0.25F, true);
				this.addLayer(new LayerRenderer<AbstractSkeleton>() {
					public void doRenderLayer(AbstractSkeleton e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						if (e instanceof EntityBogged && ((EntityBogged) e).isSheared()) return;
						overlay.setModelAttributes(self.getMainModel());
						overlay.setLivingAnimations(e, limbSwing, amt, pt);
						self.bindTexture(BOGGED_OVERLAY);
						overlay.render(e, limbSwing, amt, age, yaw, pitch, scale);
					}

					public boolean shouldCombineTextures() {
						return true;
					}
				});
			}

			protected ResourceLocation getEntityTexture(AbstractSkeleton e) {
				return BOGGED;
			}
		});
		rm.bpRegisterRender(EntityWindCharge.class, new RenderSnowball<EntityWindCharge>(rm, Backport121.WIND_CHARGE, Minecraft.getMinecraft().getRenderItem()));
	}
}
