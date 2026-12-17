package net.minecraft.client.renderer.block.model;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;

public class BakedQuad {
	/**
	 * Joined 4 vertex records, each stores packed data according to the
	 * VertexFormat of the quad. Vanilla minecraft uses DefaultVertexFormats.BLOCK,
	 * Forge uses (usually) ITEM, use BakedQuad.getFormat() to get the correct
	 * format.
	 */
	protected final int[] vertexData;
	protected final int tintIndex;
	protected final EnumFacing face;
	protected final TextureAtlasSprite sprite;

	public BakedQuad(int[] vertexDataIn, int tintIndexIn, EnumFacing faceIn, TextureAtlasSprite spriteIn) {
		this.vertexData = vertexDataIn;
		this.tintIndex = tintIndexIn;
		this.face = faceIn;
		this.sprite = spriteIn;
		this.markId = net.lax1dude.eaglercraft.opengl.ext.deferred.VertexMarkerState.markId;
	}

	/** EaglercraftX shaders: what kind of block this is (leaves, grass, water...), for waving and materials. */
	public final int markId;
	private int[] vertexDataWithNormals;

	/**
	 * The same quad for the shaders' chunk format (BLOCK_SHADERS: position, colour,
	 * uv, normal, lightmap): no baked-in face shading (the shaders light it) and a
	 * packed normal with the block marker in its top byte.
	 */
	public int[] getVertexDataWithNormals() {
		if (this.vertexDataWithNormals != null) return this.vertexDataWithNormals;
		int[] v = this.vertexData;
		int st = v.length / 4;
		float x0 = Float.intBitsToFloat(v[0]), y0 = Float.intBitsToFloat(v[1]), z0 = Float.intBitsToFloat(v[2]);
		float x1 = Float.intBitsToFloat(v[st]), y1 = Float.intBitsToFloat(v[st + 1]), z1 = Float.intBitsToFloat(v[st + 2]);
		float x2 = Float.intBitsToFloat(v[st * 2]), y2 = Float.intBitsToFloat(v[st * 2 + 1]), z2 = Float.intBitsToFloat(v[st * 2 + 2]);
		float ax = x0 - x1, ay = y0 - y1, az = z0 - z1, bx = x2 - x1, by = y2 - y1, bz = z2 - z1;
		float nx = by * az - bz * ay, ny = bz * ax - bx * az, nz = bx * ay - by * ax;
		float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (len < 1.0E-6F) {
			net.minecraft.util.math.Vec3i d = this.face == null ? new net.minecraft.util.math.Vec3i(0, 1, 0) : this.face.getDirectionVec();
			nx = d.getX(); ny = d.getY(); nz = d.getZ();
		} else {
			nx /= len; ny /= len; nz /= len;
		}
		int normal = ((byte) (int) (nx * 127.0F) & 255) | ((byte) (int) (ny * 127.0F) & 255) << 8 | ((byte) (int) (nz * 127.0F) & 255) << 16
				| ((byte) this.markId) << 24;
		int[] o = new int[32];
		for (int i = 0; i < 4; ++i) {
			int a = i * st, b = i * 8;
			o[b] = Float.floatToRawIntBits(Float.intBitsToFloat(v[a]) * net.lax1dude.eaglercraft.opengl.ext.deferred.VertexMarkerState.localCoordDeriveHackX);
			o[b + 1] = Float.floatToRawIntBits(Float.intBitsToFloat(v[a + 1]) * net.lax1dude.eaglercraft.opengl.ext.deferred.VertexMarkerState.localCoordDeriveHackY);
			o[b + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(v[a + 2]) * net.lax1dude.eaglercraft.opengl.ext.deferred.VertexMarkerState.localCoordDeriveHackZ);
			o[b + 3] = -1;
			o[b + 4] = v[a + 4];
			o[b + 5] = v[a + 5];
			o[b + 6] = normal;
			o[b + 7] = st > 6 ? v[a + 6] : 0;
		}
		return this.vertexDataWithNormals = o;
	}

	public TextureAtlasSprite getSprite() {
		return this.sprite;
	}

	public int[] getVertexData() {
		return this.vertexData;
	}

	public boolean hasTintIndex() {
		return this.tintIndex != -1;
	}

	public int getTintIndex() {
		return this.tintIndex;
	}

	public EnumFacing getFace() {
		return this.face;
	}
}
