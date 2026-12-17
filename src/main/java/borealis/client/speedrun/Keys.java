package borealis.client.speedrun;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;

/** The movement keys the bot holds down, so they can all be let go at once. */
final class Keys {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private final Set<KeyBinding> held = new HashSet<KeyBinding>();

	private void set(KeyBinding k, boolean down) {
		// letting go never cancels a key you're holding yourself
		int code = k.getKeyCode();
		KeyBinding.setKeyBindState(code, down || (code > 0 && net.lax1dude.eaglercraft.Keyboard.isKeyDown(code)));
		if (down) held.add(k);
		else held.remove(k);
	}

	void forward(boolean d) {
		set(mc.gameSettings.keyBindForward, d);
	}

	void back(boolean d) {
		set(mc.gameSettings.keyBindBack, d);
	}

	void left(boolean d) {
		set(mc.gameSettings.keyBindLeft, d);
	}

	void right(boolean d) {
		set(mc.gameSettings.keyBindRight, d);
	}

	void jump(boolean d) {
		set(mc.gameSettings.keyBindJump, d);
	}

	void sneak(boolean d) {
		set(mc.gameSettings.keyBindSneak, d);
	}

	void sprint(boolean d) {
		set(mc.gameSettings.keyBindSprint, d);
		if (!d && mc.player != null && mc.player.isSprinting() && !mc.gameSettings.keyBindForward.isKeyDown()) mc.player.setSprinting(false);
	}

	void use(boolean d) {
		set(mc.gameSettings.keyBindUseItem, d);
	}

	/** Lets go of everything except a held use key (eating) when keepUse. */
	void release() {
		for (KeyBinding k : held.toArray(new KeyBinding[0])) {
			if (k == mc.gameSettings.keyBindUseItem) continue;
			set(k, false);
		}
	}

	void releaseAll() {
		for (KeyBinding k : held.toArray(new KeyBinding[0])) set(k, false);
		held.clear();
	}
}
