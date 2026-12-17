package net.minecraft.backport.v1_21;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;

/**
 * /locatebiome <biome> (1.16+): the nearest spot of a biome. Also knows the backported
 * areas painted into older biomes: pale_garden, cherry_grove.
 */
public class CommandLocateBiome extends CommandBase {

	public String getCommandName() {
		return "locatebiome";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/locatebiome <biome>";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) throw new WrongUsageException(getCommandUsage(sender));
		String name = args[0].replace("minecraft:", "");
		World w = sender.getEntityWorld();
		BlockPos from = sender.getPosition();
		BiomeProvider bp = w.getBiomeProvider();
		BlockPos found = null;
		if ("pale_garden".equals(name)) {
			int cx0 = Gen121.floorDiv(from.getX(), GenPale.CELL), cz0 = Gen121.floorDiv(from.getZ(), GenPale.CELL);
			double best = Double.MAX_VALUE;
			for (int r = 0; r <= 24 && found == null; r++) {
				for (int cx = cx0 - r; cx <= cx0 + r; cx++) {
					for (int cz = cz0 - r; cz <= cz0 + r; cz++) {
						if (Math.max(Math.abs(cx - cx0), Math.abs(cz - cz0)) != r) continue;
						int[] g = GenPale.garden(w.getSeed(), cx, cz);
						if (g == null || !GenPale.centeredInForest(w, cx, cz, g)) continue;
						// any roofed forest inside the garden circle
						for (int dx = -g[2]; dx <= g[2]; dx += 12) {
							for (int dz = -g[2]; dz <= g[2]; dz += 12) {
								if (dx * dx + dz * dz > g[2] * g[2] / 4) continue; // near the middle
								BlockPos p = new BlockPos(g[0] + dx, 64, g[1] + dz);
								if (GenPale.roofed(bp.getBiome(p, null))) {
									double d = p.distanceSq(from);
									if (d < best) {
										best = d;
										found = p;
									}
								}
							}
						}
					}
				}
			}
		} else if ("cherry_grove".equals(name)) {
			int cx0 = Gen121.floorDiv(from.getX(), 160), cz0 = Gen121.floorDiv(from.getZ(), 160);
			for (int r = 0; r <= 30 && found == null; r++)
				for (int cx = cx0 - r; cx <= cx0 + r && found == null; cx++)
					for (int cz = cz0 - r; cz <= cz0 + r && found == null; cz++) {
						if (Math.max(Math.abs(cx - cx0), Math.abs(cz - cz0)) != r) continue;
						int[] c = net.minecraft.backport.v1_20.Gen120.groveCenter(w.getSeed(), cx, cz);
						if (c == null) continue;
						Biome b = bp.getBiome(new BlockPos(c[0], 64, c[1]), null);
						if (b instanceof net.minecraft.world.biome.BiomePlains || b instanceof net.minecraft.world.biome.BiomeHills) found = new BlockPos(c[0], 64, c[1]);
					}
		} else {
			Biome target = Biome.REGISTRY.getObject(new ResourceLocation(name));
			if (target == null) throw new CommandException("Unknown biome: " + name);
			if (bp.bpLayer() instanceof net.minecraft.world.gen.modern.GenLayerModern) { // modern worlds: rings outward, 32 blocks apart
				net.minecraft.world.gen.modern.GenLayerModern g = (net.minecraft.world.gen.modern.GenLayerModern) bp.bpLayer();
				int id = Biome.getIdForBiome(target);
				for (int r = 0; r <= 150 && found == null; r++)
					for (int dx = -r; dx <= r && found == null; dx++)
						for (int dz = -r; dz <= r && found == null; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
							int x = from.getX() + dx * 32, z = from.getZ() + dz * 32;
							if (g.biomeAtQuart(x >> 2, z >> 2) == id) found = new BlockPos(x, 64, z);
						}
			} else
			for (int range = 256; range <= 6400 && found == null; range *= 2)
				found = bp.findBiomePosition(from.getX(), from.getZ(), range, Collections.singletonList(target), new net.lax1dude.eaglercraft.EaglercraftRandom(w.getSeed()));
		}
		if (found == null) throw new CommandException("Could not find a " + name + " nearby");
		int dist = (int) Math.sqrt(found.distanceSq(from.getX(), found.getY(), from.getZ()));
		sender.addChatMessage(new TextComponentString("The nearest " + name + " is at [" + found.getX() + ", ~, " + found.getZ() + "] (" + dist + " blocks away)"));
		this.setCommandStat(sender, found.getX(), found.getZ());
	}

	void setCommandStat(ICommandSender sender, int x, int z) {
		sender.setCommandStat(net.minecraft.command.CommandResultStats.Type.QUERY_RESULT, x);
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length != 1) return Collections.emptyList();
		List<String> names = new ArrayList<String>();
		for (ResourceLocation r : Biome.REGISTRY.getKeys()) names.add(r.getResourcePath());
		names.add("pale_garden");
		names.add("cherry_grove");
		return getListOfStringsMatchingLastWord(args, names);
	}
}
