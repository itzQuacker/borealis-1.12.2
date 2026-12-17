package borealis.client.util;

import java.util.ArrayList;

import borealis.client.module.render.FPSBoost;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Sodium-style "only animate what you can see".
 *
 * While a chunk is built we note which animated block textures it uses. Every
 * frame the chunks on screen mark their textures as seen, and the texture
 * animation pass skips block textures that no chunk on screen uses. Water,
 * lava, fire and textures that only items use are never skipped.
 */
public final class AnimCulling {

	private static int frame;
	private static boolean collecting;
	private static final ArrayList<TextureAtlasSprite> found = new ArrayList<TextureAtlasSprite>();

	private AnimCulling() {
	}

	/** RenderChunk.rebuildChunk: a chunk starts building. */
	public static void beginChunk() {
		for (int i = 0, n = found.size(); i < n; i++) found.get(i).bcMark = false;
		found.clear();
		collecting = true;
	}

	/** BlockModelRenderer: one quad of the chunk being built. */
	public static void see(BakedQuad q) {
		if (!collecting) return;
		TextureAtlasSprite s = q.getSprite();
		if (s != null && s.bcAnimated && !s.bcMark) {
			s.bcMark = true;
			found.add(s);
		}
	}

	/** RenderChunk.rebuildChunk: the animated textures that chunk uses, or null. */
	public static TextureAtlasSprite[] endChunk() {
		collecting = false;
		int n = found.size();
		if (n == 0) return null;
		TextureAtlasSprite[] a = new TextureAtlasSprite[n];
		for (int i = 0; i < n; i++) {
			TextureAtlasSprite s = found.get(i);
			s.bcMark = false;
			s.bcInChunks = true;
			a[i] = s;
		}
		found.clear();
		return a;
	}

	/** RenderGlobal.setupTerrain: a new frame's list of visible chunks follows. */
	public static void nextFrame() {
		frame++;
	}

	/** RenderGlobal.setupTerrain: this chunk is on screen. */
	public static void markVisible(CompiledChunk c) {
		if (c == null) return;
		TextureAtlasSprite[] a = c.bcAnimated;
		if (a == null) return;
		int f = frame;
		for (int i = 0; i < a.length; i++) a[i].bcSeenFrame = f;
	}

	/** TextureMap.updateAnimations: false = nobody can see it, leave it paused. */
	public static boolean shouldAnimate(TextureAtlasSprite s) {
		if (!s.bcInChunks || !FPSBoost.animateVisibleOnly()) return true;
		return frame - s.bcSeenFrame <= 3;
	}
}
