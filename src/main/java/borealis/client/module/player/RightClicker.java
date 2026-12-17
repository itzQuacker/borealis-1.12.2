package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;

/** Hold right click and it clicks for you (placing blocks, throwing, using) at the CPS you set. */
public class RightClicker extends Module {

	private final Setting cps = addSlider("CPS", 12, 1, 20, true);
	private final Setting what = addMode("Works with", "Everything", "Everything", "Blocks only", "Not blocks");

	private long next;

	public RightClicker() {
		super("RightClicker", "Right-clicks for you while you hold right click", Category.PLAYER);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame() || mc.currentScreen != null || !Setting.isDown(-2) || mc.player.isHandActive()) return;
		boolean block = mc.player.getHeldItemMainhand().getItem() instanceof ItemBlock;
		if (what.getValString().equals("Blocks only") && !block) return;
		if (what.getValString().equals("Not blocks") && block) return;
		long now = System.currentTimeMillis();
		if (now < next) return;
		next = now + (long) (1000.0 / Math.max(1, cps.getValDouble() + (Math.random() - 0.5) * 2));
		mc.rightClickDelayTimer = 0;
		KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode());
	}

	@Override
	public String getInfo() {
		return String.valueOf((int) cps.getValDouble());
	}
}
