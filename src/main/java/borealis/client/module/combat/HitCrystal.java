package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

/**
 * Legit crystal macro driven by your crosshair: holding right-click on
 * obsidian/bedrock places a crystal (switching to it if needed), and any
 * crystal under your crosshair is hit straight away.
 */
public class HitCrystal extends Module {

	private final Setting placeDelay = addSlider("Place delay ms", 80, 0, 400, true);
	private final Setting breakDelay = addSlider("Hit delay ms", 50, 0, 400, true);
	private final Setting autoSwitch = addCheck("Switch to crystal", true);
	private final Setting hit = addCheck("Hit crystals", true);
	private final Setting place = addCheck("Place crystals", true);
	private final Setting holdOnly = addCheck("Only while holding right-click", true);
	private final Setting switchBack = addCheck("Switch back after placing", false);
	private final Setting weaponOnly = addCheck("Hit only holding sword / crystal", false);

	private long nextPlace, nextBreak;

	public HitCrystal() {
		super("HitCrystal", "Right-click obsidian to place, auto-hits crystals you aim at", Category.COMBAT);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null) return;
		RayTraceResult hit = mc.objectMouseOver;
		if (hit == null) return;
		long now = System.currentTimeMillis();

		if (hit.typeOfHit == RayTraceResult.Type.ENTITY && hit.entityHit instanceof EntityEnderCrystal) {
			if (!this.hit.getValBoolean()) return;
			net.minecraft.item.ItemStack h = mc.player.getHeldItemMainhand();
			if (weaponOnly.getValBoolean() && (InvUtil.isEmpty(h)
					|| !(h.getItem() instanceof net.minecraft.item.ItemSword || h.getItem() == Items.END_CRYSTAL))) return;
			if (now >= nextBreak) {
				mc.playerController.attackEntity(mc.player, hit.entityHit);
				mc.player.swingArm(EnumHand.MAIN_HAND);
				nextBreak = now + (long) breakDelay.getValDouble();
			}
			return;
		}
		if (!place.getValBoolean() || hit.typeOfHit != RayTraceResult.Type.BLOCK || now < nextPlace) return;
		if (holdOnly.getValBoolean() && !mc.gameSettings.keyBindUseItem.isKeyDown()) return;
		BlockPos p = hit.getBlockPos();
		Block b = mc.world.getBlockState(p).getBlock();
		if ((b != Blocks.OBSIDIAN && b != Blocks.BEDROCK) || !mc.world.isAirBlock(p.up())) return;

		int prev = mc.player.inventory.currentItem;
		if (InvUtil.isEmpty(mc.player.getHeldItemMainhand()) || mc.player.getHeldItemMainhand().getItem() != Items.END_CRYSTAL) {
			int slot = InvUtil.findHotbar(Items.END_CRYSTAL);
			if (slot == -1 || !autoSwitch.getValBoolean()) return;
			mc.player.inventory.currentItem = slot;
		}
		mc.playerController.processRightClickBlock(mc.player, mc.world, p, hit.sideHit, hit.hitVec, EnumHand.MAIN_HAND);
		mc.player.swingArm(EnumHand.MAIN_HAND);
		if (switchBack.getValBoolean()) mc.player.inventory.currentItem = prev;
		nextPlace = now + (long) placeDelay.getValDouble();
	}
}
