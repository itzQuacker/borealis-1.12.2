package borealis.client.replay;

import borealis.client.module.misc.Replays;
import borealis.client.util.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * The camera path drawn in the world (H): a line through it, a small cube at every position
 * keyframe (blue for spectator ones) and where the camera is at the cursor, with the way it looks.
 */
public final class PathPreview {

	private PathPreview() {
	}

	public static void render(float pt) {
		if (!ReplayController.active() || !ReplayController.preview || ReplayController.pathMode() != 0 || ReplayController.jumping) return;
		PathModel path = ReplayController.path;
		if (path.pos.isEmpty()) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || mc.getRenderViewEntity() == null) return;
		double eye = mc.player.getEyeHeight();
		int interp = Replays.defaultInterpolator();
		RenderUtil.begin3D(2.0F, pt);
		try {
			if (path.pos.size() >= 2) {
				double t0 = path.pos.get(0).t, t1 = path.pos.get(path.pos.size() - 1).t;
				int n = (int) Math.max(2, Math.min(1500, (t1 - t0) / 50));
				double[] prev = null;
				for (int i = 0; i <= n; i++) {
					double t = t0 + (t1 - t0) * i / n;
					double[] c = path.spectatorAt(t) >= 0 ? null : path.camAt(t, interp);
					if (c != null && prev != null) RenderUtil.line(prev[0], prev[1] + eye, prev[2], c[0], c[1] + eye, c[2], 0xFFE5484D);
					prev = c;
				}
			}
			for (PathModel.Pos k : path.pos) {
				int col = k == path.selected ? 0xFFFFFFFF : k.entity >= 0 ? 0xFF4C8DFF : 0xFF3DD68C;
				double y = k.y + eye;
				RenderUtil.box(new AxisAlignedBB(k.x - 0.12, y - 0.12, k.z - 0.12, k.x + 0.12, y + 0.12, k.z + 0.12), col, true, true);
			}
			double[] c = path.camAt(ReplayController.cursor, interp);
			if (c != null) {
				double y = c[1] + eye;
				RenderUtil.box(new AxisAlignedBB(c[0] - 0.2, y - 0.2, c[2] - 0.2, c[0] + 0.2, y + 0.2, c[2] + 0.2), 0xFFF5C451, false, true);
				double yaw = Math.toRadians(c[3]), pitch = Math.toRadians(c[4]);
				double dx = -Math.sin(yaw) * Math.cos(pitch), dy = -Math.sin(pitch), dz = Math.cos(yaw) * Math.cos(pitch);
				RenderUtil.line(c[0], y, c[2], c[0] + dx * 1.2, y + dy * 1.2, c[2] + dz * 1.2, 0xFFF5C451);
			}
		} finally {
			RenderUtil.end3D();
		}
	}
}
