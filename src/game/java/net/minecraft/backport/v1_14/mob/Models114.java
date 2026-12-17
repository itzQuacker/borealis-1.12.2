package net.minecraft.backport.v1_14.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelQuadruped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.MathHelper;

/** 1.14 mob models with the same boxes as 1.14: fox, panda, ravager, wandering trader. */
public final class Models114 {

	private Models114() {
	}

	static final float RAD = (float) Math.PI / 180F;

	/** For other packages: see renderAgeable. */
	public static void bpRenderAgeable(Entity e, float scale, ModelRenderer head, ModelRenderer... body) {
		renderAgeable(e, scale, head, body);
	}

	/** Renders parts at half size for babies (with a bigger head, like vanilla's quadrupeds). */
	static void renderAgeable(Entity e, float scale, ModelRenderer head, ModelRenderer... body) {
		boolean child = e instanceof EntityLivingBase && ((EntityLivingBase) e).isChild();
		if (child) {
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.75F, 0.75F, 0.75F);
			GlStateManager.translate(0.0F, 8.0F * scale, 2.0F * scale);
			if (head != null) head.render(scale);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			for (ModelRenderer r : body) r.render(scale);
			GlStateManager.popMatrix();
		} else {
			if (head != null) head.render(scale);
			for (ModelRenderer r : body) r.render(scale);
		}
	}

	public static class Fox extends ModelBase {
		final ModelRenderer head, body, leg1, leg2, leg3, leg4, tail;

		public Fox() {
			this.textureWidth = 48;
			this.textureHeight = 32;
			head = new ModelRenderer(this, 1, 5);
			head.addBox(-3.0F, -2.0F, -5.0F, 8, 6, 6);
			head.setRotationPoint(-1.0F, 16.5F, -3.0F);
			ModelRenderer earR = new ModelRenderer(this, 8, 1);
			earR.addBox(-3.0F, -4.0F, -4.0F, 2, 2, 1);
			ModelRenderer earL = new ModelRenderer(this, 15, 1);
			earL.addBox(3.0F, -4.0F, -4.0F, 2, 2, 1);
			ModelRenderer nose = new ModelRenderer(this, 6, 18);
			nose.addBox(-1.0F, 2.01F, -8.0F, 4, 2, 3);
			head.addChild(earR);
			head.addChild(earL);
			head.addChild(nose);
			body = new ModelRenderer(this, 24, 15);
			body.addBox(-3.0F, 3.999F, -3.5F, 6, 11, 6);
			body.setRotationPoint(0.0F, 16.0F, -6.0F);
			leg1 = new ModelRenderer(this, 13, 24);
			leg1.addBox(2.0F, 0.5F, -1.0F, 2, 6, 2, 0.001F);
			leg1.setRotationPoint(-5.0F, 17.5F, 7.0F);
			leg2 = new ModelRenderer(this, 4, 24);
			leg2.addBox(2.0F, 0.5F, -1.0F, 2, 6, 2, 0.001F);
			leg2.setRotationPoint(-1.0F, 17.5F, 7.0F);
			leg3 = new ModelRenderer(this, 13, 24);
			leg3.addBox(2.0F, 0.5F, -1.0F, 2, 6, 2, 0.001F);
			leg3.setRotationPoint(-5.0F, 17.5F, 0.0F);
			leg4 = new ModelRenderer(this, 4, 24);
			leg4.addBox(2.0F, 0.5F, -1.0F, 2, 6, 2, 0.001F);
			leg4.setRotationPoint(-1.0F, 17.5F, 0.0F);
			tail = new ModelRenderer(this, 30, 0);
			tail.addBox(2.0F, 0.0F, -1.0F, 4, 9, 5);
			tail.setRotationPoint(-4.0F, 15.0F, -1.0F);
			body.addChild(tail);
		}

		public void setLivingAnimations(EntityLivingBase e, float limbSwing, float amt, float pt) {
			boolean sleep = e instanceof EntityFox && ((EntityFox) e).isFoxSleeping();
			body.rotateAngleX = (float) Math.PI / 2F;
			tail.rotateAngleX = -0.05235988F;
			body.rotateAngleZ = 0.0F;
			head.rotateAngleZ = 0.0F;
			body.setRotationPoint(0.0F, 16.0F, -6.0F);
			head.setRotationPoint(-1.0F, 16.5F, -3.0F);
			tail.setRotationPoint(-4.0F, 15.0F, -1.0F);
			leg1.showModel = leg2.showModel = leg3.showModel = leg4.showModel = true;
			if (e.isSneaking()) { // crouching to pounce
				body.rotateAngleX = 1.6755161F;
				body.setRotationPoint(0.0F, 16.6F, -6.0F);
				head.setRotationPoint(-1.0F, 16.6F, -3.0F);
			}
			if (sleep) {
				body.rotateAngleZ = -(float) Math.PI / 2F;
				body.setRotationPoint(0.0F, 21.0F, -6.0F);
				tail.rotateAngleX = -2.6179938F;
				head.setRotationPoint(1.0F, 19.49F, -3.0F);
				leg1.showModel = leg2.showModel = leg3.showModel = leg4.showModel = false;
			}
		}

		public void setRotationAngles(float limbSwing, float amt, float age, float yaw, float pitch, float scale, Entity e) {
			boolean sleep = e instanceof EntityFox && ((EntityFox) e).isFoxSleeping();
			if (sleep) {
				head.rotateAngleX = 0.0F;
				head.rotateAngleY = -2.0943952F;
				head.rotateAngleZ = MathHelper.cos(age * 0.027F) / 22.0F;
				return;
			}
			head.rotateAngleX = pitch * RAD;
			head.rotateAngleY = yaw * RAD;
			leg1.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * amt;
			leg2.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * amt;
			leg3.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * amt;
			leg4.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * amt;
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, amt, age, yaw, pitch, scale, e);
			renderAgeable(e, scale, head, body, leg1, leg2, leg3, leg4);
		}
	}

	public static class Panda extends ModelQuadruped {
		public Panda() {
			super(9, 0.0F);
			this.textureWidth = 64;
			this.textureHeight = 64;
			this.childYOffset = 23.0F;
			this.childZOffset = 4.8F;
			this.head = new ModelRenderer(this, 0, 6);
			this.head.addBox(-6.5F, -5.0F, -4.0F, 13, 10, 9);
			this.head.setRotationPoint(0.0F, 11.5F, -17.0F);
			this.head.setTextureOffset(45, 16).addBox(-3.5F, 0.0F, -6.0F, 7, 5, 2);
			this.head.setTextureOffset(52, 25).addBox(-8.5F, -8.0F, -1.0F, 5, 4, 1);
			this.head.setTextureOffset(52, 25).addBox(3.5F, -8.0F, -1.0F, 5, 4, 1);
			this.body = new ModelRenderer(this, 0, 25);
			this.body.addBox(-9.5F, -13.0F, -6.5F, 19, 26, 13);
			this.body.setRotationPoint(0.0F, 10.0F, 0.0F);
			this.leg1 = new ModelRenderer(this, 40, 0);
			this.leg1.addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6);
			this.leg1.setRotationPoint(-5.5F, 15.0F, 9.0F);
			this.leg2 = new ModelRenderer(this, 40, 0);
			this.leg2.addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6);
			this.leg2.setRotationPoint(5.5F, 15.0F, 9.0F);
			this.leg3 = new ModelRenderer(this, 40, 0);
			this.leg3.addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6);
			this.leg3.setRotationPoint(-5.5F, 15.0F, -9.0F);
			this.leg4 = new ModelRenderer(this, 40, 0);
			this.leg4.addBox(-3.0F, 0.0F, -3.0F, 6, 9, 6);
			this.leg4.setRotationPoint(5.5F, 15.0F, -9.0F);
		}

		public void setRotationAngles(float limbSwing, float amt, float age, float yaw, float pitch, float scale, Entity e) {
			super.setRotationAngles(limbSwing, amt, age, yaw, pitch, scale, e);
			// worried pandas keep their head down, playful ones bob it
			if (e instanceof EntityPanda) {
				int g = ((EntityPanda) e).getGene();
				if (g == 2) this.head.rotateAngleX += 0.35F;
				else if (g == 3) this.head.rotateAngleZ = MathHelper.sin(age * 0.2F) * 0.15F;
				else this.head.rotateAngleZ = 0.0F;
			}
		}
	}

	public static class Ravager extends ModelBase {
		final ModelRenderer neck, head, mouth, body, leg1, leg2, leg3, leg4;

		public Ravager() {
			this.textureWidth = 128;
			this.textureHeight = 128;
			neck = new ModelRenderer(this);
			neck.setRotationPoint(0.0F, -7.0F, -1.5F);
			neck.setTextureOffset(68, 73).addBox(-5.0F, -1.0F, -18.0F, 10, 10, 18);
			head = new ModelRenderer(this);
			head.setRotationPoint(0.0F, 16.0F, -17.0F);
			head.setTextureOffset(0, 0).addBox(-8.0F, -20.0F, -14.0F, 16, 20, 16);
			head.setTextureOffset(0, 0).addBox(-2.0F, -6.0F, -18.0F, 4, 8, 4);
			ModelRenderer hornR = new ModelRenderer(this);
			hornR.setRotationPoint(-10.0F, -14.0F, -8.0F);
			hornR.setTextureOffset(74, 55).addBox(0.0F, -14.0F, -2.0F, 2, 14, 4);
			hornR.rotateAngleX = 1.0995574F;
			head.addChild(hornR);
			ModelRenderer hornL = new ModelRenderer(this);
			hornL.mirror = true;
			hornL.setRotationPoint(8.0F, -14.0F, -8.0F);
			hornL.setTextureOffset(74, 55).addBox(0.0F, -14.0F, -2.0F, 2, 14, 4);
			hornL.rotateAngleX = 1.0995574F;
			head.addChild(hornL);
			mouth = new ModelRenderer(this);
			mouth.setRotationPoint(0.0F, -2.0F, 2.0F);
			mouth.setTextureOffset(0, 36).addBox(-8.0F, 0.0F, -16.0F, 16, 3, 16);
			head.addChild(mouth);
			neck.addChild(head);
			body = new ModelRenderer(this);
			body.setTextureOffset(0, 55).addBox(-7.0F, -10.0F, -7.0F, 14, 16, 20);
			body.setTextureOffset(0, 91).addBox(-6.0F, 6.0F, -7.0F, 12, 13, 18);
			body.setRotationPoint(0.0F, 1.0F, 2.0F);
			leg1 = new ModelRenderer(this, 96, 0);
			leg1.addBox(-4.0F, 0.0F, -4.0F, 8, 37, 8);
			leg1.setRotationPoint(-8.0F, -13.0F, 18.0F);
			leg2 = new ModelRenderer(this, 96, 0);
			leg2.mirror = true;
			leg2.addBox(-4.0F, 0.0F, -4.0F, 8, 37, 8);
			leg2.setRotationPoint(8.0F, -13.0F, 18.0F);
			leg3 = new ModelRenderer(this, 64, 0);
			leg3.addBox(-4.0F, 0.0F, -4.0F, 8, 37, 8);
			leg3.setRotationPoint(-8.0F, -13.0F, -5.0F);
			leg4 = new ModelRenderer(this, 64, 0);
			leg4.mirror = true;
			leg4.addBox(-4.0F, 0.0F, -4.0F, 8, 37, 8);
			leg4.setRotationPoint(8.0F, -13.0F, -5.0F);
		}

		private float attack;

		public void setLivingAnimations(EntityLivingBase e, float limbSwing, float amt, float pt) {
			int t = e instanceof EntityRavager ? ((EntityRavager) e).getAttackTick() : 0;
			attack = t > 0 ? MathHelper.sin(((float) t - pt) / 10.0F * (float) Math.PI) : 0.0F;
		}

		public void setRotationAngles(float limbSwing, float amt, float age, float yaw, float pitch, float scale, Entity e) {
			head.rotateAngleX = pitch * RAD;
			head.rotateAngleY = yaw * RAD;
			body.rotateAngleX = (float) Math.PI / 2F;
			float f = 0.4F * amt;
			leg1.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * f;
			leg2.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * f;
			leg3.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * f;
			leg4.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * f;
			mouth.rotateAngleX = (float) Math.PI / 2F * 0.6F * attack;
			neck.rotationPointY = -7.0F + attack * 3.0F;
			neck.rotateAngleX = attack * 0.35F;
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			this.setRotationAngles(limbSwing, amt, age, yaw, pitch, scale, e);
			neck.render(scale);
			body.render(scale);
			leg1.render(scale);
			leg2.render(scale);
			leg3.render(scale);
			leg4.render(scale);
		}
	}

	/** 1.14 villager model with the hat/hood layer the wandering trader uses. */
	public static class Trader extends ModelVillager {
		public Trader() {
			super(0.0F, 0.0F, 64, 64);
			ModelRenderer hood = new ModelRenderer(this).setTextureSize(64, 64);
			hood.setTextureOffset(32, 0).addBox(-4.0F, -10.0F, -4.0F, 8, 10, 8, 0.51F);
			this.villagerHead.addChild(hood);
		}
	}
}
