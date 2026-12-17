package net.minecraft.backport.v1_16.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Models and renderers for the 1.16 hoglin, zoglin and strider (same boxes as 1.16). */
public final class Renders116 {

	private Renders116() {
	}

	static final float RAD = (float) Math.PI / 180F;
	static final ResourceLocation HOGLIN = new ResourceLocation("textures/entity/hoglin/hoglin.png");
	static final ResourceLocation ZOGLIN = new ResourceLocation("textures/entity/hoglin/zoglin.png");
	static final ResourceLocation STRIDER = new ResourceLocation("textures/entity/strider/strider.png");
	static final ResourceLocation STRIDER_COLD = new ResourceLocation("textures/entity/strider/strider_cold.png");
	static final ResourceLocation STRIDER_SADDLE = new ResourceLocation("textures/entity/strider/strider_saddle.png");

	static ModelRenderer part(ModelBase m, float px, float py, float pz) {
		ModelRenderer r = new ModelRenderer(m);
		r.setRotationPoint(px, py, pz);
		return r;
	}

	static void renderBaby(Entity e, float scale, ModelRenderer head, ModelRenderer... body) {
		if (e instanceof EntityLivingBase && ((EntityLivingBase) e).isChild()) {
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.4F, 1.4F, 1.4F); // babies have big heads
			GlStateManager.translate(0.0F, -4.0F * scale, 2.0F * scale);
			head.render(scale);
			GlStateManager.popMatrix();
			for (ModelRenderer r : body) r.render(scale);
			GlStateManager.popMatrix();
		} else {
			head.render(scale);
			for (ModelRenderer r : body) r.render(scale);
		}
	}

	public static class Hoglin extends ModelBase {
		final ModelRenderer body, mane, head, earR, earL, legFR, legFL, legBR, legBL;

		public Hoglin() {
			this.textureWidth = 128;
			this.textureHeight = 64;
			body = part(this, 0.0F, 7.0F, 0.0F);
			body.setTextureOffset(1, 1).addBox(-8.0F, -7.0F, -13.0F, 16, 14, 26);
			mane = part(this, 0.0F, -14.0F, -5.0F);
			mane.setTextureOffset(90, 33).addBox(0.0F, 0.0F, -9.0F, 0, 10, 19, 0.001F);
			body.addChild(mane);
			head = part(this, 0.0F, 2.0F, -12.0F);
			head.setTextureOffset(61, 1).addBox(-7.0F, -3.0F, -19.0F, 14, 6, 19);
			earR = part(this, -6.0F, -2.0F, -3.0F);
			earR.setTextureOffset(1, 1).addBox(-6.0F, -1.0F, -2.0F, 6, 1, 4);
			head.addChild(earR);
			earL = part(this, 6.0F, -2.0F, -3.0F);
			earL.setTextureOffset(1, 6).addBox(0.0F, -1.0F, -2.0F, 6, 1, 4);
			head.addChild(earL);
			ModelRenderer tuskR = part(this, -7.0F, 2.0F, -12.0F);
			tuskR.setTextureOffset(10, 13).addBox(-1.0F, -11.0F, -1.0F, 2, 11, 2);
			head.addChild(tuskR);
			ModelRenderer tuskL = part(this, 7.0F, 2.0F, -12.0F);
			tuskL.setTextureOffset(1, 13).addBox(-1.0F, -11.0F, -1.0F, 2, 11, 2);
			head.addChild(tuskL);
			legFR = part(this, -4.0F, 10.0F, -8.5F);
			legFR.setTextureOffset(66, 42).addBox(-3.0F, 0.0F, -3.0F, 6, 14, 6);
			legFL = part(this, 4.0F, 10.0F, -8.5F);
			legFL.setTextureOffset(41, 42).addBox(-3.0F, 0.0F, -3.0F, 6, 14, 6);
			legBR = part(this, -5.0F, 13.0F, 10.0F);
			legBR.setTextureOffset(21, 45).addBox(-2.5F, 0.0F, -2.5F, 5, 11, 5);
			legBL = part(this, 5.0F, 13.0F, 10.0F);
			legBL.setTextureOffset(0, 45).addBox(-2.5F, 0.0F, -2.5F, 5, 11, 5);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			earR.rotateAngleZ = -0.6981317F - amt * MathHelper.sin(limbSwing);
			earL.rotateAngleZ = 0.6981317F + amt * MathHelper.sin(limbSwing);
			head.rotateAngleY = yaw * RAD;
			int t = e instanceof EntityHoglin ? ((EntityHoglin) e).getAttackTimer() : e instanceof EntityZoglin ? ((EntityZoglin) e).getAttackTimer() : 0;
			float f = 1.0F - (float) Math.abs(10 - 2 * t) / 10.0F;
			head.rotateAngleX = t > 0 ? 0.87266463F + (-0.34906584F - 0.87266463F) * f : 0.87266463F;
			mane.showModel = !((EntityLivingBase) e).isChild();
			float s = 1.2F * amt;
			legFR.rotateAngleX = MathHelper.cos(limbSwing) * s;
			legFL.rotateAngleX = MathHelper.cos(limbSwing + (float) Math.PI) * s;
			legBR.rotateAngleX = legFL.rotateAngleX;
			legBL.rotateAngleX = legFR.rotateAngleX;
			renderBaby(e, scale, head, body, legFR, legFL, legBR, legBL);
		}
	}

	public static class Strider extends ModelBase {
		final ModelRenderer legR, legL, body;
		final ModelRenderer[] bristles = new ModelRenderer[6];

		public Strider() {
			this.textureWidth = 64;
			this.textureHeight = 128;
			legR = new ModelRenderer(this, 0, 32);
			legR.setRotationPoint(-4.0F, 8.0F, 0.0F);
			legR.addBox(-2.0F, 0.0F, -2.0F, 4, 16, 4);
			legL = new ModelRenderer(this, 0, 55);
			legL.setRotationPoint(4.0F, 8.0F, 0.0F);
			legL.addBox(-2.0F, 0.0F, -2.0F, 4, 16, 4);
			body = new ModelRenderer(this, 0, 0);
			body.setRotationPoint(0.0F, 1.0F, 0.0F);
			body.addBox(-8.0F, -6.0F, -8.0F, 16, 14, 16);
			// three bristles on each side: [x, y, u, v, roll]
			float[][] b = { { -8, 4, 16, 65, -1.2217305F }, { -8, -1, 16, 49, -1.134464F }, { -8, -5, 16, 33, -0.87266463F },
					{ 8, -6, 16, 33, 0.87266463F }, { 8, -2, 16, 49, 1.134464F }, { 8, 3, 16, 65, 1.2217305F } };
			for (int i = 0; i < 6; i++) {
				ModelRenderer r = new ModelRenderer(this, (int) b[i][2], (int) b[i][3]);
				r.setRotationPoint(b[i][0], b[i][1], -8.0F);
				r.mirror = i < 3;
				r.addBox(i < 3 ? -12.0F : 0.0F, 0.0F, 0.0F, 12, 0, 16);
				r.rotateAngleZ = b[i][4];
				body.addChild(r);
				bristles[i] = r;
			}
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			amt = Math.min(0.25F, amt);
			boolean cold = e instanceof EntityStrider && ((EntityStrider) e).isCold();
			body.rotateAngleY = yaw * RAD;
			body.rotateAngleX = pitch * RAD;
			float f = 1.5F;
			body.rotateAngleZ = 0.1F * MathHelper.sin(limbSwing * f) * 4.0F * amt;
			body.rotationPointY = 2.0F - 2.0F * MathHelper.cos(limbSwing * f) * 2.0F * amt;
			legL.rotateAngleX = MathHelper.sin(limbSwing * f * 0.5F) * 2.0F * amt;
			legR.rotateAngleX = MathHelper.sin(limbSwing * f * 0.5F + (float) Math.PI) * 2.0F * amt;
			legL.rotateAngleZ = 0.17453292F * MathHelper.cos(limbSwing * f * 0.5F) * amt;
			legR.rotateAngleZ = 0.17453292F * MathHelper.cos(limbSwing * f * 0.5F + (float) Math.PI) * amt;
			legL.rotationPointY = 8.0F + 2.0F * MathHelper.sin(limbSwing * f * 0.5F + (float) Math.PI) * 2.0F * amt;
			legR.rotationPointY = 8.0F + 2.0F * MathHelper.sin(limbSwing * f * 0.5F) * 2.0F * amt;
			float[] base = { -1.2217305F, -1.134464F, -0.87266463F, 0.87266463F, 1.134464F, 1.2217305F };
			float wave = cold ? 0.1F * MathHelper.sin(age * 2.5F) : 0.1F * MathHelper.sin(age * 0.1F);
			for (int i = 0; i < 6; i++) bristles[i].rotateAngleZ = base[i] + (i < 3 ? -wave : wave) * (1 + (i % 3) * 0.5F) + (cold ? 0.0F : (i < 3 ? 1 : -1) * amt * 0.3F);
			if (e instanceof EntityLivingBase && ((EntityLivingBase) e).isChild()) {
				GlStateManager.pushMatrix();
				GlStateManager.scale(0.5F, 0.5F, 0.5F);
				GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
				body.render(scale);
				legR.render(scale);
				legL.render(scale);
				GlStateManager.popMatrix();
			} else {
				body.render(scale);
				legR.render(scale);
				legL.render(scale);
			}
		}
	}

	/** 1.16's shiver: a fast little wobble of the body yaw. */
	static float shake(Entity e, boolean shaking) {
		return shaking ? (float) (Math.cos(e.ticksExisted * 3.25D) * Math.PI * 0.4D) : 0.0F;
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityHoglin.class, new RenderLiving<EntityHoglin>(rm, new Hoglin(), 0.7F) {
			protected ResourceLocation getEntityTexture(EntityHoglin e) {
				return HOGLIN;
			}

			protected void rotateCorpse(EntityHoglin e, float age, float yaw, float pt) {
				super.rotateCorpse(e, age, yaw + shake(e, e.world.provider.getDimensionType() != net.minecraft.world.DimensionType.NETHER), pt);
			}
		});
		rm.bpRegisterRender(EntityZoglin.class, new RenderLiving<EntityZoglin>(rm, new Hoglin(), 0.7F) {
			protected ResourceLocation getEntityTexture(EntityZoglin e) {
				return ZOGLIN;
			}
		});
		final RenderLiving<EntityStrider> strider = new RenderLiving<EntityStrider>(rm, new Strider(), 0.5F) {
			protected ResourceLocation getEntityTexture(EntityStrider e) {
				return e.isCold() ? STRIDER_COLD : STRIDER;
			}

			protected void rotateCorpse(EntityStrider e, float age, float yaw, float pt) {
				super.rotateCorpse(e, age, yaw + shake(e, e.isCold()), pt);
			}

			protected void preRenderCallback(EntityStrider e, float pt) {
				if (e.isChild()) this.shadowSize = 0.25F;
				else this.shadowSize = 0.5F;
			}
		};
		final Strider saddleModel = new Strider();
		strider.bpAddLayer(new LayerRenderer<EntityStrider>() {
			public void doRenderLayer(EntityStrider e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
				if (!e.getSaddled()) return;
				strider.bindTexture(STRIDER_SADDLE);
				saddleModel.render(e, limbSwing, amt, age, yaw, pitch, scale);
			}

			public boolean shouldCombineTextures() {
				return false;
			}
		});
		rm.bpRegisterRender(EntityStrider.class, strider);
	}
}
