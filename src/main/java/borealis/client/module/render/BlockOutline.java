package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.ui.Theme;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.HString;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Replaces the thin black block outline with a coloured one (and an optional
 * see-through fill), and shows how far along breaking the block is: a box that
 * grows from the middle, going from red to green, with the percentage.
 */
public class BlockOutline extends Module {

	public static BlockOutline INSTANCE;

	private final Setting color = addMode("Colour", "Accent", "Accent", "White", "Black", "Cyan", "Green", "Red", "Rainbow", "Custom");
	private final Setting customColor = addColor("Custom colour", 0x22E3FF);
	private final Setting opacity = addSlider("Outline opacity", 85, 10, 100, true);
	private final Setting fill = addCheck("Fill", true);
	private final Setting width = addSlider("Line width", 2, 1, 5, false);
	private final Setting progress = addCheck("Break progress", true);
	private final Setting percent = addCheck("Break percentage", true);

	public BlockOutline() {
		super("BlockOutline", "Coloured block outline and break progress", Category.RENDER);
		INSTANCE = this;
	}

	/** True while this draws the outline, so the vanilla one is skipped. */
	public static boolean replacesVanilla() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	private int baseColor() {
		String c = color.getValString();
		if (c.equals("Custom")) return customColor.color() & 0xFFFFFF;
		if (c.equals("White")) return 0xFFFFFF;
		if (c.equals("Black")) return 0x101010;
		if (c.equals("Cyan")) return 0x22E3FF;
		if (c.equals("Green")) return 0x3BD16F;
		if (c.equals("Red")) return 0xEF4444;
		if (c.equals("Rainbow")) return RenderUtil.rainbow(0) & 0xFFFFFF;
		return Theme.accent() & 0xFFFFFF;
	}

	@Override
	public void onRender3D(float pt) {
		RayTraceResult r = mc.objectMouseOver;
		if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK || mc.gameSettings.hideGUI) return;
		BlockPos pos = r.getBlockPos();
		IBlockState st = mc.world.getBlockState(pos);
		if (st.getMaterial() == Material.AIR || !mc.world.getWorldBorder().contains(pos)) return;
		AxisAlignedBB bb = st.getSelectedBoundingBox(mc.world, pos).expandXyz(0.002);
		int a = (int) (opacity.getValDouble() * 2.55);
		int c = (a << 24) | baseColor();
		RenderUtil.begin3D((float) width.getValDouble(), pt);
		RenderUtil.box(bb, c, fill.getValBoolean());
		float dmg = mc.playerController.bcBreakProgress();
		if (progress.getValBoolean() && dmg > 0 && pos.equals(mc.playerController.bcBreakingBlock())) {
			double cxp = (bb.minX + bb.maxX) / 2, cyp = (bb.minY + bb.maxY) / 2, czp = (bb.minZ + bb.maxZ) / 2;
			double hx = (bb.maxX - bb.minX) / 2 * dmg, hy = (bb.maxY - bb.minY) / 2 * dmg, hz = (bb.maxZ - bb.minZ) / 2 * dmg;
			int pc = Render2D.lerpColor(0xFFEF4444, 0xFF22C55E, dmg);
			RenderUtil.box(new AxisAlignedBB(cxp - hx, cyp - hy, czp - hz, cxp + hx, cyp + hy, czp + hz), pc, true);
			if (percent.getValBoolean()) RenderUtil.label(HString.format("%d%%", (int) (dmg * 100)), cxp, bb.maxY + 0.35, czp);
		}
		RenderUtil.end3D();
	}
}
