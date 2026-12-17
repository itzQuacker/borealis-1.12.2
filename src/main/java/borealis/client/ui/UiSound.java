package borealis.client.ui;

import borealis.client.module.render.ClickGUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MusicTicker;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

/** Menu sound packs: the click sound for buttons and the music on the home screen (Client settings). */
public final class UiSound {

	private UiSound() {
	}

	private static double lastClick;

	// Borealis sounds (assets/minecraft/sounds/borealis)
	public static final SoundEvent BOREALIS_CLICK = new SoundEvent(new ResourceLocation("borealis.click"));
	public static final SoundEvent TOGGLE_ON = new SoundEvent(new ResourceLocation("borealis.toggle_on"));
	public static final SoundEvent TOGGLE_OFF = new SoundEvent(new ResourceLocation("borealis.toggle_off"));
	public static final SoundEvent OPEN = new SoundEvent(new ResourceLocation("borealis.open"));
	public static final SoundEvent CHIME = new SoundEvent(new ResourceLocation("borealis.chime"));
	public static final SoundEvent KEY = new SoundEvent(new ResourceLocation("borealis.key"));
	public static final SoundEvent KEY_SPACE = new SoundEvent(new ResourceLocation("borealis.key_space"));

	private static float uiVolume() {
		return (float) net.minecraft.client.gui.BPOptions.get(net.minecraft.client.gui.BPOptions.UI_VOLUME).get() * 0.25F;
	}

	private static boolean borealisPack() {
		ClickGUI g = ClickGUI.INSTANCE;
		return g == null || g.clickSound.getValString().equals("Borealis");
	}

	/** Plays one of the Borealis sounds at the UI volume (times vol). */
	public static void play(SoundEvent e, float pitch, float vol) {
		float ui = uiVolume() * vol;
		if (ui <= 0.0F) return;
		Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.func_194007_a(e, pitch, Math.min(1.0F, ui)));
	}

	/** A module switched on or off from a menu: a little rising or falling blip (Borealis click sounds). */
	public static void toggled(boolean on) {
		if (!borealisPack() || Minecraft.getMinecraft().currentScreen == null) return;
		lastClick = borealis.client.util.Clock.ms(); // instead of the click, not as well
		play(on ? TOGGLE_ON : TOGGLE_OFF, 1.0F, 1.4F);
	}

	/** The mods menu or a panel opening: a soft whoosh (Borealis click sounds). */
	public static void opened() {
		if (borealisPack()) play(OPEN, 1.0F, 1.1F);
	}

	/** A message or friend alert (Borealis click sounds), instead of the note block. Returns false to use the old one. */
	public static boolean chime() {
		if (!borealisPack()) return false;
		play(CHIME, 1.0F, 2.2F);
		return true;
	}

	/** Plays the chosen button click (every menu button goes through here). */
	public static void click(SoundHandler sh) {
		ClickGUI g = ClickGUI.INSTANCE;
		String m = g == null ? "Default" : g.clickSound.getValString();
		if (m.equals("Off")) return;
		float ui = (float) net.minecraft.client.gui.BPOptions.get(net.minecraft.client.gui.BPOptions.UI_VOLUME).get() * 0.25F; // 1.21.11 UI volume
		if (ui <= 0.0F) return;
		// one sound per click, even when both the screen and a button on it ask for one
		double now = borealis.client.util.Clock.ms();
		if (now - lastClick < 60 && now >= lastClick) return;
		lastClick = now;
		if (m.equals("Borealis")) sh.playSound(PositionedSoundRecord.func_194007_a(BOREALIS_CLICK, 0.95F + (float) Math.random() * 0.1F, ui * 1.6F));
		else if (m.equals("Soft")) sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.BLOCK_WOOD_BUTTON_CLICK_ON, 1.4F, ui));
		else if (m.equals("Pop")) sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.ENTITY_ITEM_PICKUP, 1.5F, ui));
		else if (m.equals("Pling")) sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.BLOCK_NOTE_PLING, 1.6F, ui));
		else if (m.equals("Ding")) sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.3F, ui));
		else if (m.equals("Bubble")) sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.BLOCK_LAVA_POP, 1.4F, ui));
		else sh.playSound(PositionedSoundRecord.func_194007_a(SoundEvents.UI_BUTTON_CLICK, 1.0F, ui));
	}

	public static void click() {
		click(Minecraft.getMinecraft().getSoundHandler());
	}

	/** True for the client's own screens (menu, friends, gallery...), where every click makes a sound. */
	public static boolean clientScreen(net.minecraft.client.gui.GuiScreen s) {
		return s instanceof borealis.client.Clickgui.ClickGui
				|| s instanceof borealis.client.Clickgui.WindowClickGui
				|| s instanceof borealis.client.Clickgui.marlow.MarlowClickGui
				|| s instanceof GuiFriends || s instanceof GuiProfiles || s instanceof GuiQuickSearch || s instanceof GuiScreenshots
				|| s instanceof GuiChangelog || s instanceof GuiKeybinds || s instanceof GuiWaypoints || s instanceof GuiHudEditor;
	}

	/** GuiScreen calls this for every mouse press: a click anywhere in a client screen is heard. */
	public static void screenClick(net.minecraft.client.gui.GuiScreen s, int button) {
		ClickGUI g = ClickGUI.INSTANCE;
		if (g != null && !g.clickEverywhere.getValBoolean()) return;
		if (button > 1 || !clientScreen(s)) return;
		click();
	}

	/** Music type for the menus, or null to use the normal one. */
	public static MusicTicker.MusicType menuMusic(Minecraft mc) {
		if (mc.player != null) return null;
		ClickGUI g = ClickGUI.INSTANCE;
		String m = g == null ? "Default" : g.menuMusic.getValString();
		if (m.equals("Calm")) return MusicTicker.MusicType.GAME;
		if (m.equals("Creative")) return MusicTicker.MusicType.CREATIVE;
		if (m.equals("Nether")) return MusicTicker.MusicType.NETHER;
		if (m.equals("The End")) return MusicTicker.MusicType.END;
		if (m.equals("Credits")) return MusicTicker.MusicType.CREDITS;
		return null;
	}

	/** True when music is switched off in the menus. */
	public static boolean musicOff(Minecraft mc) {
		ClickGUI g = ClickGUI.INSTANCE;
		return mc.player == null && g != null && g.menuMusic.getValString().equals("Off");
	}
}
