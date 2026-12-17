package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.UiSound;
import net.minecraft.client.Minecraft;

/**
 * Creamy Keys: a soft mechanical keyboard sound for every key you press while typing (chat,
 * signs, text boxes, the menus), or everywhere if you like. The spacebar has its own deeper
 * thock. Only you hear it.
 */
public class CreamyKeys extends Module {

	public static CreamyKeys INSTANCE;

	private final Setting style = addMode("Switch", "Creamy", "Creamy", "Thocky", "Clacky");
	private final Setting volume = addSlider("Volume", 70, 5, 100, true);
	private final Setting where = addMode("Where", "Typing", "Typing", "Everywhere");
	private final Setting repeat = addCheck("Held keys repeat", false);

	private long last;

	public CreamyKeys() {
		super("CreamyKeys", "Creamy mechanical keyboard sounds when you type (only you hear them)", Category.MISC);
		INSTANCE = this;
	}

	/** Every key press (in game and in menus). */
	public static void onKey(int key, boolean down, boolean isRepeat) {
		CreamyKeys k = INSTANCE;
		if (k == null || !k.isToggled() || !down || key == 0) return;
		if (isRepeat && !k.repeat.getValBoolean()) return;
		if (k.where.getValString().equals("Typing") && Minecraft.getMinecraft().currentScreen == null) return;
		long now = System.currentTimeMillis();
		if (now - k.last < 18) return; // two keys in the same instant sound like one
		k.last = now;
		String s = k.style.getValString();
		float base = s.equals("Thocky") ? 0.82F : s.equals("Clacky") ? 1.3F : 1.0F;
		float pitch = base * (0.94F + (float) Math.random() * 0.12F); // no two presses quite the same
		float vol = (float) k.volume.getValDouble() / 100.0F * 2.0F;
		boolean space = key == 57, enter = key == 28 || key == 156, back = key == 14;
		UiSound.play(space || enter ? UiSound.KEY_SPACE : UiSound.KEY, space ? base * 0.97F : enter ? base * 1.08F : back ? pitch * 0.92F : pitch, vol);
	}
}
