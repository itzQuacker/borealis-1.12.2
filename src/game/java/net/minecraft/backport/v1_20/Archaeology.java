package net.minecraft.backport.v1_20;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 1.20 archaeology: the brush, pottery sherds and what suspicious blocks hide. */
public final class Archaeology {

	private Archaeology() {
	}

	/** All pottery sherds (1.20's twenty and 1.21's flow, guster and scrape). */
	public static final String[] SHERDS = { "angler", "archer", "arms_up", "blade", "brewer", "burn", "danger", "explorer", "flow", "friend", "guster", "heart",
			"heartbreak", "howl", "miner", "mourner", "plenty", "prize", "scrape", "sheaf", "shelter", "skull", "snort" };
	public static final Item[] SHERD_ITEMS = new Item[SHERDS.length];
	static final Map<Item, ResourceLocation> PATTERNS = new HashMap<Item, ResourceLocation>();

	public static Item sherd(String name) {
		for (int i = 0; i < SHERDS.length; i++) if (SHERDS[i].equals(name)) return SHERD_ITEMS[i];
		return null;
	}

	public static ResourceLocation patternTexture(Item sherd, ResourceLocation plain) {
		if (sherd == null) return plain;
		ResourceLocation r = PATTERNS.get(sherd);
		if (r == null) {
			for (int i = 0; i < SHERDS.length; i++) if (SHERD_ITEMS[i] == sherd) PATTERNS.put(sherd, r = new ResourceLocation("textures/entity/decorated_pot/" + SHERDS[i] + "_pottery_pattern.png"));
			if (r == null) return plain;
		}
		return r;
	}

	/** What a suspicious block of this loot table gives. */
	public static ItemStack roll(String table, EaglercraftRandom r) {
		String t = table.replace("minecraft:", "").replace("archaeology/", "");
		Object[] pool;
		if (t.equals("desert_pyramid")) pool = new Object[] { "archer", "miner", "prize", "skull", Items.DIAMOND, Item.getItemFromBlock(Blocks.TNT), Items.GUNPOWDER, Items.EMERALD };
		else if (t.equals("desert_well")) pool = new Object[] { "arms_up", "brewer", Items.BRICK, Items.EMERALD, Items.STICK, Items.MUSHROOM_STEW };
		else if (t.equals("ocean_ruin_warm")) pool = new Object[] { "angler", "shelter", "snort", Backport120.SNIFFER_EGG_ITEM, Items.IRON_AXE, Items.EMERALD, Items.WHEAT, Items.WOODEN_HOE, Items.COAL, Items.GOLD_NUGGET };
		else if (t.equals("ocean_ruin_cold")) pool = new Object[] { "blade", "explorer", "mourner", "plenty", Items.IRON_AXE, Items.EMERALD, Items.WHEAT, Items.WOODEN_HOE, Items.COAL, Items.GOLD_NUGGET };
		else if (t.equals("trail_ruins_rare")) pool = new Object[] { "burn", "danger", "friend", "heart", "heartbreak", "howl", "sheaf", Backport120.trim("wayfinder"), Backport120.trim("raiser"), Backport120.trim("shaper"), Backport120.trim("host"), Backport120.MUSIC_DISC_RELIC };
		else pool = new Object[] { Items.EMERALD, Items.WHEAT, Items.WOODEN_HOE, Items.CLAY_BALL, Items.BRICK, Items.DYE, Items.STRING, Items.LEAD, Items.BEETROOT_SEEDS, Item.getItemFromBlock(Blocks.DEADBUSH), Items.FLOWER_POT, Item.getItemFromBlock(Blocks.STAINED_GLASS_PANE), net.minecraft.backport.v1_17.Backport117.CANDLES[0] != null ? Item.getItemFromBlock(net.minecraft.backport.v1_17.Backport117.CANDLES[0]) : Items.STICK };
		Object o = pool[r.nextInt(pool.length)];
		if (o instanceof String) o = sherd((String) o);
		if (!(o instanceof Item) || o == null) return new ItemStack(Items.BRICK);
		Item i = (Item) o;
		if (i == Items.DYE) return new ItemStack(Items.DYE, 1, new int[] { 11, 4, 12, 15, 14 }[r.nextInt(5)]);
		if (i == Item.getItemFromBlock(Blocks.STAINED_GLASS_PANE)) return new ItemStack(i, 1, r.nextInt(16));
		return new ItemStack(i);
	}

	/** The brush: hold use on suspicious sand or gravel to dig out what's inside (and brush armadillos for scutes). */
	public static class Brush extends Item {
		public Brush() {
			this.setMaxStackSize(1);
			this.setMaxDamage(64);
			this.setCreativeTab(net.minecraft.creativetab.CreativeTabs.TOOLS);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float x, float y, float z) {
			player.setActiveHand(hand);
			return EnumActionResult.SUCCESS;
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			player.setActiveHand(hand);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
		}

		public int getMaxItemUseDuration(ItemStack s) {
			return 200;
		}

		public EnumAction getItemUseAction(ItemStack s) {
			return EnumAction.BRUSH;
		}

		/** While held in use: brush whatever block you're looking at. */
		public void onUpdate(ItemStack stack, World world, Entity e, int slot, boolean selected) {
			if (!(e instanceof EntityPlayer)) return;
			EntityPlayer p = (EntityPlayer) e;
			if (!p.isHandActive() || p.getActiveItemStack() != stack) return;
			Vec3d eye = new Vec3d(p.posX, p.posY + p.getEyeHeight(), p.posZ);
			Vec3d look = p.getLook(1.0F);
			RayTraceResult r = world.rayTraceBlocks(eye, eye.addVector(look.xCoord * 5, look.yCoord * 5, look.zCoord * 5), false, false, false);
			if (r == null || r.typeOfHit != RayTraceResult.Type.BLOCK) {
				p.stopActiveHand();
				return;
			}
			BlockPos pos = r.getBlockPos();
			IBlockState s = world.getBlockState(pos);
			if (p.ticksExisted % 5 == 0) {
				world.playSound(p, pos, s.getBlock().getSoundType().getHitSound(), SoundCategory.BLOCKS, 0.6F, 1.4F);
				for (int i = 0; i < 3; i++) world.spawnParticle(EnumParticleTypes.BLOCK_DUST, r.hitVec.xCoord, r.hitVec.yCoord, r.hitVec.zCoord,
						(world.rand.nextDouble() - 0.5D) * 0.2D, 0.1D, (world.rand.nextDouble() - 0.5D) * 0.2D, Block.getStateId(s));
			}
			if (world.isRemote || !(s.getBlock() instanceof Blocks120.Suspicious)) return;
			TileEntity te = world.getTileEntity(pos);
			if (te instanceof Blocks120.ArchaeologyTE && ((Blocks120.ArchaeologyTE) te).brush(p, r.sideHit)) {
				stack.damageItem(1, p);
				p.stopActiveHand();
			}
		}
	}
}
