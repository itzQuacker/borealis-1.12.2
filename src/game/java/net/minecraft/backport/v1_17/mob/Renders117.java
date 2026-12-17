package net.minecraft.backport.v1_17.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.backport.v1_14.mob.Models114;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSquid;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Models (same boxes as 1.17) and renderers for the axolotl, goat and glow squid. */
public final class Renders117 {

	private Renders117() {
	}

	static final float RAD = (float) Math.PI / 180F;
	static final ResourceLocation[] AXOLOTL = new ResourceLocation[5];
	static final ResourceLocation GOAT = new ResourceLocation("textures/entity/goat/goat.png");
	static final ResourceLocation GLOW_SQUID = new ResourceLocation("textures/entity/squid/glow_squid.png");
	static {
		for (int i = 0; i < 5; i++) AXOLOTL[i] = new ResourceLocation("textures/entity/axolotl/axolotl_" + EntityAxolotl.VARIANTS[i] + ".png");
	}

	static ModelRenderer part(ModelBase m, ModelRenderer parent, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz,
			float grow) {
		ModelRenderer r = new ModelRenderer(m, u, v);
		r.addBox(x, y, z, (int) w, (int) h, (int) d, grow);
		r.setRotationPoint(px, py, pz);
		if (parent != null) parent.addChild(r);
		return r;
	}

	public static class Axolotl extends ModelBase {
		final ModelRenderer body, head, topGills, leftGills, rightGills, legRH, legLH, legRF, legLF, tail;

		public Axolotl() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = new ModelRenderer(this, 0, 11);
			body.addBox(-4.0F, -2.0F, -9.0F, 8, 4, 10);
			body.setTextureOffset(2, 17).addBox(0.0F, -3.0F, -8.0F, 0, 5, 9);
			body.setRotationPoint(0.0F, 20.0F, 5.0F);
			head = part(this, body, 0, 1, -4, -3, -5, 8, 5, 5, 0, 0, -9, 0.001F);
			topGills = part(this, head, 3, 37, -4, -3, 0, 8, 3, 0, 0, -3, -1, 0.001F);
			leftGills = part(this, head, 0, 40, -3, -5, 0, 3, 7, 0, -4, 0, -1, 0.001F);
			rightGills = part(this, head, 11, 40, 0, -5, 0, 3, 7, 0, 4, 0, -1, 0.001F);
			legRH = part(this, body, 2, 13, -2, 0, 0, 3, 5, 0, -3.5F, 1, -1, 0.001F);
			legLH = part(this, body, 2, 13, -1, 0, 0, 3, 5, 0, 3.5F, 1, -1, 0.001F);
			legRF = part(this, body, 2, 13, -2, 0, 0, 3, 5, 0, -3.5F, 1, -8, 0.001F);
			legLF = part(this, body, 2, 13, -1, 0, 0, 3, 5, 0, 3.5F, 1, -8, 0.001F);
			tail = part(this, body, 2, 19, 0, -3, 0, 0, 5, 12, 0, 0, 1, 0.0F);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			boolean water = e.isInWater();
			boolean dead = e instanceof EntityAxolotl && ((EntityAxolotl) e).isPlayingDead();
			head.rotateAngleY = dead ? 0 : yaw * RAD * 0.5F;
			head.rotateAngleX = dead ? 0 : pitch * RAD * 0.5F;
			float g = MathHelper.cos(age * 0.15F) * 0.15F;
			topGills.rotateAngleX = -0.2F + g * 0.5F;
			leftGills.rotateAngleY = -0.4F - g;
			rightGills.rotateAngleY = 0.4F + g;
			if (water && !dead) { // swimming: legs tucked back, tail sweeping
				float s = MathHelper.sin(age * 0.33F);
				tail.rotateAngleY = s * 0.6F;
				body.rotateAngleY = -s * 0.1F;
				for (ModelRenderer l : new ModelRenderer[] { legRH, legLH, legRF, legLF }) l.rotateAngleX = 1.88F;
				legRF.rotateAngleZ = legRH.rotateAngleZ = -0.6F;
				legLF.rotateAngleZ = legLH.rotateAngleZ = 0.6F;
			} else {
				float w = MathHelper.cos(limbSwing * 0.9F) * amt;
				tail.rotateAngleY = MathHelper.sin(age * 0.1F) * 0.15F + w * 0.4F;
				body.rotateAngleY = w * 0.15F;
				legRH.rotateAngleX = legLF.rotateAngleX = w * 1.2F;
				legLH.rotateAngleX = legRF.rotateAngleX = -w * 1.2F;
				legRF.rotateAngleZ = legRH.rotateAngleZ = 0.0F;
				legLF.rotateAngleZ = legLH.rotateAngleZ = 0.0F;
			}
			if (((EntityLivingBase) e).isChild()) {
				GlStateManager.pushMatrix();
				GlStateManager.scale(0.5F, 0.5F, 0.5F);
				GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
				body.render(scale);
				GlStateManager.popMatrix();
			} else {
				body.render(scale);
			}
		}
	}

	public static class Goat extends ModelBase {
		final ModelRenderer head, body, legLH, legRH, legLF, legRF;

		public Goat() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			head = new ModelRenderer(this);
			head.setRotationPoint(1.0F, 14.0F, 0.0F);
			head.setTextureOffset(2, 61).addBox(-6.0F, -11.0F, -10.0F, 3, 2, 1);
			ModelRenderer earL = new ModelRenderer(this, 2, 61);
			earL.mirror = true;
			earL.addBox(2.0F, -11.0F, -10.0F, 3, 2, 1);
			head.addChild(earL);
			head.setTextureOffset(23, 52).addBox(-0.5F, -3.0F, -14.0F, 0, 7, 5);
			part(this, head, 12, 55, -0.01F, -16, -10, 2, 7, 2, 0, 0, 0, 0);
			part(this, head, 12, 55, -2.99F, -16, -10, 2, 7, 2, 0, 0, 0, 0);
			ModelRenderer nose = part(this, head, 34, 46, -3, -4, -8, 5, 7, 10, 0, -8, -8, 0);
			nose.rotateAngleX = 0.9599F;
			body = new ModelRenderer(this);
			body.setRotationPoint(0.0F, 24.0F, 0.0F);
			body.setTextureOffset(1, 1).addBox(-4.0F, -17.0F, -7.0F, 9, 11, 16);
			body.setTextureOffset(0, 28).addBox(-5.0F, -18.0F, -8.0F, 11, 14, 11);
			legLH = part(this, null, 36, 29, 0, 4, 0, 3, 6, 3, 1, 14, 4, 0);
			legRH = part(this, null, 49, 29, 0, 4, 0, 3, 6, 3, -3, 14, 4, 0);
			legLF = part(this, null, 49, 2, 0, 0, 0, 3, 10, 3, 1, 14, -6, 0);
			legRF = part(this, null, 35, 2, 0, 0, 0, 3, 10, 3, -3, 14, -6, 0);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			int ram = e instanceof EntityGoat ? ((EntityGoat) e).getRam() : 0;
			head.rotateAngleY = yaw * RAD;
			head.rotateAngleX = ram > 0 ? Math.min(1.0F, ram / 20.0F) * 0.6F : pitch * RAD;
			legLH.rotateAngleX = legRF.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * amt;
			legRH.rotateAngleX = legLF.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * amt;
			Models114.bpRenderAgeable(e, scale, head, body, legLH, legRH, legLF, legRF);
		}
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityAxolotl.class, new RenderLiving<EntityAxolotl>(rm, new Axolotl(), 0.3F) {
			protected ResourceLocation getEntityTexture(EntityAxolotl e) {
				return AXOLOTL[e.getVariant()];
			}

			protected void rotateCorpse(EntityAxolotl e, float age, float yaw, float pt) {
				super.rotateCorpse(e, age, yaw, pt);
				if (e.isPlayingDead()) GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F); // floats on its side
				else if (e.isInWater()) GlStateManager.rotate(e.rotationPitch, 1.0F, 0.0F, 0.0F);
			}
		});
		rm.bpRegisterRender(EntityGoat.class, new RenderLiving<EntityGoat>(rm, new Goat(), 0.7F) {
			protected ResourceLocation getEntityTexture(EntityGoat e) {
				return GOAT;
			}
		});
		rm.bpRegisterRender(EntityGlowSquid.class, new RenderSquid(rm) {
			protected ResourceLocation getEntityTexture(EntitySquid e) {
				return GLOW_SQUID;
			}

			public void doRender(EntitySquid e, double x, double y, double z, float yaw, float pt) {
				// glows: drawn at full brightness, whatever the light around it
				OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
				super.doRender(e, x, y, z, yaw, pt);
			}
		});
	}

}
