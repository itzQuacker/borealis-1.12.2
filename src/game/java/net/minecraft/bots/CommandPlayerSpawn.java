package net.minecraft.bots;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;

/**
 * /playerspawn <name> [at <x y z>] [facing <yaw pitch>|north|south|east|west|up|down] [in <gamemode>] [on <dimension>]
 * Spawns a bot player (HeRoBot syntax). Bots spawn in creative unless "in" says otherwise.
 */
public class CommandPlayerSpawn extends CommandBase {

	public String getCommandName() {
		return "playerspawn";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/playerspawn <name> [at <x> <y> <z>] [facing <yaw> <pitch>|<direction>] [in <gamemode>] [on <overworld|the_nether|the_end>]";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) throw new WrongUsageException(getCommandUsage(sender));
		String name = args[0];
		if (name.length() > 16 || !name.matches("[A-Za-z0-9_]+")) throw new CommandException("Bot names are 1-16 letters, numbers or _");
		Vec3d pos = sender.getPositionVector();
		Entity e = sender.getCommandSenderEntity();
		float yaw = e != null ? e.rotationYaw : 0, pitch = e != null ? e.rotationPitch : 0;
		int dim = e != null ? e.dimension : 0;
		GameType mode = GameType.CREATIVE;
		for (int i = 1; i < args.length; i++) {
			String k = args[i];
			if ("at".equals(k) && i + 3 < args.length + 0) {
				pos = new Vec3d(parseDouble(pos.xCoord, args[i + 1], true), parseDouble(pos.yCoord, args[i + 2], false), parseDouble(pos.zCoord, args[i + 3], true));
				i += 3;
			} else if ("facing".equals(k) && i + 1 < args.length) {
				float[] d = BotDirections.of(args[i + 1]);
				if (d != null) {
					yaw = d[0];
					pitch = d[1];
					i += 1;
				} else if (i + 2 < args.length) {
					yaw = (float) parseDouble(yaw, args[i + 1], false);
					pitch = (float) parseDouble(pitch, args[i + 2], false);
					i += 2;
				}
			} else if ("in".equals(k) && i + 1 < args.length) {
				mode = GameType.parseGameTypeWithDefault(args[++i], GameType.CREATIVE);
			} else if ("on".equals(k) && i + 1 < args.length) {
				String d = args[++i].replace("minecraft:", "");
				dim = d.contains("nether") ? -1 : d.contains("end") ? 1 : 0;
			} else throw new WrongUsageException(getCommandUsage(sender));
		}
		if (server.getPlayerList().getPlayerList().size() >= 64) throw new CommandException("Too many players");
		EntityPlayerMPFake bot = EntityPlayerMPFake.spawn(server, name, pos.xCoord, pos.yCoord, pos.zCoord, yaw, pitch, dim, mode);
		if (bot == null) throw new CommandException("Player " + name + " is already logged on");
		notifyCommandListener(sender, this, "Spawned bot " + name, new Object[0]);
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) return getListOfStringsMatchingLastWord(args, "Bot", "Steve", "Alex");
		String prev = args[args.length - 2];
		if ("in".equals(prev)) return getListOfStringsMatchingLastWord(args, "survival", "creative", "adventure", "spectator");
		if ("on".equals(prev)) return getListOfStringsMatchingLastWord(args, "overworld", "the_nether", "the_end");
		if ("facing".equals(prev)) return getListOfStringsMatchingLastWord(args, "north", "south", "east", "west", "up", "down");
		if ("at".equals(prev)) return getTabCompletionCoordinate(args, args.length - 1, pos);
		if (args.length >= 2) return getListOfStringsMatchingLastWord(args, "at", "facing", "in", "on");
		return Collections.emptyList();
	}
}
