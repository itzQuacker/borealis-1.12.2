package net.minecraft.backport.v1_14.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelIllager;
import net.minecraft.client.model.ModelOcelot;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;

/** Renderers for the 1.14 mobs (registered from Backport114.registerRenders). */
public final class Renders114 {

	private Renders114() {
	}

	static ResourceLocation tex(String path) {
		return new ResourceLocation("textures/entity/" + path + ".png");
	}

	static final ResourceLocation[] FOX = { tex("fox/fox"), tex("fox/fox_snow") };
	static final ResourceLocation[] FOX_SLEEP = { tex("fox/fox_sleep"), tex("fox/fox_snow_sleep") };
	static final ResourceLocation[] PANDA = { tex("panda/panda"), tex("panda/panda_lazy"), tex("panda/panda_worried"), tex("panda/panda_playful"),
			tex("panda/panda_brown"), tex("panda/panda_weak"), tex("panda/panda_aggressive") };
	static final ResourceLocation[] CAT = new ResourceLocation[EntityCat.COATS.length];
	static final ResourceLocation CAT_COLLAR = tex("cat/cat_collar");
	static final ResourceLocation PILLAGER = tex("illager/pillager");
	static final ResourceLocation RAVAGER = tex("illager/ravager");
	static final ResourceLocation TRADER = tex("wandering_trader/wandering_trader");
	static {
		for (int i = 0; i < CAT.length; i++) CAT[i] = tex("cat/cat_" + EntityCat.COATS[i]);
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntityFox.class, new RenderLiving<EntityFox>(rm, new Models114.Fox(), 0.4F) {
			protected ResourceLocation getEntityTexture(EntityFox e) {
				int t = e.getFoxType() == 1 ? 1 : 0;
				return e.isFoxSleeping() ? FOX_SLEEP[t] : FOX[t];
			}
		});
		rm.bpRegisterRender(EntityPanda.class, new RenderLiving<EntityPanda>(rm, new Models114.Panda(), 0.9F) {
			protected ResourceLocation getEntityTexture(EntityPanda e) {
				return PANDA[e.getGene()];
			}
		});
		final RenderLiving<EntityCat> cat = new RenderLiving<EntityCat>(rm, new ModelOcelot(), 0.4F) {
			protected ResourceLocation getEntityTexture(EntityCat e) {
				return CAT[e.getCoat()];
			}

			protected void preRenderCallback(EntityCat e, float pt) {
				GlStateManager.scale(0.8F, 0.8F, 0.8F);
			}
		};
		final ModelOcelot collarModel = new ModelOcelot();
		cat.bpAddLayer(new LayerRenderer<EntityCat>() {
			public void doRenderLayer(EntityCat e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
				if (!e.isTamed() || e.isInvisible()) return;
				cat.bindTexture(CAT_COLLAR);
				float[] c = EnumDyeColor.byDyeDamage(e.getCollar()).func_193349_f();
				GlStateManager.color(c[0], c[1], c[2]);
				collarModel.setModelAttributes(cat.getMainModel());
				collarModel.setLivingAnimations(e, limbSwing, amt, pt);
				collarModel.render(e, limbSwing, amt, age, yaw, pitch, scale);
				GlStateManager.color(1.0F, 1.0F, 1.0F);
			}

			public boolean shouldCombineTextures() {
				return true;
			}
		});
		rm.bpRegisterRender(EntityCat.class, cat);
		final RenderLiving<EntityPillager> pillager = new RenderLiving<EntityPillager>(rm, new ModelIllager(0.0F, 0.0F, 64, 64), 0.5F) {
			protected ResourceLocation getEntityTexture(EntityPillager e) {
				return PILLAGER;
			}

			protected void preRenderCallback(EntityPillager e, float pt) {
				GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
			}
		};
		pillager.bpAddLayer(new LayerHeldItem(pillager) {
			public void doRenderLayer(EntityLivingBase e, float limbSwing, float amt, float pt, float age, float yaw, float pitch, float scale) {
				if (((EntityPillager) e).func_193077_p() != net.minecraft.entity.monster.AbstractIllager.IllagerArmPose.CROSSED) super.doRenderLayer(e, limbSwing, amt, pt, age, yaw, pitch, scale);
			}

			protected void func_191361_a(EnumHandSide side) {
				((ModelIllager) this.livingEntityRenderer.getMainModel()).func_191216_a(side).postRender(0.0625F);
			}
		});
		pillager.bpAddLayer(new net.minecraft.client.renderer.entity.layers.LayerCustomHead(((ModelIllager) pillager.getMainModel()).field_191217_a));
		rm.bpRegisterRender(EntityPillager.class, pillager);
		rm.bpRegisterRender(EntityRavager.class, new RenderLiving<EntityRavager>(rm, new Models114.Ravager(), 1.1F) {
			protected ResourceLocation getEntityTexture(EntityRavager e) {
				return RAVAGER;
			}
		});
		rm.bpRegisterRender(EntityWanderingTrader.class, new RenderLiving<EntityWanderingTrader>(rm, new Models114.Trader(), 0.5F) {
			protected ResourceLocation getEntityTexture(EntityWanderingTrader e) {
				return TRADER;
			}

			protected void preRenderCallback(EntityWanderingTrader e, float pt) {
				GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
			}
		});
	}
}
