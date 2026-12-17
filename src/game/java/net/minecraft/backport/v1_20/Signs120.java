package net.minecraft.backport.v1_20;

import java.util.HashMap;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.BlockWallSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Signs for the newer woods and 1.20 hanging signs for every wood, plus what signs learned
 * after 1.12: dyed text (1.14), glowing text (1.17 glow ink; an ink sac takes it away),
 * waxing with honeycomb and editing a placed sign by using it (1.20).
 */
public final class Signs120 {

	private Signs120() {
	}

	static final Map<Block, ResourceLocation> TEXTURES = new HashMap<Block, ResourceLocation>();
	public static final Map<Block, Item> ITEMS = new HashMap<Block, Item>();
	static final ResourceLocation OAK_HANGING = new ResourceLocation("textures/entity/signs/hanging/oak.png");

	public static ResourceLocation texture(Block b, ResourceLocation fallback) {
		ResourceLocation t = TEXTURES.get(b);
		return t != null ? t : fallback;
	}

	// ------------------------------------------------------------------ interaction
	/** Dye, glow ink, ink sac, honeycomb, or (empty hand, not waxed) edit again. Server side. */
	public static boolean use(World world, BlockPos pos, TileEntitySign te, EntityPlayer player, EnumHand hand) {
		ItemStack s = player.getHeldItem(hand);
		Item i = s.getItem();
		boolean changed = false;
		if (te.bpWaxed) {
			if (i == Items.DYE || i == net.minecraft.backport.v1_17.Backport117.GLOW_INK_SAC || i == net.minecraft.backport.v1_15.Backport115.HONEYCOMB) {
				world.playSound(null, pos, SoundEvents.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 1.0F, 1.0F);
				return true;
			}
			return false;
		}
		if (i == Items.DYE) {
			EnumDyeColor c = EnumDyeColor.byDyeDamage(s.getMetadata());
			if (c == EnumDyeColor.BLACK && te.bpGlow) { // an ink sac takes the glow away
				te.bpGlow = false;
				changed = true;
			} else if (te.bpColor != c) {
				te.bpColor = c;
				changed = true;
			}
		} else if (i != null && i == net.minecraft.backport.v1_17.Backport117.GLOW_INK_SAC) {
			if (!te.bpGlow) {
				te.bpGlow = true;
				changed = true;
				world.playSound(null, pos, SoundEvents.ENTITY_SQUID_AMBIENT, SoundCategory.BLOCKS, 1.0F, 1.2F);
			}
		} else if (i != null && i == net.minecraft.backport.v1_15.Backport115.HONEYCOMB) {
			te.bpWaxed = true;
			changed = true;
			world.playEvent(2005, pos, 0);
		} else if (s.func_190926_b() && !player.isSneaking() && !hasClickCommand(te)) {
			te.setEditable(true);
			te.setPlayer(player);
			player.openEditSign(te);
			return true;
		} else return false;
		if (changed) {
			if (!player.capabilities.isCreativeMode) s.func_190918_g(1);
			te.markDirty();
			IBlockState st = world.getBlockState(pos);
			world.notifyBlockUpdate(pos, st, st, 3);
		}
		return true;
	}

	static boolean hasClickCommand(TileEntitySign te) {
		for (ITextComponent c : te.signText) if (c != null && c.getStyle().getClickEvent() != null) return true;
		return false;
	}

	/** Draws one line of sign text in the sign's colour; glowing text is bright with an outline. */
	public static void drawLine(FontRenderer fr, TileEntitySign te, String s, int x, int y) {
		int c = te.bpColor == EnumDyeColor.BLACK ? 0 : te.bpColor.func_193350_e();
		if (!te.bpGlow) {
			int r = (c >> 16 & 255) * 4 / 10, g = (c >> 8 & 255) * 4 / 10, b = (c & 255) * 4 / 10;
			fr.drawString(s, x, y, r << 16 | g << 8 | b);
			return;
		}
		int outline = te.bpColor == EnumDyeColor.BLACK ? 0xF0EBCC : ((c >> 16 & 255) * 4 / 10) << 16 | ((c >> 8 & 255) * 4 / 10) << 8 | (c & 255) * 4 / 10;
		int text = te.bpColor == EnumDyeColor.BLACK ? 0 : c;
		OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
		String plain = net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(s);
		for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) if (dx != 0 || dy != 0) fr.drawString(plain, x + dx, y + dy, outline);
		GlStateManager.translate(0, 0, -0.5F);
		fr.drawString(s, x, y, text);
		GlStateManager.translate(0, 0, 0.5F);
	}

	// ------------------------------------------------------------------ signs for newer woods
	public static class Standing extends BlockStandingSign {
		public Standing() {
			this.setHardness(1.0F);
			this.setSoundType(SoundType.WOOD);
			this.disableStats();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ITEMS.get(this);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(ITEMS.get(this));
		}
	}

	public static class Wall extends BlockWallSign {
		public Wall() {
			this.setHardness(1.0F);
			this.setSoundType(SoundType.WOOD);
			this.disableStats();
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ITEMS.get(this);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(ITEMS.get(this));
		}
	}

	// ------------------------------------------------------------------ hanging signs
	/** The block entity of hanging signs (a sign with its own renderer). */
	public static class HangingSignTE extends TileEntitySign {
	}

	/** Something a hanging sign hangs from the ceiling by its chains (rotation like a standing sign). */
	public static class Hanging extends BlockContainer {
		public static final PropertyInteger ROTATION = PropertyInteger.create("rotation", 0, 15);
		static final AxisAlignedBB BOX = new AxisAlignedBB(0.1875D, 0.0D, 0.1875D, 0.8125D, 1.0D, 0.8125D);

		public Hanging() {
			super(Material.WOOD);
			this.setHardness(1.0F);
			this.setSoundType(SoundType.WOOD);
			this.disableStats();
			if (this.blockState.getProperties().contains(ROTATION)) this.setDefaultState(this.blockState.getBaseState().withProperty(ROTATION, Integer.valueOf(0)));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { ROTATION });
		}

		public int getMetaFromState(IBlockState s) {
			return ((Integer) s.getValue(ROTATION)).intValue();
		}

		public IBlockState getStateFromMeta(int m) {
			return this.getDefaultState().withProperty(ROTATION, Integer.valueOf(m & 15));
		}

		public TileEntity createNewTileEntity(World world, int meta) {
			return new HangingSignTE();
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return BOX;
		}

		public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return NULL_AABB;
		}

		public boolean isOpaqueCube(IBlockState state) {
			return false;
		}

		public boolean isFullCube(IBlockState state) {
			return false;
		}

		public boolean isPassable(IBlockAccess world, BlockPos pos) {
			return true;
		}

		public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
			return BlockFaceShape.UNDEFINED;
		}

		boolean canStay(World world, BlockPos pos) {
			IBlockState up = world.getBlockState(pos.up());
			return up.getMaterial().isSolid() || up.getBlock() instanceof net.minecraft.block.BlockFence || up.getBlock() instanceof net.minecraft.block.BlockPane
					|| up.getBlock() instanceof net.minecraft.block.BlockWall || up.getBlock() instanceof Hanging;
		}

		public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
			if (!canStay(world, pos)) {
				this.dropBlockAsItem(world, pos, state, 0);
				world.setBlockToAir(pos);
			}
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return ITEMS.get(this);
		}

		public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
			return new ItemStack(ITEMS.get(this));
		}

		public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y,
				float z) {
			if (world.isRemote) return true;
			TileEntity te = world.getTileEntity(pos);
			if (!(te instanceof TileEntitySign)) return false;
			return use(world, pos, (TileEntitySign) te, player, hand) || ((TileEntitySign) te).executeCommand(player);
		}
	}

	/** A hanging sign on a bracket sticking out of a wall. FACING is the way its text faces (meta = facing index, like wall signs). */
	public static class WallHanging extends Hanging {
		public static final PropertyDirection FACING = BlockHorizontal.FACING;
		static final AxisAlignedBB X = new AxisAlignedBB(0.4375D, 0.375D, 0.0D, 0.5625D, 1.0D, 1.0D),
				Z = new AxisAlignedBB(0.0D, 0.375D, 0.4375D, 1.0D, 1.0D, 0.5625D);

		public WallHanging() {
			this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
		}

		protected BlockStateContainer createBlockState() {
			return new BlockStateContainer(this, new IProperty[] { FACING });
		}

		public int getMetaFromState(IBlockState s) {
			return ((EnumFacing) s.getValue(FACING)).getIndex();
		}

		public IBlockState getStateFromMeta(int m) {
			EnumFacing f = EnumFacing.getFront(m);
			return this.getDefaultState().withProperty(FACING, f.getAxis() == EnumFacing.Axis.Y ? EnumFacing.NORTH : f);
		}

		public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
			return ((EnumFacing) state.getValue(FACING)).getAxis() == EnumFacing.Axis.X ? X : Z;
		}

		boolean canStay(World world, BlockPos pos) {
			EnumFacing f = (EnumFacing) world.getBlockState(pos).getValue(FACING);
			return world.getBlockState(pos.offset(f.rotateY())).getMaterial().isSolid() || world.getBlockState(pos.offset(f.rotateYCCW())).getMaterial().isSolid();
		}
	}

	/** Places a hanging sign: under a block (hanging by chains) or against the side of one (on a bracket). */
	public static class HangingItem extends ItemBlock {
		final Hanging hanging;
		final WallHanging wall;

		public HangingItem(Hanging hanging, WallHanging wall) {
			super(hanging);
			this.hanging = hanging;
			this.wall = wall;
			this.setMaxStackSize(16);
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}

		public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing face, float hx, float hy, float hz) {
			if (face == EnumFacing.UP) return EnumActionResult.FAIL;
			BlockPos p = world.getBlockState(pos).getBlock().isReplaceable(world, pos) ? pos : pos.offset(face);
			ItemStack stack = player.getHeldItem(hand);
			if (!player.canPlayerEdit(p, face, stack) || !world.getBlockState(p).getBlock().isReplaceable(world, p)) return EnumActionResult.FAIL;
			IBlockState s;
			if (face == EnumFacing.DOWN) {
				int r = MathHelper.floor((double) ((player.rotationYaw + 180.0F) * 16.0F / 360.0F) + 0.5D) & 15;
				s = this.hanging.getDefaultState().withProperty(Hanging.ROTATION, Integer.valueOf(r));
				if (!world.getBlockState(p.up()).getMaterial().isSolid() && !(world.getBlockState(p.up()).getBlock() instanceof net.minecraft.block.BlockFence))
					return EnumActionResult.FAIL;
			} else {
				s = this.wall.getDefaultState().withProperty(WallHanging.FACING, face.rotateY());
			}
			if (world.isRemote) return EnumActionResult.SUCCESS;
			world.setBlockState(p, s, 11);
			world.playSound(null, p, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1.0F, 0.8F);
			TileEntity te = world.getTileEntity(p);
			if (te instanceof TileEntitySign && !ItemBlock.setTileEntityNBT(world, player, p, stack)) player.openEditSign((TileEntitySign) te);
			if (!player.capabilities.isCreativeMode) stack.func_190918_g(1);
			return EnumActionResult.SUCCESS;
		}
	}

	// ------------------------------------------------------------------ hanging sign rendering
	static class HangingModel extends ModelBase {
		final ModelRenderer board, plank, vChains;
		final ModelRenderer[] chains = new ModelRenderer[4];

		HangingModel() {
			this.textureWidth = 64;
			this.textureHeight = 32;
			board = new ModelRenderer(this, 0, 12);
			board.addBox(-7, 0, -1, 14, 10, 2);
			plank = new ModelRenderer(this, 0, 0);
			plank.addBox(-8, -6, -2, 16, 2, 4);
			vChains = new ModelRenderer(this, 14, 6);
			vChains.addBox(-6, -6, 0, 12, 6, 0);
			for (int i = 0; i < 4; i++) {
				chains[i] = new ModelRenderer(this, (i & 1) == 0 ? 0 : 6, 6);
				chains[i].addBox(-1.5F, 0, 0, 3, 6, 0);
				chains[i].setRotationPoint(i < 2 ? -5 : 5, -6, 0);
				chains[i].rotateAngleY = (i & 1) == 0 ? -(float) Math.PI / 4F : (float) Math.PI / 4F;
			}
		}
	}

	public static class HangingRenderer extends TileEntitySpecialRenderer<HangingSignTE> {
		final HangingModel model = new HangingModel();

		public void func_192841_a(HangingSignTE te, double x, double y, double z, float pt, int destroy, float alpha) {
			Block block = te.getBlockType();
			boolean wall = block instanceof WallHanging;
			float yaw;
			if (wall) {
				EnumFacing f = EnumFacing.getFront(te.getBlockMetadata());
				yaw = f == EnumFacing.NORTH ? 180.0F : f == EnumFacing.WEST ? 90.0F : f == EnumFacing.EAST ? -90.0F : 0.0F;
			} else {
				yaw = te.getBlockMetadata() * 360 / 16.0F;
			}
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) x + 0.5F, (float) y + 0.9375F, (float) z + 0.5F);
			GlStateManager.rotate(-yaw, 0.0F, 1.0F, 0.0F);
			GlStateManager.translate(0.0F, -0.3125F, 0.0F);
			GlStateManager.pushMatrix();
			GlStateManager.scale(1.0F, -1.0F, -1.0F);
			if (destroy >= 0) {
				this.bindTexture(DESTROY_STAGES[destroy]);
				GlStateManager.matrixMode(5890);
				GlStateManager.pushMatrix();
				GlStateManager.scale(4.0F, 2.0F, 1.0F);
				GlStateManager.translate(0.0625F, 0.0625F, 0.0625F);
				GlStateManager.matrixMode(5888);
			} else this.bindTexture(texture(block, OAK_HANGING));
			GlStateManager.enableRescaleNormal();
			float s = 0.0625F;
			this.model.board.render(s);
			if (wall) {
				this.model.plank.render(s);
				for (ModelRenderer c : this.model.chains) c.render(s);
			} else {
				for (ModelRenderer c : this.model.chains) c.render(s);
			}
			GlStateManager.popMatrix();
			if (destroy >= 0) {
				GlStateManager.matrixMode(5890);
				GlStateManager.popMatrix();
				GlStateManager.matrixMode(5888);
			}
			// text on both faces of the board (1.20 signs show the same text front and back here)
			FontRenderer fr = this.getFontRenderer();
			if (destroy < 0 && fr != null) {
				for (int side = 0; side < 2; side++) {
					GlStateManager.pushMatrix();
					if (side == 1) GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
					GlStateManager.translate(0.0F, -0.32F, 0.0635F);
					GlStateManager.scale(0.0085F, -0.0085F, 0.0085F);
					GlStateManager.depthMask(false);
					for (int j = 0; j < te.signText.length; j++) {
						if (te.signText[j] == null) continue;
						String str = te.signText[j].getFormattedText();
						if (fr.getStringWidth(str) > 80) str = fr.trimStringToWidth(str, 80);
						if (j == te.lineBeingEdited) str = "> " + str + " <";
						drawLine(fr, te, str, -fr.getStringWidth(str) / 2, j * 10 - te.signText.length * 5);
					}
					GlStateManager.depthMask(true);
					GlStateManager.popMatrix();
				}
			}
			GlStateManager.popMatrix();
		}
	}

	/** Registers the texture used by a sign or hanging sign block. */
	public static void texture(Block b, String path) {
		TEXTURES.put(b, new ResourceLocation(path));
	}
}
