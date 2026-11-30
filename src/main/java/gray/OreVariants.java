package gray;

import gregtech.api.enums.Materials;
import gregtech.common.blocks.GTBlockOre;
import gregtech.common.blocks.BlockOresAbstractLegacy;
import gregtech.common.blocks.TileEntityOres;
import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;

/** Adapter for the GregTech build bundled with the target GTNH version. */
final class OreVariants {
    private OreVariants() {}

    static boolean isLegacy(Block block) { return block instanceof BlockOresAbstractLegacy; }

    static int stable(Block block, int meta) {
        if (block instanceof GTBlockOre && ((GTBlockOre) block).isNatural(meta)) {
            return meta - GTBlockOre.NATURAL_ORE_META_OFFSET;
        }
        return meta;
    }

    static String materialName(Block block, int meta) {
        if (!(block instanceof GTBlockOre)) return null;
        Materials material = ((GTBlockOre) block).getMaterial(meta);
        return material == null ? null : material.getInternalName();
    }

    static Integer inWorld(IBlockAccess access, Block block, int x, int y, int z) {
        if (isLegacy(block)) {
            TileEntity tile = access.func_147438_o(x, y, z);
            return tile instanceof TileEntityOres ? (int) ((TileEntityOres) tile).mMetaData : null;
        }
        return stable(block, access.func_72805_g(x, y, z));
    }
}
