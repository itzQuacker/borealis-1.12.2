package borealis.client.module.combat;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/** Combat modules leave your own team alone (scoreboard team, name colour or leather armour colour). */
public class Teams extends Module {

	public static Teams INSTANCE;

	private final Setting scoreboard = addCheck("Scoreboard team", true);
	private final Setting nameColour = addCheck("Same name colour", true);
	private final Setting armour = addCheck("Same leather armour colour", false);

	public Teams() {
		super("Teams", "Combat modules don't target your teammates", Category.COMBAT);
		INSTANCE = this;
	}

	private static char colourOf(Entity e) {
		String s = e.getDisplayName().getFormattedText();
		for (int i = 0; i + 1 < s.length(); i++) {
			if (s.charAt(i) == '§') {
				char c = Character.toLowerCase(s.charAt(i + 1));
				if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) return c;
			}
		}
		return 0;
	}

	private static int leather(EntityPlayer p) {
		ItemStack s = p.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
		if (s.func_190926_b() || s.getItem() != Items.LEATHER_HELMET) s = p.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
		if (s.func_190926_b() || !(s.getItem() instanceof ItemArmor)) return -1;
		ItemArmor a = (ItemArmor) s.getItem();
		return a.getArmorMaterial() == ItemArmor.ArmorMaterial.LEATHER && a.hasColor(s) ? a.getColor(s) : -1;
	}

	public static boolean sameTeam(Entity e) {
		Teams m = INSTANCE;
		if (m == null || !m.isToggled() || !(e instanceof EntityPlayer) || mc.player == null) return false;
		if (m.scoreboard.getValBoolean() && mc.player.getTeam() != null && mc.player.isOnSameTeam(e)) return true;
		if (m.nameColour.getValBoolean()) {
			char a = colourOf(mc.player), b = colourOf(e);
			if (a != 0 && a == b && a != 'f') return true;
		}
		if (m.armour.getValBoolean()) {
			int a = leather(mc.player), b = leather((EntityPlayer) e);
			if (a != -1 && a == b) return true;
		}
		return false;
	}
}
