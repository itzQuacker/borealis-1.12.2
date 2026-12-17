package net.minecraft.backport.v1_13.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderZombie;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Renderers for the 1.13 mobs (registered from Backport113.registerRenders). */
public final class Renders113 {

	private static final ResourceLocation DROWNED = new ResourceLocation("textures/entity/zombie/drowned.png");
	private static final ResourceLocation DROWNED_OUTER = new ResourceLocation("textures/entity/zombie/drowned_outer_layer.png");
	private static final ResourceLocation PHANTOM = new ResourceLocation("textures/entity/phantom.png");
	private static final ResourceLocation PHANTOM_EYES = new ResourceLocation("textures/entity/phantom_eyes.png");
	private static final ResourceLocation DOLPHIN = new ResourceLocation("textures/entity/dolphin.png");
	private static final ResourceLocation COD = new ResourceLocation("textures/entity/fish/cod.png");
	private static final ResourceLocation SALMON = new ResourceLocation("textures/entity/fish/salmon.png");

	private Renders113() {
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityDrowned.class, new Drowned(rm));
		rm.bpRegisterRender(EntityPhantom.class, new Phantom(rm));
		rm.bpRegisterRender(EntityDolphin.class, new RenderLiving<EntityDolphin>(rm, new Models113.Dolphin(), 0.7F) {
			protected ResourceLocation getEntityTexture(EntityDolphin e) {
				return DOLPHIN;
			}
		});
		rm.bpRegisterRender(EntityBPFish.Cod.class, new Fish<EntityBPFish.Cod>(rm, new Models113.Cod(), COD, false));
		rm.bpRegisterRender(EntityBPFish.Salmon.class, new Fish<EntityBPFish.Salmon>(rm, new Models113.Salmon(), SALMON, true));
		rm.bpRegisterRender(EntityTurtle.class, new RenderLiving<EntityTurtle>(rm, new Models113b.Turtle(), 0.7F) {
			protected void preRenderCallback(EntityTurtle e, float pt) {
				if (e.isChild()) GlStateManager.scale(0.3F, 0.3F, 0.3F);
			}

			protected ResourceLocation getEntityTexture(EntityTurtle e) {
				return TURTLE;
			}
		});
		rm.bpRegisterRender(EntityPufferfish.class, new RenderLiving<EntityPufferfish>(rm, new Models113b.Puffer(), 0.2F) {
			protected void rotateCorpse(EntityPufferfish e, float age, float yaw, float pt) {
				GlStateManager.translate(0.0F, MathHelper.cos(age * 0.05F) * 0.08F, 0.0F);
				super.rotateCorpse(e, age, yaw, pt);
			}

			protected ResourceLocation getEntityTexture(EntityPufferfish e) {
				return PUFFER;
			}
		});
		rm.bpRegisterRender(EntityTropicalFish.class, new Tropical(rm));
	}

	private static final ResourceLocation TURTLE = new ResourceLocation("textures/entity/turtle/turtle.png");
	private static final ResourceLocation PUFFER = new ResourceLocation("textures/entity/fish/pufferfish.png");
	private static final ResourceLocation[] TROP_BASE = { new ResourceLocation("textures/entity/fish/tropical_a.png"), new ResourceLocation("textures/entity/fish/tropical_b.png") };
	private static final ResourceLocation[][] TROP_PATTERN = new ResourceLocation[2][6];
	static {
		for (int s = 0; s < 2; s++) for (int p = 0; p < 6; p++) TROP_PATTERN[s][p] = new ResourceLocation("textures/entity/fish/tropical_" + (s == 0 ? "a" : "b") + "_pattern_" + (p + 1) + ".png");
	}

	/** Tropical fish: the body tinted its colour, then the pattern tinted the second colour. */
	static class Tropical extends RenderLiving<EntityTropicalFish> {
		Tropical(RenderManager rm) {
			super(rm, new Models113b.Tropical(0.0F), 0.15F);
			final Tropical self = this;
			final Models113b.Tropical patternModel = new Models113b.Tropical(0.008F);
			this.addLayer(new LayerRenderer<EntityTropicalFish>() {
				public void doRenderLayer(EntityTropicalFish e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
					if (e.isInvisible()) return;
					self.bindTexture(TROP_PATTERN[e.shape()][Math.min(5, e.pattern())]);
					float[] c = net.minecraft.item.EnumDyeColor.byMetadata(e.patternColour()).func_193349_f();
					GlStateManager.color(c[0], c[1], c[2], 1.0F);
					patternModel.render(e, limbSwing, amt, age, yaw, pitch, scale);
					GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				}

				public boolean shouldCombineTextures() {
					return true;
				}
			});
		}

		public void doRender(EntityTropicalFish e, double x, double y, double z, float yaw, float pt) {
			float[] c = net.minecraft.item.EnumDyeColor.byMetadata(e.bodyColour()).func_193349_f();
			GlStateManager.color(c[0], c[1], c[2], 1.0F);
			super.doRender(e, x, y, z, yaw, pt);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}

		protected void rotateCorpse(EntityTropicalFish e, float age, float yaw, float pt) {
			super.rotateCorpse(e, age, yaw, pt);
			GlStateManager.rotate(4.3F * MathHelper.sin(0.6F * age), 0.0F, 1.0F, 0.0F);
			if (!e.isInWater()) {
				GlStateManager.translate(0.2F, 0.1F, 0.0F);
				GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
			}
		}

		protected ResourceLocation getEntityTexture(EntityTropicalFish e) {
			return TROP_BASE[e.shape()];
		}
	}

	/** Drowned: the zombie model with the drowned skin and its seaweed outer layer. */
	static class Drowned extends RenderZombie {
		Drowned(RenderManager rm) {
			super(rm);
			final ModelZombie outer = new ModelZombie(0.25F, false);
			final Drowned self = this;
			this.addLayer(new LayerRenderer<EntityZombie>() {
				public void doRenderLayer(EntityZombie e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float scale) {
					if (e.isInvisible()) return;
					outer.setModelAttributes(self.getMainModel());
					outer.setLivingAnimations(e, limbSwing, limbSwingAmount, pt);
					self.bindTexture(DROWNED_OUTER);
					GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
					outer.render(e, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
				}

				public boolean shouldCombineTextures() {
					return true;
				}
			});
		}

		protected ResourceLocation getEntityTexture(EntityZombie e) {
			return DROWNED;
		}
	}

	/** Phantom: tilts with its flight and has glowing eyes. */
	static class Phantom extends RenderLiving<EntityPhantom> {
		Phantom(RenderManager rm) {
			super(rm, new Models113.Phantom(), 0.75F);
			final Phantom self = this;
			this.addLayer(new LayerRenderer<EntityPhantom>() {
				public void doRenderLayer(EntityPhantom e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float scale) {
					self.bindTexture(PHANTOM_EYES);
					GlStateManager.enableBlend();
					GlStateManager.disableAlpha();
					GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE);
					GlStateManager.depthMask(!e.isInvisible());
					OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 61680 % 65536, 61680 / 65536);
					GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
					Minecraft.getMinecraft().entityRenderer.func_191514_d(true);
					self.getMainModel().render(e, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
					Minecraft.getMinecraft().entityRenderer.func_191514_d(false);
					int i = e.getBrightnessForRender();
					OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, i % 65536, i / 65536);
					self.setLightmap(e);
					GlStateManager.disableBlend();
					GlStateManager.enableAlpha();
					GlStateManager.depthMask(true);
				}

				public boolean shouldCombineTextures() {
					return false;
				}
			});
		}

		protected void preRenderCallback(EntityPhantom e, float pt) {
			GlStateManager.translate(0.0F, 1.3125F, 0.1875F);
		}

		protected void rotateCorpse(EntityPhantom e, float age, float yaw, float pt) {
			super.rotateCorpse(e, age, yaw, pt);
			GlStateManager.rotate(e.rotationPitch, 1.0F, 0.0F, 0.0F);
		}

		protected ResourceLocation getEntityTexture(EntityPhantom e) {
			return PHANTOM;
		}
	}

	/** Cod and salmon: wiggle as they swim, flop on their side out of water. */
	static class Fish<T extends EntityBPFish> extends RenderLiving<T> {
		private final ResourceLocation tex;
		private final boolean salmon;

		Fish(RenderManager rm, net.minecraft.client.model.ModelBase model, ResourceLocation tex, boolean salmon) {
			super(rm, model, salmon ? 0.4F : 0.3F);
			this.tex = tex;
			this.salmon = salmon;
		}

		protected void rotateCorpse(T e, float age, float yaw, float pt) {
			super.rotateCorpse(e, age, yaw, pt);
			boolean wet = e.isInWater();
			float a = (salmon && !wet ? 1.3F : 1.0F) * 4.3F * net.minecraft.util.math.MathHelper.sin((salmon && !wet ? 1.7F : 1.0F) * 0.6F * age);
			GlStateManager.rotate(a, 0.0F, 1.0F, 0.0F);
			if (salmon) GlStateManager.translate(0.0F, 0.0F, -0.4F);
			if (!wet) {
				GlStateManager.translate(salmon ? 0.2F : 0.1F, 0.1F, salmon ? 0.0F : -0.1F);
				GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
			}
		}

		protected ResourceLocation getEntityTexture(T e) {
			return tex;
		}
	}
}
