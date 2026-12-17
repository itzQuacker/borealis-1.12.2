package borealis.client.module.render;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Icons;
import borealis.client.ui.Render2D;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.HString;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Clean nametags above players: name, health, armour, ping and distance,
 * readable from far away and through walls. Replaces the vanilla tag.
 */
public class Nametags extends Module {

	public static Nametags INSTANCE;

	private final Setting health = addCheck("Health", true);
	private final Setting armour = addCheck("Armour", true);
	private final Setting ping = addCheck("Ping", true);
	private final Setting distance = addCheck("Distance", false);
	private final Setting bgColour = addColor("Background colour", 0x101218);
	private final Setting bgOpacity = addSlider("Background opacity", 88, 0, 100, true);
	private final Setting nameColour = addColor("Name colour", 0xFFFFFF);
	private final Setting friendColour = addColor("Friend edge colour", 0x4ADE80);
	private final Setting otherColour = addColor("Player edge colour", 0xF87171);
	private final Setting size = addSlider("Size", 1.0, 0.5, 2.0, false);
	private final Setting range = addSlider("Range", 96, 16, 256, true);

	public Nametags() {
		super("Nametags", "Better nametags: health, armour and ping", Category.RENDER);
		INSTANCE = this;
	}

	/** The vanilla nametag is hidden for players while this is on. */
	public static boolean hideVanilla(Entity e) {
		return INSTANCE != null && INSTANCE.isToggled() && e instanceof EntityPlayer && e != INSTANCE.mcRef().player;
	}

	private net.minecraft.client.Minecraft mcRef() {
		return mc;
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame()) return;
		double r2 = range.getValDouble() * range.getValDouble();
		RenderManager rm = mc.getRenderManager();
		boolean front = mc.gameSettings.thirdPersonView == 2;
		RenderUtil.begin3D(1.0F, pt);
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || !p.isEntityAlive() || p.isInvisible() || mc.player.getDistanceSqToEntity(p) > r2) continue;
			if (FPSBoost.skipNametag(p)) continue; // crowded lobby: nearest players only
			if (FPSBoost.frustum != null && !FPSBoost.frustum.isBoundingBoxInFrustum(p.getEntityBoundingBox().expand(0, 1, 0))) continue; // off screen
			double[] pos = RenderUtil.interp(p, pt);
			double x = pos[0] - RenderUtil.camX(), y = pos[1] + p.height + (p.isSneaking() ? 0.25 : 0.5) - RenderUtil.camY(),
					z = pos[2] - RenderUtil.camZ();
			double dist = Math.sqrt(x * x + y * y + z * z);
			float s = (float) ((0.016 + Math.max(0, dist - 4) * 0.0016) * size.getValDouble());
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) x, (float) y, (float) z);
			GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
			GlStateManager.rotate((front ? -1 : 1) * rm.playerViewX, 1.0F, 0.0F, 0.0F);
			GlStateManager.scale(-s, -s, s);
			drawTag(p, dist);
			GlStateManager.popMatrix();
		}
		RenderUtil.end3D();
	}

	private void drawTag(EntityPlayer p, double dist) {
		boolean friend = Borealis.instance.friends.isFriend(p.getName());
		String name = (friend ? "§a" : "") + p.getName();
		float hp = p.getHealth() + p.getAbsorptionAmount();
		String hpText = HString.format("%.1f", hp / 2.0F);
		String arText = String.valueOf(p.getTotalArmorValue());
		int ms = -1;
		if (mc.getConnection() != null) {
			NetworkPlayerInfo info = mc.getConnection().getPlayerInfo(p.getUniqueID());
			if (info != null) ms = info.getResponseTime();
		}
		String pingText = ms >= 0 ? ms + "ms" : "";
		String distText = HString.format("%.0fm", dist);

		float w = Render2D.widthF(name) + 8;
		if (health.getValBoolean()) w += 9 + Render2D.widthF(hpText) + 6;
		if (armour.getValBoolean()) w += 9 + Render2D.widthF(arText) + 6;
		if (ping.getValBoolean() && ms >= 0) w += Render2D.widthF(pingText) + 6;
		if (distance.getValBoolean()) w += Render2D.widthF(distText) + 6;
		float h = 13, x0 = -w / 2, y0 = -h;

		// a thin coloured edge: green for friends, red for everyone else
		int edge = 0xFF000000 | (friend ? friendColour.color() : otherColour.color());
		Render2D.roundedRect(x0 - 0.75F, y0 - 0.75F, w + 1.5F, h + 1.5F, 4.75F, Render2D.alpha(edge, 0.55F));
		Render2D.roundedRect(x0, y0, w, h, 4, ((int) (bgOpacity.getValDouble() * 2.55) << 24) | (bgColour.color() & 0xFFFFFF));
		Render2D.gradient(x0 + 1, y0 + 1, w - 2, h * 0.45F, 0x14FFFFFF, 0x00FFFFFF); // soft sheen on top
		float frac = Render2D.clamp01(p.getHealth() / Math.max(1, p.getMaxHealth()));
		int hpCol = Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, frac);
		Render2D.rect(x0 + 3, y0 + h - 1.75F, w - 6, 1.1F, 0x33FFFFFF); // health bar track
		Render2D.rect(x0 + 3, y0 + h - 1.75F, (w - 6) * frac, 1.1F, hpCol); // thin health bar under the tag
		float cx = x0 + 4;
		Render2D.textShadow(name, cx, y0 + 2.5F, 0xFF000000 | nameColour.color());
		cx += Render2D.widthF(name) + 6;
		if (health.getValBoolean()) {
			Icons.heart(cx + 3.5F, y0 + 6.5F, 7, hpCol);
			Render2D.text(hpText, cx + 9, y0 + 2.5F, hpCol);
			cx += 9 + Render2D.widthF(hpText) + 6;
		}
		if (armour.getValBoolean()) {
			Icons.shield(cx + 3.5F, y0 + 6.5F, 7, 0xFF93C5FD);
			Render2D.text(arText, cx + 9, y0 + 2.5F, 0xFFDBEAFE);
			cx += 9 + Render2D.widthF(arText) + 6;
		}
		if (ping.getValBoolean() && ms >= 0) {
			int pc = ms < 80 ? 0xFF4ADE80 : ms < 160 ? 0xFFFACC15 : 0xFFF87171;
			Render2D.text(pingText, cx, y0 + 2.5F, pc);
			cx += Render2D.widthF(pingText) + 6;
		}
		if (distance.getValBoolean()) Render2D.text(distText, cx, y0 + 2.5F, 0xFFB8BCC8);

		// shield up: a blue badge above the tag
		if (ShieldView.INSTANCE != null && ShieldView.INSTANCE.isToggled() && ShieldView.blocking(p)) {
			String b = "Blocking";
			float bw = Render2D.widthF(b) * 0.8F + 18, by = y0 - 12;
			Render2D.roundedRect(-bw / 2, by, bw, 10, 4, 0xE02563EB);
			Icons.shield(-bw / 2 + 7, by + 5, 6.5F, 0xFFFFFFFF);
			Render2D.textScaled(b, -bw / 2 + 13, by + 2, 0.8F, 0xFFFFFFFF);
		}
	}
}
