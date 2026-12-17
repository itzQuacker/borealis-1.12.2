package net.minecraft.client.renderer.entity;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.IMultipassModel;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBoat;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

public class RenderBoat extends Render<EntityBoat> {
	private static final ResourceLocation[] BOAT_TEXTURES = new ResourceLocation[] {
			new ResourceLocation("textures/entity/boat/boat_oak.png"),
			new ResourceLocation("textures/entity/boat/boat_spruce.png"),
			new ResourceLocation("textures/entity/boat/boat_birch.png"),
			new ResourceLocation("textures/entity/boat/boat_jungle.png"),
			new ResourceLocation("textures/entity/boat/boat_acacia.png"),
			new ResourceLocation("textures/entity/boat/boat_darkoak.png") };

	private static final ResourceLocation[] BP_TEXTURES = new ResourceLocation[EntityBoat.Type.values().length];

	/** instance of ModelBoat for rendering */
	protected ModelBase modelBoat = new ModelBoat();
	/** Backport (1.20): the bamboo raft's own model. */
	protected ModelBase bpRaft = new net.minecraft.backport.v1_20.mob.Renders120.Raft(false);

	public RenderBoat(RenderManager renderManagerIn) {
		super(renderManagerIn);
		this.shadowSize = 0.5F;
	}

	/**
	 * Renders the desired {@code T} type Entity.
	 */
	public void doRender(EntityBoat entity, double x, double y, double z, float entityYaw, float partialTicks) {
		GlStateManager.pushMatrix();
		this.setupTranslation(x, y, z);
		this.setupRotation(entity, entityYaw, partialTicks);
		this.bindEntityTexture(entity);

		if (this.renderOutlines) {
			GlStateManager.enableColorMaterial();
			// GlStateManager.enableOutlineMode(this.getTeamColor(entity));
		}

		(entity.getBoatType() == EntityBoat.Type.BAMBOO ? this.bpRaft : this.modelBoat).render(entity, partialTicks, 0.0F, -0.1F, 0.0F, 0.0F, 0.0625F);

		if (this.renderOutlines) {
			// GlStateManager.disableOutlineMode();
			GlStateManager.disableColorMaterial();
		}

		GlStateManager.popMatrix();
		super.doRender(entity, x, y, z, entityYaw, partialTicks);
	}

	public void setupRotation(EntityBoat p_188311_1_, float p_188311_2_, float p_188311_3_) {
		GlStateManager.rotate(180.0F - p_188311_2_, 0.0F, 1.0F, 0.0F);
		float f = (float) p_188311_1_.getTimeSinceHit() - p_188311_3_;
		float f1 = p_188311_1_.getDamageTaken() - p_188311_3_;

		if (f1 < 0.0F) {
			f1 = 0.0F;
		}

		if (f > 0.0F) {
			GlStateManager.rotate(MathHelper.sin(f) * f * f1 / 10.0F * (float) p_188311_1_.getForwardDirection(), 1.0F,
					0.0F, 0.0F);
		}

		GlStateManager.scale(-1.0F, -1.0F, 1.0F);
	}

	public void setupTranslation(double p_188309_1_, double p_188309_3_, double p_188309_5_) {
		GlStateManager.translate((float) p_188309_1_, (float) p_188309_3_ + 0.375F, (float) p_188309_5_);
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityBoat entity) {
		int t = entity.getBoatType().ordinal();
		if (t < BOAT_TEXTURES.length) return BOAT_TEXTURES[t];
		if (BP_TEXTURES[t] == null) BP_TEXTURES[t] = new ResourceLocation("textures/entity/boat/" + entity.getBoatType().getName() + ".png");
		return BP_TEXTURES[t]; // Backport: newer woods use their modern texture
	}

	public boolean isMultipass() {
		return true;
	}

	public void renderMultipass(EntityBoat p_188300_1_, double p_188300_2_, double p_188300_4_, double p_188300_6_,
			float p_188300_8_, float p_188300_9_) {
		if (p_188300_1_.getBoatType() == EntityBoat.Type.BAMBOO) return; // a raft has no inside to keep dry
		GlStateManager.pushMatrix();
		this.setupTranslation(p_188300_2_, p_188300_4_, p_188300_6_);
		this.setupRotation(p_188300_1_, p_188300_8_, p_188300_9_);
		this.bindEntityTexture(p_188300_1_);
		((IMultipassModel) this.modelBoat).renderMultipass(p_188300_1_, p_188300_9_, 0.0F, -0.1F, 0.0F, 0.0F, 0.0625F);
		GlStateManager.popMatrix();
	}
}
