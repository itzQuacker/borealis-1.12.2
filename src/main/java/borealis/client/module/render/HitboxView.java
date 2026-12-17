package borealis.client.module.render;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/**
 * A nicer F3+B: hitbox outlines in your own colour (animated if you like), an optional
 * see-through fill, the eye line and where each one is looking. Boxes are hidden behind
 * walls like vanilla's, and they show hitboxes exactly as they are (nothing gets bigger).
 */
public class HitboxView extends Module {

	private final Setting players = addCheck("Players", true);
	private final Setting mobs = addCheck("Mobs", true);
	private final Setting animals = addCheck("Animals", false);
	private final Setting items = addCheck("Items", false);
	private final Setting self = addCheck("Yourself in third person", false);
	private final Setting colour = addColor("Colour", 0xFFFFFF);
	private final Setting friendsGreen = addCheck("Friends in green", true);
	private final Setting fill = addCheck("Fill", false);
	private final Setting eyes = addCheck("Eye line", true);
	private final Setting look = addCheck("Look direction", true);
	private final Setting friendColour = addColor("Friend colour", 0x4ADE80);
	private final Setting eyeColour = addColor("Eye line colour", 0xFF3B3B);
	private final Setting lookColour = addColor("Look line colour", 0x3B82F6);
	private final Setting width = addSlider("Line width", 1.5, 1.0, 4.0, false);
	private final Setting range = addSlider("Range", 32, 8, 64, true);

	public HitboxView() {
		super("HitboxView", "A nicer F3+B: coloured hitboxes, eye line and look direction", Category.RENDER);
	}

	private boolean wanted(Entity e) {
		if (e == mc.player) return self.getValBoolean() && mc.gameSettings.thirdPersonView != 0;
		if (e instanceof EntityPlayer) return players.getValBoolean();
		if (e instanceof IMob) return mobs.getValBoolean();
		if (e instanceof EntityAnimal) return animals.getValBoolean();
		if (e instanceof EntityItem) return items.getValBoolean();
		return false;
	}

	@Override
	public void onRender3D(float pt) {
		if (mc.world == null || mc.player == null) return;
		double r2 = range.getValDouble() * range.getValDouble();
		RenderUtil.begin3D((float) width.getValDouble(), pt);
		GlStateManager.enableDepth(); // hidden behind walls, like vanilla hitboxes
		for (Entity e : mc.world.loadedEntityList) {
			if (e.isInvisible() || !wanted(e) || mc.player.getDistanceSqToEntity(e) > r2) continue;
			int c = colour.color(e.getEntityId() * 97L);
			if (friendsGreen.getValBoolean() && e instanceof EntityPlayer && Borealis.instance.friends.isFriend(e.getName())) c = 0xFF000000 | friendColour.color();
			AxisAlignedBB bb = RenderUtil.interpBox(e, pt);
			RenderUtil.box(bb, c, fill.getValBoolean(), true);
			if (!(e instanceof EntityLivingBase)) continue;
			double[] p = RenderUtil.interp(e, pt);
			double ey = p[1] + e.getEyeHeight();
			if (eyes.getValBoolean()) { // a thin red slab at eye height, like F3+B
				RenderUtil.box(new AxisAlignedBB(bb.minX, ey - 0.01, bb.minZ, bb.maxX, ey + 0.01, bb.maxZ), 0xFF000000 | eyeColour.color(), false, true);
			}
			if (look.getValBoolean()) {
				Vec3d v = e.getLook(pt);
				RenderUtil.line(p[0], ey, p[2], p[0] + v.xCoord * 2, ey + v.yCoord * 2, p[2] + v.zCoord * 2, 0xFF000000 | lookColour.color());
			}
		}
		RenderUtil.end3D();
	}
}
