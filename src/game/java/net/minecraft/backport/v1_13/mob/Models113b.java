package net.minecraft.backport.v1_13.mob;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelQuadruped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

/** 1.13 models, second batch: turtle, pufferfish (3 sizes), tropical fish (2 shapes). Same boxes and offsets as 1.13. */
public final class Models113b {

	private Models113b() {
	}

	static ModelRenderer box(ModelBase m, int u, int v, float x, float y, float z, int w, int h, int d, float rx, float ry, float rz) {
		ModelRenderer r = new ModelRenderer(m, u, v);
		r.addBox(x, y, z, w, h, d);
		r.setRotationPoint(rx, ry, rz);
		return r;
	}

	public static class Turtle extends ModelQuadruped {
		public Turtle() {
			super(12, 0.0F);
			this.textureWidth = 128;
			this.textureHeight = 64;
			this.childYOffset = 120.0F / 16.0F;
			this.head = box(this, 3, 0, -3.0F, -1.0F, -3.0F, 6, 5, 6, 0.0F, 19.0F, -10.0F);
			this.body = new ModelRenderer(this);
			this.body.setTextureOffset(7, 37).addBox(-9.5F, 3.0F, -10.0F, 19, 20, 6, 0.0F);
			this.body.setTextureOffset(31, 1).addBox(-5.5F, 3.0F, -13.0F, 11, 18, 3, 0.0F);
			this.body.setRotationPoint(0.0F, 11.0F, -10.0F);
			this.leg1 = box(this, 1, 23, -2.0F, 0.0F, 0.0F, 4, 1, 10, -3.5F, 22.0F, 11.0F);
			this.leg2 = box(this, 1, 12, -2.0F, 0.0F, 0.0F, 4, 1, 10, 3.5F, 22.0F, 11.0F);
			this.leg3 = box(this, 27, 30, -13.0F, 0.0F, -2.0F, 13, 1, 5, -5.0F, 21.0F, -4.0F);
			this.leg4 = box(this, 27, 24, 0.0F, 0.0F, -2.0F, 13, 1, 5, 5.0F, 21.0F, -4.0F);
		}

		public void setRotationAngles(float limbSwing, float amt, float age, float yaw, float pitch, float scale, Entity e) {
			super.setRotationAngles(limbSwing, amt, age, yaw, pitch, scale, e);
			float s = e.isInWater() ? 2.0F : 0.6F;
			this.leg1.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F * s) * 0.5F * amt;
			this.leg2.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F * s + (float) Math.PI) * 0.5F * amt;
			this.leg3.rotateAngleZ = MathHelper.cos(limbSwing * 0.6662F * s + (float) Math.PI) * 0.5F * amt;
			this.leg4.rotateAngleZ = MathHelper.cos(limbSwing * 0.6662F * s) * 0.5F * amt;
			this.leg3.rotateAngleX = 0.0F;
			this.leg4.rotateAngleX = 0.0F;
			this.leg1.rotateAngleY = 0.0F;
			this.leg2.rotateAngleY = 0.0F;
		}
	}

	/** Pufferfish: size 0 (deflated), 1 (half), 2 (fully puffed). */
	public static class Puffer extends ModelBase {
		private final ModelRenderer[][] parts = new ModelRenderer[3][];

		public Puffer() {
			this.textureWidth = 32;
			this.textureHeight = 32;
			float p4 = (float) Math.PI / 4F;
			parts[0] = new ModelRenderer[] { box(this, 0, 27, -1.5F, -2.0F, -1.5F, 3, 2, 3, 0.0F, 23.0F, 0.0F),
					box(this, 24, 6, -1.5F, 0.0F, -1.5F, 1, 1, 1, 0.0F, 20.0F, 0.0F), box(this, 28, 6, 0.5F, 0.0F, -1.5F, 1, 1, 1, 0.0F, 20.0F, 0.0F),
					box(this, -3, 0, -1.5F, 0.0F, 0.0F, 3, 0, 3, 0.0F, 22.0F, 1.5F), box(this, 25, 0, -1.0F, 0.0F, 0.0F, 1, 0, 2, -1.5F, 22.0F, -1.5F),
					box(this, 25, 0, 0.0F, 0.0F, 0.0F, 1, 0, 2, 1.5F, 22.0F, -1.5F) };
			ModelRenderer[] m = { box(this, 12, 22, -2.5F, -5.0F, -2.5F, 5, 5, 5, 0.0F, 22.0F, 0.0F), box(this, 24, 0, -2.0F, 0.0F, 0.0F, 2, 0, 2, -2.5F, 17.0F, -1.5F),
					box(this, 24, 3, 0.0F, 0.0F, 0.0F, 2, 0, 2, 2.5F, 17.0F, -1.5F), box(this, 15, 16, -2.5F, -1.0F, 0.0F, 5, 1, 0, 0.0F, 17.0F, -2.5F),
					box(this, 10, 16, -2.5F, -1.0F, -1.0F, 5, 1, 1, 0.0F, 17.0F, 2.5F), box(this, 8, 16, -1.0F, -5.0F, 0.0F, 1, 5, 1, -2.5F, 22.0F, -2.5F),
					box(this, 8, 16, -1.0F, -5.0F, 0.0F, 1, 5, 1, -2.5F, 22.0F, 2.5F), box(this, 4, 16, 0.0F, -5.0F, 0.0F, 1, 5, 1, 2.5F, 22.0F, 2.5F),
					box(this, 8, 16, 0.0F, -5.0F, 0.0F, 1, 5, 1, 2.5F, 22.0F, -2.5F), box(this, 8, 22, 0.0F, 0.0F, 0.0F, 1, 1, 1, 0.5F, 22.0F, 2.5F),
					box(this, 17, 21, -2.5F, 0.0F, 0.0F, 5, 1, 0, 0.0F, 22.0F, -2.5F) };
			m[3].rotateAngleX = p4;
			m[4].rotateAngleX = -p4;
			m[5].rotateAngleY = -p4;
			m[6].rotateAngleY = p4;
			m[7].rotateAngleY = -p4;
			m[8].rotateAngleY = p4;
			m[8].mirror = true;
			m[9].rotateAngleX = p4;
			m[10].rotateAngleX = -p4;
			parts[1] = m;
			ModelRenderer[] b = { box(this, 1, 1, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, 22.0F, 0.0F), box(this, 24, 0, -2.0F, 0.0F, -1.0F, 2, 1, 2, -4.0F, 15.0F, -2.0F),
					box(this, 24, 3, 0.0F, 0.0F, -1.0F, 2, 1, 2, 4.0F, 15.0F, -2.0F), box(this, 15, 17, -4.0F, -1.0F, 0.0F, 8, 1, 0, 0.0F, 14.0F, -4.0F),
					box(this, 14, 16, -4.0F, -1.0F, 0.0F, 8, 1, 1, 0.0F, 14.0F, 0.0F), box(this, 23, 18, -4.0F, -1.0F, 0.0F, 8, 1, 0, 0.0F, 14.0F, 4.0F),
					box(this, 5, 17, -1.0F, -8.0F, 0.0F, 1, 8, 0, -4.0F, 22.0F, -4.0F), box(this, 1, 17, 0.0F, -8.0F, 0.0F, 1, 8, 0, 4.0F, 22.0F, -4.0F),
					box(this, 15, 20, -4.0F, 0.0F, 0.0F, 8, 1, 0, 0.0F, 22.0F, -4.0F), box(this, 15, 20, -4.0F, 0.0F, 0.0F, 8, 1, 0, 0.0F, 22.0F, 0.0F),
					box(this, 15, 20, -4.0F, 0.0F, 0.0F, 8, 1, 0, 0.0F, 22.0F, 4.0F), box(this, 8, 18, -1.0F, -8.0F, 0.0F, 1, 8, 0, -4.0F, 22.0F, 4.0F),
					box(this, 17, 18, 0.0F, -8.0F, 0.0F, 1, 8, 0, 4.0F, 22.0F, 4.0F) };
			b[3].rotateAngleX = p4;
			b[5].rotateAngleX = -p4;
			b[6].rotateAngleY = -p4;
			b[7].rotateAngleY = p4;
			b[8].rotateAngleX = -p4;
			b[10].rotateAngleX = p4;
			b[11].rotateAngleY = p4;
			b[12].rotateAngleY = -p4;
			parts[2] = b;
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			int puff = e instanceof EntityPufferfish ? ((EntityPufferfish) e).getPuff() : 0;
			ModelRenderer[] p = parts[Math.max(0, Math.min(2, puff))];
			float fin = MathHelper.cos(age * 1.2F) * 0.2F;
			if (puff == 0) {
				p[4].rotateAngleZ = -fin;
				p[5].rotateAngleZ = fin;
			} else {
				p[1].rotateAngleZ = -0.2F + fin;
				p[2].rotateAngleZ = 0.2F - fin;
			}
			for (ModelRenderer r : p) r.render(scale);
		}
	}

	/** Tropical fish: shape A (small) or B (tall). */
	public static class Tropical extends ModelBase {
		private final ModelRenderer[] a, b;
		private final ModelRenderer tailA, tailB;

		public Tropical(float grow) {
			this.textureWidth = 32;
			this.textureHeight = 32;
			float p4 = (float) Math.PI / 4F;
			ModelRenderer bodyA = new ModelRenderer(this, 0, 0);
			bodyA.addBox(-1.0F, -1.5F, -3.0F, 2, 3, 6, grow);
			bodyA.setRotationPoint(0.0F, 22.0F, 0.0F);
			tailA = new ModelRenderer(this, 22, -6);
			tailA.addBox(0.0F, -1.5F, 0.0F, 0, 3, 6, grow);
			tailA.setRotationPoint(0.0F, 22.0F, 3.0F);
			ModelRenderer frA = box(this, 2, 16, -2.0F, -1.0F, 0.0F, 2, 2, 0, -1.0F, 22.5F, 0.0F);
			frA.rotateAngleY = p4;
			ModelRenderer flA = box(this, 2, 12, 0.0F, -1.0F, 0.0F, 2, 2, 0, 1.0F, 22.5F, 0.0F);
			flA.rotateAngleY = -p4;
			ModelRenderer ftA = new ModelRenderer(this, 10, -5);
			ftA.addBox(0.0F, -3.0F, 0.0F, 0, 3, 6, grow);
			ftA.setRotationPoint(0.0F, 20.5F, -3.0F);
			a = new ModelRenderer[] { bodyA, tailA, frA, flA, ftA };
			ModelRenderer bodyB = new ModelRenderer(this, 0, 20);
			bodyB.addBox(-1.0F, -3.0F, -3.0F, 2, 6, 6, grow);
			bodyB.setRotationPoint(0.0F, 19.0F, 0.0F);
			tailB = new ModelRenderer(this, 21, 16);
			tailB.addBox(0.0F, -3.0F, 0.0F, 0, 6, 5, grow);
			tailB.setRotationPoint(0.0F, 19.0F, 3.0F);
			ModelRenderer frB = box(this, 2, 16, -2.0F, 0.0F, 0.0F, 2, 2, 0, -1.0F, 20.0F, 0.0F);
			frB.rotateAngleY = p4;
			ModelRenderer flB = box(this, 2, 12, 0.0F, 0.0F, 0.0F, 2, 2, 0, 1.0F, 20.0F, 0.0F);
			flB.rotateAngleY = -p4;
			ModelRenderer ftB = new ModelRenderer(this, 20, 11);
			ftB.addBox(0.0F, -4.0F, 0.0F, 0, 4, 6, grow);
			ftB.setRotationPoint(0.0F, 16.0F, -3.0F);
			ModelRenderer fbB = new ModelRenderer(this, 20, 21);
			fbB.addBox(0.0F, 0.0F, 0.0F, 0, 4, 6, grow);
			fbB.setRotationPoint(0.0F, 22.0F, -3.0F);
			b = new ModelRenderer[] { bodyB, tailB, frB, flB, ftB, fbB };
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			int shape = e instanceof EntityTropicalFish ? ((EntityTropicalFish) e).shape() : 0;
			float f = e.isInWater() ? 1.0F : 1.5F;
			tailA.rotateAngleY = -f * 0.45F * MathHelper.sin(0.6F * age);
			tailB.rotateAngleY = tailA.rotateAngleY;
			for (ModelRenderer r : shape == 0 ? a : b) r.render(scale);
		}
	}
}
