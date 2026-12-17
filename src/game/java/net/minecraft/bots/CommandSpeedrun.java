package net.minecraft.bots;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

/**
 * Borealis speedrun bot helper: what a runner who knows the seed would know.
 *
 *   /speedrun fortress    - the blaze spawner of the nearest nether fortress
 *   /speedrun stronghold  - the end portal frames of the nearest stronghold, and which have an eye
 *   /speedrun warped      - the nearest warped forest in the nether (endermen live there)
 *   /speedrun bastion     - the nearest bastion remnant in the nether (gold, obsidian, piglins)
 *   /speedrun spawn       - what is near where you stand: village, temple, lava, the fortress, the biome
 *
 * Answers are chat lines starting with "[Speedrun]" that the bot reads. Only for the owner of
 * a singleplayer world (cheats don't need to be on); it only reads the world, never changes it.
 */
public class CommandSpeedrun extends CommandBase {

	public String getCommandName() {
		return "speedrun";
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/speedrun <fortress|stronghold|warped|bastion|spawn>";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
		return CommandBotArena.ownerInSingleplayer(server, sender) || super.checkPermission(server, sender);
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1 || !(sender instanceof EntityPlayerMP)) throw new WrongUsageException(getCommandUsage(sender));
		EntityPlayerMP me = (EntityPlayerMP) sender;
		if (args[0].equalsIgnoreCase("fortress")) {
			say(me, fortress(server, me));
		} else if (args[0].equalsIgnoreCase("stronghold")) {
			say(me, stronghold(server, me));
		} else if (args[0].equalsIgnoreCase("warped")) {
			say(me, warped(server, me));
		} else if (args[0].equalsIgnoreCase("bastion")) {
			say(me, bastion(server, me));
		} else if (args[0].equalsIgnoreCase("spawn")) {
			say(me, spawn(server, me));
		} else {
			throw new WrongUsageException(getCommandUsage(sender));
		}
	}

	private static void say(EntityPlayerMP me, String s) {
		me.addChatMessage(new TextComponentString("[Speedrun] " + s));
	}

	private static void loadAround(WorldServer w, int cx, int cz, int r) {
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) w.getChunkFromChunkCoords(cx + dx, cz + dz);
		}
	}

	/** "fortress x y z" (a blaze spawner), or "fortress none". */
	private static String fortress(MinecraftServer server, EntityPlayerMP me) {
		WorldServer nether = server.worldServerForDimension(-1);
		if (nether == null) return "fortress none";
		// where you'd be in the nether: overworld coordinates / 8
		BlockPos from = me.dimension == -1 ? new BlockPos(me) : new BlockPos(me.posX / 8.0, 64, me.posZ / 8.0);
		BlockPos f = nether.func_190528_a("Fortress", from, false);
		if (f == null) return "fortress none";
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		int cx = f.getX() >> 4, cz = f.getZ() >> 4;
		loadAround(nether, cx, cz, 8); // structures are only placed once the chunks around are there
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				Chunk c = nether.getChunkFromChunkCoords(cx + dx, cz + dz);
				for (TileEntity te : new ArrayList<TileEntity>(c.getTileEntityMap().values())) {
					if (!(te instanceof TileEntityMobSpawner)) continue;
					NBTTagCompound t = ((TileEntityMobSpawner) te).getSpawnerBaseLogic().writeToNBT(new NBTTagCompound());
					if (!t.getCompoundTag("SpawnData").getString("id").contains("blaze")) continue;
					double d = te.getPos().distanceSq(from);
					if (d < bd) {
						bd = d;
						best = te.getPos();
					}
				}
			}
		}
		if (best == null) return "fortress area " + f.getX() + " " + f.getY() + " " + f.getZ();
		return "fortress " + best.getX() + " " + best.getY() + " " + best.getZ();
	}

	/**
	 * "warped x z" (nether coordinates of the middle of the nearest warped forest at least ~32 blocks
	 * across), or "warped none" within 600 blocks.
	 */
	private static String warped(MinecraftServer server, EntityPlayerMP me) {
		WorldServer nether = server.worldServerForDimension(-1);
		if (nether == null) return "warped none";
		long seed = nether.getSeed();
		int fx = me.dimension == -1 ? (int) me.posX : (int) (me.posX / 8.0), fz = me.dimension == -1 ? (int) me.posZ : (int) (me.posZ / 8.0);
		for (int r = 0; r <= 600; r += 8) { // rings outward, 8 blocks apart
			int best = -1, bx = 0, bz = 0;
			int steps = Math.max(1, r / 8 * 8);
			for (int k = 0; k < steps; k++) {
				double a = Math.PI * 2.0 * k / steps;
				int x = fx + (int) (Math.cos(a) * r), z = fz + (int) (Math.sin(a) * r);
				if (!warpedAt(seed, x, z)) continue;
				int around = 0;
				for (int d = 16; d <= 32; d += 16) {
					if (warpedAt(seed, x + d, z)) around++;
					if (warpedAt(seed, x - d, z)) around++;
					if (warpedAt(seed, x, z + d)) around++;
					if (warpedAt(seed, x, z - d)) around++;
				}
				if (around >= 6 && around > best) {
					best = around;
					bx = x;
					bz = z;
				}
			}
			if (best >= 0) return "warped " + bx + " " + bz;
		}
		return "warped none";
	}

	/** "bastion x y z" (nether coordinates of the middle of its ground floor), or "bastion none" within 600 blocks. */
	private static String bastion(MinecraftServer server, EntityPlayerMP me) {
		WorldServer nether = server.worldServerForDimension(-1);
		if (nether == null) return "bastion none";
		int fx = me.dimension == -1 ? (int) me.posX : (int) (me.posX / 8.0), fz = me.dimension == -1 ? (int) me.posZ : (int) (me.posZ / 8.0);
		BlockPos b = net.minecraft.backport.v1_16.Bastions.nearest(nether.getSeed(), fx, fz, 600);
		return b == null ? "bastion none" : "bastion " + b.getX() + " " + b.getY() + " " + b.getZ();
	}

	private static boolean warpedAt(long seed, int x, int z) {
		return "WARPED".equals(net.minecraft.backport.v1_16.NetherPatches.zoneName(seed, x, z));
	}

	/**
	 * "spawn village D X Z temple D X Z fortress D lava D X Y Z biome NAME": distances in blocks from
	 * you (-1 when there is none near), the fortress measured in the nether from your spot / 8.
	 */
	private static String spawn(MinecraftServer server, EntityPlayerMP me) {
		WorldServer world = server.worldServerForDimension(0);
		BlockPos from = new BlockPos(me);
		StringBuilder sb = new StringBuilder("spawn");
		for (String kind : new String[] { "Village", "Temple" }) {
			BlockPos v = null;
			try {
				v = world.func_190528_a(kind, from, false);
			} catch (Throwable t) {
				System.out.println("[Speedrun] /speedrun spawn: no " + kind + " search (" + t + ")");
			}
			double d = v == null ? -1 : Math.sqrt(sq(v.getX() - from.getX()) + sq(v.getZ() - from.getZ()));
			if (d > 1000) v = null;
			sb.append(' ').append(kind.toLowerCase()).append(' ').append(v == null ? -1 : (int) d).append(' ')
					.append(v == null ? 0 : v.getX()).append(' ').append(v == null ? 0 : v.getZ());
		}
		BlockPos f = null;
		boolean fortressUnknown = false;
		try {
			WorldServer nether = server.worldServerForDimension(-1);
			if (nether != null) {
				// the fortress search needs the nether generator to have made a chunk once
				nether.getChunkFromChunkCoords((from.getX() / 8) >> 4, (from.getZ() / 8) >> 4);
				f = nether.func_190528_a("Fortress", new BlockPos(from.getX() / 8, 64, from.getZ() / 8), false);
			}
		} catch (Throwable t) {
			System.out.println("[Speedrun] /speedrun spawn: no fortress search (" + t + ")");
			fortressUnknown = true;
		}
		sb.append(" fortress ").append(fortressUnknown ? -2 : f == null ? -1 : (int) Math.sqrt(sq(f.getX() - from.getX() / 8) + sq(f.getZ() - from.getZ() / 8)));
		// the nearest lava (a pool for a portal, cave lava lakes too) in the loaded chunks around
		BlockPos lava = null;
		double ld = Double.MAX_VALUE;
		int cx = from.getX() >> 4, cz = from.getZ() >> 4;
		try {
			for (int dx = -6; dx <= 6; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					if (!world.getChunkProvider().chunkExists(cx + dx, cz + dz)) continue;
					Chunk c = world.getChunkFromChunkCoords(cx + dx, cz + dz);
					for (int x = 0; x < 16; x++) {
						for (int z = 0; z < 16; z++) {
							int wx = (cx + dx) * 16 + x, wz = (cz + dz) * 16 + z;
							int top = Math.min(200, c.getHeightValue(x, z) + 1);
							for (int y = 8; y <= top; y++) {
								net.minecraft.block.Block b = c.getBlockState(wx, y, wz).getBlock();
								if (b != Blocks.LAVA && b != Blocks.FLOWING_LAVA) continue;
								double d = sq(wx - from.getX()) + sq(wz - from.getZ()) + sq(y - from.getY());
								if (d < ld) {
									ld = d;
									lava = new BlockPos(wx, y, wz);
								}
							}
						}
					}
				}
			}
		} catch (Throwable t) {
			System.out.println("[Speedrun] /speedrun spawn: lava scan failed (" + t + ")");
		}
		sb.append(" lava ").append(lava == null ? -1 : (int) Math.sqrt(ld)).append(' ').append(lava == null ? 0 : lava.getX()).append(' ')
				.append(lava == null ? 0 : lava.getY()).append(' ').append(lava == null ? 0 : lava.getZ());
		String biome = "unknown";
		try {
			biome = world.getBiome(from).getBiomeName().replace(' ', '_');
		} catch (Throwable t) {
			System.out.println("[Speedrun] /speedrun spawn: no biome (" + t + ")");
		}
		sb.append(" biome ").append(biome);
		return sb.toString();
	}

	private static double sq(double d) {
		return d * d;
	}

	/** "stronghold <eyes> x,y,z,e;..." with e = 1 when that frame has an eye, or "stronghold none". */
	private static String stronghold(MinecraftServer server, EntityPlayerMP me) {
		WorldServer world = server.worldServerForDimension(0);
		BlockPos from = me.dimension == 0 ? new BlockPos(me) : new BlockPos(me.posX * 8.0, 64, me.posZ * 8.0);
		BlockPos s = world.func_190528_a("Stronghold", from, false);
		if (s == null) return "stronghold none";
		List<BlockPos> frames = new ArrayList<BlockPos>();
		int cx = s.getX() >> 4, cz = s.getZ() >> 4;
		loadAround(world, cx, cz, 8);
		for (int r = 0; r <= 7 && frames.isEmpty(); r++) { // rings outward from the stronghold's start
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					Chunk c = world.getChunkFromChunkCoords(cx + dx, cz + dz);
					for (int x = 0; x < 16; x++) {
						for (int z = 0; z < 16; z++) {
							for (int y = 1; y < 70; y++) {
								int wx = (cx + dx) * 16 + x, wz = (cz + dz) * 16 + z;
								if (c.getBlockState(wx, y, wz).getBlock() == Blocks.END_PORTAL_FRAME) frames.add(new BlockPos(wx, y, wz));
							}
						}
					}
				}
			}
		}
		if (frames.isEmpty()) return "stronghold area " + s.getX() + " " + s.getY() + " " + s.getZ();
		StringBuilder sb = new StringBuilder();
		int eyes = 0;
		for (BlockPos b : frames) {
			IBlockState st = world.getBlockState(b);
			boolean eye = st.getValue(BlockEndPortalFrame.EYE).booleanValue();
			if (eye) eyes++;
			if (sb.length() > 0) sb.append(';');
			sb.append(b.getX()).append(',').append(b.getY()).append(',').append(b.getZ()).append(',').append(eye ? 1 : 0);
		}
		return "stronghold " + eyes + " " + sb;
	}
}
