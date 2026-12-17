package net.minecraft.backport.v1_19;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.backport.core.BPSounds;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/** 1.19 items with behaviour: recovery compass, goat horn, music disc 5. */
public final class Items119 {

	private Items119() {
	}

	/** Where (and in which dimension) this player last died; the client remembers it for the recovery compass. */
	public static BlockPos lastDeath;
	public static int lastDeathDim;

	/** Called when the death screen opens. */
	public static void died(EntityPlayer p) {
		lastDeath = new BlockPos(p);
		lastDeathDim = p.dimension;
	}

	/** Points to where you last died; spins in other dimensions or if you haven't died. */
	public static class RecoveryCompass extends Item {
		public RecoveryCompass() {
			this.setCreativeTab(CreativeTabs.TOOLS);
			this.addPropertyOverride(new ResourceLocation("angle"), new IItemPropertyGetter() {
				double rotation, rota;
				long lastTick;

				public float apply(ItemStack stack, @Nullable World world, @Nullable EntityLivingBase holder) {
					Entity e = holder != null ? holder : stack.getItemFrame();
					if (e == null) return 0.0F;
					if (world == null) world = e.world;
					double d;
					if (lastDeath != null && e.dimension == lastDeathDim) {
						double facing = holder != null ? e.rotationYaw : MathHelper.clampAngle(180 + ((EntityItemFrame) e).facingDirection.getHorizontalIndex() * 90);
						facing = MathHelper.func_191273_b(facing / 360.0D, 1.0D);
						double to = Math.atan2(lastDeath.getZ() + 0.5D - e.posZ, lastDeath.getX() + 0.5D - e.posX) / (Math.PI * 2D);
						d = 0.5D - (facing - 0.25D - to);
					} else {
						d = (world.getTotalWorldTime() % 40) / 40.0D; // no death to point to: it spins
						return MathHelper.positiveModulo((float) d, 1.0F);
					}
					if (holder != null && world.getTotalWorldTime() != lastTick) {
						lastTick = world.getTotalWorldTime();
						double delta = MathHelper.func_191273_b(d - rotation + 0.5D, 1.0D) - 0.5D;
						rota = (rota + delta * 0.1D) * 0.8D;
						rotation = MathHelper.func_191273_b(rotation + rota, 1.0D);
					}
					return MathHelper.positiveModulo((float) (holder != null ? rotation : d), 1.0F);
				}
			});
		}
	}

	/** The eight goat horn sounds; goats that scream drop the last four. */
	public static final String[] INSTRUMENTS = { "ponder", "sing", "seek", "feel", "admire", "call", "yearn", "dream" };

	public static class GoatHorn extends Item {
		public GoatHorn() {
			this.setMaxStackSize(1);
			this.setCreativeTab(CreativeTabs.MISC);
		}

		public static ItemStack of(Item horn, int instrument) {
			ItemStack s = new ItemStack(horn);
			NBTTagCompound t = new NBTTagCompound();
			t.setString("instrument", "minecraft:" + INSTRUMENTS[instrument] + "_goat_horn");
			s.setTagCompound(t);
			return s;
		}

		static int instrument(ItemStack s) {
			String n = s.hasTagCompound() ? s.getTagCompound().getString("instrument") : "";
			for (int i = 0; i < INSTRUMENTS.length; i++) if (n.contains(INSTRUMENTS[i])) return i;
			return 0;
		}

		public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
			ItemStack s = player.getHeldItem(hand);
			int i = instrument(s);
			world.playSound(null, player.posX, player.posY, player.posZ, BPSounds.get("item.goat_horn.sound." + i), SoundCategory.RECORDS, 16.0F, 1.0F);
			player.getCooldownTracker().setCooldown(this, 140);
			player.setActiveHand(hand);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, s);
		}

		public EnumAction getItemUseAction(ItemStack s) {
			return EnumAction.TOOT_HORN; // held up to the mouth
		}

		public int getMaxItemUseDuration(ItemStack s) {
			return 140;
		}

		public void addInformation(ItemStack s, @Nullable World world, List<String> tip, ITooltipFlag flag) {
			String n = INSTRUMENTS[instrument(s)];
			tip.add(TextFormatting.GRAY + n.substring(0, 1).toUpperCase() + n.substring(1));
		}

		public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
			if (this.func_194125_a(tab)) for (int i = 0; i < INSTRUMENTS.length; i++) items.add(of(this, i));
		}
	}

	/** Music disc "5" (put together from 9 disc fragments found in ancient cities). */
	public static class Disc5 extends net.minecraft.item.ItemRecord {
		public Disc5() {
			super("5", BPSounds.get("music_disc.5"));
		}
	}
}
