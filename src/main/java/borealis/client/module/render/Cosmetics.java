package borealis.client.module.render;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Cosmetics on your own player (and optionally your friends): a cape, wings, a halo and
 * hats, each in your own colour from the colour wheel (animated if you like). Only you
 * see them - they're drawn by your client - in third person (F5) and in your inventory.
 */
public class Cosmetics extends Module {

	public static Cosmetics INSTANCE;

	final Setting cape = addMode("Cape", "Aurora", "None", "Solid", "Aurora", "Stripes", "Galaxy", "Flame");
	final Setting capeColour = addColor("Cape colour", 0x8B5CF6);
	final Setting wings = addMode("Wings", "None", "None", "Angel", "Dragon", "Butterfly");
	final Setting wingsColour = addColor("Wings colour", 0xF5F5FF);
	final Setting wingsSpeed = addSlider("Wings flap speed", 1.0, 0.2, 3.0, false);
	final Setting halo = addCheck("Halo", false);
	final Setting haloColour = addColor("Halo colour", 0xFACC15);
	final Setting hat = addMode("Hat", "None", "None", "Top hat", "Crown", "Party hat", "Horns", "Cat ears", "Witch hat", "Headphones");
	final Setting hatColour = addColor("Hat colour", 0x1A1A1A);
	final Setting pet = addMode("Pet", "None", "None", "Orb", "Cube buddy", "Mini ghast");
	final Setting petColour = addColor("Pet colour", 0x22D3EE);
	final Setting friends = addCheck("Show on friends too", false);
	final Setting wavy = addCheck("Cape: wavy", true);
	final Setting wave = addSlider("Cape: wave strength", 1.0, 0.2, 2.0, false);
	final Setting wavyAll = addCheck("Wavy capes on all players", true);
	final Setting share = addCheck("Share: others see mine", true);
	final Setting showOthers = addCheck("Share: show other players'", true);

	public Cosmetics() {
		super("Cosmetics", "Capes, wings, halos and hats on your player (only you see them)", Category.RENDER);
		INSTANCE = this;
	}

	/** LayerCape: give real (texture) capes the wavy physics too? Works with Cosmetics off. */
	public static boolean wavyCapes() {
		return INSTANCE != null && INSTANCE.wavyAll.getValBoolean();
	}

	public static float waveStrength() {
		return INSTANCE == null ? 1.0F : (float) INSTANCE.wave.getValDouble();
	}

	/** Draw cosmetics on this player? */
	public static boolean shows(EntityPlayer p) {
		return lookFor(p) != null;
	}

	/** LayerCape: our cape replaces the normal one. */
	public static boolean replacesCape(EntityPlayer p) {
		Look l = lookFor(p);
		return l != null && !l.cape.equals("None");
	}

	// ---- a look: your cosmetics, or another Borealis player's -------------------------------

	/** Everything needed to draw someone's cosmetics. */
	public static final class Look {
		String cape = "None", wings = "None", hat = "None", pet = "None";
		boolean halo, wavy = true;
		double wingsSpeed = 1, wave = 1;
		Setting capeColour = Setting.color("c", null, 0x8B5CF6), wingsColour = Setting.color("w", null, 0xF5F5FF),
				haloColour = Setting.color("h", null, 0xFACC15), hatColour = Setting.color("t", null, 0x1A1A1A), petColour = Setting.color("p", null, 0x22D3EE);

		org.json.JSONObject toJson() {
			return new org.json.JSONObject().put("cape", cape).put("cc", capeColour.encodeColor()).put("wings", wings).put("wc", wingsColour.encodeColor())
					.put("ws", wingsSpeed).put("halo", halo).put("hc", haloColour.encodeColor()).put("hat", hat).put("tc", hatColour.encodeColor())
					.put("pet", pet).put("pc", petColour.encodeColor()).put("wavy", wavy).put("wave", wave);
		}

		private static String pick(Setting allowed, String v) {
			return allowed.getOptions().contains(v) ? v : "None";
		}

		static Look fromJson(org.json.JSONObject j) {
			Cosmetics c = INSTANCE;
			Look l = new Look();
			l.cape = pick(c.cape, j.optString("cape"));
			l.wings = pick(c.wings, j.optString("wings"));
			l.hat = pick(c.hat, j.optString("hat"));
			l.pet = pick(c.pet, j.optString("pet"));
			l.halo = j.optBoolean("halo");
			l.wavy = j.optBoolean("wavy", true);
			l.wingsSpeed = Math.max(0.2, Math.min(3, j.optDouble("ws", 1)));
			l.wave = Math.max(0.2, Math.min(2, j.optDouble("wave", 1)));
			l.capeColour.decodeColor(j.optString("cc"));
			l.wingsColour.decodeColor(j.optString("wc"));
			l.haloColour.decodeColor(j.optString("hc"));
			l.hatColour.decodeColor(j.optString("tc"));
			l.petColour.decodeColor(j.optString("pc"));
			return l;
		}
	}

	/** Your own look, straight from the settings. */
	Look mine() {
		Look l = new Look();
		l.cape = cape.getValString(); l.wings = wings.getValString(); l.hat = hat.getValString(); l.pet = pet.getValString();
		l.halo = halo.getValBoolean(); l.wavy = wavy.getValBoolean(); l.wingsSpeed = wingsSpeed.getValDouble(); l.wave = wave.getValDouble();
		l.capeColour = capeColour; l.wingsColour = wingsColour; l.haloColour = haloColour; l.hatColour = hatColour; l.petColour = petColour;
		return l;
	}

	/** Other Borealis players on this server (lower-case name -> their look). */
	private static final java.util.Map<String, Look> others = new java.util.HashMap<String, Look>();

	/** The look to draw on this player, or null for none. */
	public static Look lookFor(EntityPlayer p) {
		Cosmetics c = INSTANCE;
		if (c == null || !c.isToggled() || p == null || p.isInvisible()) return null;
		if (p == mc.player) return c.mine();
		String name = p.getName().toLowerCase();
		if (c.showOthers.getValBoolean() && others.containsKey(name)) return others.get(name);
		if (c.friends.getValBoolean() && Borealis.instance.friends.isFriend(p.getName())) return c.mine();
		return null;
	}

	// sharing: each server has its own topic on the friends relay; Borealis players there post their look
	private String topic = "", lastSent = "";
	private long lastSentAt, changedAt;

	private static String relay() {
		borealis.client.module.misc.Friends f = borealis.client.module.misc.Friends.INSTANCE;
		return f != null ? f.server : borealis.client.module.misc.Friends.DEFAULT_SERVER;
	}

	@Override
	public void onUpdate() {
		net.minecraft.client.multiplayer.ServerData sd = mc.getCurrentServerData();
		String host = sd == null || mc.world == null || mc.isSingleplayer() ? "" : borealis.client.module.misc.Friends.niceServer(sd.serverIP);
		String want = host.isEmpty() ? "" : "bcc1-" + Integer.toHexString(host.hashCode());
		if (!want.equals(topic)) {
			topic = want;
			others.clear();
			lastSent = "";
			if (topic.isEmpty()) net.lax1dude.eaglercraft.internal.PlatformRuntime.bcNetClose("cos");
			else net.lax1dude.eaglercraft.internal.PlatformRuntime.bcNetOpen("cos", relay() + "/" + topic + "/sse?since=12h");
		}
		borealis.client.module.misc.Friends f = borealis.client.module.misc.Friends.INSTANCE;
		if (f == null || !f.isToggled()) { // Friends isn't reading the relay: read the cosmetics ourselves
			for (int i = 0; i < 20; i++) {
				String ev = net.lax1dude.eaglercraft.internal.PlatformRuntime.bcNetPoll();
				if (ev == null) break;
				try {
					org.json.JSONObject e = new org.json.JSONObject(ev);
					if (e.optString("topic").startsWith("bcc1-")) onShared(new org.json.JSONObject(e.optString("m")));
				} catch (RuntimeException ignored) {
				}
			}
		}
		if (topic.isEmpty() || !share.getValBoolean() || mc.player == null) return;
		String me = mine().toJson().toString();
		long now = System.currentTimeMillis();
		if (!me.equals(lastSent) && changedAt == 0) changedAt = now;
		boolean changedLongEnough = changedAt != 0 && now - changedAt > 2500; // after you stop fiddling with settings
		if (changedLongEnough || now - lastSentAt > 10 * 60 * 1000L) {
			changedAt = 0;
			lastSent = me;
			lastSentAt = now;
			org.json.JSONObject o = new org.json.JSONObject().put("n", mc.player.getName()).put("c", new org.json.JSONObject(me));
			net.lax1dude.eaglercraft.internal.PlatformRuntime.bcNetPost(relay() + "/" + topic, o.toString());
		}
	}

	/** A look someone posted on this server's topic (from the relay). */
	public static void onShared(org.json.JSONObject p) {
		if (INSTANCE == null || mc.player == null) return;
		String name = p.optString("n");
		if (!name.matches("[A-Za-z0-9_]{1,16}") || name.equalsIgnoreCase(mc.player.getName())) return;
		org.json.JSONObject c = p.optJSONObject("c");
		if (c == null) return;
		if (others.size() > 300) others.clear();
		others.put(name.toLowerCase(), Look.fromJson(c));
	}

	// ---- drawing helpers (pixel units, y points down like the player model) ------------------

	static void begin() {
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1, 1, 1, 1);
	}

	static void end() {
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.enableCull();
		GlStateManager.enableLighting();
		GlStateManager.enableTexture2D();
	}

	static WorldRenderer quads() {
		WorldRenderer b = Tessellator.getInstance().getBuffer();
		b.begin(7, DefaultVertexFormats.POSITION_COLOR);
		return b;
	}

	static void draw() {
		Tessellator.getInstance().draw();
	}

	/**
	 * While a wavy cape is drawn: every point is moved onto the bent chain from
	 * {@link borealis.client.util.CapeSim} (row joints in nodeY/nodeZ,
	 * the cape's thickness direction in normY/normZ, interpolated between joints).
	 */
	static boolean waveOn;
	static final float[] nodeY = new float[17], nodeZ = new float[17], normY = new float[17], normZ = new float[17];

	static void bend(float[] angle) {
		float[] dy = new float[16], dz = new float[16];
		nodeY[0] = 0; nodeZ[0] = 0;
		for (int i = 0; i < 16; i++) {
			float r = (angle[i] - angle[0]) * 0.017453292F;
			dy[i] = (float) Math.cos(r);
			dz[i] = -(float) Math.sin(r);
			nodeY[i + 1] = nodeY[i] + dy[i];
			nodeZ[i + 1] = nodeZ[i] + dz[i];
		}
		for (int k = 0; k <= 16; k++) { // the thickness direction at each joint: between the two rows' normals
			float ny = 0, nz = 0;
			if (k > 0) { ny += -dz[k - 1]; nz += dy[k - 1]; }
			if (k < 16) { ny += -dz[k]; nz += dy[k]; }
			float l = (float) Math.sqrt(ny * ny + nz * nz);
			normY[k] = l > 0 ? ny / l : 0; normZ[k] = l > 0 ? nz / l : 1;
		}
	}

	static void v(WorldRenderer b, float x, float y, float z, int argb) {
		if (waveOn) {
			int k = Math.max(0, Math.min(15, (int) Math.floor(y)));
			float f = Math.max(0, Math.min(1, y - k));
			float py = nodeY[k] + (nodeY[k + 1] - nodeY[k]) * f, pz = nodeZ[k] + (nodeZ[k + 1] - nodeZ[k]) * f;
			float ny = normY[k] + (normY[k + 1] - normY[k]) * f, nz = normZ[k] + (normZ[k + 1] - normZ[k]) * f;
			float yy = py + z * ny;
			z = pz + z * nz;
			y = yy;
		}
		b.pos(x, y, z).color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255).endVertex();
	}

	/** Darken (or lighten above 1) a colour, keeping alpha. */
	static int shade(int argb, float f) {
		int r = Math.min(255, (int) (((argb >> 16) & 255) * f)), g = Math.min(255, (int) (((argb >> 8) & 255) * f)),
				bl = Math.min(255, (int) ((argb & 255) * f));
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | bl;
	}

	/** A box, colour top -> bottom, faces shaded for a 3D look. */
	static void box(WorldRenderer b, float x1, float y1, float z1, float x2, float y2, float z2, int top, int bottom) {
		if (waveOn && y2 - y1 > 1.01F) { // cut tall boxes into 1-pixel rows so they can bend
			for (float y = y1; y < y2 - 0.001F; y += 1F) {
				float ya = y, yb = Math.min(y + 1F, y2);
				box(b, x1, ya, z1, x2, yb, z2, mixArgb(top, bottom, (ya - y1) / (y2 - y1)), mixArgb(top, bottom, (yb - y1) / (y2 - y1)));
			}
			return;
		}
		int tN = shade(top, 0.85F), bN = shade(bottom, 0.85F), tE = shade(top, 0.7F), bE = shade(bottom, 0.7F);
		// up / down
		v(b, x1, y1, z1, top); v(b, x2, y1, z1, top); v(b, x2, y1, z2, top); v(b, x1, y1, z2, top);
		int dn = shade(bottom, 0.55F);
		v(b, x1, y2, z1, dn); v(b, x1, y2, z2, dn); v(b, x2, y2, z2, dn); v(b, x2, y2, z1, dn);
		// north / south
		v(b, x1, y1, z1, tN); v(b, x1, y2, z1, bN); v(b, x2, y2, z1, bN); v(b, x2, y1, z1, tN);
		v(b, x1, y1, z2, tN); v(b, x2, y1, z2, tN); v(b, x2, y2, z2, bN); v(b, x1, y2, z2, bN);
		// west / east
		v(b, x1, y1, z1, tE); v(b, x1, y1, z2, tE); v(b, x1, y2, z2, bE); v(b, x1, y2, z1, bE);
		v(b, x2, y1, z1, tE); v(b, x2, y2, z1, bE); v(b, x2, y2, z2, bE); v(b, x2, y1, z2, tE);
	}

	static void tri(WorldRenderer b, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int c1, int c2, int c3) {
		v(b, x1, y1, z1, c1); v(b, x2, y2, z2, c2); v(b, x3, y3, z3, c3); v(b, x3, y3, z3, c3);
	}

	static int mixArgb(int a, int b, float f) {
		int al = (int) (((a >>> 24) & 255) * (1 - f) + ((b >>> 24) & 255) * f);
		return (al << 24) | Setting.mix(a, b, f);
	}

	static int opaque(int rgb) {
		return 0xFF000000 | (rgb & 0xFFFFFF);
	}

	static float time() {
		return (System.currentTimeMillis() % 1000000L) / 1000.0F;
	}

	// ---- the cosmetics (called by CosmeticsLayer with the matrix in the right body part) -----

	/** Cape space: like the normal cape (box x -5..5, y 0..16, z -1..0). */
	void drawCape(Look L, float motion, float[] bentRows) {
		String s = L.cape;
		if (s.equals("None")) return;
		waveOn = L.wavy && bentRows != null;
		if (waveOn) bend(bentRows);
		begin();
		WorldRenderer b = quads();
		float t = time();
		if (s.equals("Aurora")) {
			for (int i = 0; i < 10; i++) { // ten 1-pixel columns, each drifting between green and violet
				float k = 0.5F + 0.5F * (float) Math.sin(t * 1.3F + i * 0.55F);
				int top = opaque(borealis.client.util.RenderUtil.hsb(0.36F + 0.42F * k, 0.75F, 1.0F));
				box(b, -5 + i, 0, -1, -4 + i, 16, 0, top, 0xFF0B1030);
			}
		} else if (s.equals("Galaxy")) {
			for (int i = 0; i < 10; i++) { // deep space, a slow purple-blue drift
				float k = 0.5F + 0.5F * (float) Math.sin(t * 0.6F + i * 0.4F);
				int top = opaque(borealis.client.util.RenderUtil.hsb(0.66F + 0.12F * k, 0.8F, 0.35F + 0.15F * k));
				box(b, -5 + i, 0, -1, -4 + i, 16, 0, top, 0xFF05030E);
			}
			for (int i = 0; i < 14; i++) { // twinkling stars, always in the same spots
				float sx = -4.6F + ((i * 37) % 92) / 10F, sy = 0.6F + ((i * 53) % 146) / 10F;
				float tw = 0.35F + 0.65F * Math.abs((float) Math.sin(t * 2.2F + i * 1.7F));
				int c = 0xFF000000 | (int) (255 * tw) << 16 | (int) (255 * tw) << 8 | (int) (255 * Math.min(1F, tw + 0.15F));
				box(b, sx, sy, -1.05F, sx + 0.45F, sy + 0.45F, 0.05F, c, c);
			}
		} else if (s.equals("Flame")) {
			for (int i = 0; i < 10; i++) { // flames licking up from the bottom
				float flick = (float) (Math.sin(t * 7.0F + i * 1.3F) * 0.5 + Math.sin(t * 11.0F + i * 2.1F) * 0.5);
				float y0 = 3.5F + flick * 2.2F + ((i * 7) % 3);
				box(b, -5 + i, 0, -1, -4 + i, y0, 0, 0xFF2A0A04, 0xFF5A1606);
				box(b, -5 + i, y0, -1, -4 + i, 16, 0, 0xFFFFC23A, 0xFFE0300B);
			}
		} else if (s.equals("Stripes")) {
			for (int i = 0; i < 4; i++) {
				int c = L.capeColour.color(i * 250L);
				box(b, -5, i * 4, -1, 5, i * 4 + 4, 0, opaque(i % 2 == 0 ? c : shade(c, 0.45F)), opaque(i % 2 == 0 ? shade(c, 0.85F) : shade(c, 0.4F)));
			}
		} else {
			int c = L.capeColour.color();
			box(b, -5, 0, -1, 5, 16, 0, opaque(c), opaque(shade(c, 0.6F)));
		}
		draw();
		end();
		waveOn = false;
	}

	/** Body space (pixels, body box x -4..4, y 0..12, z -2..2; behind you is +z). */
	void drawWings(Look L, EntityPlayer p) {
		String s = L.wings;
		if (s.equals("None")) return;
		float t = time() * (float) L.wingsSpeed;
		boolean flying = !p.onGround;
		float flap = (float) Math.sin(t * (flying ? 6.0F : 2.2F)) * (flying ? 28.0F : 12.0F) + (p.isSneaking() ? 10 : 22);
		int c = L.wingsColour.color();
		boolean dragon = s.equals("Dragon");
		// outline of one wing (x out, y down), from the shoulder
		if (s.equals("Butterfly")) {
			drawButterfly(p, t, c);
			return;
		}
		float[][] pts = dragon
				? new float[][] { { 0, 0 }, { 6, -6 }, { 14, -8 }, { 18, -4 }, { 15, 0 }, { 16, 6 }, { 11, 4 }, { 10, 10 }, { 6, 7 }, { 3, 11 } }
				: new float[][] { { 0, 0 }, { 5, -5 }, { 12, -7 }, { 17, -5 }, { 18, -1 }, { 15, 3 }, { 14, 8 }, { 10, 9 }, { 7, 13 }, { 3, 11 } };
		int root = (dragon ? 0xF0000000 : 0xE6000000) | (shade(c, dragon ? 0.55F : 0.92F) & 0xFFFFFF);
		int tip = (dragon ? 0xF0000000 : 0xC8000000) | (c & 0xFFFFFF);
		begin();
		for (int side = -1; side <= 1; side += 2) {
			GlStateManager.pushMatrix();
			GlStateManager.translate(side * 1.5F, 3.0F, 2.6F);
			GlStateManager.rotate(side * -flap, 0, 1, 0); // fold back behind you as they flap
			GlStateManager.rotate(side * -8, 0, 0, 1);
			WorldRenderer b = quads();
			for (int i = 1; i < pts.length - 1; i++) {
				tri(b, 0, 0, 0, side * pts[i][0], pts[i][1], 0, side * pts[i + 1][0], pts[i + 1][1], 0, root, tip, tip);
			}
			if (dragon) { // bones
				for (int i : new int[] { 2, 4, 6, 8 }) {
					float x = side * pts[i][0], y = pts[i][1];
					float nx = -y, ny = x; // thin strip along the bone
					float l = (float) Math.sqrt(nx * nx + ny * ny) * 2.2F;
					nx /= l;
					ny /= l;
					int bone = opaque(shade(c, 0.35F));
					v(b, nx, ny, -0.05F, bone); v(b, x + nx, y + ny, -0.05F, bone); v(b, x - nx, y - ny, -0.05F, bone); v(b, -nx, -ny, -0.05F, bone);
				}
			}
			draw();
			GlStateManager.popMatrix();
		}
		end();
	}

	private void drawButterfly(EntityPlayer p, float t, int c) {
		float flap = (float) Math.abs(Math.sin(t * (p.onGround ? 3.0F : 9.0F))) * 55.0F + 10.0F;
		int edge = opaque(shade(c, 0.45F)), mid = 0xD0000000 | (c & 0xFFFFFF);
		int glow = 0xC0000000 | (borealis.client.util.RenderUtil.hsb(Setting.toHsv(c)[0] + 0.12F, 0.7F, 1F) & 0xFFFFFF);
		begin();
		for (int side = -1; side <= 1; side += 2) {
			GlStateManager.pushMatrix();
			GlStateManager.translate(side * 0.8F, 4.0F, 2.6F);
			GlStateManager.rotate(side * -flap, 0, 1, 0);
			WorldRenderer b = quads();
			// upper and lower wing: fans of triangles around the body
			float[][] up = { { 0, 0 }, { 4, -7 }, { 10, -10 }, { 14, -8 }, { 13, -3 }, { 8, 1 } };
			float[][] lo = { { 0, 1 }, { 7, 2 }, { 10, 6 }, { 8, 10 }, { 4, 9 }, { 1, 5 } };
			for (float[][] w : new float[][][] { up, lo }) {
				for (int i = 1; i < w.length - 1; i++) {
					tri(b, side * w[0][0], w[0][1], 0, side * w[i][0], w[i][1], 0, side * w[i + 1][0], w[i + 1][1], 0, edge, mid, glow);
				}
			}
			draw();
			GlStateManager.popMatrix();
		}
		end();
	}

	/** Model space, at the body: a pet floating at your shoulder. */
	void drawPet(Look L, EntityPlayer p) {
		String s = L.pet;
		if (s.equals("None")) return;
		float t = time();
		int c = opaque(L.petColour.color());
		GlStateManager.pushMatrix();
		GlStateManager.translate(11.0F, -4.0F + (float) Math.sin(t * 2.4F) * 1.2F, 3.0F);
		GlStateManager.rotate((t * 40.0F) % 360.0F, 0, 1, 0);
		begin();
		WorldRenderer b = quads();
		if (s.equals("Orb")) {
			box(b, -1.6F, -1.6F, -1.6F, 1.6F, 1.6F, 1.6F, shade(c, 1.3F), c);
			int halo = 0x40000000 | (c & 0xFFFFFF);
			box(b, -2.6F, -2.6F, -2.6F, 2.6F, 2.6F, 2.6F, halo, halo);
		} else if (s.equals("Cube buddy")) {
			box(b, -2.5F, -2.5F, -2.5F, 2.5F, 2.5F, 2.5F, c, shade(c, 0.75F));
			box(b, -1.6F, -1.0F, -2.6F, -0.6F, 0.2F, -2.5F, 0xFF101010, 0xFF101010); // eyes
			box(b, 0.6F, -1.0F, -2.6F, 1.6F, 0.2F, -2.5F, 0xFF101010, 0xFF101010);
		} else if (s.equals("Mini ghast")) {
			int w = 0xFFF0F0F0;
			box(b, -3F, -3F, -3F, 3F, 3F, 3F, w, 0xFFD8D8D8);
			box(b, -2F, -0.6F, -3.1F, -0.8F, 0.6F, -3F, 0xFF2A2A2A, 0xFF2A2A2A);
			box(b, 0.8F, -0.6F, -3.1F, 2F, 0.6F, -3F, 0xFF2A2A2A, 0xFF2A2A2A);
			box(b, -1F, 1.4F, -3.1F, 1F, 2F, -3F, 0xFF2A2A2A, 0xFF2A2A2A);
			for (int i = 0; i < 4; i++) { // dangling tentacles
				float tx = -2.2F + i * 1.5F, len = 2.5F + (float) Math.sin(t * 3F + i) * 0.8F;
				box(b, tx - 0.35F, 3F, -0.35F, tx + 0.35F, 3F + len, 0.35F, w, 0xFFCFCFCF);
			}
		}
		draw();
		end();
		GlStateManager.popMatrix();
	}

	/** Head space (pixels, head box x -4..4, y -8..0, z -4..4). */
	void drawHalo(Look L) {
		if (!L.halo) return;
		float t = time();
		String h = L.hat; // float above whatever hat you wear
		float top = h.equals("Top hat") ? -17.5F : h.equals("Party hat") ? -20.5F : h.equals("Witch hat") ? -21.5F : h.equals("Crown") || h.equals("Horns") || h.equals("Cat ears") ? -14.5F : -11.5F;
		float y = top + (float) Math.sin(t * 2.0F) * 0.5F;
		int c = L.haloColour.color();
		begin();
		WorldRenderer b = quads();
		ring(b, y, 3.9F, 5.1F, opaque(c));
		ring(b, y, 3.2F, 5.8F, 0x40000000 | (c & 0xFFFFFF)); // soft glow
		draw();
		end();
	}

	private static void ring(WorldRenderer b, float y, float r1, float r2, int c) {
		int n = 32;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
			float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
			v(b, c0 * r1, y, s0 * r1, c); v(b, c0 * r2, y, s0 * r2, c); v(b, c1 * r2, y, s1 * r2, c); v(b, c1 * r1, y, s1 * r1, c);
		}
	}

	/** Head space. */
	void drawHat(Look L) {
		String s = L.hat;
		if (s.equals("None")) return;
		int c = opaque(L.hatColour.color());
		begin();
		WorldRenderer b = quads();
		if (s.equals("Top hat")) {
			box(b, -5.5F, -8.7F, -5.5F, 5.5F, -8.0F, 5.5F, c, c);
			box(b, -3.6F, -15.5F, -3.6F, 3.6F, -8.7F, 3.6F, c, shade(c, 0.9F));
			box(b, -3.75F, -10.2F, -3.75F, 3.75F, -8.7F, 3.75F, 0xFFC0263A, 0xFF9B1C2E); // band
		} else if (s.equals("Crown")) {
			float y0 = -9.6F, y1 = -8.0F;
			box(b, -4.3F, y0, -4.3F, 4.3F, y1, -3.6F, c, shade(c, 0.8F));
			box(b, -4.3F, y0, 3.6F, 4.3F, y1, 4.3F, c, shade(c, 0.8F));
			box(b, -4.3F, y0, -3.6F, -3.6F, y1, 3.6F, c, shade(c, 0.8F));
			box(b, 3.6F, y0, -3.6F, 4.3F, y1, 3.6F, c, shade(c, 0.8F));
			for (int i = -1; i <= 1; i++) { // points on every side
				box(b, i * 2.6F - 0.6F, -11.6F, -4.3F, i * 2.6F + 0.6F, y0, -3.6F, c, c);
				box(b, i * 2.6F - 0.6F, -11.6F, 3.6F, i * 2.6F + 0.6F, y0, 4.3F, c, c);
				box(b, -4.3F, -11.6F, i * 2.6F - 0.6F, -3.6F, y0, i * 2.6F + 0.6F, c, c);
				box(b, 3.6F, -11.6F, i * 2.6F - 0.6F, 4.3F, y0, i * 2.6F + 0.6F, c, c);
			}
			box(b, -0.6F, -9.2F, -4.5F, 0.6F, -8.4F, -4.2F, 0xFFE11D48, 0xFFB0102F); // gem
		} else if (s.equals("Party hat")) {
			float base = -8.0F, apex = -17.0F, r = 3.4F;
			float[][] corners = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
			for (int i = 0; i < 4; i++) {
				float[] a = corners[i], d = corners[(i + 1) % 4];
				int side = i % 2 == 0 ? c : 0xFFF5F5F5;
				tri(b, a[0], base, a[1], d[0], base, d[1], 0, apex, 0, shade(side, 0.85F), shade(side, 0.85F), side);
			}
			box(b, -0.9F, apex - 1.6F, -0.9F, 0.9F, apex + 0.2F, 0.9F, 0xFFFFFFFF, 0xFFE5E5E5); // pompom
		} else if (s.equals("Cat ears")) {
			for (int side = -1; side <= 1; side += 2) {
				float x0 = side * 3.8F, x1 = side * 0.8F;
				tri(b, x0, -8F, -1F, x1, -8F, -1F, side * 2.6F, -11.5F, -1F, c, c, shade(c, 1.2F));
				tri(b, x0, -8F, 1F, x1, -8F, 1F, side * 2.6F, -11.5F, 1F, c, c, shade(c, 1.2F));
				tri(b, x0, -8F, -1F, x0, -8F, 1F, side * 2.6F, -11.5F, 0F, shade(c, 0.8F), shade(c, 0.8F), c);
				tri(b, x1, -8F, -1F, x1, -8F, 1F, side * 2.6F, -11.5F, 0F, shade(c, 0.8F), shade(c, 0.8F), c);
				int pink = 0xFFF9A8D4; // inner ear
				tri(b, side * 3.3F, -8.1F, -1.05F, side * 1.3F, -8.1F, -1.05F, side * 2.6F, -10.6F, -1.05F, pink, pink, pink);
			}
		} else if (s.equals("Witch hat")) {
			box(b, -6.5F, -8.6F, -6.5F, 6.5F, -8.0F, 6.5F, c, c);
			float base = -8.6F, r = 3.8F;
			float[][] corners = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
			for (int i = 0; i < 4; i++) { // tall cone leaning back
				float[] a = corners[i], d = corners[(i + 1) % 4];
				tri(b, a[0], base, a[1], d[0], base, d[1], 0, -19F, 3.5F, shade(c, 0.85F), shade(c, 0.85F), shade(c, 1.15F));
			}
			box(b, -3.95F, -10.2F, -3.95F, 3.95F, -8.6F, 3.95F, 0xFF7C3AED, 0xFF5B21B6); // band
			box(b, -0.9F, -10F, -4.1F, 0.9F, -8.8F, -3.95F, 0xFFFACC15, 0xFFEAB308); // buckle
		} else if (s.equals("Headphones")) {
			for (int i = 0; i <= 8; i++) { // band over the top of the head
				double a = Math.PI * i / 8;
				float x = (float) Math.cos(a) * 4.6F, y = -4.5F - (float) Math.sin(a) * 4.6F;
				box(b, x - 0.55F, y - 0.55F, -0.6F, x + 0.55F, y + 0.55F, 0.6F, c, shade(c, 0.85F));
			}
			for (int side = -1; side <= 1; side += 2) { // ear cups
				box(b, side * 4.0F - (side > 0 ? 0 : 1.3F), -5.6F, -1.8F, side * 4.0F + (side > 0 ? 1.3F : 0), -2.2F, 1.8F, c, shade(c, 0.7F));
				box(b, side * 4.0F + (side > 0 ? 1.3F : -1.6F), -5.0F, -1.2F, side * 4.0F + (side > 0 ? 1.6F : -1.3F), -2.8F, 1.2F, 0xFF22D3EE, 0xFF06B6D4);
			}
		} else if (s.equals("Horns")) {
			for (int side = -1; side <= 1; side += 2) {
				float x = side * 3.0F, y = -8.0F;
				for (int i = 0; i < 5; i++) {
					float w = 1.3F - i * 0.2F;
					float nx = x + side * 0.7F, ny = y - 1.4F;
					box(b, Math.min(x, nx) - w / 2, ny, -1.5F - w / 2, Math.max(x, nx) + w / 2, y, -1.5F + w / 2, shade(c, 1.0F + i * 0.08F), c);
					x = nx;
					y = ny;
				}
			}
		}
		draw();
		end();
	}
}
