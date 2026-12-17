package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntityBed;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnchantmentTable;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;

/**
 * Entity Culling / More Culling style: skips drawing mobs, items, chests,
 * signs and so on that are completely hidden behind solid blocks, and skips
 * sign text that is too far away to read.
 *
 * Visibility is worked out with rays from the camera to the middle and the
 * corners of each thing's box. A ray is blocked only by full, solid blocks,
 * so anything you could see through glass, leaves, slabs or a gap still gets
 * drawn. Answers are cached: hidden things are re-checked every tick so they
 * pop back the moment they come into view, visible things every 4 ticks,
 * and there's a per-tick work cap so a huge mob farm can't cost more than it
 * saves.
 */
public class Culling extends Module {

	public static Culling INSTANCE;

	private final Setting entities = addCheck("Mobs & items behind walls", true);
	private final Setting players = addCheck("Players behind walls", false);
	private final Setting tiles = addCheck("Chests & signs behind walls", true);
	private final Setting signText = addSlider("Sign text distance", 24, 4, 64, true);

	/** Block lookups the rays may do per game tick. */
	private static final int BUDGET = 20000;

	private static int tick, budgetTick = -1, budget;
	private static boolean active, cullEntities, cullPlayers, cullTiles;
	private static double camX, camY, camZ;
	private static int hiddenNow, hiddenShown;

	// the chunk the last block lookup was in (rays walk through the same few chunks)
	private static Chunk chunk;
	private static int chunkX, chunkZ;

	public Culling() {
		super("Culling", "Skips drawing things hidden behind walls (more FPS)", Category.MISC);
		INSTANCE = this;
		this.builtIn = true;
		this.visible = false;
		setToggled(true);
	}

	@Override
	public void onUpdate() {
		tick++;
	}

	@Override
	public void onWorldChange() {
		chunk = null;
	}

	@Override
	public String getInfo() {
		return hiddenShown + " hidden";
	}

	/** Things skipped in the last frame (for .perf). */
	public static int hiddenCount() {
		return INSTANCE != null && INSTANCE.isToggled() ? hiddenShown : 0;
	}

	// ---- hooks called from RenderGlobal -------------------------------------------------

	/** Start of the entity pass: where the camera is this frame. */
	public static void beginFrame(float partialTicks) {
		Culling c = INSTANCE;
		Entity view = mc.getRenderViewEntity();
		hiddenShown = hiddenNow;
		hiddenNow = 0;
		chunk = null;
		// a spectator's camera can be inside blocks, so walls mean nothing there
		active = c != null && c.isToggled() && mc.world != null && view != null && mc.player != null
				&& !mc.player.isSpectator();
		if (!active) return;
		cullEntities = c.entities.getValBoolean();
		cullPlayers = c.players.getValBoolean();
		cullTiles = c.tiles.getValBoolean();
		Vec3d p = ActiveRenderInfo.projectViewFromEntity(view, partialTicks);
		camX = p.xCoord;
		camY = p.yCoord;
		camZ = p.zCoord;
		if (budgetTick != tick) {
			budgetTick = tick;
			budget = BUDGET;
		}
	}

	/** True = this entity is hidden behind walls, don't draw it. */
	public static boolean hide(Entity e) {
		if (!active) return false;
		if (e instanceof EntityPlayer ? !cullPlayers : !cullEntities) return false;
		if (e == mc.getRenderViewEntity() || e.isGlowing() || e.isRidingOrBeingRiddenBy(mc.player)) return false;
		AxisAlignedBB b = e.getEntityBoundingBox();
		if (b.maxX - b.minX > 4 || b.maxY - b.minY > 5) return false; // dragons, withers, giants: always draw
		double dx = (b.minX + b.maxX) * 0.5 - camX, dy = (b.minY + b.maxY) * 0.5 - camY, dz = (b.minZ + b.maxZ) * 0.5 - camZ;
		if (dx * dx + dy * dy + dz * dz < 9) return false; // right next to you
		int age = tick - e.bcCullTick;
		if (age < 0 || age >= (e.bcCulled ? 1 : 4)) {
			if (budget > 0) {
				e.bcCullTick = tick;
				e.bcCulled = !visible(b.minX - 0.1, b.minY - 0.1, b.minZ - 0.1, b.maxX + 0.1, b.maxY + 0.1, b.maxZ + 0.1);
			}
		}
		if (e.bcCulled) hiddenNow++;
		return e.bcCulled;
	}

	/** True = this chest / sign / banner... is hidden behind walls. */
	public static boolean hideTile(TileEntity te) {
		if (!active || !cullTiles) return false;
		if (!(te instanceof TileEntityChest || te instanceof TileEntityEnderChest || te instanceof TileEntitySign
				|| te instanceof TileEntityBanner || te instanceof TileEntitySkull || te instanceof TileEntityShulkerBox
				|| te instanceof TileEntityBed || te instanceof TileEntityEnchantmentTable
				|| te instanceof TileEntityMobSpawner)) {
			return false; // beacons, end gateways, pistons...: always draw
		}
		BlockPos p = te.getPos();
		double x0 = p.getX(), y0 = p.getY(), z0 = p.getZ(), x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
		double dx = x0 + 0.5 - camX, dy = y0 + 0.5 - camY, dz = z0 + 0.5 - camZ;
		double d2 = dx * dx + dy * dy + dz * dz;
		if (d2 < 9) return false;
		if (d2 > FPSBoost.tileRenderDistanceSq(te, te.getMaxRenderDistanceSquared())) return false; // too far: not drawn anyway
		if (te instanceof TileEntityBanner) { // banners hang below or stand above their block
			y0 -= 1;
			y1 += 1;
		} else if (te instanceof TileEntityChest) { // a double chest is drawn from one half
			TileEntityChest c = (TileEntityChest) te;
			if (c.adjacentChestXPos != null) x1 += 1;
			if (c.adjacentChestZPos != null) z1 += 1;
		}
		int age = tick - te.bcCullTick;
		if (age < 0 || age >= (te.bcCulled ? 1 : 4)) {
			if (budget > 0) {
				te.bcCullTick = tick;
				// points just inside the block, so the walls it's attached to don't count
				te.bcCulled = !visible(x0 + 0.05, y0 + 0.05, z0 + 0.05, x1 - 0.05, y1 - 0.05, z1 - 0.05);
			}
		}
		if (te.bcCulled) hiddenNow++;
		return te.bcCulled;
	}

	/** TileEntitySignRenderer: false = too far away to read, skip the text. */
	public static boolean drawSignText(double relX, double relY, double relZ) {
		Culling c = INSTANCE;
		if (c == null || !c.isToggled()) return true;
		double max = c.signText.getValDouble();
		return relX * relX + relY * relY + relZ * relZ <= max * max;
	}

	// ---- rays ---------------------------------------------------------------------------

	/** Can the camera see any of the middle or the 8 corners of this box? */
	private static boolean visible(double x0, double y0, double z0, double x1, double y1, double z1) {
		if (camX >= x0 && camX <= x1 && camY >= y0 && camY <= y1 && camZ >= z0 && camZ <= z1) return true;
		if (ray((x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5)) return true;
		for (int i = 0; i < 8; i++) {
			if (ray((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1)) return true;
		}
		return false;
	}

	/**
	 * Walks the blocks between the camera and a point (a 3D DDA) and returns
	 * false at the first full solid block. The camera's own block and the
	 * point's block don't count. Out of budget = assume visible.
	 */
	private static boolean ray(double tx, double ty, double tz) {
		double dx = tx - camX, dy = ty - camY, dz = tz - camZ;
		int x = floor(camX), y = floor(camY), z = floor(camZ);
		int steps = Math.abs(floor(tx) - x) + Math.abs(floor(ty) - y) + Math.abs(floor(tz) - z);
		if (steps <= 1) return true;
		int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
		double ddx = dx != 0 ? Math.abs(1.0 / dx) : Double.MAX_VALUE;
		double ddy = dy != 0 ? Math.abs(1.0 / dy) : Double.MAX_VALUE;
		double ddz = dz != 0 ? Math.abs(1.0 / dz) : Double.MAX_VALUE;
		double mx = dx != 0 ? (dx > 0 ? x + 1 - camX : camX - x) * ddx : Double.MAX_VALUE;
		double my = dy != 0 ? (dy > 0 ? y + 1 - camY : camY - y) * ddy : Double.MAX_VALUE;
		double mz = dz != 0 ? (dz > 0 ? z + 1 - camZ : camZ - z) * ddz : Double.MAX_VALUE;
		for (int i = 1; i < steps; i++) { // the last step lands in the point's own block
			if (mx < my) {
				if (mx < mz) {
					x += sx;
					mx += ddx;
				} else {
					z += sz;
					mz += ddz;
				}
			} else if (my < mz) {
				y += sy;
				my += ddy;
			} else {
				z += sz;
				mz += ddz;
			}
			if (--budget < 0) return true;
			if (opaque(x, y, z)) return false;
		}
		return true;
	}

	private static boolean opaque(int x, int y, int z) {
		if (y < 0 || y > 255) return false;
		int cx = x >> 4, cz = z >> 4;
		if (chunk == null || cx != chunkX || cz != chunkZ) {
			chunk = mc.world.getChunkFromChunkCoords(cx, cz);
			chunkX = cx;
			chunkZ = cz;
		}
		return chunk.getBlockState(x, y, z).isOpaqueCube();
	}

	private static int floor(double d) {
		int i = (int) d;
		return d < i ? i - 1 : i;
	}
}
