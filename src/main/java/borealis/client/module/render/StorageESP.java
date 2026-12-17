package borealis.client.module.render;

import borealis.client.module.Category;
import borealis.client.module.Module;
import borealis.client.settings.Setting;
import borealis.client.util.PlayerUtil;
import borealis.client.util.RenderUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

public class StorageESP extends Module {

	private final Setting chests = addCheck("Chests", true);
	private final Setting enderChests = addCheck("Ender chests", true);
	private final Setting shulkers = addCheck("Shulkers", true);
	private final Setting other = addCheck("Furnaces/Hoppers", false);
	private final Setting fill = addCheck("Fill", true);
	private final Setting chestColour = addColor("Chest colour", 0xFFAA00);
	private final Setting enderColour = addColor("Ender chest colour", 0xAA00FF);
	private final Setting shulkerColour = addColor("Shulker colour", 0xFF55FF);
	private final Setting otherColour = addColor("Furnace/Hopper colour", 0xAAAAAA);

	private int count;

	public StorageESP() {
		super("StorageESP", "Highlights chests and shulkers (base hunting)", Category.RENDER);
	}

	@Override
	public void onRender3D(float pt) {
		if (!PlayerUtil.inGame()) return;
		count = 0;
		RenderUtil.begin3D(1.5F, pt);
		for (TileEntity te : mc.world.loadedTileEntityList) {
			int color = colorFor(te);
			if (color == 0) continue;
			BlockPos p = te.getPos();
			AxisAlignedBB bb = new AxisAlignedBB(p.getX() + 0.0625D, p.getY(), p.getZ() + 0.0625D,
					p.getX() + 0.9375D, p.getY() + 0.875D, p.getZ() + 0.9375D);
			RenderUtil.box(bb, color, fill.getValBoolean());
			count++;
		}
		RenderUtil.end3D();
	}

	private int colorFor(TileEntity te) {
		if (te instanceof TileEntityChest) return chests.getValBoolean() ? 0xFF000000 | chestColour.color() : 0;
		if (te instanceof TileEntityEnderChest) return enderChests.getValBoolean() ? 0xFF000000 | enderColour.color() : 0;
		if (te instanceof TileEntityShulkerBox) return shulkers.getValBoolean() ? 0xFF000000 | shulkerColour.color() : 0;
		if (te instanceof TileEntityFurnace || te instanceof TileEntityHopper) return other.getValBoolean() ? 0xFF000000 | otherColour.color() : 0;
		return 0;
	}

	@Override
	public String getInfo() {
		return String.valueOf(count);
	}
}
