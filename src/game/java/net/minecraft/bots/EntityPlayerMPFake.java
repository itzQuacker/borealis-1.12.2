package net.minecraft.bots;

import com.mojang.authlib.GameProfile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;

/**
 * A bot player (like HeRoBot / Carpet fake players), singleplayer only: a real
 * server-side player with no client, moved by the server's own physics and driven by
 * its {@link BotActions} (from /player commands). Bots take knockback, fall damage,
 * use items and respawn when they die.
 */
public class EntityPlayerMPFake extends EntityPlayerMP {

	public BotActions actions = new BotActions();
	boolean loggedOut;

	public EntityPlayerMPFake(MinecraftServer server, WorldServer world, GameProfile profile, PlayerInteractionManager im) {
		super(server, world, profile, im);
	}

	/** Spawns a bot at the given spot. Returns null if that name is taken. */
	public static EntityPlayerMPFake spawn(MinecraftServer server, String name, double x, double y, double z, float yaw, float pitch, int dim, GameType mode) {
		if (server.getPlayerList().getPlayerByUsername(name) != null) return null;
		WorldServer world = server.worldServerForDimension(dim);
		GameProfile profile = new GameProfile(EntityPlayer.getOfflineUUID(name), name);
		EntityPlayerMPFake bot = new EntityPlayerMPFake(server, world, profile, new PlayerInteractionManager(world));
		FakeNetworkManager net = new FakeNetworkManager(name);
		net.bot = bot;
		server.getPlayerList().initializeConnectionToPlayer(net, bot, 3, null);
		bot.dimension = dim;
		bot.setPositionAndRotation(x, y, z, yaw, pitch);
		bot.connection.setPlayerLocation(x, y, z, yaw, pitch);
		bot.setHealth(bot.getMaxHealth());
		bot.interactionManager.setGameType(mode);
		bot.rotationYawHead = yaw;
		server.getPlayerList().serverUpdateMovingPlayer(bot);
		return bot;
	}

	@Override
	public void onUpdate() {
		if (this.getHealth() > 0.0F) this.actions.tick(this);
		super.onUpdate();
		this.onUpdateEntity(); // vanilla does this when the client's movement packet arrives
		this.mcServer.getPlayerList().serverUpdateMovingPlayer(this);
		if (this.getHealth() <= 0.0F && this.deathTime >= 18 && !this.loggedOut) respawnInPlace();
	}

	/**
	 * Respawns like a client pressing Respawn, but keeps this entity: back to full health
	 * at the world spawn (or bed), empty-handed, and shown again to everyone.
	 */
	void respawnInPlace() {
		WorldServer ws = this.getServerWorld();
		ws.getEntityTracker().untrackEntity(this);
		this.deathTime = 0;
		this.isDead = false;
		this.setHealth(this.getMaxHealth());
		this.getFoodStats().setFoodLevel(20);
		this.clearActivePotions();
		this.extinguish();
		this.fallDistance = 0;
		this.motionX = this.motionY = this.motionZ = 0;
		if (!ws.getGameRules().getBoolean("keepInventory")) {
			this.inventory.clear();
			this.experienceLevel = 0;
			this.experience = 0;
			this.experienceTotal = 0;
		}
		BlockPos spawn = this.getBedLocation() != null ? this.getBedLocation() : ws.getTopSolidOrLiquidBlock(ws.getSpawnPoint());
		this.setPositionAndUpdate(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D);
		this.actions = this.actions.afterDeath();
		ws.getEntityTracker().trackEntity(this);
		this.mcServer.getPlayerList().serverUpdateMovingPlayer(this);
		this.sendPlayerAbilities();
	}

	/** Fall damage: real players report falls in movement packets; bots work them out here. */
	@Override
	protected void updateFallState(double y, boolean onGroundIn, IBlockState state, BlockPos pos) {
		this.handleFalling(y, onGroundIn);
	}

	@Override
	public void onDeath(DamageSource cause) {
		super.onDeath(cause);
		this.actions.stopAll(this);
	}

	public void logout() {
		if (loggedOut) return;
		loggedOut = true;
		this.mcServer.getPlayerList().playerLoggedOut(this);
	}
}
