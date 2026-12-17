package borealis.client.ui;

import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.world.SusChunkFinderV2;
import borealis.client.util.WaypointManager.Waypoint;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;

/**
 * Top-down map of the terrain around you (north up), with your waypoints,
 * nearby players and remembered sus chunks. The terrain is redrawn a few
 * rows per tick into a back buffer and swapped in when a pass finishes, so
 * it never stutters.
 */
public final class Minimap {

	private static final int TEX = 128;

	private static DynamicTexture texture;
	private static ResourceLocation location;
	private static final int[] back = new int[TEX * TEX];
	private static int row, range = 48, passX, passZ, shownX, shownZ;
	private static boolean ready;
	private static final BlockPos mpos = new BlockPos(0, 0, 0); // this port's BlockPos is mutable

	private Minimap() {
	}

	/** Call once per tick: draws some more rows of the next map pass. */
	public static void tick(int wantRange) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || mc.world == null) return;
		if (texture == null) {
			texture = new DynamicTexture(TEX, TEX);
			location = mc.getTextureManager().getDynamicTextureLocation("borealis_minimap", texture);
		}
		if (row == 0) { // start a new pass around where you are now
			range = Math.max(8, Math.min(TEX / 2, wantRange));
			passX = (int) Math.floor(mc.player.posX);
			passZ = (int) Math.floor(mc.player.posZ);
		}
		int size = range * 2;
		int rowsPerTick = Math.max(4, size / 6);
		boolean nether = mc.player.dimension == -1;
		int py = (int) Math.floor(mc.player.posY);
		for (int n = 0; n < rowsPerTick && row < size; n++, row++) {
			int z = passZ - range + row;
			int prevH = -1;
			for (int c = 0; c < size; c++) {
				int x = passX - range + c;
				back[row * TEX + c] = column(mc, x, z, nether, py, c == 0 ? -1 : prevH);
				prevH = lastHeight;
			}
		}
		if (row >= size) { // pass done: show it
			int[] data = texture.getTextureData();
			System.arraycopy(back, 0, data, 0, back.length);
			texture.updateDynamicTexture();
			shownX = passX;
			shownZ = passZ;
			ready = true;
			row = 0;
		}
	}

	private static int lastHeight;

	/** ARGB colour of the top block in a column, shaded by slope. */
	private static int column(Minecraft mc, int x, int z, boolean nether, int py, int westH) {
		lastHeight = -1;
		if (!mc.world.isBlockLoaded(mpos.setPos(x, 64, z))) return 0xFF0B0D12;
		Chunk ch = mc.world.getChunkFromChunkCoords(x >> 4, z >> 4);
		if (ch == null || ch.isEmpty()) return 0xFF0B0D12;
		int h;
		if (nether) { // under the nether roof: first solid block below you
			h = -1;
			for (int y = Math.min(126, py + 1); y > Math.max(0, py - 24); y--) {
				if (ch.getBlockState(x & 15, y, z & 15).getMaterial() != net.minecraft.block.material.Material.AIR) {
					h = y + 1;
					break;
				}
			}
			if (h < 0) return 0xFF1A0E0E;
		} else {
			h = ch.getHeightValue(x & 15, z & 15);
		}
		int color = 0;
		for (int y = h - 1; y >= Math.max(0, h - 4); y--) {
			IBlockState s = ch.getBlockState(x & 15, y, z & 15);
			MapColor m = s.getMapColor(mc.world, mpos.setPos(x, y, z));
			if (m != null && m.colorValue != 0) {
				color = m.colorValue;
				h = y + 1;
				break;
			}
		}
		lastHeight = h;
		if (color == 0) return 0xFF0B0D12;
		float shade = westH < 0 || westH == h ? 0.86F : h > westH ? 1.0F : 0.7F;
		int r = (int) ((color >> 16 & 255) * shade), g = (int) ((color >> 8 & 255) * shade), b = (int) ((color & 255) * shade);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** Draws the map at (x, y), {@code size} pixels square. */
	public static void draw(float x, float y, float size, float pt) {
		Minecraft mc = Minecraft.getMinecraft();
		Render2D.shadow(x, y, size, size, 6, 50);
		Render2D.roundedRect(x - 2, y - 2, size + 4, size + 4, 6, Render2D.alpha(Theme.PANEL, 0.92F));
		if (!ready || mc.player == null) {
			Render2D.textScaled("loading map...", x + 6, y + size / 2 - 3, 0.7F, Theme.TEXT_DIM);
			return;
		}
		double px = mc.player.prevPosX + (mc.player.posX - mc.player.prevPosX) * pt;
		double pz = mc.player.prevPosZ + (mc.player.posZ - mc.player.prevPosZ) * pt;
		// show a window a bit smaller than the drawn area, centred on you, so it scrolls smoothly
		float view = range * 2 - 6;
		double u0 = (px - (shownX - range)) - view / 2, v0 = (pz - (shownZ - range)) - view / 2;
		u0 = Math.max(0, Math.min(range * 2 - view, u0));
		v0 = Math.max(0, Math.min(range * 2 - view, v0));
		GlStateManager.enableTexture2D();
		GlStateManager.disableBlend();
		GlStateManager.color(1, 1, 1, 1);
		mc.getTextureManager().bindTexture(location);
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_TEX);
		float tu0 = (float) (u0 / TEX), tv0 = (float) (v0 / TEX), tu1 = (float) ((u0 + view) / TEX), tv1 = (float) ((v0 + view) / TEX);
		b.pos(x, y + size, 0).tex(tu0, tv1).endVertex();
		b.pos(x + size, y + size, 0).tex(tu1, tv1).endVertex();
		b.pos(x + size, y, 0).tex(tu1, tv0).endVertex();
		b.pos(x, y, 0).tex(tu0, tv0).endVertex();
		Tessellator.getInstance().draw();

		float scale = size / view; // pixels per block
		double ox = (shownX - range) + u0, oz = (shownZ - range) + v0; // world coords at the map's top-left
		float cx = x + size / 2, cy = y + size / 2;

		// remembered sus chunks
		SusChunkFinderV2 sus = SusChunkFinderV2.INSTANCE;
		if (sus != null) {
			for (Map.Entry<Long, Integer> e : sus.flagged().entrySet()) {
				int chx = (int) (e.getKey() >> 32), chz = (int) e.getKey().longValue();
				float sx = (float) ((chx * 16 - ox) * scale), sz = (float) ((chz * 16 - oz) * scale);
				if (sx + 16 * scale < 0 || sz + 16 * scale < 0 || sx > size || sz > size) continue;
				float rx = Math.max(0, sx), rz = Math.max(0, sz);
				float rw = Math.min(size, sx + 16 * scale) - rx, rh = Math.min(size, sz + 16 * scale) - rz;
				Render2D.rect(x + rx, y + rz, rw, rh, 0x55E040FB);
			}
		}
		// other players
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p == mc.player) continue;
			float sx = (float) ((p.posX - ox) * scale), sz = (float) ((p.posZ - oz) * scale);
			if (sx < 0 || sz < 0 || sx > size || sz > size) continue;
			boolean friend = Borealis.instance.friends.isFriend(p.getName());
			Render2D.circle(x + sx, y + sz, 2.6F, 0xFF000000);
			Render2D.circle(x + sx, y + sz, 2.0F, friend ? 0xFF4ADE80 : 0xFFF87171);
		}
		// waypoints (pinned to the edge when they're off the map)
		for (Waypoint w : Borealis.instance.waypoints.all()) {
			if (!w.visible || w.dimension != mc.player.dimension) continue;
			float sx = (float) ((w.x + 0.5 - ox) * scale), sz = (float) ((w.z + 0.5 - oz) * scale);
			sx = Math.max(3, Math.min(size - 3, sx));
			sz = Math.max(3, Math.min(size - 3, sz));
			float wx = x + sx, wy = y + sz;
			Render2D.quad(wx, wy - 3.2F, wx - 3.2F, wy, wx, wy + 3.2F, wx + 3.2F, wy, 0xFF000000);
			Render2D.quad(wx, wy - 2.4F, wx - 2.4F, wy, wx, wy + 2.4F, wx + 2.4F, wy, w.color | 0xFF000000);
		}
		// you: an arrow pointing where you look
		float pxs = x + (float) ((px - ox) * scale), pzs = y + (float) ((pz - oz) * scale);
		double a = Math.toRadians(mc.player.rotationYaw);
		float fx = (float) -Math.sin(a), fz = (float) Math.cos(a); // facing direction on the map
		float lx = -fz, lz = fx;
		Render2D.triangle(pxs + fx * 5, pzs + fz * 5, pxs - fx * 3 + lx * 3.5F, pzs - fz * 3 + lz * 3.5F,
				pxs - fx * 3 - lx * 3.5F, pzs - fz * 3 - lz * 3.5F, 0xFFFFFFFF);
		Render2D.circle(pxs, pzs, 1.2F, Theme.accent());
		// north marker and coordinates
		Render2D.roundedRect(cx - 5, y - 1, 10, 9, 3, Render2D.alpha(Theme.PANEL, 0.9F));
		Render2D.textScaled("N", cx - Render2D.widthF("N") * 0.35F, y + 1, 0.7F, 0xFFFF6B6B);
		String coords = (int) Math.floor(mc.player.posX) + ", " + (int) Math.floor(mc.player.posZ);
		float tw = Render2D.widthF(coords) * 0.65F;
		Render2D.roundedRect(cx - tw / 2 - 3, y + size - 9, tw + 6, 9, 3, Render2D.alpha(Theme.PANEL, 0.85F));
		Render2D.textScaled(coords, cx - tw / 2, y + size - 7.5F, 0.65F, Theme.TEXT);
		GlStateManager.enableBlend();
	}
}
