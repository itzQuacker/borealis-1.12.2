package borealis.client.module.combat;

import java.util.Random;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.BlockUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RotationManager;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Crystal aura: breaks end crystals near your target and places new ones on
 * obsidian/bedrock right next to them. Rotations are silent and the delays
 * are randomised a little so it looks like fast clicking rather than a bot.
 */
public class AutoCrystal extends Module {

	private final Setting targetRange = addSlider("Target range", 9, 4, 14, true);
	private final Setting placeRange = addSlider("Place range", 4.5, 2, 5.5, false);
	private final Setting breakRange = addSlider("Break range", 4.5, 2, 5.5, false);
	private final Setting placeDelay = addSlider("Place delay ms", 150, 0, 600, true);
	private final Setting breakDelay = addSlider("Break delay ms", 120, 0, 600, true);
	private final Setting autoSwitch = addCheck("Auto switch", true);
	private final Setting safety = addCheck("Self safety", true);

	private final Random rng = new Random();
	private long nextPlace, nextBreak;
	private EntityPlayer target;

	public AutoCrystal() {
		super("AutoCrystal", "Places and breaks end crystals on nearby players", Category.COMBAT);
	}

	private long jitter(double ms) {
		return (long) (ms * (0.8 + rng.nextDouble() * 0.4));
	}

	@Override
	public void onUpdate() {
		target = null;
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		target = findTarget();
		if (target == null) return;
		long now = System.currentTimeMillis();
		if (now >= nextBreak && breakCrystal()) {
			nextBreak = now + jitter(breakDelay.getValDouble());
			return;
		}
		if (now >= nextPlace && placeCrystal()) nextPlace = now + jitter(placeDelay.getValDouble());
	}

	private EntityPlayer findTarget() {
		EntityPlayer best = null;
		double bestD = targetRange.getValDouble();
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player || !p.isEntityAlive() || Borealis.instance.friends.isFriend(p.getName())) continue;
			double d = mc.player.getDistanceToEntity(p);
			if (d < bestD) {
				bestD = d;
				best = p;
			}
		}
		return best;
	}

	private boolean breakCrystal() {
		EntityEnderCrystal best = null;
		double bestD = Double.MAX_VALUE;
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityEnderCrystal) || !e.isEntityAlive()) continue;
			if (mc.player.getDistanceToEntity(e) > breakRange.getValDouble()) continue;
			double dt = target.getDistanceToEntity(e);
			if (dt > 6) continue;
			if (safety.getValBoolean() && mc.player.getDistanceToEntity(e) < 2.5 && mc.player.getHealth() < 10) continue;
			if (dt < bestD) {
				bestD = dt;
				best = (EntityEnderCrystal) e;
			}
		}
		if (best == null) return false;
		float[] rot = PlayerUtil.rotationsTo(best);
		RotationManager.set(rot[0], rot[1], 20);
		mc.playerController.attackEntity(mc.player, best);
		mc.player.swingArm(EnumHand.MAIN_HAND);
		return true;
	}

	private boolean placeCrystal() {
		EnumHand hand;
		if (!InvUtil.isEmpty(mc.player.getHeldItemOffhand()) && mc.player.getHeldItemOffhand().getItem() == Items.END_CRYSTAL) {
			hand = EnumHand.OFF_HAND;
		} else {
			int slot = InvUtil.findHotbar(Items.END_CRYSTAL);
			if (slot == -1 || (!autoSwitch.getValBoolean() && slot != mc.player.inventory.currentItem)) return false;
			mc.player.inventory.currentItem = slot;
			hand = EnumHand.MAIN_HAND;
		}

		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		BlockPos me = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
		int r = (int) Math.ceil(placeRange.getValDouble());
		for (BlockPos p : BlockPos.getAllInBox(me.add(-r, -r, -r), me.add(r, r, r))) {
			Block b = mc.world.getBlockState(p).getBlock();
			if (b != Blocks.OBSIDIAN && b != Blocks.BEDROCK) continue;
			BlockPos up = p.up();
			if (!mc.world.isAirBlock(up) || !mc.world.isAirBlock(up.up())) continue;
			if (!BlockUtil.inReach(p)) continue;
			AxisAlignedBB space = new AxisAlignedBB(up).addCoord(0, 1, 0);
			if (!mc.world.getEntitiesWithinAABBExcludingEntity(null, space).isEmpty()) continue;
			Vec3d c = new Vec3d(up.getX() + 0.5, up.getY(), up.getZ() + 0.5);
			double dt = Math.sqrt(target.getDistanceSq(c.xCoord, c.yCoord, c.zCoord));
			double ds = Math.sqrt(mc.player.getDistanceSq(c.xCoord, c.yCoord, c.zCoord));
			if (dt > 3.5) continue;
			if (safety.getValBoolean() && ds < dt + 0.5 && mc.player.getHealth() < 12) continue;
			double score = dt - ds * 0.15;
			if (score < bestScore) {
				bestScore = score;
				best = p;
			}
		}
		if (best == null) return false;
		Vec3d hit = new Vec3d(best.getX() + 0.5, best.getY() + 1.0, best.getZ() + 0.5);
		float[] rot = PlayerUtil.rotationsTo(hit);
		RotationManager.set(rot[0], rot[1], 20);
		mc.playerController.processRightClickBlock(mc.player, mc.world, best, EnumFacing.UP, hit, hand);
		mc.player.swingArm(hand);
		return true;
	}

	@Override
	public String getInfo() {
		return target != null ? target.getName() : null;
	}
}
