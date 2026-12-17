package net.minecraft.world.biome;

public class BiomeOcean extends Biome {
	public BiomeOcean(Biome.BiomeProperties properties) {
		super(properties);
		this.spawnableCreatureList.clear();
	}

	public Biome.TempCategory getTempCategory() {
		return Biome.TempCategory.OCEAN;
	}

	public void decorate(net.minecraft.world.World worldIn, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.util.math.BlockPos pos) {
		super.decorate(worldIn, rand, pos);
		net.minecraft.backport.v1_13.OceanPlants.decorate(worldIn, rand, pos, this); // Backport (1.13): kelp, seagrass, sea pickles
	}
}
