package borealis.client.module.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.CommandModule;
import borealis.client.util.InvUtil;
import borealis.client.util.LegacyBlocks;
import borealis.client.util.Litematic;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import borealis.client.util.WalkUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * Builds a Litematica schematic in the world. Load it with ".build load"
 * (opens the browser file picker), anchor it with ".build here" or
 * ".build at x y z", then turn the module on. Each tick it places missing
 * blocks within reach (bottom layer first) using matching items from your
 * inventory, and walks toward the nearest missing block when nothing is in
 * reach. Block rotation (stairs, logs...) follows how you are facing.
 */
public class AutoBuilder extends Module implements CommandModule {

	private final Setting blocksPerTick = addSlider("Blocks per tick", 1, 1, 4, true);
	private final Setting delay = addSlider("Delay ticks", 1, 0, 10, true);
	private final Setting walk = addCheck("Walk to blocks", true);
	private final Setting rotate = addCheck("Rotate", true);
	private final Setting ghosts = addCheck("Show missing blocks", true);
	private final Setting ghostStyle = addMode("Missing block look", "Block colours", "Block colours", "Outline", "Filled");
	private final Setting ghostOpacity = addSlider("Missing block opacity", 60, 15, 100, true);
	private final Setting replaceWrong = addCheck("Replace wrong blocks", false);

	private Litematic schematic;
	private BlockPos origin;
	private boolean waitingForFile;
	private int wait;
	private int remaining, missingItems;
	private BlockPos walkTarget;
	private final List<BlockPos> ghostList = new ArrayList<BlockPos>();
	private final List<BlockPos> wrongList = new ArrayList<BlockPos>();

	public AutoBuilder() {
		super("AutoBuilder", "Builds .litematic schematics (.build load / here)", Category.BAGEL);
	}

	// ---- commands -------------------------------------------------------------

	public String command() {
		return "build";
	}

	public String usage() {
		return ".build load | here | at <x y z> | info | missing | clear";
	}

	public void onCommand(String[] a) {
		String sub = a.length > 0 ? a[0].toLowerCase() : "info";
		if (sub.equals("load")) {
			EagRuntime.displayFileChooser(null, "litematic");
			waitingForFile = true;
			PlayerUtil.chat("Choose a .litematic file...");
		} else if (sub.equals("here")) {
			setOrigin(new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ));
		} else if (sub.equals("at") && a.length >= 4) {
			setOrigin(new BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])));
		} else if (sub.equals("missing")) {
			listMissing();
		} else if (sub.equals("clear")) {
			schematic = null;
			origin = null;
			ghostList.clear();
			Borealis.instance.extra.remove("builder.origin");
			PlayerUtil.chat("Schematic cleared");
		} else {
			info();
		}
	}

	private void setOrigin(BlockPos p) {
		origin = p;
		Borealis.instance.extra.put("builder.origin", p.getX() + "," + p.getY() + "," + p.getZ());
		PlayerUtil.chat("Build origin set to §f" + p.getX() + " " + p.getY() + " " + p.getZ()
				+ (schematic == null ? " §7(now .build load)" : ""));
		scanning = false;
	}

	/** What's still left to place and why (no item, wrong block in the way...). */
	private void listMissing() {
		if (schematic == null || origin == null) {
			info();
			return;
		}
		int shown = 0, total = 0;
		for (int y = schematic.minY; y <= schematic.maxY; y++)
			for (int z = schematic.minZ; z <= schematic.maxZ; z++)
				for (int x = schematic.minX; x <= schematic.maxX; x++) {
					IBlockState want = schematic.get(x, y, z);
					if (want == null) continue;
					BlockPos p = origin.add(x, y, z);
					IBlockState cur = mc.world.getBlockState(p);
					if (LegacyBlocks.matches(cur, want)) continue;
					total++;
					if (shown++ >= 8) continue;
					String why = !cur.getMaterial().isReplaceable() ? "§cwrong block there: " + cur
							: !hasItemFor(want, p) ? "§eno item in inventory" : "§7waiting to be placed";
					PlayerUtil.chat("§f" + p.getX() + " " + p.getY() + " " + p.getZ() + "§7 wants §f" + want + "§7 - " + why);
				}
		PlayerUtil.chat(total == 0 ? "§aNothing missing!" : "§7" + total + " block(s) left");
	}

	private void info() {
		if (schematic == null) {
			PlayerUtil.chat("No schematic loaded. §f.build load");
			return;
		}
		PlayerUtil.chat("§f" + schematic.name + "§7: " + schematic.totalBlocks + " blocks, size "
				+ (schematic.maxX - schematic.minX + 1) + "x" + (schematic.maxY - schematic.minY + 1) + "x"
				+ (schematic.maxZ - schematic.minZ + 1) + (origin == null ? ", no origin (.build here)" : ", " + remaining + " left"));
	}

	@Override
	public void onConfigLoaded() {
		String o = Borealis.instance.extra.get("builder.origin");
		if (o != null) {
			String[] p = o.split(",");
			try {
				origin = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
			} catch (RuntimeException ignored) {
			}
		}
	}

	// ---- ticking ----------------------------------------------------------------

	@Override
	public void onTickAlways() {
		pollFile(); // a file picked with .build load is read even while the builder is off
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || schematic == null || origin == null || mc.currentScreen != null) {
			WalkUtil.stop();
			return;
		}
		scanStep(); // a slice of the schematic per tick, never the whole thing at once
		if (wait > 0) {
			wait--;
			return;
		}

		int placed = 0;
		boolean placedAny = false;
		// bottom layer first, nearest first inside the reach cube
		int px = (int) Math.floor(mc.player.posX), py = (int) Math.floor(mc.player.posY), pz = (int) Math.floor(mc.player.posZ);
		int r = 5;
		// every missing block in reach, lowest layer first, then nearest; a block that can't go in
		// yet (a log waiting for a neighbour on its axis, a torch waiting for its wall) is skipped
		// for now instead of blocking everything behind it
		final java.util.List<BlockPos> cands = new java.util.ArrayList<BlockPos>();
		for (int y = py - r; y <= py + r; y++) {
			for (int x = px - r; x <= px + r; x++) {
				for (int z = pz - r; z <= pz + r; z++) {
					BlockPos p = new BlockPos(x, y, z);
					IBlockState target = targetAt(p);
					if (target == null || !BlockUtil.inReach(p)) continue;
					IBlockState cur = mc.world.getBlockState(p);
					if (LegacyBlocks.matches(cur, target)) continue;
					if (!BlockUtil.isReplaceable(p)) continue; // wrong block: handled below
					if (hasItemFor(target, p)) cands.add(p);
				}
			}
		}
		java.util.Collections.sort(cands, new java.util.Comparator<BlockPos>() {
			public int compare(BlockPos a, BlockPos b) {
				if (a.getY() != b.getY()) return a.getY() - b.getY();
				return Double.compare(BlockUtil.distSqToCenter(a), BlockUtil.distSqToCenter(b));
			}
		});
		int tries = 0;
		for (BlockPos p : cands) {
			if (placed >= blocksPerTick.getValDouble() || tries++ >= 12) break;
			IBlockState target = targetAt(p);
			if (!placeFacing(p, target, CAN_NOW)) continue; // no usable face yet
			if (selectItemFor(target, p) && placeFacing(p, target, PLACE)) {
				placed++;
				placedAny = true;
			}
		}

		if (placedAny) {
			WalkUtil.stop();
			wait = (int) delay.getValDouble();
			return;
		}
		if (replaceWrong.getValBoolean()) {
			for (BlockPos p : wrongList) {
				if (BlockUtil.inReach(p) && !BlockUtil.isUnbreakable(p)) {
					WalkUtil.stop();
					BlockUtil.mine(p);
					return;
				}
			}
		}
		if (walk.getValBoolean() && walkTarget != null) {
			WalkUtil.walkTowards(walkTarget.getX() + 0.5, walkTarget.getZ() + 0.5, 2.5);
		} else {
			WalkUtil.stop();
		}
	}

	private void pollFile() {
		if (!waitingForFile || !EagRuntime.fileChooserHasResult()) return;
		waitingForFile = false;
		FileChooserResult f = EagRuntime.getFileChooserResult();
		if (f == null) {
			PlayerUtil.chat("§cNo file chosen");
			return;
		}
		try {
			schematic = Litematic.read(f.fileName, f.fileData);
			PlayerUtil.chat("Loaded §f" + f.fileName + "§7 (" + schematic.totalBlocks + " blocks)");
			if (!schematic.unknownNames.isEmpty()) {
				StringBuilder sb = new StringBuilder();
				int n = 0;
				for (Map.Entry<String, Integer> e : schematic.unknownNames.entrySet()) {
					if (n++ == 4) {
						sb.append(", ...");
						break;
					}
					sb.append(n > 1 ? ", " : "").append(e.getKey());
				}
				PlayerUtil.chat("§eSkipping blocks that don't exist in 1.12 (" + schematic.unknownNames.size() + " kinds): §f" + sb);
			}
			if (origin == null) PlayerUtil.chat("Stand where it should go and type §f.build here");
			else if (!isToggled()) PlayerUtil.chat("Turn §fAutoBuilder§7 on to start building (origin "
					+ origin.getX() + " " + origin.getY() + " " + origin.getZ() + ")");
			scanning = false;
		} catch (Throwable t) {
			PlayerUtil.chat("§cCouldn't read that file: " + t.getMessage());
		}
	}

	// resumable scan state: results go into the "next" lists and are swapped in when a pass ends
	private static final int SCAN_BUDGET = 25000;
	private int sx, sy, sz;
	private boolean scanning;
	private int nRemaining, nMissing, nLowest;
	private double nBestD;
	private BlockPos nWalk;
	private final List<BlockPos> nGhosts = new ArrayList<BlockPos>(), nWrong = new ArrayList<BlockPos>();

	/** Recount what is missing and pick the walk target / ghost blocks, a slice per tick. */
	private void scanStep() {
		if (!scanning) {
			scanning = true;
			sx = schematic.minX;
			sy = schematic.minY;
			sz = schematic.minZ;
			nRemaining = nMissing = 0;
			nLowest = Integer.MAX_VALUE;
			nBestD = Double.MAX_VALUE;
			nWalk = null;
			nGhosts.clear();
			nWrong.clear();
		}
		for (int budget = SCAN_BUDGET; budget > 0; budget--) {
			visit(sx, sy, sz);
			if (++sx > schematic.maxX) {
				sx = schematic.minX;
				if (++sz > schematic.maxZ) {
					sz = schematic.minZ;
					if (++sy > schematic.maxY) { // pass complete
						scanning = false;
						remaining = nRemaining;
						missingItems = nMissing;
						walkTarget = nWalk;
						ghostList.clear();
						ghostList.addAll(nGhosts);
						wrongList.clear();
						wrongList.addAll(nWrong);
						if (remaining == 0 && isToggled()) {
							PlayerUtil.chat("\u00a7aSchematic complete!");
							setToggled(false);
						}
						return;
					}
				}
			}
		}
	}

	private void visit(int x, int y, int z) {
		IBlockState target = schematic.get(x, y, z);
		if (target == null) return;
		BlockPos p = origin.add(x, y, z);
		if (!mc.world.isBlockLoaded(p)) return;
		IBlockState cur = mc.world.getBlockState(p);
		if (LegacyBlocks.matches(cur, target)) return;
		nRemaining++;
		boolean wrong = !cur.getMaterial().isReplaceable();
		double d = mc.player.getDistanceSq(p);
		if (d < 24 * 24) {
			if (wrong && nWrong.size() < 300) nWrong.add(p);
			else if (!wrong && nGhosts.size() < 400) nGhosts.add(p);
		}
		if (wrong) return;
		if (!hasItemFor(target, p)) {
			nMissing++;
			return;
		}
		if (!placeFacing(p, target, CAN_EVER)) return; // nothing to place it against yet: not a walk target
		// walk toward the lowest unfinished layer, nearest first
		if (p.getY() < nLowest || (p.getY() == nLowest && d < nBestD)) {
			nLowest = p.getY();
			nBestD = d;
			nWalk = p;
		}
	}

	private IBlockState targetAt(BlockPos p) {
		return schematic.get(p.getX() - origin.getX(), p.getY() - origin.getY(), p.getZ() - origin.getZ());
	}

	// ---- placing with the right facing ----------------------------------------------

	/**
	 * Places the block so it ends up like the schematic: the server sets stairs, logs,
	 * slabs, torches... from where you look and which face you click, so this picks the
	 * face to click (and the height on it) and looks the right way while placing.
	 */
	private static final int CAN_EVER = 0, CAN_NOW = 1, PLACE = 2;

	/**
	 * mode CAN_EVER: is there a face it could go against (ignoring reach)? CAN_NOW: and in
	 * reach right now? PLACE: place it.
	 */
	private boolean placeFacing(BlockPos target, IBlockState want, int mode) {
		if (!BlockUtil.isReplaceable(target)) return false;
		if (mode != CAN_EVER && mc.player.getEntityBoundingBox().intersectsWith(new AxisAlignedBB(target))) return false;
		Block b = want.getBlock();
		EnumFacing facing = prop(want, "facing", EnumFacing.class);
		String axis = axisOf(want);
		String half = valueOf(want, "half");
		boolean top = "top".equals(half);

		// which neighbours we may click (direction from the target to the neighbour), best first
		java.util.List<EnumFacing> dirs = new java.util.ArrayList<EnumFacing>();
		boolean attached = b instanceof BlockTorch || b instanceof BlockLadder || b instanceof BlockWallSign
				|| b instanceof BlockBanner.BlockBannerHanging || b instanceof BlockTripWireHook || b instanceof BlockButton
				|| b instanceof BlockEndRod || b instanceof BlockShulkerBox || b instanceof BlockCocoa;
		if (attached && facing != null) {
			dirs.add(b instanceof BlockCocoa ? facing : facing.getOpposite()); // hangs on the block behind it
		} else if (b instanceof BlockLever) {
			String v = valueOf(want, "facing");
			dirs.add(v.startsWith("up") ? EnumFacing.DOWN : v.startsWith("down") ? EnumFacing.UP : EnumFacing.byName(v).getOpposite());
		} else if (b instanceof BlockHopper && facing != null) {
			dirs.add(facing == EnumFacing.DOWN ? EnumFacing.DOWN : facing);
		} else if (axis != null && !axis.equals("none")) {
			EnumFacing.Axis ax = EnumFacing.Axis.byName(axis);
			dirs.add(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, ax));
			dirs.add(EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.POSITIVE, ax));
		} else if (half != null && (b instanceof BlockSlab || b instanceof BlockStairs || b instanceof BlockTrapDoor)) {
			dirs.add(top ? EnumFacing.UP : EnumFacing.DOWN); // under the block above / on the block below
			for (EnumFacing f : EnumFacing.HORIZONTALS) dirs.add(f); // or a side, clicked high or low
		} else if (b instanceof BlockTrapDoor && facing != null) {
			dirs.add(facing.getOpposite());
		}
		// blocks whose shape depends on the clicked face wait for a usable neighbour instead of
		// being placed wrong; everything else can be placed against any neighbour
		boolean constrained = attached || b instanceof BlockLever || axis != null && !axis.equals("none")
				|| half != null && (b instanceof BlockSlab || b instanceof BlockStairs || b instanceof BlockTrapDoor);
		if (!constrained) {
			for (EnumFacing f : EnumFacing._VALUES) if (!dirs.contains(f)) dirs.add(f);
		}

		// which way to look
		float yaw = mc.player.rotationYaw;
		if (facing != null && facing.getAxis().isHorizontal() && !attached && !(b instanceof BlockHopper)) {
			EnumFacing look = facing;
			if (b instanceof BlockFurnace || b instanceof BlockChest || b instanceof BlockEnderChest || b instanceof BlockPumpkin
					|| b instanceof BlockRedstoneDiode || b instanceof BlockPistonBase || b instanceof BlockDispenser
					|| b instanceof BlockGlazedTerracotta || b instanceof BlockEndPortalFrame || b instanceof BlockTrapDoor) {
				look = facing.getOpposite(); // these face you when placed
			} else if (b instanceof BlockAnvil) {
				look = facing.rotateYCCW();
			}
			yaw = look.getHorizontalAngle();
		}

		for (EnumFacing dir : dirs) {
			BlockPos neighbor = target.offset(dir);
			IBlockState ns = mc.world.getBlockState(neighbor);
			if (ns.getMaterial().isReplaceable()) continue;
			// furnaces, chests, doors... would open instead: sneak, like a player does
			boolean sneak = BlockUtil.isInteractive(ns.getBlock());
			EnumFacing side = dir.getOpposite(); // the neighbour's face that touches the target
			double hy = side.getAxis().isHorizontal() ? (half == null ? 0.5 : top ? 0.8 : 0.2) : 0.5;
			Vec3d hit = new Vec3d(neighbor.getX() + 0.5 + side.getFrontOffsetX() * 0.5,
					side == EnumFacing.UP ? neighbor.getY() + 1.0 : side == EnumFacing.DOWN ? neighbor.getY() : target.getY() + hy,
					neighbor.getZ() + 0.5 + side.getFrontOffsetZ() * 0.5);
			if (mode == CAN_EVER) return true;
			if (BlockUtil.eyes().squareDistanceTo(hit) > 4.5 * 4.5) continue;
			if (mode == CAN_NOW) return true; // just checking that it can go in now
			float pitch = PlayerUtil.rotationsTo(hit)[1];
			if (facing != null && facing.getAxis().isVertical() && (b instanceof BlockPistonBase || b instanceof BlockDispenser
					|| b instanceof BlockObserver)) {
				boolean lookDown = b instanceof BlockObserver ? facing == EnumFacing.DOWN : facing == EnumFacing.UP;
				pitch = lookDown ? 90 : -90;
			}
			float realYaw = mc.player.rotationYaw, realPitch = mc.player.rotationPitch;
			if (rotate.getValBoolean()) PlayerUtil.sendRotation(yaw, pitch);
			mc.player.rotationYaw = yaw; // the client's own guess of the result uses this too
			mc.player.rotationPitch = pitch;
			boolean wasSneaking = mc.player.isSneaking();
			if (sneak && !wasSneaking) {
				mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketEntityAction(mc.player,
						net.minecraft.network.play.client.CPacketEntityAction.Action.START_SNEAKING));
			}
			mc.playerController.processRightClickBlock(mc.player, mc.world, neighbor, side, hit, EnumHand.MAIN_HAND);
			if (sneak && !wasSneaking) {
				mc.player.connection.sendPacket(new net.minecraft.network.play.client.CPacketEntityAction(mc.player,
						net.minecraft.network.play.client.CPacketEntityAction.Action.STOP_SNEAKING));
			}
			mc.player.rotationYaw = realYaw;
			mc.player.rotationPitch = realPitch;
			mc.player.swingArm(EnumHand.MAIN_HAND);
			return true;
		}
		return false;
	}

	@SuppressWarnings("unchecked")
	private static <T> T prop(IBlockState s, String name, Class<T> type) {
		for (net.minecraft.block.properties.IProperty<?> p : s.getPropertyNames()) {
			if (p.getName().equals(name)) {
				Object v = s.getValue(p);
				return type.isInstance(v) ? (T) v : null;
			}
		}
		return null;
	}

	private static String valueOf(IBlockState s, String name) {
		for (net.minecraft.block.properties.IProperty<?> p : s.getPropertyNames()) {
			if (p.getName().equals(name)) return String.valueOf(s.getValue(p)).toLowerCase();
		}
		return null;
	}

	/** x / y / z / none for logs, pillars, hay, quartz pillars; null otherwise. */
	private static String axisOf(IBlockState s) {
		String a = valueOf(s, "axis");
		if (a != null) return a;
		String v = valueOf(s, "variant");
		if (v != null && v.startsWith("lines_")) return v.substring(6);
		return null;
	}

	// ---- items ------------------------------------------------------------------

	private ItemStack itemFor(IBlockState state, BlockPos p) {
		return state.getBlock().getItem(mc.world, p, state);
	}

	private int findSlot(ItemStack want) {
		if (InvUtil.isEmpty(want)) return -1;
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!InvUtil.isEmpty(s) && ItemStack.areItemsEqual(s, want)) return i;
		}
		return -1;
	}

	private boolean hasItemFor(IBlockState state, BlockPos p) {
		return findSlot(itemFor(state, p)) != -1;
	}

	/** Puts the right block in hand; pulls it into the hotbar if needed. */
	private boolean selectItemFor(IBlockState state, BlockPos p) {
		int slot = findSlot(itemFor(state, p));
		if (slot == -1) return false;
		if (slot < 9) {
			mc.player.inventory.currentItem = slot;
			return true;
		}
		// swap from main inventory (container slot = inventory index) into the current hotbar slot
		InvUtil.click(slot, mc.player.inventory.currentItem, ClickType.SWAP);
		return true;
	}

	// ---- rendering --------------------------------------------------------------

	@Override
	public void onRender3D(float pt) {
		if (!ghosts.getValBoolean() || schematic == null || origin == null) return;
		RenderUtil.begin3D(1.2F, pt);
		String look = ghostStyle.getValString();
		int alpha = (int) (ghostOpacity.getValDouble() * 2.55) << 24;
		for (BlockPos p : ghostList) {
			int c = 0x4FA3FF;
			if (look.equals("Block colours")) {
				IBlockState t = schematic.get(p.getX() - origin.getX(), p.getY() - origin.getY(), p.getZ() - origin.getZ());
				if (t != null) {
					try {
						int mc2 = t.getMapColor(mc.world, p).colorValue;
						if (mc2 != 0) c = mc2;
					} catch (RuntimeException e) {
						// some blocks need a real world position; keep blue
					}
				}
			}
			RenderUtil.box(new AxisAlignedBB(p).expandXyz(look.equals("Outline") ? -0.08 : -0.02), alpha | c, !look.equals("Outline"));
		}
		for (BlockPos p : wrongList) RenderUtil.box(new AxisAlignedBB(p).expandXyz(0.002), 0xFFFF4040, true);
		RenderUtil.end3D();
	}

	@Override
	public void onDisable() {
		WalkUtil.stop();
	}

	@Override
	public String getInfo() {
		if (schematic == null) return "no file";
		if (origin == null) return "no origin";
		return remaining + " left" + (missingItems > 0 ? ", " + missingItems + " need items" : "");
	}
}
