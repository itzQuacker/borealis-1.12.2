package net.minecraft.bots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * /player <bots> ... drives bot players, with HeRoBot's syntax:
 *   use | attack | swing | jump | drop | dropStack | swapHands  [once | continuous | interval <ticks>]  (no word = stop it)
 *   autojump [true|false], move [forward|backward|left|right], sneak, unsneak, sprint, unsprint,
 *   look north|south|east|west|up|down|left|right|back|random | look <yaw> <pitch> | look relative <yaw> <pitch>
 *        | look at <x y z> | look upon <entity> [eyes|feet|closest]   (add "delta <ticks>" to turn smoothly),
 *   hotbar <1-9>, stop, kill, disconnect, copycat <player>, handedness left|right,
 * plus Borealis extras for PvP practice: fight [target] [easy|normal|hard], fight off, kit <pvp|sword|axe|empty>.
 */
public class CommandBotPlayer extends CommandBase {

	static final String[] ACTIONS = { "use", "attack", "swing", "jump", "drop", "dropStack", "swapHands", "autojump", "move", "sneak", "unsneak",
			"sprint", "unsprint", "look", "hotbar", "stop", "kill", "disconnect", "copycat", "handedness", "fight", "kit" };

	public String getCommandName() {
		return "player";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/player <bot> <use|attack|jump|move|look|sneak|sprint|hotbar|stop|kill|disconnect|fight|kit|...>";
	}

	static List<EntityPlayerMPFake> bots(MinecraftServer server, ICommandSender sender, String target) throws CommandException {
		List<EntityPlayerMPFake> out = new ArrayList<EntityPlayerMPFake>();
		if (target.startsWith("@")) {
			for (Entity e : getEntityList(server, sender, target)) if (e instanceof EntityPlayerMPFake) out.add((EntityPlayerMPFake) e);
		} else {
			EntityPlayerMP p = server.getPlayerList().getPlayerByUsername(target);
			if (p instanceof EntityPlayerMPFake) out.add((EntityPlayerMPFake) p);
		}
		if (out.isEmpty()) throw new CommandException("No bot called " + target + " (spawn one with /playerspawn " + target + ")");
		return out;
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) throw new WrongUsageException(getCommandUsage(sender));
		for (EntityPlayerMPFake bot : bots(server, sender, args[0])) run(server, sender, bot, args);
	}

	void run(MinecraftServer server, ICommandSender sender, EntityPlayerMPFake bot, String[] args) throws CommandException {
		BotActions a = bot.actions;
		String act = args[1];
		String arg = args.length > 2 ? args[2] : null;
		BotActions.Type type = null;
		switch (act) {
		case "use": type = BotActions.Type.USE; break;
		case "attack": type = BotActions.Type.ATTACK; break;
		case "swing": type = BotActions.Type.SWING; break;
		case "jump": type = BotActions.Type.JUMP; break;
		case "drop": type = BotActions.Type.DROP; break;
		case "dropStack": type = BotActions.Type.DROP_STACK; break;
		case "swapHands": type = BotActions.Type.SWAP_HANDS; break;
		default: break;
		}
		if (type != null) {
			if (arg == null) {
				if (type == BotActions.Type.USE) a.stopUse(bot);
				else a.set(type, 0, false);
			} else if ("once".equals(arg)) a.set(type, 0, true);
			else if ("continuous".equals(arg)) a.set(type, -1, false);
			else if ("interval".equals(arg) && args.length > 3) a.set(type, parseInt(args[3], 1, 72000), false);
			else throw new WrongUsageException("/player <bot> " + act + " [once|continuous|interval <ticks>]");
			return;
		}
		switch (act) {
		case "autojump":
			if (arg == null) a.autojump = a.autojump; else a.autojump = parseBoolean(arg);
			break;
		case "move":
			a.forward = a.strafe = 0;
			if ("forward".equals(arg)) a.forward = 1;
			else if ("backward".equals(arg)) a.forward = -1;
			else if ("left".equals(arg)) a.strafe = 1;
			else if ("right".equals(arg)) a.strafe = -1;
			break;
		case "sneak": a.sneak = true; break;
		case "unsneak": a.sneak = false; break;
		case "sprint": a.sprint = true; break;
		case "unsprint": a.sprint = false; break;
		case "look": look(server, sender, bot, args); break;
		case "hotbar": bot.inventory.currentItem = parseInt(arg == null ? "" : arg, 1, 9) - 1; break;
		case "stop": a.stopAll(bot); break;
		case "kill": bot.attackEntityFrom(DamageSource.outOfWorld, Float.MAX_VALUE); break;
		case "disconnect": bot.logout(); break;
		case "handedness": bot.setPrimaryHand("left".equals(arg) ? EnumHandSide.LEFT : EnumHandSide.RIGHT); break;
		case "copycat": {
			EntityPlayerMP src = getPlayer(server, sender, arg == null ? "" : arg);
			for (int i = 0; i < src.inventory.getSizeInventory(); i++) bot.inventory.setInventorySlotContents(i, src.inventory.getStackInSlot(i).copy());
			bot.inventory.currentItem = src.inventory.currentItem;
			if (src instanceof EntityPlayerMPFake) bot.actions = ((EntityPlayerMPFake) src).actions.afterDeath();
			break;
		}
		case "fight": {
			if ("off".equals(arg) || "stop".equals(arg)) {
				a.stopAll(bot);
				break;
			}
			a.fightTarget = "";
			for (int i = 2; i < args.length; i++) {
				if ("easy".equals(args[i])) a.fightLevel = 1;
				else if ("normal".equals(args[i])) a.fightLevel = 2;
				else if ("hard".equals(args[i])) a.fightLevel = 3;
				else a.fightTarget = args[i];
			}
			break;
		}
		case "kit": kit(bot, arg == null ? "pvp" : arg); break;
		default: throw new WrongUsageException(getCommandUsage(sender));
		}
	}

	void look(MinecraftServer server, ICommandSender sender, EntityPlayerMPFake bot, String[] args) throws CommandException {
		BotActions a = bot.actions;
		int delta = 0;
		List<String> w = new ArrayList<String>();
		for (int i = 2; i < args.length; i++) {
			if ("delta".equals(args[i]) && i + 1 < args.length) delta = parseInt(args[++i], 0, 1200);
			else w.add(args[i]);
		}
		if (w.isEmpty()) throw new WrongUsageException("/player <bot> look <direction|yaw pitch|at x y z|upon entity>");
		String k = w.get(0);
		float[] d = BotDirections.of(k);
		if (d != null) a.lookAt(d[0], d[1], delta);
		else if ("left".equals(k)) a.lookAt(bot.rotationYaw - 90, bot.rotationPitch, delta);
		else if ("right".equals(k)) a.lookAt(bot.rotationYaw + 90, bot.rotationPitch, delta);
		else if ("back".equals(k)) a.lookAt(bot.rotationYaw + 180, bot.rotationPitch, delta);
		else if ("random".equals(k)) a.lookAt(bot.getRNG().nextFloat() * 360 - 180, bot.getRNG().nextFloat() * 180 - 90, delta);
		else if ("relative".equals(k) && w.size() >= 3) a.lookAt(bot.rotationYaw + (float) parseDouble(w.get(1)), bot.rotationPitch + (float) parseDouble(w.get(2)), delta);
		else if ("at".equals(k) && w.size() >= 4) {
			Vec3d to = new Vec3d(parseDouble(bot.posX, w.get(1), true), parseDouble(bot.posY, w.get(2), false), parseDouble(bot.posZ, w.get(3), true));
			Vec3d eye = bot.getPositionEyes(1.0F);
			double dx = to.xCoord - eye.xCoord, dy = to.yCoord - eye.yCoord, dz = to.zCoord - eye.zCoord;
			a.lookAt((float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90, (float) (-MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI), delta);
		} else if ("upon".equals(k) && w.size() >= 2) {
			a.lookUpon(getEntity(server, sender, w.get(1)), w.size() >= 3 ? w.get(2) : "eyes");
		} else if (w.size() >= 2) a.lookAt((float) parseDouble(k), (float) parseDouble(w.get(1)), delta);
		else throw new WrongUsageException("/player <bot> look <direction|yaw pitch|at x y z|upon entity>");
	}

	/** Quick loadouts for practice. */
	static void kit(EntityPlayerMPFake bot, String kind) {
		bot.inventory.clear();
		if ("empty".equals(kind)) return;
		boolean axe = "axe".equals(kind);
		bot.inventory.setInventorySlotContents(0, new ItemStack(axe ? Items.DIAMOND_AXE : Items.DIAMOND_SWORD));
		if ("pvp".equals(kind) || axe) {
			bot.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			bot.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			bot.setItemStackToSlot(EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			bot.setItemStackToSlot(EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
			bot.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			bot.inventory.setInventorySlotContents(1, new ItemStack(Items.GOLDEN_APPLE, 6));
			bot.inventory.setInventorySlotContents(2, new ItemStack(Items.COOKED_BEEF, 32));
		}
		bot.inventory.currentItem = 0;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			List<String> names = new ArrayList<String>();
			for (EntityPlayerMP p : server.getPlayerList().getPlayerList()) if (p instanceof EntityPlayerMPFake) names.add(p.getName());
			return getListOfStringsMatchingLastWord(args, names);
		}
		if (args.length == 2) return getListOfStringsMatchingLastWord(args, ACTIONS);
		String act = args[1];
		if (args.length == 3) {
			switch (act) {
			case "use": case "attack": case "swing": case "jump": case "drop": case "dropStack": case "swapHands":
				return getListOfStringsMatchingLastWord(args, "once", "continuous", "interval");
			case "move": return getListOfStringsMatchingLastWord(args, "forward", "backward", "left", "right");
			case "look": return getListOfStringsMatchingLastWord(args, "north", "south", "east", "west", "up", "down", "left", "right", "back", "random", "relative", "at", "upon");
			case "autojump": return getListOfStringsMatchingLastWord(args, "true", "false");
			case "hotbar": return getListOfStringsMatchingLastWord(args, "1", "2", "3", "4", "5", "6", "7", "8", "9");
			case "handedness": return getListOfStringsMatchingLastWord(args, "left", "right");
			case "kit": return getListOfStringsMatchingLastWord(args, "pvp", "sword", "axe", "empty");
			case "copycat": return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
			case "fight": {
				List<String> o = new ArrayList<String>();
				Collections.addAll(o, "off", "easy", "normal", "hard");
				Collections.addAll(o, server.getAllUsernames());
				return getListOfStringsMatchingLastWord(args, o);
			}
			default: break;
			}
		}
		if (args.length == 4 && "fight".equals(act)) return getListOfStringsMatchingLastWord(args, "easy", "normal", "hard");
		if ("look".equals(act) && "upon".equals(args[2]) && args.length == 4) return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		if ("look".equals(act) && "upon".equals(args[2]) && args.length == 5) return getListOfStringsMatchingLastWord(args, "eyes", "feet", "closest");
		return Collections.emptyList();
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}
}
