package borealis.client.module;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Sub-sections inside a category, so a big category (Combat) is split into
 * groups in the menu. A category without sections here is shown as before.
 */
public final class Sections {

	public static final class Section {
		public final String name, icon;

		Section(String name, String icon) {
			this.name = name;
			this.icon = icon;
		}
	}

	private static final HashMap<Category, List<Section>> SECTIONS = new HashMap<Category, List<Section>>();
	private static final HashMap<String, String> OF = new HashMap<String, String>();

	private static void section(Category c, String name, String icon, String... modules) {
		List<Section> l = SECTIONS.get(c);
		if (l == null) SECTIONS.put(c, l = new ArrayList<Section>());
		l.add(new Section(name, icon));
		for (String m : modules) OF.put(m.toLowerCase(), name);
	}

	static {
		section(Category.COMBAT, "Fighting", "sec/fighting", "KillAura", "TriggerBot", "AimAssist", "SilentAim", "HitFlick", "Criticals",
				"Reach", "Hitboxes", "KeepSprint", "WTap", "NoMissDelay", "SwapHit", "Backtrack", "ShieldBreaker", "AutoMace");
		section(Category.COMBAT, "Crystal & Anchor", "sec/crystals", "AutoCrystal", "HitCrystal", "ObbyCrystal", "CrystalOptimizer", "AnchorMacro");
		section(Category.COMBAT, "Defense", "sec/defense", "AutoTotem", "AutoShield", "AutoPot", "Velocity", "CombatLog");
		section(Category.COMBAT, "Utility", "sec/utility", "AntiBot", "Teams", "CobwebPlacer", "PearlFollow");

		section(Category.MOVEMENT, "Moving", "sec/moving", "Sprint", "ToggleSprintSneak", "NoJumpDelay", "Step", "Parkour", "AutoJumpReset", "AntiWeb", "FakeLag");
		section(Category.MOVEMENT, "Flying & falling", "mod/autoelytra", "Fly", "NoFall", "AutoElytra", "Freecam");
		section(Category.MOVEMENT, "Bridging", "mod/fastbridge", "Scaffold", "FastBridge");

		section(Category.PLAYER, "Clicking", "mod/autoclicker", "AutoClicker", "RightClicker", "FastPlace");
		section(Category.PLAYER, "Inventory", "sec/inventory", "AutoArmor", "AutoTool", "Refill", "AutoEat", "AutoXP");
		section(Category.PLAYER, "Shortcuts", "mod/keypearl", "KeyPearl", "MiddleClickFriend");

		section(Category.RENDER, "HUD & menu", "mod/clickgui", "ClickGUI", "HUD", "Crosshair");
		section(Category.RENDER, "ESP & tags", "sec/esp", "ESP", "Tracers", "Nametags", "HitboxView", "StorageESP", "TargetRenderer", "HitColor");
		section(Category.RENDER, "Camera", "mod/zoom", "Zoom", "FreeLook", "NoHurtCam", "NoDynamicFOV", "FullBright");
		section(Category.RENDER, "World", "sec/world", "Ambience", "BlockOutline", "ChunkBorders", "LightLevels", "Trajectories", "ItemPhysics", "SmoothFPS");
		section(Category.RENDER, "Effects", "sec/effects", "Cosmetics", "Animations", "HitParticles", "JumpCircles", "Trails", "TotemAnimation", "ShieldView");

		section(Category.BAGEL, "Money & spawners", "sec/money", "AutoAuctionFlipper", "AutoSell", "AutoTrade", "BoneDropper", "SpawnerProtect");
		section(Category.BAGEL, "Finding bases", "sec/bases", "ChunkFinderV2", "SusChunkFinderV2", "SpawnerFinder", "TraderFinder", "SeedCracker", "Xray");
		section(Category.BAGEL, "Building & mining", "mod/autobuilder", "AutoBuilder", "AreaMiner");
		section(Category.BAGEL, "Handy", "sec/utility", "CommandShortcuts", "AfkGuard");

		section(Category.MISC, "Friends & chat", "sec/social", "Friends", "PlayerAlert", "AutoText", "StreamerMode");
		section(Category.MISC, "Server", "sec/server", "AutoLogin", "AutoRespawn", "AntiResourcePack");
		section(Category.MISC, "Performance", "mod/dynamicfps", "DynamicFPS", "MemoryFix");
		section(Category.MISC, "Tools", "sec/utility", "Waypoints", "ChestTools", "Screenshots", "SpeedrunBot");
	}

	private Sections() {
	}

	/** The sections of a category, or null if it has none. */
	public static List<Section> of(Category c) {
		return SECTIONS.get(c);
	}

	/** The section a module is in (the last one, "Utility" style, if it isn't listed). */
	public static String sectionOf(Module m) {
		String s = OF.get(m.getName().toLowerCase());
		if (s != null) return s;
		List<Section> l = SECTIONS.get(m.getCategory());
		return l == null ? null : l.get(l.size() - 1).name;
	}
}
