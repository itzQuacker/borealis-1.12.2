package borealis.client.module;

import java.util.ArrayList;

import borealis.client.module.combat.*;
import borealis.client.module.misc.*;
import borealis.client.module.movement.*;
import borealis.client.module.player.*;
import borealis.client.module.render.*;
import borealis.client.module.world.*;

public class ModuleManager {

	public ArrayList<Module> modules;
	/** Lower-case name -> module, so lookups in render loops are O(1). */
	private final java.util.HashMap<String, Module> byName = new java.util.HashMap<String, Module>();

	public ModuleManager() {
		modules = new ArrayList<Module>();
		// Combat
		this.modules.add(new KillAura());
		this.modules.add(new TriggerBot());
		this.modules.add(new AimAssist());
		this.modules.add(new SilentAim());
		this.modules.add(new HitFlick());
		this.modules.add(new KBDisplace());
		this.modules.add(new AutoMace());
		this.modules.add(new CombatLog());
		this.modules.add(new WTap());
		this.modules.add(new NoMissDelay());
		this.modules.add(new AutoCrystal());
		this.modules.add(new HitCrystal());
		this.modules.add(new AnchorMacro());
		this.modules.add(new AutoPlay());
		this.modules.add(new borealis.client.speedrun.SpeedrunBot());
		this.modules.add(new borealis.client.module.movement.SpearLunge());
		this.modules.add(new PearlHang());
		this.modules.add(new DiagonalPearlHang());
		this.modules.add(new Bots());
		this.modules.add(new ShieldBreaker());
		this.modules.add(new AutoTotem());
		this.modules.add(new AutoPot());
		this.modules.add(new Velocity());
		this.modules.add(new Criticals());
		this.modules.add(new KeepSprint());
		this.modules.add(new Reach());
		this.modules.add(new Hitboxes());
		this.modules.add(new AntiBot());
		this.modules.add(new Teams());
		this.modules.add(new AutoShield());
		this.modules.add(new SwapHit());
		this.modules.add(new CobwebPlacer());
		this.modules.add(new AutoCobweb());
		this.modules.add(new ObbyCrystal());
		this.modules.add(new CrystalOptimizer());
		this.modules.add(new Backtrack());
		this.modules.add(new PearlFollow());
		// Movement
		this.modules.add(new Sprint());
		this.modules.add(new ToggleSprintSneak());
		this.modules.add(new NoJumpDelay());
		this.modules.add(new Fly());
		this.modules.add(new Step());
		this.modules.add(new NoFall());
		this.modules.add(new Scaffold());
		this.modules.add(new FastBridge());
		this.modules.add(new Parkour());
		this.modules.add(new AutoJumpReset());
		this.modules.add(new AntiWeb());
		this.modules.add(new AutoElytra());
		this.modules.add(new Freecam());
		this.modules.add(new FakeLag());
		// Player
		this.modules.add(new AutoEat());
		this.modules.add(new borealis.client.module.player.FastEat());
		this.modules.add(new AutoArmor());
		this.modules.add(new AutoXP());
		this.modules.add(new FastPlace());
		this.modules.add(new AutoTool());
		this.modules.add(new OffhandKey());
		this.modules.add(new AutoClicker());
		this.modules.add(new RightClicker());
		this.modules.add(new Refill());
		this.modules.add(new KeyPearl());
		this.modules.add(new MiddleClickFriend());
		// Render
		this.modules.add(new ClickGUI());
		this.modules.add(new HUD());
		this.modules.add(new ESP());
		this.modules.add(new Tracers());
		this.modules.add(new StorageESP());
		this.modules.add(new FullBright());
		this.modules.add(new ShieldView());
		this.modules.add(new Nametags());
		this.modules.add(new HitColor());
		this.modules.add(new Zoom());
		this.modules.add(new Cosmetics());
		this.modules.add(new HitboxView());
		this.modules.add(new EnchantGlow());
		this.modules.add(new FreeLook());
		this.modules.add(new NoHurtCam());
		this.modules.add(new NoDynamicFOV());
		this.modules.add(new FPSBoost());
		this.modules.add(new Culling());
		this.modules.add(new Trajectories());
		this.modules.add(new BlockOutline());
		this.modules.add(new Crosshair());
		this.modules.add(new ItemPhysics());
		this.modules.add(new HitParticles());
		this.modules.add(new ChunkBorders());
		this.modules.add(new LightLevels());
		this.modules.add(new Ambience());
		this.modules.add(new SmoothFPS());
		this.modules.add(new Xray());
		this.modules.add(new Animations());
		this.modules.add(new TotemAnimation());
		this.modules.add(new TargetRenderer());
		this.modules.add(new JumpCircles());
		this.modules.add(new Trails());
		// World: building, mining, scanning
		this.modules.add(new AutoBuilder());
		this.modules.add(new AreaMiner());
		this.modules.add(new ChunkFinderV2());
		this.modules.add(new SusChunkFinderV2());
		this.modules.add(new SeedCracker());
		this.modules.add(new TraderFinder());
		this.modules.add(new CommandShortcuts());
		this.modules.add(new AfkGuard());
		// Misc / DonutSMP-style
		this.modules.add(new AutoTrade());
		this.modules.add(new AutoAuctionFlipper());
		this.modules.add(new AutoSell());
		this.modules.add(new BoneDropper());
		this.modules.add(new SpawnerProtect());
		this.modules.add(new SpawnerFinder());
		this.modules.add(new Waypoints());
		this.modules.add(new PlayerAlert());
		this.modules.add(new AutoLogin());
		this.modules.add(new StreamerMode());
		this.modules.add(new AutoRespawn());
		this.modules.add(new DynamicFPS());
		this.modules.add(new MemoryFix());
		this.modules.add(new Friends());
		this.modules.add(new ChestTools());
		this.modules.add(new Screenshots());
		this.modules.add(new borealis.client.module.misc.Clips());
		this.modules.add(new borealis.client.module.misc.Replays());
		this.modules.add(new borealis.client.module.misc.CreamyKeys());
		this.modules.add(new AutoText());
		this.modules.add(new AntiResourcePack());
	}

	public Module getModule(String name) {
		if (name == null) return null;
		if (byName.size() != modules.size()) {
			byName.clear();
			for (Module m : this.modules) byName.put(m.getName().toLowerCase(), m);
		}
		return byName.get(name.toLowerCase());
	}

	public ArrayList<Module> getModuleList() {
		return this.modules;
	}

	/** The modules shown in menus: everything except the built-in ones. */
	public ArrayList<Module> getMenuModules() {
		ArrayList<Module> mods = new ArrayList<Module>();
		for (Module m : this.modules) {
			if (!m.builtIn) mods.add(m);
		}
		return mods;
	}

	public ArrayList<Module> getModulesInCategory(Category c) {
		ArrayList<Module> mods = new ArrayList<Module>();
		for (Module m : this.modules) {
			if (m.getCategory() == c && !m.builtIn) {
				mods.add(m);
			}
		}
		return mods;
	}
}
