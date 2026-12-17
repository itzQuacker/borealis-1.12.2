package net.minecraft.backport.v1_16.mob;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** 1.16 piglin model (player body, wide snouted head, floppy ears) and renderers for piglins and zombie pigmen (1.16 look). */
public class RenderPiglin<T extends EntityLiving> extends RenderBiped<T> {

	private final ResourceLocation tex;

	public RenderPiglin(RenderManager rm, ResourceLocation tex) {
		super(rm, new Model(), 0.5F);
		this.tex = tex;
		this.addLayer(new LayerBipedArmor(this) {
			protected void initArmor() {
				this.modelLeggings = new ModelBiped(0.5F);
				this.modelArmor = new ModelBiped(1.02F);
			}
		});
	}

	protected ResourceLocation getEntityTexture(T e) {
		return tex;
	}

	public static class Model extends ModelPlayer {
		private final ModelRenderer earRight, earLeft;

		public Model() {
			super(0.0F, false);
			this.bipedHead = new ModelRenderer(this);
			this.bipedHead.setRotationPoint(0.0F, 0.0F, 0.0F);
			this.bipedHead.setTextureOffset(0, 0).addBox(-5.0F, -8.0F, -4.0F, 10, 8, 8, 0.0F);
			this.bipedHead.setTextureOffset(31, 1).addBox(-2.0F, -4.0F, -5.0F, 4, 4, 1, 0.0F);
			this.bipedHead.setTextureOffset(2, 4).addBox(2.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F);
			this.bipedHead.setTextureOffset(2, 0).addBox(-3.0F, -2.0F, -5.0F, 1, 2, 1, 0.0F);
			earRight = new ModelRenderer(this);
			earRight.setRotationPoint(4.5F, -6.0F, 0.0F);
			earRight.setTextureOffset(51, 6).addBox(0.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F);
			this.bipedHead.addChild(earRight);
			earLeft = new ModelRenderer(this);
			earLeft.setRotationPoint(-4.5F, -6.0F, 0.0F);
			earLeft.setTextureOffset(39, 6).addBox(-1.0F, 0.0F, -2.0F, 1, 5, 4, 0.0F);
			this.bipedHead.addChild(earLeft);
			this.bipedHeadwear = new ModelRenderer(this);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			super.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			float wiggle = age * 0.1F + limbSwing * 0.5F;
			float amount = 0.08F + limbSwingAmount * 0.4F;
			earRight.rotateAngleZ = -0.5235988F - MathHelper.cos(wiggle * 1.2F) * amount;
			earLeft.rotateAngleZ = 0.5235988F + MathHelper.cos(wiggle) * amount;
		}
	}
}
