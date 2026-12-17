package net.minecraft.backport.v1_19;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBoat;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBoat;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;

/** Draws a boat with a chest using the modern chest boat textures (textures/entity/chest_boat/<wood>.png). */
public class RenderChestBoat extends RenderBoat {

	private static final ResourceLocation[] TEXTURES = new ResourceLocation[EntityBoat.Type.values().length];

	public RenderChestBoat(RenderManager rm) {
		super(rm);
		this.modelBoat = new Model();
		this.bpRaft = new net.minecraft.backport.v1_20.mob.Renders120.Raft(true);
	}

	protected ResourceLocation getEntityTexture(EntityBoat boat) {
		int t = boat.getBoatType().ordinal();
		if (TEXTURES[t] == null) TEXTURES[t] = new ResourceLocation("textures/entity/chest_boat/" + boat.getBoatType().getName() + ".png");
		return TEXTURES[t];
	}

	/** The boat plus the 1.19 chest (bottom, lid and lock) at the back. */
	static class Model extends ModelBoat {
		final ModelRenderer bottom, lid, lock;

		Model() {
			super(128);
			bottom = new ModelRenderer(this, 0, 76).setTextureSize(128, 128);
			bottom.addBox(0.0F, 0.0F, 0.0F, 12, 8, 12);
			bottom.setRotationPoint(-2.0F, -5.0F, -6.0F);
			bottom.rotateAngleY = -(float) Math.PI / 2F;
			lid = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
			lid.addBox(0.0F, 0.0F, 0.0F, 12, 4, 12);
			lid.setRotationPoint(-2.0F, -9.0F, -6.0F);
			lid.rotateAngleY = -(float) Math.PI / 2F;
			lock = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
			lock.addBox(0.0F, 0.0F, 0.0F, 2, 4, 1);
			lock.setRotationPoint(-1.0F, -6.0F, -1.0F);
			lock.rotateAngleY = -(float) Math.PI / 2F;
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			super.render(e, limbSwing, amt, age, yaw, pitch, scale); // (already turned 90 degrees by the boat model)
			bottom.render(scale);
			lid.render(scale);
			lock.render(scale);
		}
	}

	/** Same rotation hooks as a normal boat; kept for symmetry with RenderBoat's multipass water mask. */
	public void doRender(EntityBoat entity, double x, double y, double z, float yaw, float partialTicks) {
		super.doRender(entity, x, y, z, yaw, partialTicks);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
