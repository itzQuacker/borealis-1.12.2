package borealis.client.module.render;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * The big totem that fills your screen when you pop one: smaller or gone.
 * Also counts how many totems each player pops, in chat.
 */
public class TotemAnimation extends Module {

	public static TotemAnimation INSTANCE;

	private final Setting mode = addMode("Pop animation", "Smaller", "Normal", "Smaller", "Hidden");
	private final Setting size = addSlider("Size when smaller", 0.5, 0.1, 1.0, false);
	private final Setting counter = addCheck("Count pops in chat", true);
	private final Setting mine = addCheck("Count your own pops", true);

	private final HashMap<String, Integer> pops = new HashMap<String, Integer>();

	public TotemAnimation() {
		super("TotemAnimation", "Smaller totem pop animation and a pop counter", Category.RENDER);
		INSTANCE = this;
	}

	private static boolean on() {
		return INSTANCE != null && INSTANCE.isToggled();
	}

	public static boolean hide() {
		return on() && INSTANCE.mode.getValString().equals("Hidden");
	}

	public static float scale() {
		return on() && INSTANCE.mode.getValString().equals("Smaller") ? (float) INSTANCE.size.getValDouble() : 1.0F;
	}

	/** NetHandlerPlayClient: an entity just used a totem. */
	public static void onPop(Entity e) {
		if (!on() || !INSTANCE.counter.getValBoolean() || !(e instanceof EntityPlayer)) return;
		if (e == mc.player && !INSTANCE.mine.getValBoolean()) return;
		String name = e.getName();
		Integer n = INSTANCE.pops.get(name);
		n = n == null ? 1 : n + 1;
		INSTANCE.pops.put(name, n);
		PlayerUtil.chat("§e" + (e == mc.player ? "You" : name) + " §7popped §f" + n + " §7totem" + (n == 1 ? "" : "s"));
	}

	@Override
	public void onUpdate() {
		if (mc.world == null || pops.isEmpty()) return;
		Iterator<Map.Entry<String, Integer>> it = pops.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<String, Integer> en = it.next();
			EntityPlayer p = mc.world.getPlayerEntityByName(en.getKey());
			if (p != null && (p.isDead || p.getHealth() <= 0)) {
				PlayerUtil.chat("§c" + (p == mc.player ? "You" : en.getKey()) + " §7died after popping §f" + en.getValue()
						+ " §7totem" + (en.getValue() == 1 ? "" : "s"));
				it.remove();
			}
		}
	}

	@Override
	public void onWorldChange() {
		pops.clear();
	}
}
