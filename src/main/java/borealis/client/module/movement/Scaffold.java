package borealis.client.module.movement;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Render2D;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCake;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDragonEgg;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockSoulSand;
import net.minecraft.block.BlockTNT;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class Scaffold extends Module {

	public static Scaffold INSTANCE;

	private final Setting rotate = addCheck("Rotate", true);
	private final Setting swing = addCheck("Swing", true);
	private final Setting delay = addSlider("Delay ticks", 0, 0, 10, true);
	private final Setting expand = addSlider("Expand ahead", 0, 0, 4, true);
	private final Setting tower = addCheck("Tower (hold jump)", true);
	private final Setting keepY = addCheck("Keep Y (flat bridges)", false);
	private final Setting sneakOnly = addCheck("Only while sneaking", false);
	private final Setting fromInv = addCheck("Take blocks from inventory", true);
	private final Setting showCount = addCheck("Show block count", true);
	private final Setting edge = addMode("Edge safety", "When out of blocks", "Off", "When out of blocks", "Always");

	private int wait;
	private int blocks = -1; // good blocks you carry, counted each tick
	private double startY = Double.NaN;

	public Scaffold() {
		super("Scaffold", "Places blocks under your feet as you walk", Category.MOVEMENT);
		INSTANCE = this;
	}

	@Override
	public void onEnable() {
		startY = mc.player != null ? Math.floor(mc.player.posY) : Double.NaN;
	}

	@Override
	public void onDisable() {
		blocks = -1;
	}

	@Override
	public String getInfo() {
		String n = blocks >= 0 ? String.valueOf(blocks) : null;
		if (!keepY.getValBoolean()) return n;
		return n == null ? "Keep Y" : "Keep Y | " + n;
	}

	/** Entity.move: stop at edges like crouching does, while Edge safety says so. */
	public static boolean edgeStop(Entity e) {
		Scaffold s = INSTANCE;
		if (s == null || !s.isToggled() || e != mc.player) return false;
		String m = s.edge.getValString();
		if (m.equals("Always")) return true;
		return m.equals("When out of blocks") && s.blocks == 0;
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		blocks = countBlocks();
		if (mc.currentScreen != null) return;
		if (sneakOnly.getValBoolean() && !mc.player.isSneaking()) return;
		if (wait > 0) {
			wait--;
			return;
		}
		if (findBlockSlot() == -1) {
			if (fromInv.getValBoolean()) pullFromInventory();
			return;
		}
		if (Double.isNaN(startY) || (!keepY.getValBoolean() && mc.player.onGround)) startY = Math.floor(mc.player.posY);
		double y = keepY.getValBoolean() && !(tower.getValBoolean() && mc.player.movementInput.jump) ? startY - 1.0D : mc.player.posY - 1.0D;
		BlockPos below = new BlockPos(mc.player.posX, y, mc.player.posZ);
		// expand: the next blocks in the direction you're walking
		int n = (int) expand.getValDouble();
		if (n > 0 && PlayerUtil.isMoving()) {
			double dx = mc.player.motionX, dz = mc.player.motionZ, len = Math.sqrt(dx * dx + dz * dz);
			if (len > 0.01) {
				for (int i = n; i >= 1; i--) {
					BlockPos p = new BlockPos(mc.player.posX + dx / len * i, y, mc.player.posZ + dz / len * i);
					if (isReplaceable(p) && place(p)) return;
				}
			}
		}
		if (!isReplaceable(below)) return;
		if (place(below) && tower.getValBoolean() && mc.player.movementInput.jump && !PlayerUtil.isMoving()) {
			mc.player.motionY = 0.42D; // straight up, a block per jump
			startY = Math.floor(mc.player.posY + 1);
		}
	}

	@Override
	public void onRender2D() {
		if (!showCount.getValBoolean() || blocks < 0 || mc.currentScreen != null || !PlayerUtil.inGame()) return;
		ScaledResolution sr = new ScaledResolution(mc);
		String s = blocks == 1 ? "1 block" : blocks + " blocks";
		int c = blocks < 16 ? 0xFFFF5050 : blocks < 32 ? 0xFFFFD54C : 0xFFFFFFFF;
		Render2D.textScaled(s, sr.getScaledWidth() / 2.0F - Render2D.widthF(s) * 0.35F, sr.getScaledHeight() / 2.0F + 16, 0.7F, c);
	}

	/** Places a block at {@code below} against a solid neighbour that won't open or toggle. */
	private boolean place(BlockPos below) {
		int slot = findBlockSlot();
		if (slot == -1) return false;

		for (EnumFacing face : EnumFacing._VALUES) {
			BlockPos neighbor = below.offset(face);
			if (isReplaceable(neighbor)) continue;
			if (!mc.player.isSneaking() && usable(mc.world.getBlockState(neighbor).getBlock())) continue;

			EnumFacing side = face.getOpposite();
			Vec3d hit = new Vec3d(neighbor.getX() + 0.5D + side.getFrontOffsetX() * 0.5D,
					neighbor.getY() + 0.5D + side.getFrontOffsetY() * 0.5D,
					neighbor.getZ() + 0.5D + side.getFrontOffsetZ() * 0.5D);

			int prev = mc.player.inventory.currentItem;
			mc.player.inventory.currentItem = slot;
			if (rotate.getValBoolean()) {
				float[] rot = PlayerUtil.rotationsTo(hit);
				PlayerUtil.sendRotation(rot[0], rot[1]);
			}
			mc.playerController.processRightClickBlock(mc.player, mc.world, neighbor, side, hit, EnumHand.MAIN_HAND);
			if (swing.getValBoolean()) mc.player.swingArm(EnumHand.MAIN_HAND);
			mc.player.inventory.currentItem = prev;
			wait = (int) delay.getValDouble();
			return true;
		}
		return false;
	}

	/** Blocks that do something when right-clicked: clicking them would open or toggle them instead of placing. */
	private static boolean usable(Block b) {
		return b instanceof ITileEntityProvider || b instanceof BlockWorkbench || b instanceof BlockDoor || b instanceof BlockTrapDoor
				|| b instanceof BlockFenceGate || b instanceof BlockButton || b instanceof BlockLever || b instanceof BlockAnvil
				|| b instanceof BlockCake || b instanceof BlockRedstoneDiode || b instanceof BlockDragonEgg;
	}

	/** Solid full blocks only: no torches, flowers or slabs, nothing that falls, opens or blows up. */
	private static boolean good(ItemStack s) {
		if (InvUtil.isEmpty(s) || !(s.getItem() instanceof ItemBlock)) return false;
		Block b = ((ItemBlock) s.getItem()).getBlock();
		if (b instanceof BlockFalling || b instanceof ITileEntityProvider || b instanceof BlockTNT || b instanceof BlockSoulSand) return false;
		if (b instanceof BlockWorkbench) return false;
		try {
			return b.getStateFromMeta(s.getMetadata()).isFullCube();
		} catch (RuntimeException e) {
			return false;
		}
	}

	private boolean isReplaceable(BlockPos pos) {
		return mc.world.getBlockState(pos).getMaterial().isReplaceable();
	}

	/** The held stack if it's a good block, else the biggest good stack in the hotbar, or -1. */
	private int findBlockSlot() {
		int cur = mc.player.inventory.currentItem;
		if (good(mc.player.inventory.getStackInSlot(cur))) return cur;
		int best = -1, most = 0;
		for (int i = 0; i < 9; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (good(s) && s.func_190916_E() > most) {
				most = s.func_190916_E();
				best = i;
			}
		}
		return best;
	}

	/** Good blocks in your hotbar, plus the rest of your inventory when Scaffold may take from it. */
	private int countBlocks() {
		int n = 0, end = fromInv.getValBoolean() ? 36 : 9;
		for (int i = 0; i < end; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (good(s)) n += s.func_190916_E();
		}
		return n;
	}

	/** Out of blocks in the hotbar: move the biggest good stack in, into an empty slot if there is one. */
	private void pullFromInventory() {
		if (!InvUtil.isEmpty(mc.player.inventory.getItemStack()) || mc.player.isHandActive()) return;
		int from = -1, most = 0;
		for (int slot = 9; slot <= 35; slot++) {
			ItemStack s = InvUtil.containerStack(slot);
			if (good(s) && s.func_190916_E() > most) {
				most = s.func_190916_E();
				from = slot;
			}
		}
		if (from < 0) return;
		int to = mc.player.inventory.currentItem;
		for (int i = 0; i < 9; i++) {
			if (InvUtil.isEmpty(mc.player.inventory.getStackInSlot(i))) {
				to = i;
				break;
			}
		}
		InvUtil.click(from, to, ClickType.SWAP);
		wait = Math.max(1, (int) delay.getValDouble());
	}
}
