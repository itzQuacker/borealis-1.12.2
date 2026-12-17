package net.minecraft.backport.v1_20.mob;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/** Models (1.20 boxes) and renderers for the sniffer, camel, bamboo raft and piglin head. */
public final class Renders120 {

	private Renders120() {
	}

	static final float RAD = (float) Math.PI / 180F;
	static final ResourceLocation SNIFFER = new ResourceLocation("textures/entity/sniffer/sniffer.png");
	static final ResourceLocation SNIFFLET = new ResourceLocation("textures/entity/sniffer/snifflet.png");
	static final ResourceLocation CAMEL = new ResourceLocation("textures/entity/camel/camel.png");
	public static final ResourceLocation PIGLIN = new ResourceLocation("textures/entity/piglin/piglin.png");

	static ModelRenderer part(ModelBase m, ModelRenderer parent, int u, int v, float x, float y, float z, int w, int h, int d, float px, float py, float pz,
			float grow) {
		ModelRenderer r = new ModelRenderer(m, u, v);
		r.addBox(x, y, z, w, h, d, grow);
		r.setRotationPoint(px, py, pz);
		if (parent != null) parent.addChild(r);
		return r;
	}

	static ModelRenderer part(ModelBase m, ModelRenderer parent, int u, int v, float x, float y, float z, int w, int h, int d, float px, float py, float pz) {
		return part(m, parent, u, v, x, y, z, w, h, d, px, py, pz, 0.0F);
	}

	// ------------------------------------------------------------------ sniffer
	public static class Sniffer extends ModelBase {
		final ModelRenderer bone, body, head, earL, earR, beak;
		final ModelRenderer[] legs = new ModelRenderer[6];

		public Sniffer() {
			this.textureWidth = 192;
			this.textureHeight = 192;
			bone = new ModelRenderer(this, 0, 0);
			bone.setRotationPoint(0, 5, 0);
			body = part(this, bone, 62, 68, -12.5F, -14, -20, 25, 29, 40, 0, 0, 0);
			part(this, body, 62, 0, -12.5F, -14, -20, 25, 24, 40, 0, 0, 0, 0.5F);
			part(this, body, 87, 68, -12.5F, 12, -20, 25, 0, 40, 0, 0, 0);
			int[][] lt = { { 32, 87 }, { 32, 105 }, { 32, 123 }, { 0, 87 }, { 0, 105 }, { 0, 123 } };
			for (int i = 0; i < 6; i++)
				legs[i] = part(this, bone, lt[i][0], lt[i][1], -3.5F, -1, -4, 7, 10, 8, i < 3 ? -7.5F : 7.5F, 10, (i % 3 - 1) * 15);
			head = part(this, body, 8, 15, -6.5F, -7.5F, -11.5F, 13, 18, 11, 0, 2, -20);
			part(this, head, 8, 4, -6.5F, 7.5F, -11.5F, 13, 0, 11, 0, 0, 0);
			earL = part(this, head, 2, 0, 0, 0, -3, 1, 19, 7, 6.51F, -7.5F, -4.51F);
			earR = part(this, head, 48, 0, -1, 0, -3, 1, 19, 7, -6.51F, -7.5F, -4.51F);
			part(this, head, 10, 45, -6.5F, -2, -2, 13, 2, 2, 0, -4.5F, -11.5F);
			beak = part(this, head, 10, 57, -6.5F, -7, -8, 13, 12, 9, 0, 2.5F, -11.5F);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			int st = e instanceof EntitySniffer ? ((EntitySniffer) e).getState() : 0;
			head.rotateAngleY = yaw * RAD * 0.5F;
			head.rotateAngleX = pitch * RAD * 0.3F;
			float w = MathHelper.cos(limbSwing * 1.2F) * amt;
			for (int i = 0; i < 6; i++) legs[i].rotateAngleX = (i % 2 == 0 ? w : -w) * 0.8F;
			float ear = MathHelper.sin(age * 0.2F) * 0.1F;
			earL.rotateAngleZ = -0.1F - ear;
			earR.rotateAngleZ = 0.1F + ear;
			beak.rotateAngleX = 0;
			body.rotateAngleX = 0;
			if (st == EntitySniffer.SNIFFING) {
				head.rotateAngleX = 0.3F + MathHelper.sin(age * 0.8F) * 0.1F;
				beak.rotateAngleX = MathHelper.sin(age * 1.6F) * 0.05F;
			} else if (st == EntitySniffer.DIGGING) {
				head.rotateAngleX = 0.9F;
				body.rotateAngleX = 0.15F;
				beak.rotateAngleX = 0.2F + MathHelper.sin(age * 1.2F) * 0.2F;
				head.rotateAngleY = MathHelper.sin(age * 0.6F) * 0.3F;
			} else if (st == EntitySniffer.RISING) {
				head.rotateAngleX = 0.4F;
			} else if (st == EntitySniffer.HAPPY) {
				head.rotateAngleX = -0.2F;
				earL.rotateAngleZ = -0.5F;
				earR.rotateAngleZ = 0.5F;
			}
			bone.render(scale);
		}
	}

	// ------------------------------------------------------------------ camel
	public static class Camel extends ModelBase {
		final ModelRenderer body, head, tail, legLH, legRH, legLF, legRF, earL, earR, saddle;

		public Camel() {
			this.textureWidth = 128;
			this.textureHeight = 128;
			body = part(this, null, 0, 25, -7.5F, -12, -23.5F, 15, 12, 27, 0, 4, 9.5F);
			part(this, body, 74, 0, -4.5F, -5, -5.5F, 9, 5, 11, 0, -12, -10);
			tail = part(this, body, 122, 0, -1.5F, 0, 0, 3, 14, 0, 0, -9, 3.5F);
			head = part(this, body, 60, 24, -3.5F, -7, -15, 7, 8, 19, 0, -3, -19.5F);
			part(this, head, 21, 0, -3.5F, -21, -15, 7, 14, 7, 0, 0, 0);
			part(this, head, 50, 0, -2.5F, -21, -21, 5, 5, 6, 0, 0, 0);
			earL = part(this, head, 45, 0, -0.5F, 0.5F, -1, 3, 1, 2, 3, -21, -9.5F);
			earR = part(this, head, 67, 0, -2.5F, 0.5F, -1, 3, 1, 2, -3, -21, -9.5F);
			saddle = part(this, body, 74, 64, -4.5F, -17, -15.5F, 9, 5, 11, 0, 0, 0, 0.05F);
			part(this, saddle, 92, 114, -3.5F, -20, -15.5F, 7, 3, 11, 0, 0, 0, 0.05F);
			part(this, saddle, 0, 89, -7.5F, -12, -23.5F, 15, 12, 27, 0, 0, 0, 0.05F);
			legLH = part(this, null, 58, 16, -2.5F, 2, -2.5F, 5, 21, 5, 4.9F, 1, 9.5F);
			legRH = part(this, null, 94, 16, -2.5F, 2, -2.5F, 5, 21, 5, -4.9F, 1, 9.5F);
			legLF = part(this, null, 0, 0, -2.5F, 2, -2.5F, 5, 21, 5, 4.9F, 1, -10.5F);
			legRF = part(this, null, 0, 26, -2.5F, 2, -2.5F, 5, 21, 5, -4.9F, 1, -10.5F);
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			EntityCamel c = e instanceof EntityCamel ? (EntityCamel) e : null;
			boolean sit = c != null && c.isSitting();
			head.rotateAngleY = MathHelper.clamp(yaw, -30, 30) * RAD;
			head.rotateAngleX = MathHelper.clamp(pitch, -25, 45) * RAD;
			float w = MathHelper.cos(limbSwing * 0.6662F) * 1.2F * amt;
			legLH.rotateAngleX = legRF.rotateAngleX = w;
			legRH.rotateAngleX = legLF.rotateAngleX = -w;
			tail.rotateAngleX = 0.1F + MathHelper.cos(age * 0.1F) * 0.05F;
			earL.rotateAngleZ = -0.2F + MathHelper.sin(age * 0.15F) * 0.1F;
			earR.rotateAngleZ = 0.2F - MathHelper.sin(age * 0.15F) * 0.1F;
			saddle.isHidden = c == null || !c.isHorseSaddled();
			if (c != null && c.getDash() > 40) body.rotateAngleX = 0.1F;
			else body.rotateAngleX = 0;
			GlStateManager.pushMatrix();
			if (this.isChild) {
				GlStateManager.scale(0.45F, 0.45F, 0.45F);
				GlStateManager.translate(0.0F, 29.0F * scale, 0.0F);
			}
			if (sit) { // folds its legs and lies down
				GlStateManager.translate(0.0F, 18.0F * scale, 0.0F);
				legLH.rotateAngleX = legRH.rotateAngleX = legLF.rotateAngleX = legRF.rotateAngleX = (float) Math.PI / 2F;
				legLH.rotationPointY = legRH.rotationPointY = legLF.rotationPointY = legRF.rotationPointY = 3;
			} else {
				legLH.rotationPointY = legRH.rotationPointY = legLF.rotationPointY = legRF.rotationPointY = 1;
			}
			body.render(scale);
			legLH.render(scale);
			legRH.render(scale);
			legLF.render(scale);
			legRF.render(scale);
			GlStateManager.popMatrix();
		}
	}

	// ------------------------------------------------------------------ bamboo raft (and raft with chest)
	public static class Raft extends ModelBase {
		final ModelRenderer bottom, paddleL, paddleR;
		ModelRenderer chestBottom, chestLid, chestLock;

		public Raft(boolean chest) {
			int th = chest ? 128 : 64;
			this.textureWidth = 128;
			this.textureHeight = th;
			bottom = new ModelRenderer(this, 0, 0).setTextureSize(128, th);
			bottom.addBox(-14, -11, -4, 28, 20, 4);
			bottom.addBox(-14, -9, -8, 28, 16, 4);
			bottom.setRotationPoint(0, -2.1F, 1);
			bottom.rotateAngleX = (float) Math.PI / 2F;
			paddleL = new ModelRenderer(this, 0, 24).setTextureSize(128, th);
			paddleL.addBox(-1, 0, -5, 2, 2, 18);
			paddleL.addBox(-1.001F, -3, 8, 1, 6, 7);
			paddleL.setRotationPoint(3, -4, 9);
			paddleL.rotateAngleZ = 0.19634955F;
			paddleR = new ModelRenderer(this, 40, 24).setTextureSize(128, th);
			paddleR.addBox(-1, 0, -5, 2, 2, 18);
			paddleR.addBox(0.001F, -3, 8, 1, 6, 7);
			paddleR.setRotationPoint(3, -4, -9);
			paddleR.rotateAngleY = (float) Math.PI;
			paddleR.rotateAngleZ = 0.19634955F;
			if (chest) {
				chestBottom = new ModelRenderer(this, 0, 76).setTextureSize(128, 128);
				chestBottom.addBox(0, 0, 0, 12, 8, 12);
				chestBottom.setRotationPoint(-2, -10.1F, -6);
				chestBottom.rotateAngleY = -(float) Math.PI / 2F;
				chestLid = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
				chestLid.addBox(0, 0, 0, 12, 4, 12);
				chestLid.setRotationPoint(-2, -14.1F, -6);
				chestLid.rotateAngleY = -(float) Math.PI / 2F;
				chestLock = new ModelRenderer(this, 0, 59).setTextureSize(128, 128);
				chestLock.addBox(0, 0, 0, 2, 4, 1);
				chestLock.setRotationPoint(-1, -11.1F, -1);
				chestLock.rotateAngleY = -(float) Math.PI / 2F;
			}
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
			bottom.render(scale);
			if (e instanceof EntityBoat) {
				EntityBoat b = (EntityBoat) e;
				paddle(b, 0, paddleL, limbSwing, scale);
				paddle(b, 1, paddleR, limbSwing, scale);
			}
			if (chestBottom != null) {
				chestBottom.render(scale);
				chestLid.render(scale);
				chestLock.render(scale);
			}
		}

		static void paddle(EntityBoat b, int side, ModelRenderer p, float pt, float scale) {
			float f = b.getRowingTime(side, pt);
			p.rotateAngleX = (float) MathHelper.clampedLerp(-1.0471975803375244D, -0.2617993950843811D, (double) ((MathHelper.sin(-f) + 1.0F) / 2.0F));
			p.rotateAngleY = (float) MathHelper.clampedLerp(-(Math.PI / 4D), (Math.PI / 4D), (double) ((MathHelper.sin(-f + 1.0F) + 1.0F) / 2.0F));
			if (side == 1) p.rotateAngleY = (float) Math.PI - p.rotateAngleY;
			p.render(scale);
		}
	}

	// ------------------------------------------------------------------ piglin head (skull type 6)
	public static class PiglinHead extends ModelBase {
		final ModelRenderer head;

		public PiglinHead() {
			this.textureWidth = 64;
			this.textureHeight = 64;
			head = new ModelRenderer(this, 0, 0);
			head.addBox(-5, -8, -4, 10, 8, 8);
			head.setTextureOffset(31, 1).addBox(-2, -4, -5, 4, 4, 1);
			head.setTextureOffset(2, 4).addBox(2, -2, -5, 1, 2, 1);
			head.setTextureOffset(2, 0).addBox(-3, -2, -5, 1, 2, 1);
			ModelRenderer earL = part(this, head, 51, 6, 0, 0, -2, 1, 5, 4, 4.5F, -6, 0);
			earL.rotateAngleZ = -0.5235988F;
			ModelRenderer earR = part(this, head, 39, 6, -1, 0, -2, 1, 5, 4, -4.5F, -6, 0);
			earR.rotateAngleZ = 0.5235988F;
		}

		public void render(Entity e, float limbSwing, float amt, float age, float yaw, float pitch, float scale) {
			head.rotateAngleY = yaw * RAD;
			head.rotateAngleX = pitch * RAD;
			head.render(scale);
		}
	}

	public static void register(RenderManager rm) {
		rm.bpRegisterRender(EntitySniffer.class, new RenderLiving<EntitySniffer>(rm, new Sniffer(), 1.1F) {
			protected ResourceLocation getEntityTexture(EntitySniffer e) {
				return e.isChild() ? SNIFFLET : SNIFFER;
			}

			protected void preRenderCallback(EntitySniffer e, float pt) {
				if (e.isChild()) GlStateManager.scale(0.5F, 0.5F, 0.5F);
			}
		});
		rm.bpRegisterRender(EntityCamel.class, new RenderLiving<EntityCamel>(rm, new Camel(), 0.7F) {
			protected ResourceLocation getEntityTexture(EntityCamel e) {
				return CAMEL;
			}
		});
	}
}
