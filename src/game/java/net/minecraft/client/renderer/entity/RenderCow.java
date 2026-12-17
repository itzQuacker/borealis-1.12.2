package net.minecraft.client.renderer.entity;

import net.minecraft.client.model.ModelCow;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.util.ResourceLocation;

public class RenderCow extends RenderLiving<EntityCow> {
	private static final ResourceLocation BP_WARM = new ResourceLocation("textures/entity/cow/cow_warm.png");
	private static final ResourceLocation BP_COLD = new ResourceLocation("textures/entity/cow/cow_cold.png");

	private static final ResourceLocation COW_TEXTURES = new ResourceLocation("textures/entity/cow/cow.png");

	public RenderCow(RenderManager p_i47210_1_) {
		super(p_i47210_1_, new ModelCow(), 0.7F);
	}

	/**
	 * Returns the location of an entity's texture. Doesn't seem to be called unless
	 * you call Render.bindEntityTexture.
	 */
	protected ResourceLocation getEntityTexture(EntityCow entity) {
		int v = entity.bpVariant(); // Borealis (1.21.5): warm / cold variants
		return v == 1 ? BP_WARM : v == 2 ? BP_COLD : COW_TEXTURES;
	}
}
