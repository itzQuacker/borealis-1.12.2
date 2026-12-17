package net.minecraft.backport.v1_13.mob;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/** 1.13 mob models, laid out to match the modern textures (same boxes and texture offsets as the 1.13 models). */
public final class Models113 {

	private Models113() {
	}

	private static ModelRenderer box(ModelBase m, int u, int v, float x, float y, float z, int w, int h, int d) {
		ModelRenderer r = new ModelRenderer(m, u, v);
		r.addBox(x, y, z, w, h, d);
		return r;
	}

	public static class Phantom extends ModelBase {
		private final ModelRenderer body, leftWing, leftWingTip, rightWing, rightWingTip, tail1, tail2;

		public Phantom() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = box(this, 0, 8, -3.0F, -2.0F, -8.0F, 5, 3, 9);
			tail1 = box(this, 3, 20, -2.0F, 0.0F, 0.0F, 3, 2, 6);
			tail1.setRotationPoint(0.0F, -2.0F, 1.0F);
			body.addChild(tail1);
			tail2 = box(this, 4, 29, -1.0F, 0.0F, 0.0F, 1, 1, 6);
			tail2.setRotationPoint(0.0F, 0.5F, 6.0F);
			tail1.addChild(tail2);
			leftWing = box(this, 23, 12, 0.0F, 0.0F, 0.0F, 6, 2, 9);
			leftWing.setRotationPoint(2.0F, -2.0F, -8.0F);
			leftWingTip = box(this, 16, 24, 0.0F, 0.0F, 0.0F, 13, 1, 9);
			leftWingTip.setRotationPoint(6.0F, 0.0F, 0.0F);
			leftWing.addChild(leftWingTip);
			rightWing = new ModelRenderer(this, 23, 12);
			rightWing.mirror = true;
			rightWing.addBox(-6.0F, 0.0F, 0.0F, 6, 2, 9);
			rightWing.setRotationPoint(-3.0F, -2.0F, -8.0F);
			rightWingTip = new ModelRenderer(this, 16, 24);
			rightWingTip.mirror = true;
			rightWingTip.addBox(-13.0F, 0.0F, 0.0F, 13, 1, 9);
			rightWingTip.setRotationPoint(-6.0F, 0.0F, 0.0F);
			rightWing.addChild(rightWingTip);
			body.rotateAngleX = -0.1F;
			ModelRenderer head = box(this, 0, 0, -4.0F, -2.0F, -5.0F, 7, 3, 5);
			head.setRotationPoint(0.0F, 1.0F, -7.0F);
			head.rotateAngleX = 0.2F;
			body.addChild(head);
			body.addChild(leftWing);
			body.addChild(rightWing);
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			body.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			float f = ((float) (e.getEntityId() * 3) + age) * 0.13F;
			leftWing.rotateAngleZ = MathHelper.cos(f) * 16.0F * 0.017453292F;
			leftWingTip.rotateAngleZ = MathHelper.cos(f) * 16.0F * 0.017453292F;
			rightWing.rotateAngleZ = -leftWing.rotateAngleZ;
			rightWingTip.rotateAngleZ = -leftWingTip.rotateAngleZ;
			tail1.rotateAngleX = -(5.0F + MathHelper.cos(f * 2.0F) * 5.0F) * 0.017453292F;
			tail2.rotateAngleX = -(5.0F + MathHelper.cos(f * 2.0F) * 5.0F) * 0.017453292F;
		}
	}

	public static class Dolphin extends ModelBase {
		private final ModelRenderer body, tail, tailFin;

		public Dolphin() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			body = box(this, 22, 0, -4.0F, -7.0F, 0.0F, 8, 7, 13);
			body.setRotationPoint(0.0F, 22.0F, -5.0F);
			ModelRenderer backFin = box(this, 51, 0, -0.5F, 0.0F, 8.0F, 1, 4, 5);
			backFin.rotateAngleX = (float) Math.PI / 3F;
			body.addChild(backFin);
			ModelRenderer leftFin = new ModelRenderer(this, 48, 20);
			leftFin.mirror = true;
			leftFin.addBox(-0.5F, -4.0F, 0.0F, 1, 4, 7);
			leftFin.setRotationPoint(2.0F, -2.0F, 4.0F);
			leftFin.rotateAngleX = (float) Math.PI / 3F;
			leftFin.rotateAngleZ = 2.0943952F;
			body.addChild(leftFin);
			ModelRenderer rightFin = box(this, 48, 20, -0.5F, -4.0F, 0.0F, 1, 4, 7);
			rightFin.setRotationPoint(-2.0F, -2.0F, 4.0F);
			rightFin.rotateAngleX = (float) Math.PI / 3F;
			rightFin.rotateAngleZ = -2.0943952F;
			body.addChild(rightFin);
			tail = box(this, 0, 19, -2.0F, -2.5F, 0.0F, 4, 5, 11);
			tail.setRotationPoint(0.0F, -2.5F, 11.0F);
			tail.rotateAngleX = -0.10471976F;
			body.addChild(tail);
			tailFin = box(this, 19, 20, -5.0F, -0.5F, 0.0F, 10, 1, 6);
			tailFin.setRotationPoint(0.0F, 0.0F, 9.0F);
			tail.addChild(tailFin);
			ModelRenderer head = box(this, 0, 0, -4.0F, -3.0F, -3.0F, 8, 7, 6);
			head.setRotationPoint(0.0F, -4.0F, -3.0F);
			head.addChild(box(this, 0, 13, -1.0F, 2.0F, -7.0F, 2, 2, 4));
			body.addChild(head);
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			body.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			body.rotateAngleX = pitch * 0.017453292F;
			body.rotateAngleY = yaw * 0.017453292F;
			if (e.motionX * e.motionX + e.motionZ * e.motionZ > 1.0E-7D) {
				body.rotateAngleX += -0.05F - 0.05F * MathHelper.cos(age * 0.3F);
				tail.rotateAngleX = -0.1F * MathHelper.cos(age * 0.3F);
				tailFin.rotateAngleX = -0.2F * MathHelper.cos(age * 0.3F);
			}
		}
	}

	public static class Cod extends ModelBase {
		private final ModelRenderer body, head, nose, finRight, finLeft, tailFin, topFin;

		public Cod() {
			this.textureWidth = 32;
			this.textureHeight = 32;
			body = box(this, 0, 0, -1.0F, -2.0F, 0.0F, 2, 4, 7);
			body.setRotationPoint(0.0F, 22.0F, 0.0F);
			head = box(this, 11, 0, -1.0F, -2.0F, -3.0F, 2, 4, 3);
			head.setRotationPoint(0.0F, 22.0F, 0.0F);
			nose = box(this, 0, 0, -1.0F, -2.0F, -1.0F, 2, 3, 1);
			nose.setRotationPoint(0.0F, 22.0F, -3.0F);
			finRight = box(this, 22, 1, -2.0F, 0.0F, -1.0F, 2, 0, 2);
			finRight.setRotationPoint(-1.0F, 23.0F, 0.0F);
			finRight.rotateAngleZ = -(float) Math.PI / 4F;
			finLeft = box(this, 22, 4, 0.0F, 0.0F, -1.0F, 2, 0, 2);
			finLeft.setRotationPoint(1.0F, 23.0F, 0.0F);
			finLeft.rotateAngleZ = (float) Math.PI / 4F;
			tailFin = box(this, 22, 3, 0.0F, -2.0F, 0.0F, 0, 4, 4);
			tailFin.setRotationPoint(0.0F, 22.0F, 7.0F);
			topFin = box(this, 20, -6, 0.0F, -1.0F, -1.0F, 0, 1, 6);
			topFin.setRotationPoint(0.0F, 20.0F, 0.0F);
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			body.render(scale);
			head.render(scale);
			nose.render(scale);
			finRight.render(scale);
			finLeft.render(scale);
			tailFin.render(scale);
			topFin.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			float f = e.isInWater() ? 1.0F : 1.5F;
			tailFin.rotateAngleY = -f * 0.45F * MathHelper.sin(0.6F * age);
		}
	}

	public static class Salmon extends ModelBase {
		private final ModelRenderer bodyFront, bodyRear, head, finRight, finLeft;

		public Salmon() {
			this.textureWidth = 32;
			this.textureHeight = 32;
			bodyFront = box(this, 0, 0, -1.5F, -2.5F, 0.0F, 3, 5, 8);
			bodyFront.setRotationPoint(0.0F, 20.0F, 0.0F);
			bodyRear = box(this, 0, 13, -1.5F, -2.5F, 0.0F, 3, 5, 8);
			bodyRear.setRotationPoint(0.0F, 20.0F, 8.0F);
			head = box(this, 22, 0, -1.0F, -2.0F, -3.0F, 2, 4, 3);
			head.setRotationPoint(0.0F, 20.0F, 0.0F);
			ModelRenderer tail = box(this, 20, 10, 0.0F, -2.5F, 0.0F, 0, 5, 6);
			tail.setRotationPoint(0.0F, 0.0F, 8.0F);
			bodyRear.addChild(tail);
			ModelRenderer topFront = box(this, 2, 1, 0.0F, 0.0F, 0.0F, 0, 2, 3);
			topFront.setRotationPoint(0.0F, -4.5F, 5.0F);
			bodyFront.addChild(topFront);
			ModelRenderer topBack = box(this, 0, 2, 0.0F, 0.0F, 0.0F, 0, 2, 4);
			topBack.setRotationPoint(0.0F, -4.5F, -1.0F);
			bodyRear.addChild(topBack);
			finRight = box(this, -4, 0, -2.0F, 0.0F, 0.0F, 2, 0, 2);
			finRight.setRotationPoint(-1.5F, 21.5F, 0.0F);
			finRight.rotateAngleZ = -(float) Math.PI / 4F;
			finLeft = box(this, 0, 0, 0.0F, 0.0F, 0.0F, 2, 0, 2);
			finLeft.setRotationPoint(1.5F, 21.5F, 0.0F);
			finLeft.rotateAngleZ = (float) Math.PI / 4F;
		}

		public void render(Entity e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, e);
			bodyFront.render(scale);
			bodyRear.render(scale);
			head.render(scale);
			finRight.render(scale);
			finLeft.render(scale);
		}

		public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity e) {
			float f = e.isInWater() ? 1.0F : 1.3F, g = e.isInWater() ? 1.0F : 1.7F;
			bodyRear.rotateAngleY = -f * 0.25F * MathHelper.sin(g * 0.6F * age);
		}
	}
}
