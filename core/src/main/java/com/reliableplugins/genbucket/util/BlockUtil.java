package com.reliableplugins.genbucket.util;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;

/**
 * Bukkit-only block writing. Replaces the per-version NMS adapters:
 * {@code setType(material, false)} is the supported way to write a block
 * without triggering physics/light cascades, which is what the NMS path
 * existed for. Cannon/redstone behaviour is untouched because no physics is
 * requested here either.
 */
public final class BlockUtil {

    private BlockUtil() {
    }

    /**
     * Writes the block and reports whether it actually took effect, so callers
     * never charge for a placement that did nothing.
     */
    public static boolean set(World world, int x, int y, int z, Material material) {
        if (world == null || material == null || !material.isBlock()) return false;
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) return false;

        Block block = world.getBlockAt(x, y, z);
        try {
            BlockData data = material.createBlockData();
            if (data instanceof Slab slab) slab.setType(Slab.Type.BOTTOM);
            block.setBlockData(data, false);
        } catch (RuntimeException notPlaceable) {
            return false;
        }
        return block.getType() == material
                && (!(block.getBlockData() instanceof Slab slab) || slab.getType() == Slab.Type.BOTTOM);
    }

    /** Air and liquids may be replaced by a generated block. */
    public static boolean isReplaceable(Block block) {
        if (block == null) return false;
        Material type = block.getType();
        return type.isAir() || block.isLiquid();
    }
}
