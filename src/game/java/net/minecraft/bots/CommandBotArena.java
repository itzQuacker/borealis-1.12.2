package net.minecraft.bots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.GameType;

/**
 * Borealis bot menu backend: sword PvP practice rounds against bots in your own singleplayer world.
 *
 *   /botarena start <count> <easy|normal|hard> <pvp|sword|axe> [kitme]  - bots in a ring in front of you, fighting you
 *   /botarena reset [kitme]   - next round: everyone healed and fed, kits refilled, bots back in the ring
 *   /botarena stop            - bots stop fighting
 *   /botarena clear           - bots leave
 *   /botarena kitme <kind>    - you get the kit
 *
 *   /botarena build           - a walled 25x25 PvP arena where you stand
 *
 * Works for the world's owner in singleplayer even with cheats off (it's practice, and only
 * touches the arena bots and you); otherwise it needs cheats like /player.
 */
public class CommandBotArena extends CommandBase {

	static final String PREFIX = "PvPBot";
	/** What the last start used, so reset can redo it. */
	static String lastKit = "pvp";
	static int lastLevel = 2;

	public String getCommandName() {
		return "botarena";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
		return ownerInSingleplayer(server, sender) || super.checkPermission(server, sender);
	}

	/** The person whose singleplayer world this is. */
	static boolean ownerInSingleplayer(MinecraftServer server, ICommandSender sender) {
		return server != null && !server.isDedicatedServer() && sender instanceof EntityPlayerMP && !(sender instanceof EntityPlayerMPFake)
				&& sender.getName().equals(server.getServerOwner());
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/botarena <start <count> <easy|normal|hard> <pvp|sword|axe> [kitme] | reset [kitme] | stop | clear | kitme <kit>>";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) throw new WrongUsageException(getCommandUsage(sender));
		EntityPlayerMP me = getCommandSenderAsPlayer(sender);
		switch (args[0]) {
		case "start": {
			int count = args.length > 1 ? parseInt(args[1], 1, 6) : 1;
			int level = args.length > 2 ? level(args[2]) : 2;
			String kit = args.length > 3 ? kitName(args[3]) : "pvp";
			boolean kitMe = has(args, "kitme");
			lastKit = kit;
			lastLevel = level;
			for (EntityPlayerMPFake b : arenaBots(server)) b.logout();
			for (int i = 1; i <= count; i++) {
				EntityPlayerMPFake b = EntityPlayerMPFake.spawn(server, PREFIX + i, me.posX, me.posY, me.posZ, 0, 0, me.dimension, GameType.SURVIVAL);
				if (b == null) continue;
				setUp(b, kit, level, me);
			}
			prepareMe(me, kit, kitMe);
			place(server, me);
			me.addChatMessage(new TextComponentString("§b[Bots]§r " + count + " bot" + (count == 1 ? "" : "s") + " (" + levelName(level)
					+ ", " + kit + " kit): fight!"));
			break;
		}
		case "reset": {
			List<EntityPlayerMPFake> bots = arenaBots(server);
			if (bots.isEmpty()) throw new CommandException("No arena bots: start a fight first");
			for (EntityPlayerMPFake b : bots) setUp(b, lastKit, lastLevel, me);
			prepareMe(me, lastKit, has(args, "kitme"));
			place(server, me);
			break;
		}
		case "stop":
			for (EntityPlayerMPFake b : arenaBots(server)) b.actions.stopAll(b);
			break;
		case "clear":
			for (EntityPlayerMPFake b : arenaBots(server)) b.logout();
			break;
		case "build":
			buildArena(me);
			me.addChatMessage(new TextComponentString("\u00a7b[Bots]\u00a7r Arena built: press Start fight in the bot menu"));
			break;
		case "kitme":
			giveKit(me, args.length > 1 ? kitName(args[1]) : lastKit);
			break;
		default:
			throw new WrongUsageException(getCommandUsage(sender));
		}
	}

	static boolean has(String[] args, String word) {
		for (String a : args) if (word.equals(a)) return true;
		return false;
	}

	static int level(String s) {
		return "easy".equals(s) ? 1 : "hard".equals(s) ? 3 : 2;
	}

	static String levelName(int l) {
		return l == 1 ? "easy" : l == 3 ? "hard" : "normal";
	}

	static String kitName(String s) {
		return "sword".equals(s) || "axe".equals(s) ? s : "pvp";
	}

	static List<EntityPlayerMPFake> arenaBots(MinecraftServer server) {
		List<EntityPlayerMPFake> out = new ArrayList<EntityPlayerMPFake>();
		for (EntityPlayerMP p : server.getPlayerList().getPlayerList()) {
			if (p instanceof EntityPlayerMPFake && p.getName().startsWith(PREFIX)) out.add((EntityPlayerMPFake) p);
		}
		return out;
	}

	/** Fresh bot for a round: full health and food, the kit, fighting you. */
	static void setUp(EntityPlayerMPFake b, String kit, int level, EntityPlayerMP me) {
		if (b.getHealth() <= 0) return; // respawns by itself in a moment
		b.setGameType(GameType.SURVIVAL);
		heal(b);
		CommandBotPlayer.kit(b, kit);
		b.actions.stopAll(b);
		b.actions.fightTarget = me.getName();
		b.actions.fightLevel = level;
		if (arenaCenter != null) b.setSpawnPoint(arenaCenter, true);
	}

	static void heal(EntityPlayerMP p) {
		p.setHealth(p.getMaxHealth());
		p.getFoodStats().setFoodLevel(20);
		p.getFoodStats().setFoodSaturationLevel(5.0F);
		p.extinguish();
		p.clearActivePotions();
		p.fallDistance = 0;
	}

	static void prepareMe(EntityPlayerMP me, String kit, boolean kitMe) {
		// the bots only fight players who can be hurt
		if (me.interactionManager.getGameType() != GameType.SURVIVAL && me.interactionManager.getGameType() != GameType.ADVENTURE) {
			me.setGameType(GameType.SURVIVAL);
		}
		heal(me);
		me.addPotionEffect(new net.minecraft.potion.PotionEffect(MobEffects.RESISTANCE, 40, 4, false, false)); // no hits during the countdown
		if (kitMe) giveKit(me, kit);
	}

	/** Your kit: the same as the bots get. */
	static void giveKit(EntityPlayerMP me, String kit) {
		me.inventory.clear();
		boolean axe = "axe".equals(kit);
		me.inventory.setInventorySlotContents(0, new ItemStack(axe ? Items.DIAMOND_AXE : Items.DIAMOND_SWORD));
		if (!"sword".equals(kit)) {
			me.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			me.setItemStackToSlot(EntityEquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			me.setItemStackToSlot(EntityEquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			me.setItemStackToSlot(EntityEquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
			me.setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			me.inventory.setInventorySlotContents(1, new ItemStack(Items.GOLDEN_APPLE, 6));
			me.inventory.setInventorySlotContents(2, new ItemStack(Items.COOKED_BEEF, 32));
		}
		me.inventory.currentItem = 0;
		me.inventoryContainer.detectAndSendChanges();
	}

	static final int ARENA_R = 12; // 25x25 floor
	/** Where the arena is (bots respawn there), or null. */
	static BlockPos arenaCenter;

	/**
	 * A sword PvP arena around you: a 25x25 stone brick floor (quartz border, sea lanterns for
	 * light) on a stone base, cleared 7 blocks up, walled with stone bricks and glass above so no
	 * one falls off or wanders away. You end up in the middle, facing north.
	 */
	static void buildArena(EntityPlayerMP me) {
		net.minecraft.world.World w = me.world;
		int cx = MathHelper.floor(me.posX), cz = MathHelper.floor(me.posZ), fy = MathHelper.floor(me.posY) - 1;
		fy = Math.max(4, Math.min(fy, 240));
		int r = ARENA_R, wall = r + 1;
		net.minecraft.block.state.IBlockState air = net.minecraft.init.Blocks.AIR.getDefaultState();
		net.minecraft.block.state.IBlockState brick = net.minecraft.init.Blocks.STONEBRICK.getDefaultState();
		net.minecraft.block.state.IBlockState stone = net.minecraft.init.Blocks.STONE.getDefaultState();
		net.minecraft.block.state.IBlockState quartz = net.minecraft.init.Blocks.QUARTZ_BLOCK.getDefaultState();
		net.minecraft.block.state.IBlockState lantern = net.minecraft.init.Blocks.SEA_LANTERN.getDefaultState();
		net.minecraft.block.state.IBlockState glass = net.minecraft.init.Blocks.GLASS.getDefaultState();
		for (int x = -wall; x <= wall; x++) {
			for (int z = -wall; z <= wall; z++) {
				boolean edge = Math.abs(x) == wall || Math.abs(z) == wall;
				// base under the floor so nothing sags or opens into caves
				w.setBlockState(new BlockPos(cx + x, fy - 1, cz + z), stone, 2);
				net.minecraft.block.state.IBlockState floor;
				if (edge) floor = brick;
				else if (Math.abs(x) == r || Math.abs(z) == r) floor = quartz;
				else if (x % 6 == 0 && z % 6 == 0) floor = lantern;
				else floor = brick;
				w.setBlockState(new BlockPos(cx + x, fy, cz + z), floor, 2);
				for (int y = 1; y <= 7; y++) {
					net.minecraft.block.state.IBlockState b = !edge ? air : y <= 2 ? brick : y <= 5 ? glass : air;
					w.setBlockState(new BlockPos(cx + x, fy + y, cz + z), b, 2);
				}
			}
		}
		me.connection.setPlayerLocation(cx + 0.5, fy + 1, cz + 0.5 + r / 2, 180.0F, 0.0F);
		heal(me);
		// everyone respawns in the arena, not at the world spawn
		arenaCenter = new BlockPos(cx, fy + 1, cz);
		me.setSpawnPoint(arenaCenter, true);
	}

	/** Bots in an arc 7 blocks in front of you, facing you. */
	static void place(MinecraftServer server, EntityPlayerMP me) {
		List<EntityPlayerMPFake> bots = arenaBots(server);
		int n = bots.size();
		for (int i = 0; i < n; i++) {
			EntityPlayerMPFake b = bots.get(i);
			if (b.getHealth() <= 0 || b.dimension != me.dimension) continue;
			float spread = n == 1 ? 0 : (i / (float) (n - 1) - 0.5F) * 70.0F;
			float yaw = (me.rotationYaw + spread) * 0.017453292F;
			double x = me.posX - MathHelper.sin(yaw) * 7.0, z = me.posZ + MathHelper.cos(yaw) * 7.0;
			double y = groundY(me, x, z);
			float face = (float) (MathHelper.atan2(me.posZ - z, me.posX - x) * 180.0 / Math.PI) - 90.0F;
			b.setPositionAndRotation(x, y, z, face, 0);
			b.rotationYawHead = face;
			b.connection.setPlayerLocation(x, y, z, face, 0);
			b.motionX = b.motionY = b.motionZ = 0;
		}
	}

	/** Standing height at x,z: the ground near your level, so bots don't end up inside blocks. */
	static double groundY(EntityPlayerMP me, double x, double z) {
		BlockPos base = new BlockPos(x, me.posY, z);
		for (int dy = 3; dy >= -4; dy--) {
			BlockPos p = base.up(dy);
			if (me.world.getBlockState(p.down()).getMaterial().blocksMovement() && !me.world.getBlockState(p).getMaterial().blocksMovement()
					&& !me.world.getBlockState(p.up()).getMaterial().blocksMovement()) {
				return p.getY();
			}
		}
		return me.posY;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) return getListOfStringsMatchingLastWord(args, "start", "reset", "stop", "clear", "kitme", "build");
		if ("start".equals(args[0])) {
			if (args.length == 2) return getListOfStringsMatchingLastWord(args, "1", "2", "3");
			if (args.length == 3) return getListOfStringsMatchingLastWord(args, "easy", "normal", "hard");
			if (args.length == 4) return getListOfStringsMatchingLastWord(args, "pvp", "sword", "axe");
			if (args.length == 5) return getListOfStringsMatchingLastWord(args, "kitme");
		}
		if ("kitme".equals(args[0]) && args.length == 2) return getListOfStringsMatchingLastWord(args, "pvp", "sword", "axe");
		if ("reset".equals(args[0]) && args.length == 2) return getListOfStringsMatchingLastWord(args, "kitme");
		return Collections.emptyList();
	}
}
