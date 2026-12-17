package net.minecraft.backport.v1_15.mob;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/** 1.15 bee nests: hung on the trunk of an oak or birch tree under its leaves, with 2-3 bees inside. */
public final class BeeNests {

	private BeeNests() {
	}

	public static void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		String n = biome.getBiomeName().toLowerCase();
		int chance = n.contains("flower") ? 3 : (n.contains("plains") || n.contains("meadow")) ? 6 : n.contains("forest") ? 30 : 0;
		if (chance == 0 || rand.nextInt(chance) != 0 || net.minecraft.backport.v1_15.Backport115.BEE_NEST == null) return;
		for (int tries = 0; tries < 24; tries++) {
			BlockPos top = world.getHeight(corner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
			BlockPos p = top.down();
			while (p.getY() > 1 && world.getBlockState(p).getMaterial() == Material.LEAVES) p = p.down();
			if (!(world.getBlockState(p).getBlock() instanceof BlockLog)) continue;
			// go down the trunk to just under the crown
			BlockPos under = p;
			while (under.getY() > 1 && world.getBlockState(under.down()).getBlock() instanceof BlockLog) under = under.down();
			BlockPos spot = under.up(Math.min(2, p.getY() - under.getY()));
			EnumFacing f = EnumFacing.Plane.HORIZONTAL.random(rand);
			BlockPos nest = spot.offset(f);
			if (!world.isAirBlock(nest)) continue;
			world.setBlockState(nest, net.minecraft.backport.v1_15.Backport115.BEE_NEST.getDefaultState().withProperty(BlockBeehive.FACING, f), 2);
			TileEntity te = world.getTileEntity(nest);
			if (te instanceof TileEntityBeehive) {
				int bees = 2 + rand.nextInt(2);
				for (int i = 0; i < bees; i++) {
					EntityBee bee = new EntityBee(world);
					bee.hivePos = nest;
					NBTTagCompound c = new NBTTagCompound();
					bee.writeToNBTOptional(c);
					((TileEntityBeehive) te).addNewBee(c);
				}
			}
			return;
		}
	}
}
