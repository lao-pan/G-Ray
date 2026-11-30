package gray;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStairs;

final class BlockVariants {
    private static final int LAST_STAIR_STATE = 7;

    private BlockVariants() {}

    private static boolean vanillaStairs(Block block) {
        // A mod's subclass may use metadata for real variants instead of just orientation.
        return block != null && block.getClass() == BlockStairs.class;
    }

    static int fromStack(Block block, int damage) {
        return stablePlacement(block, OreVariants.stable(block, damage));
    }

    static int stablePlacement(Block block, int meta) {
        // Vanilla stairs use two bits for facing and one bit for the upper half.
        return meta > 0 && meta <= LAST_STAIR_STATE && vanillaStairs(block) ? 0 : meta;
    }

    static boolean hasOpposingPlacementOverride(Block block, String id, String key, RuleSet rules, boolean target) {
        if (!vanillaStairs(block) || rules.overrides().containsKey(key)) return false;
        for (int meta = 1; meta <= LAST_STAIR_STATE; meta++) {
            Boolean value = rules.overrides().get(RuleSet.variantKey(id, meta));
            if (value != null && value != target) return true;
        }
        return false;
    }
}
