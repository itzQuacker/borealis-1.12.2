package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/** Shows the edges of the chunk you're in (yellow), the chunks around it (red) and a grid on the walls. */
public class ChunkBorders extends Module {

	private final Setting grid = addCheck("Wall grid", true);
	private final Setting gridStep = addSlider("Grid spacing", 2, 1, 8, true);
	private final Setting neighbours = addCheck("Nearby chunk corners", true);
	private final Setting height = addSlider("Grid height", 16, 4, 64, true);
	private final Setting borderColour = addColor("Border colour", 0xFFE633);
	private final Setting cornerColour = addColor("Nearby corners colour", 0xFF4040);

	public ChunkBorders() {
		super("ChunkBorders", "Shows chunk edges and a grid", Category.RENDER);
	}

	@Override
	public void onRender3D(float pt) {
		if (mc.player == null) return;
		RenderUtil.begin3D(1.5F, pt);
		double cxr = RenderUtil.camX(), cyr = RenderUtil.camY(), czr = RenderUtil.camZ();
		int x0 = (mc.player.chunkCoordX) << 4, z0 = (mc.player.chunkCoordZ) << 4;
		double py = mc.player.posY;
		int h = (int) height.getValDouble();
		double ylo = Math.max(0, Math.floor(py) - h), yhi = Math.min(256, Math.floor(py) + h);
		int bc = borderColour.color(), nc = cornerColour.color();
		float cr = ((bc >> 16) & 255) / 255F, cg = ((bc >> 8) & 255) / 255F, cb = (bc & 255) / 255F;
		float nr = ((nc >> 16) & 255) / 255F, ng = ((nc >> 8) & 255) / 255F, nb = (nc & 255) / 255F;
		Tessellator tess = Tessellator.getInstance();
		WorldRenderer b = tess.getBuffer();
		b.begin(1, DefaultVertexFormats.POSITION_COLOR);
		if (neighbours.getValBoolean()) {
			for (int i = -1; i <= 2; i++) {
				for (int k = -1; k <= 2; k++) {
					if ((i == 0 || i == 1) && (k == 0 || k == 1)) continue;
					line(b, x0 + i * 16 - cxr, 0 - cyr, z0 + k * 16 - czr, x0 + i * 16 - cxr, 256 - cyr, z0 + k * 16 - czr, nr, ng, nb, 0.6F);
				}
			}
		}
		for (int i = 0; i <= 1; i++) {
			for (int k = 0; k <= 1; k++) {
				line(b, x0 + i * 16 - cxr, 0 - cyr, z0 + k * 16 - czr, x0 + i * 16 - cxr, 256 - cyr, z0 + k * 16 - czr, cr, cg, cb, 1);
			}
		}
		if (grid.getValBoolean()) {
			int step = (int) gridStep.getValDouble();
			for (double y = Math.ceil(ylo / step) * step; y <= yhi; y += step) {
				float a = y % 16 == 0 ? 0.9F : 0.35F;
				double yy = y - cyr;
				line(b, x0 - cxr, yy, z0 - czr, x0 + 16 - cxr, yy, z0 - czr, cr, cg, cb, a);
				line(b, x0 - cxr, yy, z0 + 16 - czr, x0 + 16 - cxr, yy, z0 + 16 - czr, cr, cg, cb, a);
				line(b, x0 - cxr, yy, z0 - czr, x0 - cxr, yy, z0 + 16 - czr, cr, cg, cb, a);
				line(b, x0 + 16 - cxr, yy, z0 - czr, x0 + 16 - cxr, yy, z0 + 16 - czr, cr, cg, cb, a);
			}
			for (int s = step; s < 16; s += step) {
				line(b, x0 + s - cxr, ylo - cyr, z0 - czr, x0 + s - cxr, yhi - cyr, z0 - czr, cr, cg, cb, 0.35F);
				line(b, x0 + s - cxr, ylo - cyr, z0 + 16 - czr, x0 + s - cxr, yhi - cyr, z0 + 16 - czr, cr, cg, cb, 0.35F);
				line(b, x0 - cxr, ylo - cyr, z0 + s - czr, x0 - cxr, yhi - cyr, z0 + s - czr, cr, cg, cb, 0.35F);
				line(b, x0 + 16 - cxr, ylo - cyr, z0 + s - czr, x0 + 16 - cxr, yhi - cyr, z0 + s - czr, cr, cg, cb, 0.35F);
			}
		}
		tess.draw();
		RenderUtil.end3D();
	}

	private static void line(WorldRenderer b, double ax, double ay, double az, double bx, double by, double bz, float r, float g, float bl, float a) {
		b.pos(ax, ay, az).color(r, g, bl, a).endVertex();
		b.pos(bx, by, bz).color(r, g, bl, a).endVertex();
	}
}
