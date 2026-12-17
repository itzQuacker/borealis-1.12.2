package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelPig;
import net.minecraft.client.renderer.entity.layers.LayerSaddle;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.util.ResourceLocation;

public class RenderPig extends RenderLiving<EntityPig> {
	private static final ResourceLocation BP_WARM = new ResourceLocation("textures/entity/pig/pig_warm.png");
	private static final ResourceLocation BP_COLD = new ResourceLocation("textures/entity/pig/pig_cold.png");

	private static final ResourceLocation PIG_TEXTURES = new ResourceLocation("textures/entity/pig/pig.png");

	public RenderPig(RenderManager p_i47198_1_) {
		super(p_i47198_1_, new ModelPig(), 0.7F);
		this.addLayer(new LayerSaddle(this));
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityPig entity) {
		int v = entity.bpVariant(); // Borealis (1.21.5): warm / cold variants
		return v == 1 ? BP_WARM : v == 2 ? BP_COLD : PIG_TEXTURES;
	}
}
