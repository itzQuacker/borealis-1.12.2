package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;

/**
 * Engine-level performance settings, on by default. Applies faster video
 * options (restored when you turn it off) and feeds render-loop hooks in the
 * game code: entity / block-entity render distances, a particle cap and
 * off-screen particle culling, how long chunk building may take per frame
 * (smooth instead of stuttering while chunks load), and Sodium-style texture
 * animation that only animates textures on screen.
 */
public class FPSBoost extends Module implements borealis.client.util.CommandModule {

	public static FPSBoost INSTANCE;

	private final Setting resolution = addMode("Resolution", "Full", "Full", "75%", "50%");
	private final Setting fastGraphics = addCheck("Fast graphics", true);
	private final Setting noClouds = addCheck("No clouds", true);
	private final Setting noShadows = addCheck("No entity shadows", true);
	private final Setting smoothLightingOff = addCheck("Smooth lighting off", false);
	private final Setting particles = addMode("Particles", "Decreased", "All", "Decreased", "Minimal");
	private final Setting renderCap = addSlider("Max render distance", 8, 2, 16, true);
	private final Setting entityDistance = addSlider("Entity distance", 64, 16, 128, true);
	private final Setting itemDistance = addSlider("Item distance", 24, 8, 64, true);
	private final Setting tileDistance = addSlider("Chest/sign distance", 40, 16, 64, true);
	private final Setting throttleMobs = addCheck("Throttle far mobs", true);
	private final Setting animations = addMode("Animated textures", "Visible only", "Visible only", "Normal", "Half", "Off");
	private final Setting chunkLoading = addMode("Chunk loading", "Balanced", "Smooth", "Balanced", "Fast");
	private final Setting cullParticles = addCheck("Cull off-screen particles", true);
	private final Setting crowdPlayers = addSlider("Crowds: players drawn", 60, 10, 200, true);
	private final Setting crowdTags = addSlider("Crowds: nametags drawn", 20, 5, 100, true);
	private final Setting crowdDetail = addSlider("Crowds: full detail within", 24, 8, 64, true);

	/** Other players ranked nearest first, refreshed a few times a second (entity id -> rank). */
	private static final java.util.HashMap<Integer, Integer> rank = new java.util.HashMap<Integer, Integer>();
	private static int crowdSize;

	/** The camera of the frame being drawn (set by EntityRenderer). */
	public static net.minecraft.client.renderer.culling.Frustum frustum;

	/** Counts client ticks for the throttles (an int, cheap in JavaScript). */
	private static int tick;

	// what the options were before we touched them
	private boolean savedFancy, savedShadows;
	private int savedClouds, savedParticles, savedAO, savedRender;
	private boolean saved;
	private boolean applied;

	public FPSBoost() {
		super("FPSBoost", "Built-in render optimisations", Category.MISC);
		INSTANCE = this;
		this.builtIn = true;
		this.visible = false;
		setToggled(true);
	}

	@Override
	public String command() {
		return "perf";
	}

	@Override
	public String usage() {
		return ".perf - FPS, chunk loading, culling, memory";
	}

	@Override
	public void onCommand(String[] args) {
		String d = mc.debug == null ? "" : mc.debug;
		int cut = d.indexOf(" T:");
		long total = net.lax1dude.eaglercraft.EagRuntime.totalMemory(), free = net.lax1dude.eaglercraft.EagRuntime.freeMemory();
		long max = net.lax1dude.eaglercraft.EagRuntime.maxMemory();
		String mem = total == 1073741824L && free == 1073741824L ? "not reported by this browser"
				: ((total - free) >> 20) + " / " + (max >> 20) + " MB";
		String dyn = borealis.client.module.misc.DynamicFPS.INSTANCE == null ? ""
				: borealis.client.module.misc.DynamicFPS.INSTANCE.getInfo();
		borealis.client.util.PlayerUtil.chat("\u00a7b[Perf] \u00a7f" + (cut > 0 ? d.substring(0, cut) : d)
				+ (mc.renderGlobal != null ? "\u00a77 | entities " + mc.renderGlobal.getDebugInfoEntities().replace("E: ", "drawn ") : "")
				+ "\u00a77 | hidden by Culling: \u00a7f" + Culling.hiddenCount()
				+ "\u00a77 | memory: \u00a7f" + mem
				+ "\u00a77 | chunk loading: \u00a7f" + chunkLoading.getValString()
				+ "\u00a77 | textures: \u00a7f" + animations.getValString()
				+ (dyn.isEmpty() ? "" : "\u00a77 | DynamicFPS: \u00a7f" + dyn));
	}

	@Override
	public void onTickAlways() {
		// Resolution (works in menus too): Full unless you pick a lower one yourself; never lowered on its own
		String r = resolution.getValString();
		net.lax1dude.eaglercraft.internal.PlatformRuntime.bcSetRenderScale(isToggled() && r.equals("75%") ? 0.75
				: isToggled() && r.equals("50%") ? 0.5 : 1.0);
	}

	@Override
	public void onUpdate() {
		tick++;
		if ((tick & 3) == 0) rankPlayers();
		if (mc.gameSettings == null || borealis.client.Borealis.instance == null) return;
		// FPS Boost is built in now. The faster video options are set once, the first time the
		// client runs; after that they're ordinary options you change in Options > Video Settings.
		java.util.Map<String, String> extra = borealis.client.Borealis.instance.extra;
		if (applied || "1".equals(extra.get("perf.applied"))) {
			applied = true;
			return;
		}
		applied = true;
		extra.put("perf.applied", "1");
		GameSettings gs = mc.gameSettings;
		if (!saved) {
			savedFancy = gs.fancyGraphics;
			savedShadows = gs.entityShadows;
			savedClouds = gs.clouds;
			savedParticles = gs.particleSetting;
			savedAO = gs.ambientOcclusion;
			savedRender = gs.renderDistanceChunks;
			saved = true;
		}
		boolean reload = false;
		if (fastGraphics.getValBoolean() && gs.fancyGraphics) {
			gs.fancyGraphics = false;
			reload = true;
		}
		if (smoothLightingOff.getValBoolean() && gs.ambientOcclusion != 0) {
			gs.ambientOcclusion = 0;
			reload = true;
		}
		if (noClouds.getValBoolean()) gs.clouds = 0;
		if (noShadows.getValBoolean()) gs.entityShadows = false;
		String p = particles.getValString();
		gs.particleSetting = p.equals("Minimal") ? 2 : p.equals("Decreased") ? 1 : gs.particleSetting;
		int cap = (int) renderCap.getValDouble();
		if (gs.renderDistanceChunks > cap) {
			gs.renderDistanceChunks = cap;
			reload = true;
		}
		gs.saveOptions();
		saved = false; // these are the player's options now: nothing to put back
		if (reload && mc.renderGlobal != null && mc.world != null) mc.renderGlobal.loadRenderers();
	}

	@Override
	public void onDisable() {
		if (!saved || mc.gameSettings == null) return;
		GameSettings gs = mc.gameSettings;
		boolean reload = gs.fancyGraphics != savedFancy || gs.ambientOcclusion != savedAO || gs.renderDistanceChunks != savedRender;
		gs.fancyGraphics = savedFancy;
		gs.entityShadows = savedShadows;
		gs.clouds = savedClouds;
		gs.particleSetting = savedParticles;
		gs.ambientOcclusion = savedAO;
		gs.renderDistanceChunks = savedRender;
		saved = false;
		if (reload && mc.renderGlobal != null && mc.world != null) mc.renderGlobal.loadRenderers();
	}

	// ---- hooks called from the game's render code ------------------------------------

	/** Sorts the other players by distance so crowded lobbies only draw the nearest ones. */
	private static void rankPlayers() {
		rank.clear();
		crowdSize = 0;
		if (mc.world == null || mc.player == null) return;
		java.util.List<EntityPlayer> list = new java.util.ArrayList<EntityPlayer>();
		for (EntityPlayer p : mc.world.playerEntities) if (p != mc.player) list.add(p);
		crowdSize = list.size();
		if (crowdSize <= 10) return; // not a crowd: draw everything
		final double px = mc.player.posX, pz = mc.player.posZ;
		java.util.Collections.sort(list, new java.util.Comparator<EntityPlayer>() {
			public int compare(EntityPlayer a, EntityPlayer b) {
				double da = (a.posX - px) * (a.posX - px) + (a.posZ - pz) * (a.posZ - pz);
				double db = (b.posX - px) * (b.posX - px) + (b.posZ - pz) * (b.posZ - pz);
				return da < db ? -1 : da > db ? 1 : 0;
			}
		});
		borealis.client.Borealis bc = borealis.client.Borealis.instance;
		int r = 0;
		for (EntityPlayer p : list) {
			// friends always count as nearest, so they never vanish in a crowd
			boolean friend = bc != null && bc.friends != null && bc.friends.isFriend(p.getName());
			rank.put(p.getEntityId(), friend ? 0 : r++);
		}
	}

	private static int rankOf(Entity e) {
		Integer r = rank.get(e.getEntityId());
		return r == null ? 0 : r.intValue();
	}

	private static boolean crowdOn() {
		FPSBoost f = INSTANCE;
		return f != null && f.isToggled() && crowdSize > 10;
	}

	/** Render.renderLivingLabel and Nametags: in a crowd only the nearest players get a nametag. */
	public static boolean skipNametag(Entity e) {
		return crowdOn() && e instanceof EntityPlayer && e != mc.player && rankOf(e) >= (int) INSTANCE.crowdTags.getValDouble();
	}

	/** RenderLivingBase.renderLayers: in a crowd, far players skip armour, held items, capes and cosmetics. */
	public static boolean skipLayers(Entity e) {
		if (!crowdOn() || !(e instanceof EntityPlayer) || e == mc.player) return false;
		Entity view = mc.getRenderViewEntity();
		if (view == null) return false;
		double d = INSTANCE.crowdDetail.getValDouble();
		return e.getDistanceSqToEntity(view) > d * d;
	}

	/** RenderManager.shouldRender: skip far-away entities; in a crowd, only the nearest players. */
	public static boolean shouldRenderEntity(Entity e, double camX, double camY, double camZ) {
		FPSBoost f = INSTANCE;
		if (f == null || !f.isToggled()) return true;
		if (e instanceof EntityPlayer) return e == mc.player || crowdSize <= 10 || rankOf(e) < (int) f.crowdPlayers.getValDouble();
		double max = e instanceof EntityItem ? f.itemDistance.getValDouble() : f.entityDistance.getValDouble();
		double dx = e.posX - camX, dy = e.posY - camY, dz = e.posZ - camZ;
		return dx * dx + dy * dy + dz * dz <= max * max;
	}

	/** TileEntityRendererDispatcher: squared max distance for chests, signs, banners... */
	public static double tileRenderDistanceSq(TileEntity te, double vanilla) {
		FPSBoost f = INSTANCE;
		if (f == null || !f.isToggled()) return vanilla;
		double d = f.tileDistance.getValDouble();
		return Math.min(vanilla, d * d);
	}

	/** World.updateEntityWithOptionalForce: true = skip this tick for a far, invisible mob. */
	public static boolean skipFarEntityTick(Entity e) {
		FPSBoost f = INSTANCE;
		if (f == null || !f.isToggled() || !f.throttleMobs.getValBoolean() || e instanceof EntityPlayer) return false;
		Entity view = mc.getRenderViewEntity();
		if (view == null) return false;
		double max = f.entityDistance.getValDouble();
		double dx = e.posX - view.posX, dz = e.posZ - view.posZ;
		if (dx * dx + dz * dz <= max * max) return false;
		return ((tick + e.getEntityId()) & 3) != 0; // far away: tick 1 in 4
	}

	/** RenderGlobal.updateChunks: when chunk building must stop this frame. */
	public static long chunkDeadline(long finishTimeNano) {
		FPSBoost f = INSTANCE;
		// Eaglercraft lets chunk building run up to 100 ms per frame, which is the
		// stutter you get while chunks load; Smooth and Balanced spread it out.
		if (f == null || !f.isToggled()) return finishTimeNano + 100000000L;
		String m = f.chunkLoading.getValString();
		// gliding loads new chunks every second: keep the picture moving, chunks fill in a moment later
		if (!m.equals("Fast") && net.minecraft.client.Minecraft.getMinecraft().player != null && net.minecraft.client.Minecraft.getMinecraft().player.isElytraFlying()) return finishTimeNano;
		if (m.equals("Smooth")) return finishTimeNano;
		if (m.equals("Balanced")) return finishTimeNano + 8000000L;
		return finishTimeNano + 100000000L;
	}

	/** ParticleManager.renderParticles: true = off screen, don't draw it. */
	public static boolean cullParticle(net.minecraft.client.particle.Particle p) {
		FPSBoost f = INSTANCE;
		net.minecraft.client.renderer.culling.Frustum c = frustum;
		if (c == null || f == null || !f.isToggled() || !f.cullParticles.getValBoolean()) return false;
		net.minecraft.util.math.AxisAlignedBB b = p.getEntityBoundingBox();
		// a particle is drawn as a camera-facing square around its box, so pad it
		return !c.isBoxInFrustum(b.minX - 1, b.minY - 1, b.minZ - 1, b.maxX + 1, b.maxY + 1, b.maxZ + 1);
	}

	/** AnimCulling: only animate the block textures that are on screen. */
	public static boolean animateVisibleOnly() {
		FPSBoost f = INSTANCE;
		return f != null && f.isToggled() && f.animations.getValString().equals("Visible only");
	}

	/** TextureManager.tick: animated textures every tick, every other tick, or never. */
	public static boolean animateTexturesThisTick() {
		FPSBoost f = INSTANCE;
		if (f == null || !f.isToggled()) return true;
		String a = f.animations.getValString();
		return !a.equals("Off") && (!a.equals("Half") || (tick & 1) == 0);
	}

	/** The game's own Particles option: 0 all, 1 decreased, 2 minimal. */
	private static int particleLevel() {
		return mc.gameSettings == null ? 0 : mc.gameSettings.particleSetting;
	}

	/** WorldClient.doVoidFogParticles: ambient particle probes per tick (vanilla 667). */
	public static int ambientProbes() {
		int p = particleLevel();
		return p == 2 ? 60 : p == 1 ? 200 : 667;
	}

	/** ParticleManager: particles kept per layer (vanilla 16384). */
	public static int maxParticles() {
		int p = particleLevel();
		return p == 2 ? 800 : p == 1 ? 3000 : 8000;
	}
}
