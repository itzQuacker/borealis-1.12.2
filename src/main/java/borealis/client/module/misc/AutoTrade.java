package borealis.client.module.misc;

import java.util.HashMap;
import java.util.Map;

import borealis.client.Borealis;
import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.CommandModule;
import borealis.client.util.GuiUtil;
import borealis.client.util.InvUtil;
import borealis.client.util.PlayerUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.client.gui.GuiMerchant;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerMerchant;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.util.EnumHand;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;

/**
 * Goal-driven villager trading. ".trade want <item>" sets what you want
 * (matches the trade's result name), ".trade goal <n>" how many. While on,
 * it opens nearby villagers, picks the matching trade, moves the payment in,
 * takes the result, and moves on when a villager's trade is used up.
 */
public class AutoTrade extends Module implements CommandModule {

	// container slots in ContainerMerchant
	private static final int IN1 = 0, IN2 = 1, OUT = 2, INV_START = 3, INV_END = 38;

	private final Setting autoOpen = addCheck("Open villagers", true);
	private final Setting delay = addSlider("Delay ms", 250, 50, 1500, true);
	private final Setting reach = addSlider("Villager reach", 4, 2, 6, false);
	private final Setting restock = addSlider("Skip traded-out villager (min)", 5, 1, 30, true);
	private final Setting rotate = addCheck("Look at villagers", true);
	private final Setting stopWhenOut = addCheck("Turn off when out of payment", true);
	private final Setting goalSound = addCheck("Sound when goal reached", true);

	private String want = "";
	private int goal = 64;
	private int startCount = -1;
	private long last;
	private final Map<Integer, Long> exhausted = new HashMap<Integer, Long>();
	private int talkingTo = -1;

	public AutoTrade() {
		super("AutoTrade", "Trades with villagers until you reach a goal (.trade)", Category.BAGEL);
	}

	public String command() {
		return "trade";
	}

	public String usage() {
		return ".trade want <item> | goal <n> | info";
	}

	public void onCommand(String[] a) {
		if (a.length >= 2 && a[0].equalsIgnoreCase("want")) {
			StringBuilder sb = new StringBuilder();
			for (int i = 1; i < a.length; i++) sb.append(i > 1 ? " " : "").append(a[i]);
			want = sb.toString().toLowerCase();
			Borealis.instance.extra.put("trade.want", want);
			PlayerUtil.chat("Trading for §f" + want);
		} else if (a.length >= 2 && a[0].equalsIgnoreCase("goal")) {
			goal = Math.max(1, Integer.parseInt(a[1]));
			Borealis.instance.extra.put("trade.goal", String.valueOf(goal));
			PlayerUtil.chat("Goal: §f" + goal);
		} else {
			PlayerUtil.chat("Want: §f" + (want.isEmpty() ? "anything" : want) + "§7, goal: §f" + goal
					+ (startCount >= 0 ? "§7, got §f" + progress() : ""));
		}
	}

	@Override
	public void onConfigLoaded() {
		String w = Borealis.instance.extra.get("trade.want");
		if (w != null) want = w;
		String g = Borealis.instance.extra.get("trade.goal");
		if (g != null) {
			try {
				goal = Integer.parseInt(g);
			} catch (NumberFormatException ignored) {
			}
		}
	}

	@Override
	public void onEnable() {
		startCount = -1;
		exhausted.clear();
	}

	private boolean resultMatches(ItemStack result) {
		return want.isEmpty() || GuiUtil.name(result).toLowerCase().contains(want);
	}

	private int countWanted() {
		int n = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = mc.player.inventory.getStackInSlot(i);
			if (!InvUtil.isEmpty(s) && !want.isEmpty() && resultMatches(s)) n += s.func_190916_E();
		}
		return n;
	}

	private int progress() {
		return Math.max(0, countWanted() - startCount);
	}

	@Override
	public void onUpdate() {
		if (!PlayerUtil.inGame()) return;
		if (startCount < 0) startCount = countWanted();
		if (!want.isEmpty() && progress() >= goal) {
			PlayerUtil.chat("§aTrade goal reached: " + progress() + " " + want);
			if (goalSound.getValBoolean()) mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord
					.getMasterRecord(net.minecraft.init.SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0F));
			if (mc.currentScreen instanceof GuiMerchant) mc.player.closeScreen();
			setToggled(false);
			return;
		}
		if (System.currentTimeMillis() - last < (long) delay.getValDouble()) return;
		last = System.currentTimeMillis();

		if (mc.currentScreen instanceof GuiMerchant) {
			trade((GuiMerchant) mc.currentScreen);
		} else if (mc.currentScreen == null && autoOpen.getValBoolean()) {
			openNearestVillager();
		}
	}

	private void trade(GuiMerchant gui) {
		Container c = mc.player.openContainer;
		if (!(c instanceof ContainerMerchant)) return;
		MerchantRecipeList recipes = gui.getMerchant().getRecipes(mc.player);
		if (recipes == null) return; // trades not received yet

		int index = -1;
		for (int i = 0; i < recipes.size(); i++) {
			MerchantRecipe r = recipes.get(i);
			if (!r.isRecipeDisabled() && resultMatches(r.getItemToSell())) {
				index = i;
				break;
			}
		}
		if (index == -1) { // nothing (left) to buy from this villager
			markExhausted();
			mc.player.closeScreen();
			return;
		}
		MerchantRecipe r = recipes.get(index);
		((ContainerMerchant) c).setCurrentRecipeIndex(index);
		PacketBuffer buf = new PacketBuffer(Unpooled.buffer());
		buf.writeInt(index);
		mc.getConnection().sendPacket(new CPacketCustomPayload("MC|TrSel", buf));

		if (!fill(c, IN1, r.getItemToBuy()) || (r.hasSecondItemToBuy() && !fill(c, IN2, r.getSecondItemToBuy()))) {
			PlayerUtil.chat("§cOut of payment items for that trade");
			mc.player.closeScreen();
			if (stopWhenOut.getValBoolean()) setToggled(false);
			else markExhausted();
			return;
		}
		if (!InvUtil.isEmpty(c.getSlot(OUT).getStack())) {
			GuiUtil.click(OUT, 0, ClickType.QUICK_MOVE); // shift-click takes as many trades as possible
		}
	}

	/** Makes sure an input slot holds at least {@code need}; returns false if we don't have it. */
	private boolean fill(Container c, int slot, ItemStack need) {
		ItemStack in = c.getSlot(slot).getStack();
		if (!InvUtil.isEmpty(in) && ItemStack.areItemsEqual(in, need) && in.func_190916_E() >= need.func_190916_E()) return true;
		for (int i = INV_START; i <= INV_END && i < c.inventorySlots.size(); i++) {
			ItemStack s = c.getSlot(i).getStack();
			if (InvUtil.isEmpty(s) || !ItemStack.areItemsEqual(s, need)) continue;
			GuiUtil.click(i, 0, ClickType.PICKUP);
			GuiUtil.click(slot, 0, ClickType.PICKUP);
			if (!InvUtil.isEmpty(mc.player.inventory.getItemStack())) GuiUtil.click(i, 0, ClickType.PICKUP);
			return true;
		}
		return false;
	}

	private void markExhausted() {
		if (talkingTo != -1) exhausted.put(talkingTo, System.currentTimeMillis());
	}

	private void openNearestVillager() {
		long now = System.currentTimeMillis();
		EntityVillager best = null;
		double bestD = reach.getValDouble() * reach.getValDouble();
		for (Entity e : mc.world.loadedEntityList) {
			if (!(e instanceof EntityVillager) || ((EntityVillager) e).isChild()) continue;
			Long t = exhausted.get(e.getEntityId());
			if (t != null && now - t < (long) restock.getValDouble() * 60 * 1000L) continue; // trades restock later
			double d = mc.player.getDistanceSqToEntity(e);
			if (d < bestD) {
				bestD = d;
				best = (EntityVillager) e;
			}
		}
		if (best == null) return;
		talkingTo = best.getEntityId();
		if (rotate.getValBoolean()) {
			float[] rot = PlayerUtil.rotationsTo(best);
			PlayerUtil.sendRotation(rot[0], rot[1]);
		}
		mc.playerController.interactWithEntity(mc.player, best, EnumHand.MAIN_HAND);
	}

	@Override
	public String getInfo() {
		return want.isEmpty() ? "any" : progress() + "/" + goal;
	}
}
