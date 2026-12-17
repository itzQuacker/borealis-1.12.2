package borealis.client.ui;

import borealis.client.module.Module;

/**
 * A small vector icon for every module, drawn with Render2D (no image
 * files). {@link #draw} takes the icon centre and size; unknown modules fall
 * back to their category icon.
 */
public final class ModuleIcons {

	private ModuleIcons() {
	}

	public static void draw(Module m, float cx, float cy, float s, int fg, int bg) {
		if (ImageIcons.drawIfExists("mod/" + m.getName().toLowerCase(), cx, cy, s, fg)) return; // Higgsfield icons
		float h = s / 2, t = Math.max(0.9F, s * 0.11F); // half size, stroke width
		String n = m.getName();
		if (n.equals("KillAura")) {
			ring(cx, cy, h * 0.95F, t * 0.8F, fg, bg);
			Icons.sword(cx, cy, s * 0.62F, fg);
		} else if (n.equals("TriggerBot")) {
			crosshair(cx, cy, h, t, fg, bg);
			Render2D.circle(cx, cy, t * 0.9F, fg);
		} else if (n.equals("AimAssist")) {
			crosshair(cx, cy, h * 0.75F, t, fg, bg);
			Render2D.triangle(cx - h, cy - h * 0.25F, cx - h, cy + h * 0.25F, cx - h * 0.6F, cy, fg);
			Render2D.triangle(cx + h, cy - h * 0.25F, cx + h, cy + h * 0.25F, cx + h * 0.6F, cy, fg);
		} else if (n.equals("SilentAim") || n.equals("StreamerMode")) {
			Icons.eye(cx, cy, s, fg, bg);
			Render2D.line(cx - h * 0.85F, cy + h * 0.75F, cx + h * 0.85F, cy - h * 0.75F, t * 1.2F, bg);
			Render2D.line(cx - h * 0.85F, cy + h * 0.6F, cx + h * 0.85F, cy - h * 0.9F, t * 0.8F, fg);
		} else if (n.equals("HitFlick")) {
			Render2D.line(cx - h * 0.8F, cy + h * 0.6F, cx - h * 0.1F, cy - h * 0.2F, t, fg);
			Render2D.line(cx - h * 0.1F, cy - h * 0.2F, cx + h * 0.7F, cy - h * 0.5F, t, fg);
			Render2D.triangle(cx + h * 0.95F, cy - h * 0.6F, cx + h * 0.45F, cy - h * 0.85F, cx + h * 0.55F, cy - h * 0.2F, fg);
		} else if (n.equals("ShieldView")) { // shield with an up arrow
			shield(cx, cy, h, fg);
			Render2D.triangle(cx - h * 0.35F, cy - h * 0.05F, cx + h * 0.35F, cy - h * 0.05F, cx, cy - h * 0.55F, bg);
			Render2D.rect(cx - t / 2, cy - h * 0.1F, t, h * 0.45F, bg);
		} else if (n.equals("NoHurtCam")) { // heart with a strike-through
			Icons.heart(cx, cy, s * 0.8F, fg);
			Render2D.line(cx - h * 0.85F, cy + h * 0.75F, cx + h * 0.85F, cy - h * 0.75F, t * 1.4F, bg);
			Render2D.line(cx - h * 0.85F, cy + h * 0.6F, cx + h * 0.85F, cy - h * 0.9F, t * 0.8F, fg);
		} else if (n.equals("NoDynamicFOV")) { // fixed viewing cone
			Render2D.triangle(cx - h * 0.8F, cy, cx + h * 0.7F, cy - h * 0.7F, cx + h * 0.7F, cy + h * 0.7F, fg);
			Render2D.triangle(cx - h * 0.35F, cy, cx + h * 0.55F, cy - h * 0.42F, cx + h * 0.55F, cy + h * 0.42F, bg);
			Render2D.circle(cx - h * 0.8F, cy, t * 1.1F, fg);
		} else if (n.equals("AutoMace")) { // spiked mace head on a handle
			Render2D.line(cx - h * 0.75F, cy + h * 0.75F, cx + h * 0.05F, cy - h * 0.05F, t * 1.3F, fg);
			Render2D.circle(cx + h * 0.3F, cy - h * 0.3F, h * 0.42F, fg);
			for (int i = 0; i < 4; i++) {
				float a = (float) (i * Math.PI / 2 + Math.PI / 4);
				float sx = cx + h * 0.3F + (float) Math.cos(a) * h * 0.62F, sy = cy - h * 0.3F + (float) Math.sin(a) * h * 0.62F;
				Render2D.circle(sx, sy, h * 0.13F, fg);
			}
			Render2D.circle(cx + h * 0.3F, cy - h * 0.3F, h * 0.14F, bg);
		} else if (n.equals("WTap")) {
			float y0 = cy - h * 0.55F, y1 = cy + h * 0.55F;
			Render2D.line(cx - h * 0.8F, y0, cx - h * 0.4F, y1, t, fg);
			Render2D.line(cx - h * 0.4F, y1, cx, y0 + h * 0.3F, t, fg);
			Render2D.line(cx, y0 + h * 0.3F, cx + h * 0.4F, y1, t, fg);
			Render2D.line(cx + h * 0.4F, y1, cx + h * 0.8F, y0, t, fg);
		} else if (n.equals("NoMissDelay")) {
			ring(cx, cy, h * 0.85F, t, fg, bg);
			Render2D.line(cx, cy, cx, cy - h * 0.55F, t, fg);
			Render2D.line(cx, cy, cx + h * 0.4F, cy, t, fg);
		} else if (n.equals("NoJumpDelay")) {
			Render2D.triangle(cx - h * 0.6F, cy - h * 0.05F, cx + h * 0.6F, cy - h * 0.05F, cx, cy - h * 0.8F, fg);
			Render2D.rect(cx - t / 2, cy - h * 0.1F, t, h * 0.55F, fg);
			Render2D.rect(cx - h * 0.7F, cy + h * 0.65F, h * 1.4F, t, fg);
		} else if (n.equals("AutoCrystal") || n.equals("HitCrystal")) {
			Render2D.quad(cx, cy - h * 0.9F, cx - h * 0.65F, cy, cx, cy + h * 0.9F, cx + h * 0.65F, cy, fg);
			Render2D.quad(cx, cy - h * 0.45F, cx - h * 0.32F, cy, cx, cy + h * 0.45F, cx + h * 0.32F, cy, bg);
			if (n.equals("HitCrystal")) {
				Render2D.line(cx + h * 0.55F, cy - h * 0.75F, cx + h * 0.9F, cy - h * 0.95F, t * 0.8F, fg);
				Render2D.line(cx + h * 0.7F, cy - h * 0.35F, cx + h, cy - h * 0.35F, t * 0.8F, fg);
			}
		} else if (n.equals("AutoTotem")) {
			Render2D.roundedRect(cx - h * 0.35F, cy - h * 0.9F, h * 0.7F, h * 0.6F, h * 0.15F, fg); // head
			Render2D.roundedRect(cx - h * 0.3F, cy - h * 0.25F, h * 0.6F, h * 1.1F, h * 0.12F, fg); // body
			Render2D.triangle(cx - h * 0.3F, cy - h * 0.2F, cx - h * 0.95F, cy + h * 0.1F, cx - h * 0.3F, cy + h * 0.3F, fg);
			Render2D.triangle(cx + h * 0.3F, cy - h * 0.2F, cx + h * 0.95F, cy + h * 0.1F, cx + h * 0.3F, cy + h * 0.3F, fg);
			Render2D.rect(cx - h * 0.2F, cy - h * 0.7F, h * 0.12F, h * 0.12F, bg);
			Render2D.rect(cx + h * 0.08F, cy - h * 0.7F, h * 0.12F, h * 0.12F, bg);
		} else if (n.equals("AutoPot")) {
			Render2D.circle(cx, cy + h * 0.25F, h * 0.6F, fg);
			Render2D.rect(cx - h * 0.2F, cy - h * 0.6F, h * 0.4F, h * 0.5F, fg);
			Render2D.rect(cx - h * 0.3F, cy - h * 0.85F, h * 0.6F, h * 0.25F, fg);
			Render2D.circle(cx - h * 0.2F, cy + h * 0.1F, h * 0.14F, bg);
		} else if (n.equals("Velocity")) {
			shield(cx, cy, h, fg);
			Render2D.line(cx - h * 0.3F, cy - h * 0.1F, cx + h * 0.3F, cy - h * 0.1F, t, bg);
		} else if (n.equals("SpawnerProtect")) {
			shield(cx, cy, h, fg);
			for (int i = -1; i <= 1; i++) Render2D.rect(cx + i * h * 0.3F - t / 2, cy - h * 0.45F, t * 0.8F, h * 0.75F, bg);
		} else if (n.equals("Sprint")) {
			for (int i = 0; i < 3; i++) Render2D.rect(cx - h * 0.9F + i * h * 0.15F, cy - h * 0.5F + i * h * 0.5F, h * 0.75F, t, fg);
			Icons.chevrons(cx + h * 0.35F, cy, s * 0.55F, fg);
		} else if (n.equals("Fly")) {
			Render2D.line(cx - h * 0.9F, cy - h * 0.3F, cx, cy + h * 0.3F, t * 1.2F, fg);
			Render2D.line(cx, cy + h * 0.3F, cx + h * 0.9F, cy - h * 0.3F, t * 1.2F, fg);
			Render2D.line(cx - h * 0.6F, cy - h * 0.7F, cx, cy - h * 0.25F, t, fg);
			Render2D.line(cx, cy - h * 0.25F, cx + h * 0.6F, cy - h * 0.7F, t, fg);
		} else if (n.equals("Step")) {
			for (int i = 0; i < 3; i++) Render2D.rect(cx - h * 0.9F + i * h * 0.6F, cy + h * 0.6F - (i + 1) * h * 0.5F, h * 0.6F, (i + 1) * h * 0.5F, fg);
		} else if (n.equals("NoFall")) {
			Render2D.rect(cx - t / 2, cy - h * 0.9F, t, h * 0.9F, fg);
			Render2D.triangle(cx - h * 0.5F, cy - h * 0.1F, cx + h * 0.5F, cy - h * 0.1F, cx, cy + h * 0.45F, fg);
			Render2D.roundedRect(cx - h * 0.85F, cy + h * 0.6F, h * 1.7F, h * 0.3F, h * 0.15F, fg);
		} else if (n.equals("Scaffold") || n.equals("AutoBuilder")) {
			float b = h * 0.55F;
			Render2D.roundedRect(cx - b * 1.05F, cy, b, b * 0.9F, 1, fg);
			Render2D.roundedRect(cx + b * 0.05F, cy, b, b * 0.9F, 1, fg);
			Render2D.roundedRect(cx - b * 0.5F, cy - b, b, b * 0.9F, 1, fg);
		} else if (n.equals("AutoEat")) {
			Render2D.circle(cx - h * 0.25F, cy + h * 0.15F, h * 0.55F, fg);
			Render2D.circle(cx + h * 0.25F, cy + h * 0.15F, h * 0.55F, fg);
			Render2D.line(cx, cy - h * 0.35F, cx + h * 0.15F, cy - h * 0.85F, t, fg);
			Render2D.triangle(cx + h * 0.1F, cy - h * 0.55F, cx + h * 0.7F, cy - h * 0.85F, cx + h * 0.4F, cy - h * 0.4F, fg);
		} else if (n.equals("AutoArmor")) {
			Render2D.roundedRect(cx - h * 0.55F, cy - h * 0.45F, h * 1.1F, h * 1.3F, h * 0.2F, fg);
			Render2D.roundedRect(cx - h * 0.95F, cy - h * 0.75F, h * 0.6F, h * 0.55F, h * 0.15F, fg);
			Render2D.roundedRect(cx + h * 0.35F, cy - h * 0.75F, h * 0.6F, h * 0.55F, h * 0.15F, fg);
			Render2D.triangle(cx - h * 0.3F, cy - h * 0.75F, cx + h * 0.3F, cy - h * 0.75F, cx, cy - h * 0.35F, bg);
		} else if (n.equals("AutoXP")) {
			Render2D.circle(cx, cy, h * 0.75F, fg);
			Render2D.circle(cx - h * 0.25F, cy - h * 0.25F, h * 0.22F, bg);
		} else if (n.equals("FastPlace")) {
			Render2D.quad(cx + h * 0.2F, cy - h * 0.95F, cx - h * 0.6F, cy + h * 0.1F, cx - h * 0.05F, cy + h * 0.1F, cx + h * 0.35F, cy - h * 0.2F, fg);
			Render2D.quad(cx - h * 0.2F, cy + h * 0.95F, cx + h * 0.6F, cy - h * 0.1F, cx + h * 0.05F, cy - h * 0.1F, cx - h * 0.35F, cy + h * 0.2F, fg);
		} else if (n.equals("ClickGUI")) {
			Icons.gear(cx, cy, s, fg, bg);
		} else if (n.equals("HUD")) {
			ringRect(cx - h * 0.9F, cy - h * 0.75F, h * 1.8F, h * 1.5F, t, fg, bg);
			Render2D.rect(cx - h * 0.6F, cy - h * 0.45F, h * 0.5F, t, fg);
			Render2D.rect(cx + h * 0.15F, cy - h * 0.45F, h * 0.45F, t, fg);
			Render2D.rect(cx + h * 0.25F, cy - h * 0.15F, h * 0.35F, t, fg);
			Render2D.rect(cx - h * 0.6F, cy + h * 0.3F, h * 0.6F, t, fg);
		} else if (n.equals("ESP")) {
			ringRect(cx - h * 0.55F, cy - h * 0.85F, h * 1.1F, h * 1.7F, t, fg, bg);
			Render2D.circle(cx, cy - h * 0.35F, h * 0.2F, fg);
			Render2D.rect(cx - h * 0.15F, cy - h * 0.1F, h * 0.3F, h * 0.65F, fg);
		} else if (n.equals("Tracers")) {
			Render2D.line(cx, cy + h * 0.9F, cx - h * 0.8F, cy - h * 0.7F, t, fg);
			Render2D.line(cx, cy + h * 0.9F, cx + h * 0.1F, cy - h * 0.9F, t, fg);
			Render2D.line(cx, cy + h * 0.9F, cx + h * 0.85F, cy - h * 0.4F, t, fg);
		} else if (n.equals("StorageESP")) {
			chest(cx, cy, h, t, fg, bg);
		} else if (n.equals("FullBright")) {
			for (int i = 0; i < 8; i++) {
				double a = Math.PI * i / 4;
				Render2D.line(cx + (float) Math.cos(a) * h * 0.6F, cy + (float) Math.sin(a) * h * 0.6F,
						cx + (float) Math.cos(a) * h * 0.95F, cy + (float) Math.sin(a) * h * 0.95F, t, fg);
			}
			Render2D.circle(cx, cy, h * 0.42F, fg);
		} else if (n.equals("FPSBoost")) {
			for (int i = 0; i <= 6; i++) {
				double a = Math.PI + Math.PI * i / 6;
				Render2D.line(cx + (float) Math.cos(a) * h * 0.6F, cy + h * 0.25F + (float) Math.sin(a) * h * 0.6F,
						cx + (float) Math.cos(a) * h * 0.9F, cy + h * 0.25F + (float) Math.sin(a) * h * 0.9F, t * 0.8F, fg);
			}
			Render2D.line(cx, cy + h * 0.25F, cx + h * 0.5F, cy - h * 0.3F, t * 1.2F, fg);
			Render2D.circle(cx, cy + h * 0.25F, t * 1.3F, fg);
		} else if (n.equals("AreaMiner")) {
			Render2D.line(cx - h * 0.6F, cy + h * 0.8F, cx + h * 0.3F, cy - h * 0.3F, t * 1.2F, fg);
			Render2D.line(cx - h * 0.4F, cy - h * 0.75F, cx + h * 0.2F, cy - h * 0.55F, t * 1.4F, fg);
			Render2D.line(cx + h * 0.2F, cy - h * 0.55F, cx + h * 0.75F, cy + h * 0.05F, t * 1.4F, fg);
		} else if (n.equals("ChunkFinderV2") || n.equals("SusChunkFinderV2")) {
			float g = h * 0.55F;
			for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
				boolean hot = i == 2 && j == 0;
				Render2D.roundedRect(cx - h * 0.85F + i * g, cy - h * 0.85F + j * g, g - 1, g - 1, 0.8F, hot ? fg : Render2D.alpha(fg, 0.4F));
			}
			if (n.startsWith("Sus")) Icons.search(cx + h * 0.2F, cy + h * 0.25F, s * 0.65F, fg, bg);
		} else if (n.equals("TraderFinder")) {
			Render2D.roundedRect(cx - h * 0.55F, cy - h * 0.85F, h * 1.1F, h * 1.35F, h * 0.2F, fg);
			Render2D.roundedRect(cx - h * 0.15F, cy - h * 0.2F, h * 0.3F, h * 0.75F, h * 0.12F, bg); // big nose
			Render2D.rect(cx - h * 0.35F, cy - h * 0.45F, h * 0.18F, h * 0.12F, bg);
			Render2D.rect(cx + h * 0.17F, cy - h * 0.45F, h * 0.18F, h * 0.12F, bg);
		} else if (n.equals("AutoTrade")) {
			Render2D.rect(cx - h * 0.7F, cy - h * 0.4F, h * 1.2F, t, fg);
			Render2D.triangle(cx + h * 0.5F, cy - h * 0.7F, cx + h * 0.5F, cy - h * 0.1F, cx + h * 0.95F, cy - h * 0.4F, fg);
			Render2D.rect(cx - h * 0.5F, cy + h * 0.35F, h * 1.2F, t, fg);
			Render2D.triangle(cx - h * 0.5F, cy + h * 0.05F, cx - h * 0.5F, cy + h * 0.65F, cx - h * 0.95F, cy + h * 0.35F, fg);
		} else if (n.equals("AutoAuctionFlipper")) {
			Render2D.quad(cx - h * 0.9F, cy - h * 0.15F, cx - h * 0.15F, cy - h * 0.9F, cx + h * 0.9F, cy + h * 0.15F, cx + h * 0.15F, cy + h * 0.9F, fg);
			Render2D.circle(cx - h * 0.3F, cy - h * 0.3F, h * 0.15F, bg);
		} else if (n.equals("AutoSell")) {
			for (int i = 0; i < 3; i++) {
				Render2D.roundedRect(cx - h * 0.7F, cy + h * 0.45F - i * h * 0.45F, h * 1.4F, h * 0.4F, h * 0.2F, fg);
				Render2D.rect(cx - h * 0.5F, cy + h * 0.62F - i * h * 0.45F, h, t * 0.5F, bg);
			}
		} else if (n.equals("BoneDropper")) {
			Render2D.line(cx - h * 0.5F, cy + h * 0.5F, cx + h * 0.5F, cy - h * 0.5F, t * 1.6F, fg);
			Render2D.circle(cx - h * 0.75F, cy + h * 0.45F, h * 0.22F, fg);
			Render2D.circle(cx - h * 0.45F, cy + h * 0.75F, h * 0.22F, fg);
			Render2D.circle(cx + h * 0.75F, cy - h * 0.45F, h * 0.22F, fg);
			Render2D.circle(cx + h * 0.45F, cy - h * 0.75F, h * 0.22F, fg);
		} else if (n.equals("SpawnerFinder")) {
			ringRect(cx - h * 0.8F, cy - h * 0.8F, h * 1.6F, h * 1.6F, t, fg, bg);
			for (int i = 1; i <= 2; i++) Render2D.rect(cx - h * 0.8F + i * h * 0.53F - t / 2, cy - h * 0.8F, t, h * 1.6F, fg);
			Render2D.rect(cx - h * 0.8F, cy - t / 2, h * 1.6F, t, fg);
		} else if (n.equals("Waypoints")) {
			Render2D.circle(cx, cy - h * 0.25F, h * 0.55F, fg);
			Render2D.triangle(cx - h * 0.45F, cy, cx + h * 0.45F, cy, cx, cy + h * 0.9F, fg);
			Render2D.circle(cx, cy - h * 0.25F, h * 0.22F, bg);
		} else if (n.equals("AutoRespawn")) {
			Render2D.circle(cx - h * 0.32F, cy - h * 0.2F, h * 0.42F, fg);
			Render2D.circle(cx + h * 0.32F, cy - h * 0.2F, h * 0.42F, fg);
			Render2D.triangle(cx - h * 0.72F, cy, cx + h * 0.72F, cy, cx, cy + h * 0.8F, fg);
		} else {
			Icons.category(m.getCategory(), cx, cy, s, fg, bg);
		}
	}

	// ---- shared pieces ----------------------------------------------------------------

	private static void ring(float cx, float cy, float r, float t, int fg, int bg) {
		Render2D.circle(cx, cy, r, fg);
		Render2D.circle(cx, cy, r - t, bg);
	}

	private static void ringRect(float x, float y, float w, float h, float t, int fg, int bg) {
		Render2D.roundedRect(x, y, w, h, Math.min(w, h) * 0.18F, fg);
		Render2D.roundedRect(x + t, y + t, w - t * 2, h - t * 2, Math.max(0, Math.min(w, h) * 0.18F - t), bg);
	}

	private static void crosshair(float cx, float cy, float r, float t, int fg, int bg) {
		ring(cx, cy, r * 0.7F, t, fg, bg);
		Render2D.rect(cx - t / 2, cy - r, t, r * 0.45F, fg);
		Render2D.rect(cx - t / 2, cy + r * 0.55F, t, r * 0.45F, fg);
		Render2D.rect(cx - r, cy - t / 2, r * 0.45F, t, fg);
		Render2D.rect(cx + r * 0.55F, cy - t / 2, r * 0.45F, t, fg);
	}

	private static void shield(float cx, float cy, float h, int fg) {
		Render2D.roundedRect(cx - h * 0.7F, cy - h * 0.85F, h * 1.4F, h * 0.95F, h * 0.2F, fg);
		Render2D.triangle(cx - h * 0.7F, cy - h * 0.05F, cx + h * 0.7F, cy - h * 0.05F, cx, cy + h * 0.9F, fg);
	}

	private static void chest(float cx, float cy, float h, float t, int fg, int bg) {
		Render2D.roundedRect(cx - h * 0.85F, cy - h * 0.6F, h * 1.7F, h * 1.25F, h * 0.15F, fg);
		Render2D.rect(cx - h * 0.85F, cy - h * 0.15F, h * 1.7F, t, bg);
		Render2D.roundedRect(cx - h * 0.15F, cy - h * 0.3F, h * 0.3F, h * 0.4F, h * 0.08F, bg);
	}
}
