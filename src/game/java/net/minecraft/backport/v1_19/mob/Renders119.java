package net.minecraft.backport.v1_19.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Models (the 1.19 boxes) and renderers for the frog, tadpole, allay and warden. */
public final class Renders119 {

	private Renders119() {
	}

	static final float RAD = (float) Math.PI / 180F;
	static final ResourceLocation[] FROG = new ResourceLocation[3];
	static final ResourceLocation TADPOLE = new ResourceLocation("textures/entity/tadpole/tadpole.png");
	static final ResourceLocation ALLAY = new ResourceLocation("textures/entity/allay/allay.png");
	static final ResourceLocation WARDEN = new ResourceLocation("textures/entity/warden/warden.png");
	static final ResourceLocation WARDEN_GLOW = new ResourceLocation("textures/entity/warden/warden_bioluminescent_layer.png");
	static final ResourceLocation WARDEN_HEART = new ResourceLocation("textures/entity/warden/warden_heart.png");
	static final ResourceLocation WARDEN_SPOTS_1 = new ResourceLocation("textures/entity/warden/warden_pulsating_spots_1.png");
	static final ResourceLocation WARDEN_SPOTS_2 = new ResourceLocation("textures/entity/warden/warden_pulsating_spots_2.png");
	static {
		for (int i = 0; i < 3; i++) FROG[i] = new ResourceLocation("textures/entity/frog/frog_" + EntityFrog.VARIANTS[i] + ".png");
	}

	static ModelRenderer part(ModelBase m, ModelRenderer parent, int u, int v, float x, float y, float z, int w, int h, int d, float px, float py, float pz) {
		return part(m, parent, u, v, x, y, z, w, h, d, px, py, pz, 0.0F);
	}

	static ModelRenderer part(ModelBase m, ModelRenderer parent, int u, int v, float x, float y, float z, int w, int h, int d, float px, float py, float pz,
			float grow) {
		ModelRenderer r = new ModelRenderer(m, u, v);
		r.addBox(x, y, z, w, h, d, grow);
		r.setRotationPoint(px, py, pz);
		if (parent != null) parent.addChild(r);
		return r;
	}

	static ModelRenderer group(ModelRenderer parent, ModelBase m, float px, float py, float pz) {
		ModelRenderer r = new ModelRenderer(m, 0, 0);
		r.setRotationPoint(px, py, pz);
		if (parent != null) parent.addChild(r);
		return r;
	}

	// ------------------------------------------------------------------ frog
	public static class Frog extends ModelBase {
		final ModelRenderer root, body, head, tongue, croak, armL, armR, legL, legR;

		public Frog() {
			this.textureWidth = 48;
			this.textureHeight = 48;
			root = group(null, this, 0, 24, 0);
			body = part(this, root, 3, 1, -3.5F, -2, -8, 7, 3, 9, 0, -2, 4);
			part(this, body, 23, 22, -3.5F, -1, -8, 7, 0, 9, 0, 0, 0);
			head = part(this, body, 23, 13, -3.5F, -1, -7, 7, 0, 9, 0, -2, -1);
			part(this, head, 0, 13, -3.5F, -2, -7, 7, 3, 9, 0, 0, 0);
			part(this, head, 0, 0, -1.5F, -1, -1.5F, 3, 2, 3, -2, -3, -4.5F);
			part(this, head, 0, 5, -1.5F, -1, -1.5F, 3, 2, 3, 2, -3, -4.5F);
			croak = part(this, body, 26, 5, -3.5F, -0.1F, -2.9F, 7, 2, 3, 0, -1, -5);
			tongue = part(this, body, 17, 13, -2, 0, -7.1F, 4, 0, 7, 0, -1.01F, 1);
			armL = part(this, body, 0, 32, -1, 0, -1, 2, 3, 3, 4, -1, -6.5F);
			part(this, armL, 18, 40, -4, 0.01F, -4, 8, 0, 8, 0, 3, -1);
			armR = part(this, body, 0, 38, -1, 0, -1, 2, 3, 3, -4, -1, -6.5F);
			part(this, armR, 2, 40, -4, 0.01F, -5, 8, 0, 8, 0, 3, 0);
			legL = part(this, root, 14, 25, -1, 0, -2, 3, 3, 4, 3.5F, -3, 4);
			part(this, legL, 2, 32, -4, 0.01F, -4, 8, 0, 8, 2, 3, 0);
			legR = part(this, root, 0, 25, -2, 0, -2, 3, 3, 4, -3.5F, -3, 4);
			part(this, legR, 18, 32, -4, 0.01F, -4, 8, 0, 8, -2, 3, 0);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			int t = e instanceof EntityFrog ? ((EntityFrog) e).getTongue() : 0;
			float stick = t > 0 ? MathHelper.sin((10 - t) / 10.0F * (float) Math.PI) : 0;
			tongue.isHidden = t == 0;
			tongue.rotateAngleX = -stick * 0.3F;
			head.rotateAngleX = -stick * 0.6F;
			// croaks now and then: the throat puffs out
			float c = (age + e.getEntityId() * 37) % 200;
			croak.isHidden = c > 40;
			float puff = c <= 40 ? 1.0F + MathHelper.sin(c / 40.0F * (float) Math.PI * 4) * 0.3F : 1.0F;
			croak.offsetZ = 0;
			float swim = e.isInWater() ? 1 : 0;
			float w = MathHelper.cos(limbSwing * 1.3F) * amt;
			legL.rotateAngleX = w * 1.2F + swim * 0.8F;
			legR.rotateAngleX = -w * 1.2F + swim * 0.8F;
			armL.rotateAngleX = -w * 0.8F;
			armR.rotateAngleX = w * 0.8F;
			body.rotateAngleX = -Math.abs(w) * 0.2F;
			root.render(scale);
			if (!croak.isHidden && puff != 1.0F) {
				// (the croak sack is drawn with the body)
			}
		}
	}

	// ------------------------------------------------------------------ tadpole
	public static class Tadpole extends ModelBase {
		final ModelRenderer body, tail;

		public Tadpole() {
			this.textureWidth = 16;
			this.textureHeight = 16;
			body = part(this, null, 0, 0, -1.5F, -1, 0, 3, 2, 3, 0, 22, -3);
			tail = part(this, null, 0, 0, 0, -1, 0, 0, 2, 7, 0, 22, 0);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			tail.rotateAngleY = MathHelper.sin(age * (e.isInWater() ? 0.6F : 1.5F)) * 0.5F;
			body.render(scale);
			tail.render(scale);
		}
	}

	// ------------------------------------------------------------------ allay
	public static class Allay extends ModelBase {
		final ModelRenderer root, head, body, armR, armL, wingR, wingL;

		public Allay() {
			this.textureWidth = 32;
			this.textureHeight = 32;
			root = group(null, this, 0, 23.5F, 0);
			head = part(this, root, 0, 0, -2.5F, -5, -2.5F, 5, 5, 5, 0, -3.99F, 0);
			body = part(this, root, 0, 10, -1.5F, 0, -1, 3, 4, 2, 0, -4, 0);
			part(this, body, 0, 16, -1.5F, 0, -1, 3, 5, 2, 0, 0, 0, -0.2F);
			armR = part(this, body, 23, 0, -0.75F, -0.5F, -1, 1, 4, 2, -1.75F, 0.5F, 0, -0.01F);
			armL = part(this, body, 23, 6, -0.25F, -0.5F, -1, 1, 4, 2, 1.75F, 0.5F, 0, -0.01F);
			wingR = part(this, body, 16, 14, 0, 1, 0, 0, 5, 8, -0.5F, 0, 0.6F);
			wingL = part(this, body, 16, 14, 0, 1, 0, 0, 5, 8, 0.5F, 0, 0.6F);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			boolean dancing = e instanceof EntityAllay && ((EntityAllay) e).isDancing();
			boolean holding = e instanceof EntityLivingBase && !((EntityLivingBase) e).getHeldItemMainhand().func_190926_b();
			head.rotateAngleY = yaw * RAD;
			head.rotateAngleX = pitch * RAD;
			float flap = MathHelper.cos(age * 0.6F) * 0.6F;
			wingR.rotateAngleY = -0.78F - flap * 0.5F;
			wingL.rotateAngleY = 0.78F + flap * 0.5F;
			wingR.rotateAngleX = wingL.rotateAngleX = 0.43F;
			body.rotateAngleX = amt * 0.75F;
			// arms forward while carrying, swinging while dancing
			float armX = holding ? -1.0F : -0.2F - amt * 0.5F;
			armR.rotateAngleX = armL.rotateAngleX = armX;
			armR.rotateAngleZ = holding ? 0.2F : 0.35F + MathHelper.sin(age * 0.1F) * 0.1F;
			armL.rotateAngleZ = -armR.rotateAngleZ;
			root.rotateAngleY = 0;
			root.offsetY = MathHelper.sin(age * 0.1F) * 0.02F;
			if (dancing) {
				root.rotateAngleZ = MathHelper.sin(age * 0.4F) * 0.2F;
				head.rotateAngleZ = MathHelper.sin(age * 0.4F) * 0.3F;
			} else {
				root.rotateAngleZ = 0;
				head.rotateAngleZ = 0;
			}
			root.render(scale);
		}
	}

	// ------------------------------------------------------------------ warden
	public static class Warden extends ModelBase {
		final ModelRenderer root, body, head, tendrilR, tendrilL, armR, armL, legR, legL, ribR, ribL;

		public Warden() {
			this.textureWidth = 128;
			this.textureHeight = 128;
			root = group(null, this, 0, 24, 0);
			body = part(this, root, 0, 0, -9, -13, -4, 18, 21, 11, 0, -21, 0);
			ribR = part(this, body, 90, 11, -2, -11, -0.1F, 9, 21, 0, -7, -2, -4);
			ribL = new ModelRenderer(this, 90, 11);
			ribL.mirror = true;
			ribL.addBox(-7, -11, -0.1F, 9, 21, 0);
			ribL.setRotationPoint(7, -2, -4);
			body.addChild(ribL);
			head = part(this, body, 0, 32, -8, -16, -5, 16, 16, 10, 0, -13, 0);
			tendrilR = part(this, head, 52, 32, -16, -13, 0, 16, 16, 0, -8, -12, 0);
			tendrilL = part(this, head, 58, 0, 0, -13, 0, 16, 16, 0, 8, -12, 0);
			armR = part(this, body, 44, 50, -4, 0, -4, 8, 28, 8, -13, -13, 1);
			armL = part(this, body, 0, 58, -4, 0, -4, 8, 28, 8, 13, -13, 1);
			legR = part(this, root, 76, 48, -3.1F, 0, -3, 6, 13, 6, -5.9F, -13, 0);
			legL = part(this, root, 76, 76, -2.9F, 0, -3, 6, 13, 6, 5.9F, -13, 0);
		}

		public void setLivingAnimations(EntityLivingBase e, float limbSwing, float amt, float pt) {
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			EntityWarden w = e instanceof EntityWarden ? (EntityWarden) e : null;
			int pose = w != null ? w.getPose() : 0;
			float pt = age - e.ticksExisted;
			head.rotateAngleY = yaw * RAD;
			head.rotateAngleX = pitch * RAD;
			float walk = MathHelper.cos(limbSwing * 0.6662F) * amt;
			legR.rotateAngleX = walk * 1.0F;
			legL.rotateAngleX = -walk * 1.0F;
			armR.rotateAngleX = -walk * 0.8F;
			armL.rotateAngleX = walk * 0.8F;
			body.rotateAngleZ = walk * 0.1F;
			body.rotateAngleX = 0;
			armR.rotateAngleZ = armL.rotateAngleZ = 0;
			float twitch = w != null && w.tendrilTicks > 0 ? MathHelper.cos(age * 2.25F) * (float) Math.PI * 0.1F * (w.tendrilTicks - pt) / 10.0F : 0;
			tendrilR.rotateAngleX = twitch;
			tendrilL.rotateAngleX = -twitch;
			// attack swing
			if (this.swingProgress > 0) {
				float s = MathHelper.sin(this.swingProgress * (float) Math.PI);
				armR.rotateAngleX = armL.rotateAngleX = -s * 2.0F;
			}
			root.offsetY = 0;
			if (w != null) {
				float t = w.clientPoseTicks + pt;
				if (pose == EntityWarden.ROARING) {
					float r = MathHelper.clamp(t / 10.0F, 0, 1);
					head.rotateAngleX = -0.6F * r;
					body.rotateAngleX = -0.2F * r;
					armR.rotateAngleZ = 0.6F * r;
					armL.rotateAngleZ = -0.6F * r;
				} else if (pose == EntityWarden.SNIFFING) {
					head.rotateAngleX = -0.3F + MathHelper.sin(t * 0.5F) * 0.1F;
					head.rotateAngleY = MathHelper.sin(t * 0.15F) * 0.8F;
				} else if (pose == EntityWarden.SONIC) {
					float r = MathHelper.clamp(t / 20.0F, 0, 1);
					armR.rotateAngleX = armL.rotateAngleX = -1.2F * r;
					armR.rotateAngleZ = 0.5F * r;
					armL.rotateAngleZ = -0.5F * r;
					body.rotateAngleX = -0.2F * r;
				} else if (pose == EntityWarden.EMERGING) {
					root.offsetY = 3.0F * (1.0F - MathHelper.clamp(t / 134.0F, 0, 1)); // rises out of the ground
				} else if (pose == EntityWarden.DIGGING) {
					root.offsetY = 3.0F * MathHelper.clamp(t / 100.0F, 0, 1);
				}
			}
			root.render(scale);
		}
	}

	/** Draws the model again with an extra texture at full brightness, faded by {@code alpha(e, pt)}. */
	static abstract class GlowLayer<T extends EntityLivingBase> implements LayerRenderer<T> {
		final RenderLivingBase<T> renderer;
		final ResourceLocation tex;

		GlowLayer(RenderLivingBase<T> r, ResourceLocation tex) {
			this.renderer = r;
			this.tex = tex;
		}

		abstract float alpha(T e, float pt);

		public void doRenderLayer(T e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
			float a = alpha(e, pt);
			if (a <= 0.01F) return;
			this.renderer.bindTexture(this.tex);
			GlStateManager.enableBlend();
			GlStateManager.blendFunc(770, 771);
			GlStateManager.depthFunc(515);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
			GlStateManager.color(1.0F, 1.0F, 1.0F, a);
			this.renderer.getMainModel().render(e, limbSwing, amt, age, yaw, pitch, scale);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			int light = e.getBrightnessForRender();
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
			GlStateManager.disableBlend();
		}

		public boolean shouldCombineTextures() {
			return false;
		}
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityFrog.class, new RenderLiving<EntityFrog>(rm, new Frog(), 0.3F) {
			protected ResourceLocation getEntityTexture(EntityFrog e) {
				return FROG[e.getVariant()];
			}
		});
		rm.bpRegisterRender(EntityTadpole.class, new RenderLiving<EntityTadpole>(rm, new Tadpole(), 0.14F) {
			protected ResourceLocation getEntityTexture(EntityTadpole e) {
				return TADPOLE;
			}
		});
		rm.bpRegisterRender(EntityAllay.class, new RenderLiving<EntityAllay>(rm, new Allay(), 0.2F) {
			{
				this.addLayer(new LayerRenderer<EntityAllay>() { // the item it's carrying, held out in front
					public void doRenderLayer(EntityAllay e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
						ItemStack s = e.getHeldItemMainhand();
						if (s.func_190926_b()) return;
						GlStateManager.pushMatrix();
						GlStateManager.translate(0.0F, 1.2F, -0.2F);
						GlStateManager.scale(0.5F, 0.5F, 0.5F);
						GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
						Minecraft.getMinecraft().getItemRenderer().renderItemSide(e, s, ItemCameraTransforms.TransformType.GROUND, false);
						GlStateManager.popMatrix();
					}

					public boolean shouldCombineTextures() {
						return false;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityAllay e) {
				return ALLAY;
			}

			public void doRender(EntityAllay e, double x, double y, double z, float yaw, float pt) {
				GlStateManager.enableBlend();
				GlStateManager.blendFunc(770, 771);
				super.doRender(e, x, y, z, yaw, pt);
				GlStateManager.disableBlend();
			}
		});
		rm.bpRegisterRender(EntityWarden.class, new RenderLiving<EntityWarden>(rm, new Warden(), 0.9F) {
			{
				this.addLayer(new GlowLayer<EntityWarden>(this, WARDEN_GLOW) {
					float alpha(EntityWarden e, float pt) {
						return 1.0F;
					}
				});
				this.addLayer(new GlowLayer<EntityWarden>(this, WARDEN_HEART) {
					float alpha(EntityWarden e, float pt) { // beats faster when angry
						float rate = 0.1F + MathHelper.clamp(e.getAnger() / 80.0F, 0, 1) * 0.3F;
						return Math.max(0.0F, MathHelper.cos((e.ticksExisted + pt) * rate));
					}
				});
				this.addLayer(new GlowLayer<EntityWarden>(this, WARDEN_SPOTS_1) {
					float alpha(EntityWarden e, float pt) {
						return Math.max(0.0F, MathHelper.cos((e.ticksExisted + pt) * 0.045F)) * 0.6F;
					}
				});
				this.addLayer(new GlowLayer<EntityWarden>(this, WARDEN_SPOTS_2) {
					float alpha(EntityWarden e, float pt) {
						return Math.max(0.0F, MathHelper.cos((e.ticksExisted + pt) * 0.045F + (float) Math.PI)) * 0.6F;
					}
				});
			}

			protected ResourceLocation getEntityTexture(EntityWarden e) {
				return WARDEN;
			}
		});
		rm.bpRegisterRender(net.minecraft.backport.v1_19.EntityChestBoat.class, new net.minecraft.backport.v1_19.RenderChestBoat(rm));
	}
}
