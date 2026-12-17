package net.minecraft.backport.v1_20;

import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_16.Backport116;
import net.minecraft.backport.v1_16.NetheriteUpgradeRecipe;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IInteractionObject;
import net.minecraft.world.World;

/**
 * The 1.20 smithing table: template + base item + addition. The netherite upgrade
 * template turns diamond gear into netherite; armour trim templates put a trim
 * (pattern + the colour of the material used) on armour. Trims show on the armour
 * when worn and in the tooltip.
 */
public final class Smithing {

	private Smithing() {
	}

	/** Trim materials: the item, its name and the colour the trim is drawn in. */
	static final String[] MATERIALS = { "quartz", "iron", "netherite", "redstone", "copper", "gold", "emerald", "diamond", "lapis", "amethyst", "resin" };
	static final int[] COLOURS = { 0xE3D4C4, 0xCECACA, 0x5A5555, 0x9A1C0E, 0xB4684D, 0xDEB12D, 0x11A036, 0x6EECD2, 0x416E97, 0x9A5CC6, 0xFC7812 };

	static int material(ItemStack s) {
		Item i = s.getItem();
		if (i == Items.QUARTZ) return 0;
		if (i == Items.IRON_INGOT) return 1;
		if (i == Backport116.NETHERITE_INGOT) return 2;
		if (i == Items.REDSTONE) return 3;
		if (i == net.minecraft.backport.v1_17.Backport117.COPPER_INGOT) return 4;
		if (i == Items.GOLD_INGOT) return 5;
		if (i == Items.EMERALD) return 6;
		if (i == Items.DIAMOND) return 7;
		if (i == Items.DYE && s.getMetadata() == 4) return 8;
		if (i == net.minecraft.backport.v1_17.Backport117.AMETHYST_SHARD) return 9;
		if (i != null && i == Item.getByNameOrId("resin_brick")) return 10;
		return -1;
	}

	static int pattern(Item template) {
		for (int i = 0; i < Backport120.TRIMS.length; i++) if (Backport120.TRIM_TEMPLATES[i] == template) return i;
		return -1;
	}

	/** What the table makes from these three, or empty. */
	public static ItemStack result(ItemStack template, ItemStack base, ItemStack addition) {
		if (template.func_190926_b() || base.func_190926_b() || addition.func_190926_b()) return ItemStack.field_190927_a;
		if (template.getItem() == Backport120.NETHERITE_UPGRADE) {
			Item up = NetheriteUpgradeRecipe.upgrade(base.getItem());
			if (up == null || addition.getItem() != Backport116.NETHERITE_INGOT) return ItemStack.field_190927_a;
			ItemStack out = new ItemStack(up);
			if (base.hasTagCompound()) out.setTagCompound(base.getTagCompound().copy());
			out.setItemDamage(base.getItemDamage());
			return out;
		}
		int p = pattern(template.getItem()), m = material(addition);
		if (p < 0 || m < 0 || !(base.getItem() instanceof ItemArmor)) return ItemStack.field_190927_a;
		ItemStack out = base.copy();
		out.func_190920_e(1);
		NBTTagCompound t = new NBTTagCompound();
		t.setString("pattern", "minecraft:" + Backport120.TRIMS[p]);
		t.setString("material", "minecraft:" + MATERIALS[m]);
		NBTTagCompound old = out.getTagCompound() != null ? out.getTagCompound().getCompoundTag("Trim") : null;
		if (old != null && old.getString("pattern").equals(t.getString("pattern")) && old.getString("material").equals(t.getString("material")))
			return ItemStack.field_190927_a;
		if (!out.hasTagCompound()) out.setTagCompound(new NBTTagCompound());
		out.getTagCompound().setTag("Trim", t);
		return out;
	}

	// ------------------------------------------------------------------ trims on armour
	public static void tooltip(ItemStack s, List<String> tip) {
		if (!s.hasTagCompound() || !s.getTagCompound().hasKey("Trim")) return;
		NBTTagCompound t = s.getTagCompound().getCompoundTag("Trim");
		String p = t.getString("pattern").replace("minecraft:", ""), m = t.getString("material").replace("minecraft:", "");
		int mi = -1;
		for (int i = 0; i < MATERIALS.length; i++) if (MATERIALS[i].equals(m)) mi = i;
		tip.add(TextFormatting.GRAY + "Upgrade:");
		String col = mi >= 0 ? nearest(COLOURS[mi]) : "";
		tip.add(" " + col + cap(p) + " Armor Trim");
		tip.add(" " + col + cap(m) + " Material");
	}

	static String cap(String s) {
		return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1);
	}

	static String nearest(int c) {
		TextFormatting best = TextFormatting.WHITE;
		int bd = Integer.MAX_VALUE;
		for (TextFormatting f : TextFormatting.values()) {
			if (!f.isColor()) continue;
			Integer fc = net.minecraft.client.Minecraft.getMinecraft().fontRendererObj.getColorCode(f.toString().charAt(1));
			int dr = (fc >> 16 & 255) - (c >> 16 & 255), dg = (fc >> 8 & 255) - (c >> 8 & 255), db = (fc & 255) - (c & 255);
			int d = dr * dr + dg * dg + db * db;
			if (d < bd) {
				bd = d;
				best = f;
			}
		}
		return best.toString();
	}

	static final java.util.Map<String, ResourceLocation> TEX = new java.util.HashMap<String, ResourceLocation>();

	/** Draws the trim of the worn piece over the armour model (called by LayerArmorBase). */
	public static void renderTrim(RenderLivingBase<?> renderer, ModelBase model, EntityLivingBase e, ItemStack s, boolean legs, float limbSwing, float amt,
			float age, float yaw, float pitch, float scale) {
		if (!s.hasTagCompound() || !s.getTagCompound().hasKey("Trim")) return;
		NBTTagCompound t = s.getTagCompound().getCompoundTag("Trim");
		String p = t.getString("pattern").replace("minecraft:", ""), m = t.getString("material").replace("minecraft:", "");
		int c = 0xFFFFFF;
		for (int i = 0; i < MATERIALS.length; i++) if (MATERIALS[i].equals(m)) c = COLOURS[i];
		String key = (legs ? "humanoid_leggings/" : "humanoid/") + p;
		ResourceLocation r = TEX.get(key);
		if (r == null) TEX.put(key, r = new ResourceLocation("textures/trims/entity/" + key + ".png"));
		renderer.bindTexture(r);
		GlStateManager.color((c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F, 1.0F);
		GlStateManager.enablePolygonOffset();
		GlStateManager.doPolygonOffset(-1.0F, -1.0F);
		model.render(e, limbSwing, amt, age, yaw, pitch, scale);
		GlStateManager.disablePolygonOffset();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Where trim templates (and the netherite upgrade) turn up: added to chest loot as it's generated. */
	public static void extraLoot(ResourceLocation table, IInventory inv, EaglercraftRandom r) {
		if (table == null || Backport120.NETHERITE_UPGRADE == null) return;
		String n = table.getResourcePath();
		Item add = null;
		if (n.equals("chests/nether_bridge")) add = r.nextInt(10) == 0 ? Backport120.NETHERITE_UPGRADE : r.nextInt(7) == 0 ? Backport120.trim("rib")
				: r.nextInt(12) == 0 ? Backport120.trim("snout") : null;
		else if (n.equals("chests/desert_pyramid") && r.nextInt(7) == 0) add = Backport120.trim("dune");
		else if (n.equals("chests/jungle_temple") && r.nextInt(3) == 0) add = Backport120.trim("wild");
		else if (n.equals("chests/woodland_mansion") && r.nextInt(2) == 0) add = Backport120.trim("vex");
		else if (n.startsWith("chests/stronghold") && r.nextInt(10) == 0) add = Backport120.trim("eye");
		else if (n.equals("chests/end_city_treasure") && r.nextInt(15) == 0) add = Backport120.trim("spire");
		else if (n.equals("chests/simple_dungeon") && r.nextInt(8) == 0) add = r.nextBoolean() ? Backport120.trim("sentry") : Backport120.trim("coast");
		else if (n.equals("chests/abandoned_mineshaft") && r.nextInt(20) == 0) add = Backport120.NETHERITE_UPGRADE;
		if (add == null) return;
		for (int tries = 0; tries < 27; tries++) {
			int slot = r.nextInt(inv.getSizeInventory());
			if (inv.getStackInSlot(slot).func_190926_b()) {
				inv.setInventorySlotContents(slot, new ItemStack(add));
				return;
			}
		}
	}

	// ------------------------------------------------------------------ the table
	public static class TableBlock extends BlockSimple {
		public TableBlock() {
			super(Material.WOOD, MapColor.WOOD, 2.5F, 2.5F, SoundType.WOOD, CreativeTabs.DECORATIONS);
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			if (!world.isRemote) player.displayGui(new Interaction(world, pos));
			return true;
		}
	}

	public static class Interaction implements IInteractionObject {
		final World world;
		final BlockPos pos;

		public Interaction(World world, BlockPos pos) {
			this.world = world;
			this.pos = pos;
		}

		public Container createContainer(InventoryPlayer inv, EntityPlayer player) {
			return new SmithingContainer(inv, this.world, this.pos);
		}

		public String getGuiID() {
			return "minecraft:smithing";
		}

		public String getName() {
			return "Upgrade Gear";
		}

		public boolean hasCustomName() {
			return false;
		}

		public ITextComponent getDisplayName() {
			return new TextComponentString("Upgrade Gear");
		}
	}

	public static class SmithingContainer extends Container {
		final InventoryBasic in = new InventoryBasic("Smithing", false, 3);
		final InventoryCraftResult out = new InventoryCraftResult();
		final World world;
		final BlockPos pos;

		public SmithingContainer(InventoryPlayer inv, World world, BlockPos pos) {
			this.world = world;
			this.pos = pos;
			this.in.addInventoryChangeListener(i -> this.onCraftMatrixChanged(i));
			this.addSlotToContainer(new Slot(this.in, 0, 8, 48));
			this.addSlotToContainer(new Slot(this.in, 1, 26, 48));
			this.addSlotToContainer(new Slot(this.in, 2, 44, 48));
			this.addSlotToContainer(new Slot(this.out, 0, 98, 48) {
				public boolean isItemValid(ItemStack s) {
					return false;
				}

				public ItemStack func_190901_a(EntityPlayer p, ItemStack s) {
					for (int i = 0; i < 3; i++) {
						ItemStack x = SmithingContainer.this.in.getStackInSlot(i);
						if (!x.func_190926_b()) x.func_190918_g(1);
						SmithingContainer.this.in.setInventorySlotContents(i, x.func_190926_b() ? ItemStack.field_190927_a : x);
					}
					if (!SmithingContainer.this.world.isRemote)
						SmithingContainer.this.world.playSound(null, SmithingContainer.this.pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.6F, 1.4F);
					return s;
				}
			});
			for (int i = 0; i < 3; ++i) for (int j = 0; j < 9; ++j) this.addSlotToContainer(new Slot(inv, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
			for (int k = 0; k < 9; ++k) this.addSlotToContainer(new Slot(inv, k, 8 + k * 18, 142));
		}

		public void onCraftMatrixChanged(IInventory i) {
			this.out.setInventorySlotContents(0, result(this.in.getStackInSlot(0), this.in.getStackInSlot(1), this.in.getStackInSlot(2)));
			this.detectAndSendChanges();
		}

		public boolean canInteractWith(EntityPlayer p) {
			return p.getDistanceSq(this.pos.getX() + 0.5D, this.pos.getY() + 0.5D, this.pos.getZ() + 0.5D) <= 64.0D;
		}

		public void onContainerClosed(EntityPlayer p) {
			super.onContainerClosed(p);
			if (!this.world.isRemote) this.func_193327_a(p, this.world, this.in);
		}

		public ItemStack transferStackInSlot(EntityPlayer p, int index) {
			Slot slot = this.inventorySlots.get(index);
			if (slot == null || !slot.getHasStack()) return ItemStack.field_190927_a;
			ItemStack s = slot.getStack(), copy = s.copy();
			if (index == 3) {
				if (!this.mergeItemStack(s, 4, 40, true)) return ItemStack.field_190927_a;
				slot.onSlotChange(s, copy);
			} else if (index < 3) {
				if (!this.mergeItemStack(s, 4, 40, false)) return ItemStack.field_190927_a;
			} else {
				int target = s.getItem() == Backport120.NETHERITE_UPGRADE || pattern(s.getItem()) >= 0 ? 0
						: (s.getItem() instanceof ItemArmor || NetheriteUpgradeRecipe.upgrade(s.getItem()) != null) ? 1 : 2;
				if (!this.mergeItemStack(s, target, target + 1, false)) return ItemStack.field_190927_a;
			}
			if (s.func_190926_b()) slot.putStack(ItemStack.field_190927_a);
			else slot.onSlotChanged();
			if (s.func_190916_E() == copy.func_190916_E()) return ItemStack.field_190927_a;
			slot.func_190901_a(p, s);
			return copy;
		}
	}

	/** The smithing screen (uses the 1.20 smithing background). */
	public static class Gui extends GuiContainer {
		static final ResourceLocation BG = new ResourceLocation("textures/gui/container/smithing.png");

		public Gui(InventoryPlayer inv, World world) {
			super(new SmithingContainer(inv, world, BlockPos.ORIGIN));
		}

		public void drawScreen(int mx, int my, float pt) {
			this.drawDefaultBackground();
			super.drawScreen(mx, my, pt);
			this.func_191948_b(mx, my);
		}

		protected void drawGuiContainerForegroundLayer(int mx, int my) {
			this.fontRendererObj.drawString("Upgrade Gear", 44, 15, 4210752);
			this.fontRendererObj.drawString(net.minecraft.client.resources.I18n.format("container.inventory"), 8, this.ySize - 94, 4210752);
		}

		protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			this.mc.getTextureManager().bindTexture(BG);
			this.drawTexturedModalRect((this.width - this.xSize) / 2, (this.height - this.ySize) / 2, 0, 0, this.xSize, this.ySize);
		}
	}
}
