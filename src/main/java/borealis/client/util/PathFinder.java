package borealis.client.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;

/**
 * A small walking pathfinder for automation: finds a route a normal player
 * could walk (step up one block with a jump, drop down at most 3, no
 * squeezing past corners, no lava/water), and follows it with real
 * movement keys while facing where it walks.
 */
public final class PathFinder {

	private static final Minecraft mc = Minecraft.getMinecraft();

	/** What counts as "arrived" for {@link #find}. */
	public interface Goal {
		boolean reached(BlockPos feet);
	}

	private PathFinder() {
	}

	// ---- world checks -------------------------------------------------------------------

	private static boolean passable(BlockPos p) {
		IBlockState s = mc.world.getBlockState(p);
		Material m = s.getMaterial();
		return !m.blocksMovement() && !m.isLiquid() && m != Material.FIRE && m != Material.CACTUS;
	}

	private static boolean solidFloor(BlockPos p) {
		Material m = mc.world.getBlockState(p).getMaterial();
		return m.blocksMovement() && m != Material.LAVA && m != Material.CACTUS;
	}

	/** You could stand with your feet in this block. */
	public static boolean standable(BlockPos feet) {
		return mc.world.isBlockLoaded(feet) && passable(feet) && passable(feet.up()) && solidFloor(feet.down());
	}

	/** Feet block of the player right now. */
	public static BlockPos feet() {
		return new BlockPos(mc.player.posX, mc.player.posY + 0.2, mc.player.posZ);
	}

	// ---- search -------------------------------------------------------------------------

	private static final class Node implements Comparable<Node> {
		final BlockPos pos;
		final double cost, est;

		Node(BlockPos pos, double cost, double est) {
			this.pos = pos;
			this.cost = cost;
			this.est = est;
		}

		public int compareTo(Node o) {
			return Double.compare(cost + est, o.cost + o.est);
		}
	}

	private static final int[][] DIRS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };

	/**
	 * Walkable route from where you stand to the nearest spot that satisfies
	 * the goal (head toward {@code hint} first). Null if there's none nearby.
	 */
	public static List<BlockPos> find(Goal goal, BlockPos hint, int maxNodes) {
		BlockPos start = feet();
		if (!standable(start)) {
			if (standable(start.down())) start = start.down();
			else if (!mc.player.onGround) return null;
		}
		if (goal.reached(start)) return new ArrayList<BlockPos>();
		PriorityQueue<Node> open = new PriorityQueue<Node>();
		Map<BlockPos, BlockPos> parent = new HashMap<BlockPos, BlockPos>();
		Map<BlockPos, Double> best = new HashMap<BlockPos, Double>();
		open.add(new Node(start, 0, est(start, hint)));
		best.put(start, 0.0);
		parent.put(start, null);
		int expanded = 0;
		while (!open.isEmpty() && expanded++ < maxNodes) {
			Node n = open.poll();
			if (n.cost > best.get(n.pos)) continue;
			if (goal.reached(n.pos)) return rebuild(parent, n.pos);
			for (int[] d : DIRS) {
				boolean diag = d[0] != 0 && d[1] != 0;
				for (int dy = 1; dy >= -3; dy--) {
					BlockPos next = n.pos.add(d[0], dy, d[1]);
					if (!canMove(n.pos, next, d, dy, diag)) continue;
					double c = n.cost + (diag ? 1.414 : 1.0) + (dy > 0 ? 0.6 : dy < 0 ? -dy * 0.3 : 0);
					Double old = best.get(next);
					if (old != null && old <= c) break;
					best.put(next, c);
					parent.put(next, n.pos);
					open.add(new Node(next, c, est(next, hint)));
					break; // only one height per direction
				}
			}
		}
		return null;
	}

	private static boolean canMove(BlockPos from, BlockPos to, int[] d, int dy, boolean diag) {
		if (!standable(to)) return false;
		if (dy > 0 && !passable(from.up(2))) return false; // room to jump
		if (dy < 0) { // the column we drop through has to be clear
			for (int k = 0; k <= -dy; k++) {
				BlockPos c = new BlockPos(to.getX(), from.getY() - k + 1, to.getZ());
				if (!passable(c)) return false;
			}
		}
		if (diag) { // don't cut corners
			BlockPos a = from.add(d[0], 0, 0), b = from.add(0, 0, d[1]);
			int top = Math.max(0, dy);
			for (int k = 0; k <= 1 + top; k++) {
				if (!passable(a.up(k)) || !passable(b.up(k))) return false;
			}
		}
		return true;
	}

	private static double est(BlockPos p, BlockPos hint) {
		if (hint == null) return 0;
		double dx = p.getX() - hint.getX(), dy = p.getY() - hint.getY(), dz = p.getZ() - hint.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.9;
	}

	private static List<BlockPos> rebuild(Map<BlockPos, BlockPos> parent, BlockPos end) {
		List<BlockPos> path = new ArrayList<BlockPos>();
		for (BlockPos p = end; p != null; p = parent.get(p)) path.add(p);
		Collections.reverse(path);
		if (!path.isEmpty()) path.remove(0); // that's where we already are
		return path;
	}
}
