package borealis.client.module.render;

import java.util.ArrayList;
import java.util.List;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.RenderUtil;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;

/**
 * Marks blocks where mobs can spawn: red = dark enough any time,
 * yellow = only at night (lit by the sky, not by torches).
 */
public class LightLevels extends Module {

	private final Setting range = addSlider("Range", 16, 6, 32, true);
	private final Setting nightSpots = addCheck("Show night-only spots", true);
	private final Setting numbers = addCheck("Show light numbers", false);
	private final Setting dangerColour = addColor("Mobs spawn colour", 0xEF4444);
	private final Setting nightColour = addColor("Night-only colour", 0xFACC15);
	private final Setting opacity = addSlider("Opacity", 45, 10, 100, true);

	/** Each entry: x, y, z, block light, sky light. */
	private List<int[]> spots = new ArrayList<int[]>();
	/** The scan in progress: a few columns per tick, so it never causes a hitch. */
	private List<int[]> building = new ArrayList<int[]>();
	private int scanDx = Integer.MIN_VALUE, scanR;
	private BlockPos scanCenter;

	public LightLevels() {
		super("LightLevels", "Shows where mobs can spawn (dark blocks)", Category.RENDER);
	}

	@Override
	public void onUpdate() {
		if (mc.world == null || mc.player == null) return;
		if (scanDx == Integer.MIN_VALUE) { // start a new pass around where you are now
			scanR = (int) range.getValDouble();
			scanCenter = new BlockPos(mc.player);
			scanDx = -scanR;
			building = new ArrayList<int[]>();
		}
		int r = scanR, cols = Math.max(1, (2 * r + 1) / 8); // a full pass every ~8 ticks
		BlockPos c = scanCenter;
		for (int k = 0; k < cols && scanDx <= r; k++, scanDx++) {
			int dx = scanDx;
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				for (int dy = -8; dy <= 6; dy++) {
					BlockPos p = new BlockPos(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
					if (p.getY() < 1 || p.getY() > 255) continue;
					IBlockState here = mc.world.getBlockState(p);
					if (here.getMaterial().blocksMovement() || here.getMaterial().isLiquid()) continue;
					BlockPos below = p.down();
					IBlockState floor = mc.world.getBlockState(below);
					if (floor.func_193401_d(mc.world, below, EnumFacing.UP) != net.minecraft.block.state.BlockFaceShape.SOLID || floor.getMaterial().isLiquid()) continue;
					if (floor.getBlock() == net.minecraft.init.Blocks.BEDROCK || floor.getBlock() == net.minecraft.init.Blocks.BARRIER) continue;
					int bl = mc.world.getLightFor(EnumSkyBlock.BLOCK, p), sky = mc.world.getLightFor(EnumSkyBlock.SKY, p);
					if (bl > 7) continue;
					if (sky > 7 && !nightSpots.getValBoolean()) continue;
					if (building.size() < 4000) building.add(new int[] { p.getX(), p.getY(), p.getZ(), bl, sky });
				}
			}
		}
		if (scanDx > r) { // pass done: show it and start the next one
			spots = building;
			scanDx = Integer.MIN_VALUE;
		}
	}

	@Override
	public void onDisable() {
		spots = new ArrayList<int[]>();
		scanDx = Integer.MIN_VALUE;
	}

	@Override
	public void onRender3D(float pt) {
		if (spots.isEmpty()) return;
		RenderUtil.begin3D(1F, pt);
		int a = (int) (opacity.getValDouble() * 2.55);
		for (int[] s : spots) {
			int rgb = (s[4] > 7 ? nightColour.color() : dangerColour.color()) & 0xFFFFFF;
			RenderUtil.box(new AxisAlignedBB(s[0] + 0.05, s[1] + 0.005, s[2] + 0.05, s[0] + 0.95, s[1] + 0.02, s[2] + 0.95), (a << 24) | rgb, true, false);
		}
		RenderUtil.flushBoxes();
		if (numbers.getValBoolean()) {
			double px = mc.player.posX, pz = mc.player.posZ;
			for (int[] s : spots) {
				double dx = s[0] + 0.5 - px, dz = s[2] + 0.5 - pz;
				if (dx * dx + dz * dz < 64) RenderUtil.label(String.valueOf(s[3]), s[0] + 0.5, s[1] + 0.3, s[2] + 0.5);
			}
		}
		RenderUtil.end3D();
	}
}
