package borealis.client.module.player;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumHand;

/** Press a key to throw an ender pearl (or another throwable) from your hotbar without switching to it yourself. */
public class KeyPearl extends Module {

	private final Setting key = addBind("Pearl key", -3); // middle mouse button
	private final Setting what = addMode("Throw", "Ender pearl", "Ender pearl", "Splash potion", "XP bottle", "Snowball");
	private final Setting back = addCheck("Switch back", true);

	private boolean wasDown;

	public KeyPearl() {
		super("KeyPearl", "Throws a pearl on a key press", Category.PLAYER);
	}

	private Item item() {
		switch (what.getValString()) {
		case "Splash potion": return Items.SPLASH_POTION;
		case "XP bottle": return Items.EXPERIENCE_BOTTLE;
		case "Snowball": return Items.SNOWBALL;
		default: return Items.ENDER_PEARL;
		}
	}

	@Override
	public void onUpdate() {
		boolean down = Setting.isDown(key.getKey());
		boolean pressed = down && !wasDown;
		wasDown = down;
		if (!pressed || !PlayerUtil.inGame() || mc.currentScreen != null) return;
		// middle-clicking a player is for MiddleClickFriend
		if (mc.objectMouseOver != null && mc.objectMouseOver.entityHit instanceof EntityPlayer && key.getKey() == -3
				&& MiddleClickFriend.INSTANCE != null && MiddleClickFriend.INSTANCE.isToggled()) return;
		Item it = item();
		if (mc.player.getCooldownTracker().hasCooldown(it)) return;
		if (mc.player.getHeldItemOffhand().getItem() == it) {
			mc.playerController.processRightClick(mc.player, mc.world, EnumHand.OFF_HAND);
			return;
		}
		int slot = InvUtil.findHotbar(it);
		if (slot < 0) return;
		int old = mc.player.inventory.currentItem;
		mc.player.inventory.currentItem = slot;
		mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
		if (back.getValBoolean()) mc.player.inventory.currentItem = old;
	}
}
