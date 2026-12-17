package borealis.client.module.render;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.math.MathHelper;

/** Draws Borealis cosmetics on a player: the cape swings like a normal cape, wings follow the body, halo and hat the head. */
public class CosmeticsLayer implements LayerRenderer<AbstractClientPlayer> {

	private final RenderPlayer renderer;

	public CosmeticsLayer(RenderPlayer renderer) {
		this.renderer = renderer;
	}

	@Override
	public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch, float scale) {
		Cosmetics.Look L = Cosmetics.lookFor(p);
		if (L == null) return;
		Cosmetics c = Cosmetics.INSTANCE;
		net.minecraft.client.model.ModelBiped m = this.renderer.getMainModel();
		try {
			if (!L.cape.equals("None") && p.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() != Items.ELYTRA) {
				GlStateManager.pushMatrix();
				GlStateManager.translate(0.0F, 0.0F, 0.125F);
				double d0 = p.prevChasingPosX + (p.chasingPosX - p.prevChasingPosX) * pt - (p.prevPosX + (p.posX - p.prevPosX) * pt);
				double d1 = p.prevChasingPosY + (p.chasingPosY - p.prevChasingPosY) * pt - (p.prevPosY + (p.posY - p.prevPosY) * pt);
				double d2 = p.prevChasingPosZ + (p.chasingPosZ - p.prevChasingPosZ) * pt - (p.prevPosZ + (p.posZ - p.prevPosZ) * pt);
				float f = p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt;
				double d3 = MathHelper.sin(f * 0.017453292F), d4 = -MathHelper.cos(f * 0.017453292F);
				float f1 = MathHelper.clamp((float) d1 * 10.0F, -6.0F, 32.0F);
				float f2 = Math.max(0.0F, (float) (d0 * d3 + d2 * d4) * 100.0F);
				float f3 = (float) (d0 * d4 - d2 * d3) * 100.0F;
				float f4 = p.prevCameraYaw + (p.cameraYaw - p.prevCameraYaw) * pt;
				f1 += MathHelper.sin((p.prevDistanceWalkedModified + (p.distanceWalkedModified - p.prevDistanceWalkedModified) * pt) * 6.0F) * 32.0F * f4;
				if (p.isSneaking()) f1 += 25.0F;
				float[] rows = null;
				if (L.wavy) { // Borealis: wavy cape physics
					borealis.client.util.CapeSim sim = borealis.client.util.CapeSim.of(p);
					sim.update(6.0F + f2 / 2.0F + f1, (float) Math.sqrt(d0 * d0 + d2 * d2), (float) L.wave);
					rows = sim.angle;
					GlStateManager.rotate(sim.angle[0], 1.0F, 0.0F, 0.0F);
				} else {
					GlStateManager.rotate(6.0F + f2 / 2.0F + f1, 1.0F, 0.0F, 0.0F);
				}
				GlStateManager.rotate(f3 / 2.0F, 0.0F, 0.0F, 1.0F);
				GlStateManager.rotate(-f3 / 2.0F, 0.0F, 1.0F, 0.0F);
				GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
				GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
				c.drawCape(L, (float) Math.sqrt(d0 * d0 + d2 * d2), rows);
				GlStateManager.popMatrix();
			}
			GlStateManager.pushMatrix();
			m.bipedBody.postRender(0.0625F);
			GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
			c.drawWings(L, p);
			c.drawPet(L, p);
			GlStateManager.popMatrix();
			GlStateManager.pushMatrix();
			m.bipedHead.postRender(0.0625F);
			GlStateManager.scale(0.0625F, 0.0625F, 0.0625F);
			c.drawHalo(L);
			c.drawHat(L);
			GlStateManager.popMatrix();
		} catch (RuntimeException e) {
			System.err.println("[Borealis] Cosmetics: " + e);
		}
	}

	@Override
	public boolean shouldCombineTextures() {
		return false;
	}
}
