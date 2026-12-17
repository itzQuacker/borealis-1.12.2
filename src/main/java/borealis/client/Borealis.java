package borealis.client;

import borealis.client.Clickgui.ClickGui;
import borealis.client.module.Module;
import borealis.client.module.ModuleManager;
import borealis.client.settings.SettingsManager;
import borealis.client.util.CommandManager;
import borealis.client.util.ConfigManager;
import borealis.client.util.FriendManager;
import borealis.client.util.WaypointManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

public class Borealis {

	public static Borealis instance;

	public static final String NAME = "Borealis";
	public static final String VERSION = "v1.42.4";

	public static final int CLICKGUI_KEY = 54; // Right Shift (default; change it in the keybind list)
	public static final int WAYPOINT_KEY = 48; // B (default)
	public static final int SEARCH_KEY = 36; // J (default): quick module search

	/** Client keys you can change in the keybind list, saved with the config. */
	public static int clientKey(String id, int def) {
		if (instance == null || instance.extra == null) return def;
		String v = instance.extra.get("key." + id);
		if (v == null) return def;
		try {
			return Integer.parseInt(v);
		} catch (RuntimeException e) {
			return def;
		}
	}

	public static void setClientKey(String id, int key) {
		if (id.equals("zoom") && borealis.client.module.render.Zoom.INSTANCE != null) {
			borealis.client.module.render.Zoom.INSTANCE.setKeyCode(key);
			return;
		}
		if (id.equals("freelook") && borealis.client.module.render.FreeLook.INSTANCE != null) {
			borealis.client.module.render.FreeLook.INSTANCE.setKeyCode(key);
			return;
		}
		instance.extra.put("key." + id, String.valueOf(key));
	}

	/** Menus outside a world show the aurora instead of dirt (ClickGUI "Custom menus"). */
	public static boolean auroraMenus() {
		if (Variant.vanilla()) return false;
		if (Minecraft.getMinecraft().world != null) return false;
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		return g == null || g.customMenu.getValBoolean();
	}

	public static int menuKey() {
		int k = clientKey("menu", CLICKGUI_KEY);
		return k > 0 ? k : CLICKGUI_KEY; // the menu always needs a key
	}

	public static int waypointKey() {
		return clientKey("waypoints", WAYPOINT_KEY);
	}

	public ModuleManager moduleManager;
	public SettingsManager settingsManager;
	public FriendManager friends;
	public WaypointManager waypoints;
	public CommandManager commands;
	public ConfigManager config;
	/** Free-form saved data for modules (schematic origin, price lists...). Saved with the config. */
	public final java.util.Map<String, String> extra = new java.util.LinkedHashMap<String, String>();

	private World lastWorld;
	private int saveTimer;
	private boolean hadScreen;
	private boolean openGuiRequested;
	/** A screen to open at the start of the next tick (same reason as requestOpenGui). */
	public net.minecraft.client.gui.GuiScreen pendingScreen;

	public void init() {
		settingsManager = new SettingsManager();
		friends = new FriendManager();
		waypoints = new WaypointManager();
		commands = new CommandManager();
		moduleManager = new ModuleManager();
		config = new ConfigManager();
		config.load();
		// v1.34.1: the Borealis home screen is the default again; switch everyone over once
		if (!"1".equals(extra.get("home.borealis"))) {
			extra.put("home.borealis", "1");
			if (borealis.client.module.render.ClickGUI.INSTANCE != null)
				borealis.client.module.render.ClickGUI.INSTANCE.titleScreen.setValString("Borealis");
		}
		System.out.println("[" + NAME + "] " + VERSION + " initialised with " + moduleManager.getModuleList().size() + " modules");
	}

	/**
	 * Asks for the ClickGUI to open at the start of the next tick. Opening it
	 * straight from a key press does not work: the game then hands that same
	 * key event to the new screen, and Right Shift closes the menu instantly.
	 */
	public void requestOpenGui() {
		openGuiRequested = true;
	}

	private void openGuiIfRequested(Minecraft mc) {
		if (!openGuiRequested) return;
		openGuiRequested = false;
		if (mc.currentScreen != null) return; // e.g. chat still open; ignore
		Module gui = moduleManager.getModule("ClickGUI");
		if (gui instanceof borealis.client.module.render.ClickGUI) {
			((borealis.client.module.render.ClickGUI) gui).open();
		} else {
			mc.displayGuiScreen(new ClickGui());
		}
	}

	/** Every client tick. */
	public void onUpdate() {
		if (moduleManager == null) return;
		Minecraft mc = Minecraft.getMinecraft();
		openGuiIfRequested(mc);
		if (pendingScreen != null) {
			if (mc.currentScreen == null || mc.currentScreen instanceof borealis.client.Clickgui.ClickGui) {
				mc.displayGuiScreen(pendingScreen); // over the click menu too (its buttons open screens this way)
				// opened right after chat closes, the game may still be grabbing the mouse: let it go
				mc.mouseHelper.ungrabMouseCursor();
			}
			pendingScreen = null;
		}
		borealis.client.util.RotationManager.clear();
		pollClientButtons(mc);
		if (mc.world != null) config.pollHotkeys(); // config hotkeys

		// save straight away when a menu closes or the world changes, not just on the timer
		boolean screenOpen = mc.currentScreen != null;
		if (hadScreen && !screenOpen) config.saveIfChanged();
		hadScreen = screenOpen;

		if (mc.world != lastWorld) {
			config.saveIfChanged();
			lastWorld = mc.world;
			for (Module m : moduleManager.getModuleList()) m.onWorldChange();
		}

		borealis.client.util.ServerStats.tick();
		borealis.client.util.ServerRules.tick(); // Tierfall: only looks-only mods
		borealis.client.ui.Theme.sync();
		borealis.client.module.render.ShieldView.tick();

		for (Module m : moduleManager.getModuleList()) {
			try {
				m.onTickAlways();
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onTickAlways failed: " + e);
			}
			if (m.builtIn && !m.isToggled()) m.setToggled(true); // e.g. an old config had it off
			if (!m.isToggled()) continue;
			try {
				m.onUpdate();
			} catch (RuntimeException e) {
				// one broken module must not crash the game
				System.err.println("[" + NAME + "] " + m.getName() + " onUpdate failed: " + e);
			}
		}

		if (++saveTimer >= 40) { // every 2s, writes only if something changed
			saveTimer = 0;
			config.saveIfChanged();
		}
	}

	/** ClickGUI's button-style settings (keybind list, config backup) and the backup file picker. */
	private void pollClientButtons(Minecraft mc) {
		borealis.client.module.render.ClickGUI g = borealis.client.module.render.ClickGUI.INSTANCE;
		if (g != null) {
			if (g.keybinds.getValBoolean()) {
				g.keybinds.setValBoolean(false);
				mc.displayGuiScreen(new borealis.client.ui.GuiKeybinds(mc.currentScreen));
			}
			if (g.profilesButton.getValBoolean()) {
				g.profilesButton.setValBoolean(false);
				mc.displayGuiScreen(new borealis.client.ui.GuiProfiles(mc.currentScreen));
			}
			if (g.downloadBackup.getValBoolean()) {
				g.downloadBackup.setValBoolean(false);
				config.downloadBackup();
				borealis.client.ui.Notifications.push("Config", "Backup downloaded", true);
			}
			if (g.loadBackup.getValBoolean()) {
				g.loadBackup.setValBoolean(false);
				config.startUpload();
			}
		}
		String msg = config.pollUpload();
		if (msg != null) {
			if (mc.player != null) borealis.client.util.PlayerUtil.chat(msg);
			borealis.client.ui.Notifications.push("Config", borealis.client.util.GuiUtil.strip(msg), !msg.contains("isn't"));
		}
	}

	public void onKey(int key) {
		if (moduleManager == null) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.currentScreen != null) return;
		if (borealis.client.replay.ReplayController.onKey(key)) return; // replay keys while watching
		if (key > 0 && borealis.client.replay.ReplayRecorder.isRecording() && key == borealis.client.module.misc.Replays.markerKeyCode()) {
			borealis.client.replay.ReplayRecorder.addMarker(); // event marker while recording
			return;
		}
		if (borealis.client.module.misc.Clips.INSTANCE != null && borealis.client.module.misc.Clips.INSTANCE.onKeyPress(key)) return; // record / pause / instant replay

		if (key == menuKey()) {
			requestOpenGui();
			return;
		}
		borealis.client.module.misc.Friends fr = borealis.client.module.misc.Friends.INSTANCE;
		if (fr != null && key > 0 && key == fr.panelKey()) {
			pendingScreen = new borealis.client.ui.GuiFriends(null);
			return;
		}
		if (key > 0 && key == clientKey("search", SEARCH_KEY)) {
			pendingScreen = new borealis.client.ui.GuiQuickSearch();
			return;
		}
		if (key > 0 && key == waypointKey() && mc.player != null) {
			pendingScreen = new borealis.client.ui.GuiWaypoints();
			return;
		}
		for (Module m : moduleManager.getModuleList()) {
			if (m.getKey() != 0 && m.getKey() == key) m.toggle();
		}
	}

	public void onRender2D() {
		if (moduleManager == null) return;
		boolean hideMods = borealis.client.replay.ReplayController.active()
				&& borealis.client.module.misc.Replays.hideModHudWatching();
		if (!hideMods) {
			for (Module m : moduleManager.getModuleList()) {
				if (m.isToggled()) m.onRender2D();
			}
		}
		borealis.client.replay.ReplayOverlay.renderHud();
		borealis.client.module.misc.Replays.renderDot();
		borealis.client.ui.Notifications.render();
	}

	/** Called from EntityRenderer after the world is drawn, before the hand. */
	public void onRender3D(float partialTicks) {
		if (moduleManager == null || Minecraft.getMinecraft().world == null) return;
		for (Module m : moduleManager.getModuleList()) {
			if (!m.isToggled()) continue;
			try {
				m.onRender3D(partialTicks);
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onRender3D failed: " + e);
			}
		}
		net.lax1dude.eaglercraft.opengl.GlowOutlines.flush(partialTicks); // glowing outlines (spectral arrows, ESP Glowing)
	}

	/**
	 * Called by Minecraft.displayGuiScreen: swaps the vanilla title screen for
	 * the client's own one (unless turned off in ClickGUI settings).
	 */
	public static net.minecraft.client.gui.GuiScreen replaceScreen(net.minecraft.client.gui.GuiScreen screen) {
		net.minecraft.client.gui.GuiScreen out = replaceScreen0(screen);
		// every start: sign in to a Borealis account before the title screen
		if (out instanceof net.minecraft.client.gui.GuiMainMenu && instance != null && instance.extra != null && !Variant.vanilla()
				&& !borealis.client.util.Accounts.signedIn()) {
			return new borealis.client.ui.GuiSignIn(out);
		}
		return out;
	}

	private static net.minecraft.client.gui.GuiScreen replaceScreen0(net.minecraft.client.gui.GuiScreen screen) {
		if (screen == null || instance == null || instance.moduleManager == null) return screen;
		boolean mainMenu = screen.getClass() == net.minecraft.client.gui.GuiMainMenu.class;
		boolean multiplayer = screen.getClass() == net.minecraft.client.gui.GuiMultiplayer.class;
		if (!mainMenu && !multiplayer) return screen;
		Module gui = instance.moduleManager.getModule("ClickGUI");
		if (gui instanceof borealis.client.module.render.ClickGUI
				&& !((borealis.client.module.render.ClickGUI) gui).customMenu.getValBoolean()) {
			return screen;
		}
		if (multiplayer) {
			return new borealis.client.ui.ClientMultiplayer(
					((net.minecraft.client.gui.GuiMultiplayer) screen).getParentScreen());
		}
		if (!Variant.classic() && gui instanceof borealis.client.module.render.ClickGUI
				&& "Minecraft".equals(((borealis.client.module.render.ClickGUI) gui).titleScreen.getValString()))
			return new borealis.client.ui.ModernTitleScreen();
		return new borealis.client.ui.ClientMainMenu();
	}

	/** @return true to stop the message being sent to the server. */
	public void onChatReceived(String text) {
		if (moduleManager == null || text == null) return;
		for (Module m : moduleManager.getModuleList()) {
			if (!m.isToggled()) continue;
			try {
				m.onChatReceived(text);
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onChatReceived failed: " + e);
			}
		}
	}

	public boolean onChat(String message) {
		return commands != null && commands.handle(message);
	}

	/** NoMissDelay: skip the cooldown/click penalty after swinging at nothing. */
	public static boolean skipMissPenalty() {
		if (instance == null || instance.moduleManager == null) return false;
		Module m = instance.moduleManager.getModule("NoMissDelay");
		return m != null && m.isToggled();
	}

	/** Silent rotation for this tick's movement packet, or null. */
	public static float[] silentRotation() {
		return borealis.client.util.RotationManager.get();
	}

	public void onAttack(net.minecraft.entity.Entity target) {
		if (moduleManager == null) return;
		borealis.client.util.ServerStats.onAttack(target);
		borealis.client.module.render.ShieldView.noteAttack(target);
		for (Module m : moduleManager.getModuleList()) {
			if (!m.isToggled()) continue;
			try {
				m.onAttack(target);
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onAttack failed: " + e);
			}
		}
	}

	/** PlayerControllerMP.attackEntity, right after the attack packet. */
	public void onAttackSent(net.minecraft.entity.Entity target) {
		if (moduleManager == null) return;
		for (Module m : moduleManager.getModuleList()) {
			if (!m.isToggled()) continue;
			try {
				m.onAttackSent(target);
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onAttackSent failed: " + e);
			}
		}
	}

	public void onKnockback(double mx, double my, double mz, boolean explosion) {
		if (moduleManager == null) return;
		for (Module m : moduleManager.getModuleList()) {
			if (m.isToggled()) m.onKnockback(mx, my, mz, explosion);
		}
	}

	/** Set while a module sends packets it held back, so they are not caught again. */
	public static boolean bcSendingDirect;

	/** NetHandlerPlayClient.sendPacket: @return true to drop or hold the packet. */
	public static boolean onSendPacket(net.minecraft.network.Packet<?> packet) {
		if (bcSendingDirect || instance == null || instance.moduleManager == null) return false;
		boolean cancel = false;
		for (Module m : instance.moduleManager.getModuleList()) {
			if (!m.isToggled()) continue;
			try {
				if (m.onSendPacket(packet)) cancel = true;
			} catch (RuntimeException e) {
				System.err.println("[" + NAME + "] " + m.getName() + " onSendPacket failed: " + e);
			}
			if (cancel) break;
		}
		return cancel;
	}

	/** Sends a packet past every module (e.g. ones FakeLag held back). */
	public static void sendDirect(net.minecraft.network.Packet<?> packet) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.getConnection() == null) return;
		bcSendingDirect = true;
		try {
			mc.getConnection().sendPacket(packet);
		} finally {
			bcSendingDirect = false;
		}
	}

	public boolean onVelocity(int entityId) {
		if (moduleManager == null) return false;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || mc.player.getEntityId() != entityId) return false;
		boolean cancel = false;
		for (Module m : moduleManager.getModuleList()) {
			if (m.isToggled() && m.onVelocity(entityId)) cancel = true;
		}
		return cancel;
	}
}
