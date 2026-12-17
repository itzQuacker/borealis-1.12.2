package borealis.client.module.misc;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.PlatformAudio;

/**
 * Keeps memory in check on long sessions. The browser does the garbage
 * collecting, so this module frees what the game holds on to: decoded
 * sounds from the last world when you switch worlds, and every few minutes
 * the ones that haven't played in a while. It also shows real memory use
 * (Chrome / ChromeOS report it; F3 shows it too) and warns you before the
 * tab runs out.
 */
public class MemoryFix extends Module {

	private final Setting worldChange = addCheck("Clean up on world change", true);
	private final Setting periodic = addCheck("Free unused sounds", true);
	private final Setting warn = addCheck("Warn when memory is low", true);

	private long lastClean, lastWarn;

	public MemoryFix() {
		super("MemoryFix", "Frees unused memory on long sessions and shows real memory use", Category.MISC);
		setToggled(true);
	}

	/** Used memory in MB, or -1 when the browser doesn't say. */
	private static long usedMB() {
		long total = EagRuntime.totalMemory(), free = EagRuntime.freeMemory(), max = EagRuntime.maxMemory();
		if (total == 1073741824L && free == 1073741824L && max == 1073741824L) return -1; // placeholder values
		return (total - free) >> 20;
	}

	@Override
	public String getInfo() {
		long used = usedMB();
		return used < 0 ? "" : used + " MB";
	}

	@Override
	public void onWorldChange() {
		if (!isToggled() || !worldChange.getValBoolean()) return;
		// sounds only the old world used (its music, mob and block sounds)
		PlatformAudio.freeUnusedAudio(15000L);
		lastClean = System.currentTimeMillis();
	}

	@Override
	public void onUpdate() {
		long now = System.currentTimeMillis();
		if (periodic.getValBoolean() && now - lastClean > 180000L) { // every 3 minutes
			lastClean = now;
			PlatformAudio.freeUnusedAudio(120000L);
		}
		if (warn.getValBoolean() && now - lastWarn > 300000L) {
			long used = usedMB(), max = EagRuntime.maxMemory() >> 20;
			if (used > 0 && max > 0 && used > max * 85 / 100) {
				lastWarn = now;
				PlayerUtil.chat("§eMemory is almost full (" + used + " / " + max
						+ " MB). Lower your render distance or reload the tab to avoid a crash.");
			}
		}
	}
}
