package net.minecraft.item;

import com.google.common.collect.Sets;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

public class ItemAxe extends ItemTool {
	private static final Set<Block> EFFECTIVE_ON = Sets.newHashSet(Blocks.PLANKS, Blocks.BOOKSHELF, Blocks.LOG,
			Blocks.LOG2, Blocks.CHEST, Blocks.PUMPKIN, Blocks.LIT_PUMPKIN, Blocks.MELON_BLOCK, Blocks.LADDER,
			Blocks.WOODEN_BUTTON, Blocks.WOODEN_PRESSURE_PLATE);
	private static final float[] ATTACK_DAMAGES = new float[] { 6.0F, 8.0F, 8.0F, 8.0F, 6.0F, 9.0F, 8.0F }; // Backport: + copper
	private static final float[] ATTACK_SPEEDS = new float[] { -3.2F, -3.2F, -3.1F, -3.0F, -3.0F, -3.0F, -3.2F }; // Backport: + netherite, copper

	protected ItemAxe(Item.ToolMaterial material) {
		super(material, EFFECTIVE_ON);
		// Borealis: maces sent by newer servers as a stand-in axe get the mace model
		this.addPropertyOverride(new net.minecraft.util.ResourceLocation("bc_mace"), new IItemPropertyGetter() {
			public float apply(ItemStack stack, @javax.annotation.Nullable net.minecraft.world.World worldIn,
					@javax.annotation.Nullable net.minecraft.entity.EntityLivingBase entityIn) {
				return borealis.client.util.Maces.isMace(stack) ? 1.0F : 0.0F;
			}
		});
		this.damageVsEntity = ATTACK_DAMAGES[material.ordinal()];
		this.attackSpeed = ATTACK_SPEEDS[material.ordinal()];
	}

	public float getStrVsBlock(ItemStack stack, IBlockState state) {
		Material material = state.getMaterial();
		return material != Material.WOOD && material != Material.PLANTS && material != Material.VINE
				? super.getStrVsBlock(stack, state)
				: this.efficiencyOnProperMaterial;
	}

	/** Backport (1.13): right-click a log or wood to strip its bark. */
	public net.minecraft.util.EnumActionResult onItemUse(net.minecraft.entity.player.EntityPlayer player, net.minecraft.world.World worldIn,
			net.minecraft.util.math.BlockPos pos, net.minecraft.util.EnumHand hand, net.minecraft.util.EnumFacing facing, float hitX, float hitY, float hitZ) {
		return net.minecraft.backport.v1_13.Stripping.onAxeUse(player, worldIn, pos, hand, facing);
	}
}
