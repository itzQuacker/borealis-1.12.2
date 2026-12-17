package borealis.client.module.misc;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.ui.Notifications;
import net.lax1dude.eaglercraft.internal.PlatformApplication;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/**
 * Screenshots (F2) go into a gallery kept in the browser instead of filling
 * your downloads folder. Open it from the home screen, with the gallery key or
 * .gallery: view them big, download them, or send them to a friend.
 */
public class Screenshots extends Module {

	public static Screenshots INSTANCE;

	private final Setting gallery = addCheck("Save to gallery", true);
	private final Setting download = addCheck("Also download the file", false);
	private final Setting openKey = addBind("Gallery key", 0);
	private final Setting open = addCheck("Open gallery", false);
	private boolean keyWasDown;

	public Screenshots() {
		super("Screenshots", "Screenshot gallery: F2 saves, view and send them to friends", Category.MISC);
		INSTANCE = this;
		this.visible = false;
		setToggled(true);
	}

	/** Called for the screenshot key instead of the plain save. */
	public static ITextComponent take() {
		Screenshots s = INSTANCE;
		if (s == null || !s.isToggled() || !s.gallery.getValBoolean()) return ScreenShotHelper.saveScreenshot();
		PlatformApplication.bcCaptureScreenshot();
		if (s.download.getValBoolean()) ScreenShotHelper.saveScreenshot();
		Notifications.push("Screenshot", "Saved to the gallery", true);
		return new TextComponentString("§bScreenshot saved to the gallery §7(.gallery or the home screen to view)");
	}

	public static void openGallery() {
		Borealis.instance.pendingScreen = new borealis.client.ui.GuiScreenshots(mc.currentScreen);
	}

	@Override
	public void onTickAlways() {
		if (open.getValBoolean()) { // button in the ClickGUI
			open.setValBoolean(false);
			mc.displayGuiScreen(null);
			openGallery();
		}
		int k = openKey.getKey();
		boolean down = k != 0 && mc.currentScreen == null && borealis.client.settings.Setting.isDown(k);
		if (down && !keyWasDown) openGallery();
		keyWasDown = down;
	}
}
