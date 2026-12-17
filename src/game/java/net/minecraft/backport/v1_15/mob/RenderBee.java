package net.minecraft.backport.v1_15.mob;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** 1.15 bee model (the 1.15 boxes and texture offsets) and its renderer (angry / nectar skins). */
public class RenderBee extends RenderLiving<EntityBee> {

	private static final ResourceLocation BEE = new ResourceLocation("textures/entity/bee/bee.png");
	private static final ResourceLocation ANGRY = new ResourceLocation("textures/entity/bee/bee_angry.png");
	private static final ResourceLocation NECTAR = new ResourceLocation("textures/entity/bee/bee_nectar.png");
	private static final ResourceLocation ANGRY_NECTAR = new ResourceLocation("textures/entity/bee/bee_angry_nectar.png");

	public RenderBee(RenderManager rm) {
		super(rm, new Model(), 0.4F);
	}

	protected ResourceLocation getEntityTexture(EntityBee e) {
		return e.isAngry() ? (e.hasNectar() ? ANGRY_NECTAR : ANGRY) : (e.hasNectar() ? NECTAR : BEE);
	}

	public static class Model extends ModelBase {
		private final ModelRenderer body, torso, stinger, leftWing, rightWing, frontLegs, middleLegs, backLegs;

		public Model() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = new ModelRenderer(this);
			body.setRotationPoint(0.0F, 19.0F, 0.0F);
			torso = new ModelRenderer(this, 0, 0);
			torso.setRotationPoint(0.0F, 0.0F, 0.0F);
			body.addChild(torso);
			torso.setTextureOffset(0, 0).addBox(-3.5F, -4.0F, -5.0F, 7, 7, 10, 0.0F);
			stinger = new ModelRenderer(this, 26, 7);
			stinger.addBox(0.0F, -1.0F, 5.0F, 0, 1, 2, 0.0F);
			torso.addChild(stinger);
			ModelRenderer leftAntenna = new ModelRenderer(this, 2, 0);
			leftAntenna.setRotationPoint(0.0F, -2.0F, -5.0F);
			leftAntenna.addBox(1.5F, -2.0F, -3.0F, 1, 2, 3, 0.0F);
			ModelRenderer rightAntenna = new ModelRenderer(this, 2, 3);
			rightAntenna.setRotationPoint(0.0F, -2.0F, -5.0F);
			rightAntenna.addBox(-2.5F, -2.0F, -3.0F, 1, 2, 3, 0.0F);
			torso.addChild(leftAntenna);
			torso.addChild(rightAntenna);
			rightWing = new ModelRenderer(this, 0, 18);
			rightWing.setRotationPoint(-1.5F, -4.0F, -3.0F);
			rightWing.rotateAngleY = -0.2618F;
			body.addChild(rightWing);
			rightWing.addBox(-9.0F, 0.0F, 0.0F, 9, 0, 6, 0.001F);
			leftWing = new ModelRenderer(this, 0, 18);
			leftWing.setRotationPoint(1.5F, -4.0F, -3.0F);
			leftWing.rotateAngleY = 0.2618F;
			leftWing.mirror = true;
			body.addChild(leftWing);
			leftWing.addBox(0.0F, 0.0F, 0.0F, 9, 0, 6, 0.001F);
			frontLegs = new ModelRenderer(this);
			frontLegs.setRotationPoint(1.5F, 3.0F, -2.0F);
			body.addChild(frontLegs);
			frontLegs.setTextureOffset(26, 1).addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
			middleLegs = new ModelRenderer(this);
			middleLegs.setRotationPoint(1.5F, 3.0F, 0.0F);
			body.addChild(middleLegs);
			middleLegs.setTextureOffset(26, 3).addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
			backLegs = new ModelRenderer(this);
			backLegs.setRotationPoint(1.5F, 3.0F, 2.0F);
			body.addChild(backLegs);
			backLegs.setTextureOffset(26, 5).addBox(-5.0F, 0.0F, 0.0F, 7, 2, 0, 0.0F);
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			if (this.isChild) {
				net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
				net.lax1dude.eaglercraft.opengl.GlStateManager.scale(0.5F, 0.5F, 0.5F);
				net.lax1dude.eaglercraft.opengl.GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
				body.render(scale);
				net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
			} else {
				body.render(scale);
			}
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			EntityBee bee = (EntityBee) e;
			stinger.showModel = !bee.hasStung();
			rightWing.rotateAngleX = 0.0F;
			rightWing.rotateAngleZ = MathHelper.cos(age * 2.1F) * (float) Math.PI * 0.15F;
			leftWing.rotateAngleX = rightWing.rotateAngleX;
			leftWing.rotateAngleY = 0.2618F;
			leftWing.rotateAngleZ = -rightWing.rotateAngleZ;
			frontLegs.rotateAngleX = (float) Math.PI / 4F;
			middleLegs.rotateAngleX = (float) Math.PI / 4F;
			backLegs.rotateAngleX = (float) Math.PI / 4F;
			body.rotateAngleX = 0.0F;
			body.rotateAngleY = 0.0F;
			body.rotateAngleZ = 0.0F;
			if (!bee.isAngry()) {
				float f = MathHelper.cos(age * 0.18F);
				body.rotateAngleX = 0.1F + f * (float) Math.PI * 0.025F;
				frontLegs.rotateAngleX = -f * (float) Math.PI * 0.1F + (float) Math.PI / 8F;
				backLegs.rotateAngleX = -f * (float) Math.PI * 0.05F + (float) Math.PI / 4F;
				body.rotationPointY = 19.0F - MathHelper.cos(age * 0.18F) * 0.9F;
			}
		}
	}
}
