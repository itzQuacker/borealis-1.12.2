package borealis.client.module.render;

import java.util.ArrayList;
import java.util.List;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * Shows where a bow, crossbow-style throwable, ender pearl, snowball, egg,
 * potion or XP bottle will land: the flight path as a line, and a box where it
 * hits a block or a mob. Works out the same physics the game uses.
 */
public class Trajectories extends Module {

	private final Setting color = addMode("Colour", "Accent", "Accent", "White", "Green", "Red", "Custom");
	private final Setting customColor = addColor("Custom colour", 0x8B5CF6);
	private final Setting hitColor = addCheck("Red when it hits a mob", true);
	private final Setting landBox = addCheck("Landing box", true);
	private final Setting thickness = addSlider("Line width", 2, 1, 5, false);
	private final Setting pearls = addCheck("Ender pearls", true);
	private final Setting potions = addCheck("Potions & XP bottles", true);
	private final Setting throwables = addCheck("Snowballs & eggs", true);
	private final Setting bows = addCheck("Bows", true);

	public Trajectories() {
		super("Trajectories", "Shows where arrows, pearls and potions will land", Category.RENDER);
	}

	/** Speed, gravity, drag and pitch offset for what you're holding, or null. */
	private float[] physics(ItemStack s) {
		if (s == null || s.func_190926_b()) return null;
		Item i = s.getItem();
		if (i instanceof ItemBow && bows.getValBoolean()) {
			float charge = 1;
			if (mc.player.isHandActive() && mc.player.getActiveItemStack() == s) {
				charge = ItemBow.getArrowVelocity(s.getMaxItemUseDuration() - mc.player.getItemInUseCount());
				if (charge < 0.1F) charge = 0.1F;
			}
			return new float[] { charge * 3.0F, 0.05F, 0.99F, 0 };
		}
		if (i == Items.ENDER_PEARL && pearls.getValBoolean()) return new float[] { 1.5F, 0.03F, 0.99F, 0 };
		if ((i == Items.SNOWBALL || i == Items.EGG) && throwables.getValBoolean()) return new float[] { 1.5F, 0.03F, 0.99F, 0 };
		if ((i == Items.SPLASH_POTION || i == Items.LINGERING_POTION) && potions.getValBoolean()) return new float[] { 0.5F, 0.05F, 0.99F, -20 };
		if (i == Items.EXPERIENCE_BOTTLE && potions.getValBoolean()) return new float[] { 0.7F, 0.07F, 0.99F, -20 };
		return null;
	}

	@Override
	public void onRender3D(float pt) {
		if (mc.player == null || mc.world == null || mc.gameSettings.thirdPersonView != 0) return;
		ItemStack held = mc.player.getHeldItem(EnumHand.MAIN_HAND);
		float[] ph = physics(held);
		if (ph == null) ph = physics(mc.player.getHeldItem(EnumHand.OFF_HAND));
		if (ph == null) return;

		double[] at = RenderUtil.interp(mc.player, pt);
		float yaw = mc.player.prevRotationYaw + (mc.player.rotationYaw - mc.player.prevRotationYaw) * pt;
		float pitch = mc.player.prevRotationPitch + (mc.player.rotationPitch - mc.player.prevRotationPitch) * pt;
		double x = at[0] - MathHelper.cos(yaw / 180F * (float) Math.PI) * 0.16F;
		double y = at[1] + mc.player.getEyeHeight() - 0.1;
		double z = at[2] - MathHelper.sin(yaw / 180F * (float) Math.PI) * 0.16F;
		float p = pitch + ph[3];
		double mx = -MathHelper.sin(yaw / 180F * (float) Math.PI) * MathHelper.cos(p / 180F * (float) Math.PI);
		double my = -MathHelper.sin(p / 180F * (float) Math.PI);
		double mz = MathHelper.cos(yaw / 180F * (float) Math.PI) * MathHelper.cos(p / 180F * (float) Math.PI);
		double len = Math.sqrt(mx * mx + my * my + mz * mz);
		mx = mx / len * ph[0];
		my = my / len * ph[0];
		mz = mz / len * ph[0];
		mx += mc.player.motionX; // the game adds your own movement to the throw
		mz += mc.player.motionZ;
		if (!mc.player.onGround) my += mc.player.motionY;

		List<double[]> path = new ArrayList<double[]>();
		path.add(new double[] { x, y, z });
		Entity hitEntity = null;
		Vec3d hitPos = null;
		for (int step = 0; step < 300; step++) {
			Vec3d from = new Vec3d(x, y, z), to = new Vec3d(x + mx, y + my, z + mz);
			RayTraceResult r = mc.world.rayTraceBlocks(from, to, false, true, false);
			if (r != null) to = r.hitVec;
			// mobs in the way
			AxisAlignedBB sweep = new AxisAlignedBB(x, y, z, x, y, z).addCoord(mx, my, mz).expandXyz(1.0);
			double best = Double.MAX_VALUE;
			for (Entity e : mc.world.getEntitiesWithinAABBExcludingEntity(mc.player, sweep)) {
				if (!e.canBeCollidedWith()) continue;
				RayTraceResult er = e.getEntityBoundingBox().expandXyz(0.3).calculateIntercept(from, to);
				if (er != null) {
					double d = from.squareDistanceTo(er.hitVec);
					if (d < best) {
						best = d;
						hitEntity = e;
						hitPos = er.hitVec;
					}
				}
			}
			if (hitEntity != null) {
				path.add(new double[] { hitPos.xCoord, hitPos.yCoord, hitPos.zCoord });
				break;
			}
			if (r != null) {
				hitPos = r.hitVec;
				path.add(new double[] { hitPos.xCoord, hitPos.yCoord, hitPos.zCoord });
				break;
			}
			x += mx;
			y += my;
			z += mz;
			path.add(new double[] { x, y, z });
			boolean water = mc.world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z)).getMaterial().isLiquid();
			float drag = water ? 0.6F : ph[2];
			mx *= drag;
			my *= drag;
			mz *= drag;
			my -= ph[1];
			if (y < -64) break;
		}

		int c = color.getValString().equals("Custom") ? customColor.color() : color.getValString().equals("White") ? 0xFFFFFFFF : color.getValString().equals("Green") ? 0xFF3BD16F
				: color.getValString().equals("Red") ? 0xFFEF4444 : Theme.accent();
		if (hitEntity != null && hitColor.getValBoolean()) c = 0xFFEF4444;
		RenderUtil.begin3D((float) thickness.getValDouble(), pt);
		float r = (c >> 16 & 255) / 255F, g = (c >> 8 & 255) / 255F, b = (c & 255) / 255F;
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer buf = tess.getBuffer();
		buf.begin(3, DefaultVertexFormats.POSITION_COLOR);
		double cx = RenderUtil.camX(), cy = RenderUtil.camY(), cz = RenderUtil.camZ();
		for (int i = 0; i < path.size(); i++) {
			double[] v = path.get(i);
			float a = Math.min(1, i / 4F); // fade in near your hand
			buf.pos(v[0] - cx, v[1] - cy, v[2] - cz).color(r, g, b, a).endVertex();
		}
		tess.draw();
		if (landBox.getValBoolean() && hitPos != null) {
			if (hitEntity != null) RenderUtil.box(RenderUtil.interpBox(hitEntity, pt), c, true);
			else RenderUtil.box(new AxisAlignedBB(hitPos.xCoord - 0.25, hitPos.yCoord - 0.25, hitPos.zCoord - 0.25, hitPos.xCoord + 0.25,
					hitPos.yCoord + 0.25, hitPos.zCoord + 0.25), c, true);
		}
		RenderUtil.end3D();
	}
}
