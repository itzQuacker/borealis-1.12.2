package net.minecraft.client.model;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;

public class ModelBiped extends ModelBase {
	public ModelRenderer bipedHead;

	/** The Biped's Headwear. Used for the outer layer of player skins. */
	public ModelRenderer bipedHeadwear;
	public ModelRenderer bipedBody;

	/** The Biped's Right Arm */
	public ModelRenderer bipedRightArm;

	/** The Biped's Left Arm */
	public ModelRenderer bipedLeftArm;

	/** The Biped's Right Leg */
	public ModelRenderer bipedRightLeg;

	/** The Biped's Left Leg */
	public ModelRenderer bipedLeftLeg;
	public ModelBiped.ArmPose leftArmPose;
	public ModelBiped.ArmPose rightArmPose;
	public boolean isSneak;

	public ModelBiped() {
		this(0.0F);
	}

	public ModelBiped(float modelSize) {
		this(modelSize, 0.0F, 64, 32);
	}

	public ModelBiped(float modelSize, float p_i1149_2_, int textureWidthIn, int textureHeightIn) {
		this.leftArmPose = ModelBiped.ArmPose.EMPTY;
		this.rightArmPose = ModelBiped.ArmPose.EMPTY;
		this.textureWidth = textureWidthIn;
		this.textureHeight = textureHeightIn;
		this.bipedHead = new ModelRenderer(this, 0, 0);
		this.bipedHead.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, modelSize);
		this.bipedHead.setRotationPoint(0.0F, 0.0F + p_i1149_2_, 0.0F);
		this.bipedHeadwear = new ModelRenderer(this, 32, 0);
		this.bipedHeadwear.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, modelSize + 0.5F);
		this.bipedHeadwear.setRotationPoint(0.0F, 0.0F + p_i1149_2_, 0.0F);
		this.bipedBody = new ModelRenderer(this, 16, 16);
		this.bipedBody.addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, modelSize);
		this.bipedBody.setRotationPoint(0.0F, 0.0F + p_i1149_2_, 0.0F);
		this.bipedRightArm = new ModelRenderer(this, 40, 16);
		this.bipedRightArm.addBox(-3.0F, -2.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedRightArm.setRotationPoint(-5.0F, 2.0F + p_i1149_2_, 0.0F);
		this.bipedLeftArm = new ModelRenderer(this, 40, 16);
		this.bipedLeftArm.mirror = true;
		this.bipedLeftArm.addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedLeftArm.setRotationPoint(5.0F, 2.0F + p_i1149_2_, 0.0F);
		this.bipedRightLeg = new ModelRenderer(this, 0, 16);
		this.bipedRightLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedRightLeg.setRotationPoint(-1.9F, 12.0F + p_i1149_2_, 0.0F);
		this.bipedLeftLeg = new ModelRenderer(this, 0, 16);
		this.bipedLeftLeg.mirror = true;
		this.bipedLeftLeg.addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, modelSize);
		this.bipedLeftLeg.setRotationPoint(1.9F, 12.0F + p_i1149_2_, 0.0F);
	}

	/**
	 * Sets the models various rotation angles then renders the model.
	 */
	public void render(Entity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scale) {
		this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entityIn);
		GlStateManager.pushMatrix();

		if (this.isChild) {
			float f = 2.0F;
			GlStateManager.scale(0.75F, 0.75F, 0.75F);
			GlStateManager.translate(0.0F, 16.0F * scale, 0.0F);
			this.bipedHead.render(scale);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			GlStateManager.scale(0.5F, 0.5F, 0.5F);
			GlStateManager.translate(0.0F, 24.0F * scale, 0.0F);
			this.bipedBody.render(scale);
			this.bipedRightArm.render(scale);
			this.bipedLeftArm.render(scale);
			this.bipedRightLeg.render(scale);
			this.bipedLeftLeg.render(scale);
			this.bipedHeadwear.render(scale);
		} else {
			if (entityIn != null && entityIn.isSneaking()) {
				GlStateManager.translate(0.0F, 0.2F, 0.0F);
			}

			this.bipedHead.render(scale);
			this.bipedBody.render(scale);
			this.bipedRightArm.render(scale);
			this.bipedLeftArm.render(scale);
			this.bipedRightLeg.render(scale);
			this.bipedLeftLeg.render(scale);
			this.bipedHeadwear.render(scale);
		}

		GlStateManager.popMatrix();
	}

	@SuppressWarnings("incomplete-switch")

	/**
	 * Sets the model's various rotation angles. For bipeds, par1 and par2 are used
	 * for animating the movement of arms and legs, where par1 represents the
	 * time(so that arms and legs swing back and forth) and par2 represents how
	 * "far" arms and legs can swing at most.
	 */
	public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch, float scaleFactor, Entity entityIn) {
		boolean flag = entityIn instanceof EntityLivingBase && ((EntityLivingBase) entityIn).getTicksElytraFlying() > 4;
		this.bipedHead.rotateAngleY = netHeadYaw * 0.017453292F;

		if (flag) {
			this.bipedHead.rotateAngleX = -((float) Math.PI / 4F);
		} else if (this.swimAnimation > 0.0F) {
			// Backport (1.13): swimming looks ahead; crawling keeps your own head pitch
			boolean swimming = entityIn instanceof net.minecraft.entity.player.EntityPlayer && ((net.minecraft.entity.player.EntityPlayer) entityIn).bpSwimming;
			this.bipedHead.rotateAngleX = net.minecraft.backport.core.SwimPose.lerpAngle(this.swimAnimation, headPitch * 0.017453292F,
					swimming ? -((float) Math.PI / 4F) : headPitch * 0.017453292F);
		} else {
			this.bipedHead.rotateAngleX = headPitch * 0.017453292F;
		}

		this.bipedBody.rotateAngleY = 0.0F;
		this.bipedRightArm.rotationPointZ = 0.0F;
		this.bipedRightArm.rotationPointX = -5.0F;
		this.bipedLeftArm.rotationPointZ = 0.0F;
		this.bipedLeftArm.rotationPointX = 5.0F;
		float f = 1.0F;

		if (flag) {
			f = (float) (entityIn.motionX * entityIn.motionX + entityIn.motionY * entityIn.motionY
					+ entityIn.motionZ * entityIn.motionZ);
			f = f / 0.2F;
			f = f * f * f;
		}

		if (f < 1.0F) {
			f = 1.0F;
		}

		this.bipedRightArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 2.0F * limbSwingAmount
				* 0.5F / f;
		this.bipedLeftArm.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 2.0F * limbSwingAmount * 0.5F / f;
		this.bipedRightArm.rotateAngleZ = 0.0F;
		this.bipedLeftArm.rotateAngleZ = 0.0F;
		this.bipedRightLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount / f;
		this.bipedLeftLeg.rotateAngleX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount
				/ f;
		this.bipedRightLeg.rotateAngleY = 0.0F;
		this.bipedLeftLeg.rotateAngleY = 0.0F;
		this.bipedRightLeg.rotateAngleZ = 0.0F;
		this.bipedLeftLeg.rotateAngleZ = 0.0F;

		if (this.isRiding) {
			this.bipedRightArm.rotateAngleX += -((float) Math.PI / 5F);
			this.bipedLeftArm.rotateAngleX += -((float) Math.PI / 5F);
			this.bipedRightLeg.rotateAngleX = -1.4137167F;
			this.bipedRightLeg.rotateAngleY = ((float) Math.PI / 10F);
			this.bipedRightLeg.rotateAngleZ = 0.07853982F;
			this.bipedLeftLeg.rotateAngleX = -1.4137167F;
			this.bipedLeftLeg.rotateAngleY = -((float) Math.PI / 10F);
			this.bipedLeftLeg.rotateAngleZ = -0.07853982F;
		}

		this.bipedRightArm.rotateAngleY = 0.0F;
		this.bipedRightArm.rotateAngleZ = 0.0F;

		switch (this.leftArmPose) {
		case EMPTY:
			this.bipedLeftArm.rotateAngleY = 0.0F;
			break;

		case BLOCK:
			if (borealis.client.module.render.ShieldView.raised()) { // Borealis: shield held right up
				this.bipedLeftArm.rotateAngleX = this.bipedLeftArm.rotateAngleX * 0.1F - 1.35F;
				this.bipedLeftArm.rotateAngleY = 0.75F;
				break;
			}
			this.bipedLeftArm.rotateAngleX = this.bipedLeftArm.rotateAngleX * 0.5F - 0.9424779F;
			this.bipedLeftArm.rotateAngleY = 0.5235988F;
			break;

		case ITEM:
			this.bipedLeftArm.rotateAngleX = this.bipedLeftArm.rotateAngleX * 0.5F - ((float) Math.PI / 10F);
			this.bipedLeftArm.rotateAngleY = 0.0F;
		}

		switch (this.rightArmPose) {
		case EMPTY:
			this.bipedRightArm.rotateAngleY = 0.0F;
			break;

		case BLOCK:
			if (borealis.client.module.render.ShieldView.raised()) { // Borealis: shield held right up
				this.bipedRightArm.rotateAngleX = this.bipedRightArm.rotateAngleX * 0.1F - 1.35F;
				this.bipedRightArm.rotateAngleY = -0.75F;
				break;
			}
			this.bipedRightArm.rotateAngleX = this.bipedRightArm.rotateAngleX * 0.5F - 0.9424779F;
			this.bipedRightArm.rotateAngleY = -0.5235988F;
			break;

		case ITEM:
			this.bipedRightArm.rotateAngleX = this.bipedRightArm.rotateAngleX * 0.5F - ((float) Math.PI / 10F);
			this.bipedRightArm.rotateAngleY = 0.0F;
		}

		if (this.swingProgress > 0.0F) {
			EnumHandSide enumhandside = this.getMainHand(entityIn);
			ModelRenderer modelrenderer = this.getArmForSide(enumhandside);
			float f1 = this.swingProgress;
			this.bipedBody.rotateAngleY = MathHelper.sin(MathHelper.sqrt(f1) * ((float) Math.PI * 2F)) * 0.2F;

			if (enumhandside == EnumHandSide.LEFT) {
				this.bipedBody.rotateAngleY *= -1.0F;
			}

			this.bipedRightArm.rotationPointZ = MathHelper.sin(this.bipedBody.rotateAngleY) * 5.0F;
			this.bipedRightArm.rotationPointX = -MathHelper.cos(this.bipedBody.rotateAngleY) * 5.0F;
			this.bipedLeftArm.rotationPointZ = -MathHelper.sin(this.bipedBody.rotateAngleY) * 5.0F;
			this.bipedLeftArm.rotationPointX = MathHelper.cos(this.bipedBody.rotateAngleY) * 5.0F;
			this.bipedRightArm.rotateAngleY += this.bipedBody.rotateAngleY;
			this.bipedLeftArm.rotateAngleY += this.bipedBody.rotateAngleY;
			this.bipedLeftArm.rotateAngleX += this.bipedBody.rotateAngleY;
			f1 = 1.0F - this.swingProgress;
			f1 = f1 * f1;
			f1 = f1 * f1;
			f1 = 1.0F - f1;
			float f2 = MathHelper.sin(f1 * (float) Math.PI);
			float f3 = MathHelper.sin(this.swingProgress * (float) Math.PI) * -(this.bipedHead.rotateAngleX - 0.7F)
					* 0.75F;
			modelrenderer.rotateAngleX = (float) ((double) modelrenderer.rotateAngleX
					- ((double) f2 * 1.2D + (double) f3));
			modelrenderer.rotateAngleY += this.bipedBody.rotateAngleY * 2.0F;
			modelrenderer.rotateAngleZ += MathHelper.sin(this.swingProgress * (float) Math.PI) * -0.4F;
		}

		if (this.isSneak) {
			this.bipedBody.rotateAngleX = 0.5F;
			this.bipedRightArm.rotateAngleX += 0.4F;
			this.bipedLeftArm.rotateAngleX += 0.4F;
			this.bipedRightLeg.rotationPointZ = 4.0F;
			this.bipedLeftLeg.rotationPointZ = 4.0F;
			this.bipedRightLeg.rotationPointY = 9.0F;
			this.bipedLeftLeg.rotationPointY = 9.0F;
			this.bipedHead.rotationPointY = 1.0F;
		} else {
			this.bipedBody.rotateAngleX = 0.0F;
			this.bipedRightLeg.rotationPointZ = 0.1F;
			this.bipedLeftLeg.rotationPointZ = 0.1F;
			this.bipedRightLeg.rotationPointY = 12.0F;
			this.bipedLeftLeg.rotationPointY = 12.0F;
			this.bipedHead.rotationPointY = 0.0F;
		}

		this.bipedRightArm.rotateAngleZ += MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
		this.bipedLeftArm.rotateAngleZ -= MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
		this.bipedRightArm.rotateAngleX += MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
		this.bipedLeftArm.rotateAngleX -= MathHelper.sin(ageInTicks * 0.067F) * 0.05F;

		if (this.rightArmPose == ModelBiped.ArmPose.BOW_AND_ARROW) {
			this.bipedRightArm.rotateAngleY = -0.1F + this.bipedHead.rotateAngleY;
			this.bipedLeftArm.rotateAngleY = 0.1F + this.bipedHead.rotateAngleY + 0.4F;
			this.bipedRightArm.rotateAngleX = -((float) Math.PI / 2F) + this.bipedHead.rotateAngleX;
			this.bipedLeftArm.rotateAngleX = -((float) Math.PI / 2F) + this.bipedHead.rotateAngleX;
		} else if (this.leftArmPose == ModelBiped.ArmPose.BOW_AND_ARROW) {
			this.bipedRightArm.rotateAngleY = -0.1F + this.bipedHead.rotateAngleY - 0.4F;
			this.bipedLeftArm.rotateAngleY = 0.1F + this.bipedHead.rotateAngleY;
			this.bipedRightArm.rotateAngleX = -((float) Math.PI / 2F) + this.bipedHead.rotateAngleX;
			this.bipedLeftArm.rotateAngleX = -((float) Math.PI / 2F) + this.bipedHead.rotateAngleX;
		}

		// Backport (1.14): crossbow poses (loading it, and holding it up loaded)
		boolean right = this.rightArmPose == ModelBiped.ArmPose.CROSSBOW_CHARGE || this.rightArmPose == ModelBiped.ArmPose.CROSSBOW_HOLD;
		ModelBiped.ArmPose cb = right ? this.rightArmPose : this.leftArmPose;
		ModelRenderer main = right ? this.bipedRightArm : this.bipedLeftArm, other = right ? this.bipedLeftArm : this.bipedRightArm;
		float side = right ? 1.0F : -1.0F;
		if (cb == ModelBiped.ArmPose.CROSSBOW_CHARGE && entityIn instanceof net.minecraft.entity.EntityLivingBase) {
			net.minecraft.entity.EntityLivingBase e = (net.minecraft.entity.EntityLivingBase) entityIn;
			float max = Math.max(1, net.minecraft.backport.v1_14.ItemCrossbow.chargeTime(e.getActiveItemStack()));
			float pull = MathHelper.clamp(e.getItemInUseMaxCount() / max, 0.0F, 1.0F);
			main.rotateAngleY = -0.8F * side;
			main.rotateAngleX = -0.97079635F;
			main.rotateAngleZ = 0.0F;
			other.rotateAngleY = (0.4F + (0.85F - 0.4F) * pull) * side;
			other.rotateAngleX = -0.97079635F + (-((float) Math.PI / 2F) + 0.97079635F) * pull;
			other.rotateAngleZ = 0.0F;
		} else if (cb == ModelBiped.ArmPose.CROSSBOW_HOLD && this.swingProgress <= 0.0F) {
			main.rotateAngleY = (-0.3F * side) + this.bipedHead.rotateAngleY;
			other.rotateAngleY = (0.6F * side) + this.bipedHead.rotateAngleY;
			main.rotateAngleX = -((float) Math.PI / 2F) + this.bipedHead.rotateAngleX + 0.1F;
			other.rotateAngleX = -1.5F + this.bipedHead.rotateAngleX;
			main.rotateAngleZ = 0.0F;
			other.rotateAngleZ = 0.0F;
		}

		this.bpModernPose(true, entityIn);
		this.bpModernPose(false, entityIn);
		if (this.bpJab && this.swingProgress > 0.0F) this.bpSpearJab(entityIn);

		if (this.swimAnimation > 0.0F) this.bpSwimStroke(limbSwing);

		copyModelAngles(this.bipedHead, this.bipedHeadwear);
	}

	/** Backport (1.21.11): the main hand holds a spear, so attacks are a forward jab instead of a swing (set by the renderer). */
	public boolean bpJab;

	/** Backport: modern item poses for one arm (spear charge, spyglass, goat horn, brush). */
	private void bpModernPose(boolean right, Entity entityIn) {
		ModelBiped.ArmPose pose = right ? this.rightArmPose : this.leftArmPose;
		ModelRenderer arm = right ? this.bipedRightArm : this.bipedLeftArm;
		float side = right ? 1.0F : -1.0F;
		float hx = this.bipedHead.rotateAngleX, hy = this.bipedHead.rotateAngleY;
		switch (pose) {
		case SPEAR: // held low at the hip like a lance, the tip following where you look
			arm.rotateAngleX = -0.35F + MathHelper.clamp(hx, -1.0F, 1.0F) * 0.55F;
			arm.rotateAngleY = hy * 0.7F - 0.12F * side;
			arm.rotateAngleZ = 0.08F * side;
			break;
		case SPYGLASS: // up to the eye
			arm.rotateAngleX = MathHelper.clamp(hx - 1.9198622F - (this.isSneak ? 0.2617994F : 0.0F), -2.4F, 3.3F);
			arm.rotateAngleY = hy - 0.2617994F * side;
			arm.rotateAngleZ = 0.0F;
			break;
		case TOOT_HORN: // to the mouth
			arm.rotateAngleX = MathHelper.clamp(hx, -1.2F, 1.2F) - 1.4835298F;
			arm.rotateAngleY = hy - ((float) Math.PI / 6F) * side;
			arm.rotateAngleZ = 0.0F;
			break;
		case BRUSH: // reaching down to brush, wiggling side to side
			float t = entityIn instanceof net.minecraft.entity.EntityLivingBase ? ((net.minecraft.entity.EntityLivingBase) entityIn).getItemInUseMaxCount() : 0;
			arm.rotateAngleX = arm.rotateAngleX * 0.5F - ((float) Math.PI / 5F);
			arm.rotateAngleY = MathHelper.sin(t * 0.6F) * 0.25F * side;
			arm.rotateAngleZ = 0.0F;
			break;
		default:
			break;
		}
	}

	/** Backport (1.21.11): the spear jab, a straight thrust forward and back. */
	private void bpSpearJab(Entity entityIn) {
		EnumHandSide hand = this.getMainHand(entityIn);
		ModelRenderer arm = this.getArmForSide(hand);
		float side = hand == EnumHandSide.RIGHT ? 1.0F : -1.0F;
		float p = this.swingProgress;
		float thrust = p < 0.35F ? MathHelper.sin(p / 0.35F * ((float) Math.PI / 2F)) : MathHelper.cos((p - 0.35F) / 0.65F * ((float) Math.PI / 2F));
		this.bipedBody.rotateAngleY = 0.25F * thrust * side;
		this.bipedRightArm.rotationPointZ = MathHelper.sin(this.bipedBody.rotateAngleY) * 5.0F;
		this.bipedRightArm.rotationPointX = -MathHelper.cos(this.bipedBody.rotateAngleY) * 5.0F;
		this.bipedLeftArm.rotationPointZ = -MathHelper.sin(this.bipedBody.rotateAngleY) * 5.0F;
		this.bipedLeftArm.rotationPointX = MathHelper.cos(this.bipedBody.rotateAngleY) * 5.0F;
		arm.rotateAngleX = -0.3F - 1.15F * thrust + MathHelper.clamp(this.bipedHead.rotateAngleX, -1.0F, 1.0F) * 0.5F * thrust;
		arm.rotateAngleY = this.bipedBody.rotateAngleY + this.bipedHead.rotateAngleY * 0.5F * thrust;
		arm.rotateAngleZ = 0.0F;
		arm.rotationPointZ -= 2.5F * thrust;
	}

	/** Backport (1.13): 0..1 how far the swim/crawl pose is blended in; set from the player each frame. */
	public float swimAnimation;

	public void setLivingAnimations(net.minecraft.entity.EntityLivingBase entitylivingbaseIn, float limbSwing, float limbSwingAmount, float partialTickTime) {
		super.setLivingAnimations(entitylivingbaseIn, limbSwing, limbSwingAmount, partialTickTime);
		this.swimAnimation = entitylivingbaseIn instanceof net.minecraft.entity.player.EntityPlayer
				? ((net.minecraft.entity.player.EntityPlayer) entitylivingbaseIn).getSwimAnimation(partialTickTime) : 0.0F;
	}

	/** Backport (1.13 ModelBiped): the front-crawl arm stroke and flutter kick. */
	private void bpSwimStroke(float limbSwing) {
		float swim = this.swimAnimation;
		float t = limbSwing % 26.0F;
		float left = this.swingProgress > 0.0F ? 0.0F : swim; // the arm you hit with stays put
		float pi = (float) Math.PI;
		if (t < 14.0F) {
			float a = 1.8707964F * net.minecraft.backport.core.SwimPose.armAngle(t) / net.minecraft.backport.core.SwimPose.armAngle(14.0F);
			this.bipedLeftArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleX, 0.0F);
			this.bipedRightArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleX, 0.0F);
			this.bipedLeftArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleY, pi);
			this.bipedRightArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleY, pi);
			this.bipedLeftArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleZ, pi + a);
			this.bipedRightArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleZ, pi - a);
		} else if (t < 22.0F) {
			float f = (t - 14.0F) / 8.0F;
			this.bipedLeftArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(left, this.bipedLeftArm.rotateAngleX, pi / 2F * f);
			this.bipedRightArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleX, pi / 2F * f);
			this.bipedLeftArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleY, pi);
			this.bipedRightArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleY, pi);
			this.bipedLeftArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleZ, 5.012389F - 1.8707964F * f);
			this.bipedRightArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleZ, 1.2707963F + 1.8707964F * f);
		} else {
			float f = (t - 22.0F) / 4.0F;
			this.bipedLeftArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(left, this.bipedLeftArm.rotateAngleX, pi / 2F - pi / 2F * f);
			this.bipedRightArm.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleX, pi / 2F - pi / 2F * f);
			this.bipedLeftArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleY, pi);
			this.bipedRightArm.rotateAngleY = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleY, pi);
			this.bipedLeftArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerpAngle(left, this.bipedLeftArm.rotateAngleZ, pi);
			this.bipedRightArm.rotateAngleZ = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightArm.rotateAngleZ, pi);
		}
		this.bipedLeftLeg.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedLeftLeg.rotateAngleX, 0.3F * MathHelper.cos(limbSwing * 0.33333334F + pi));
		this.bipedRightLeg.rotateAngleX = net.minecraft.backport.core.SwimPose.lerp(swim, this.bipedRightLeg.rotateAngleX, 0.3F * MathHelper.cos(limbSwing * 0.33333334F));
	}

	public void setModelAttributes(ModelBase model) {
		super.setModelAttributes(model);

		if (model instanceof ModelBiped) {
			ModelBiped modelbiped = (ModelBiped) model;
			this.leftArmPose = modelbiped.leftArmPose;
			this.rightArmPose = modelbiped.rightArmPose;
			this.isSneak = modelbiped.isSneak;
			this.swimAnimation = modelbiped.swimAnimation; // Backport: armour follows the swim pose
		}
	}

	public void setInvisible(boolean invisible) {
		this.bipedHead.showModel = invisible;
		this.bipedHeadwear.showModel = invisible;
		this.bipedBody.showModel = invisible;
		this.bipedRightArm.showModel = invisible;
		this.bipedLeftArm.showModel = invisible;
		this.bipedRightLeg.showModel = invisible;
		this.bipedLeftLeg.showModel = invisible;
	}

	public void postRenderArm(float scale, EnumHandSide side) {
		this.getArmForSide(side).postRender(scale);
	}

	protected ModelRenderer getArmForSide(EnumHandSide side) {
		return side == EnumHandSide.LEFT ? this.bipedLeftArm : this.bipedRightArm;
	}

	protected EnumHandSide getMainHand(Entity entityIn) {
		if (entityIn instanceof EntityLivingBase) {
			EntityLivingBase entitylivingbase = (EntityLivingBase) entityIn;
			EnumHandSide enumhandside = entitylivingbase.getPrimaryHand();
			return entitylivingbase.swingingHand == EnumHand.MAIN_HAND ? enumhandside : enumhandside.opposite();
		} else {
			return EnumHandSide.RIGHT;
		}
	}

	public static enum ArmPose {
		EMPTY, ITEM, BLOCK, BOW_AND_ARROW, CROSSBOW_CHARGE, CROSSBOW_HOLD, // Backport (1.14): crossbow poses
		SPEAR, SPYGLASS, TOOT_HORN, BRUSH; // Backport (1.17-1.21.11): spear charge, spyglass, goat horn, brush
	}
}
