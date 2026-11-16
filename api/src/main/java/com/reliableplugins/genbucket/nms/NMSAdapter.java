package com.reliableplugins.genbucket.nms;

import org.bukkit.Material;
import org.bukkit.World;

/**
 * Retained for API compatibility only. The plugin no longer uses version
 * specific block writers: {@link com.reliableplugins.genbucket.util.BlockUtil}
 * calls {@code Block#setType(Material, false)} instead.
 */
public interface NMSAdapter {

    String key = "GENBUCKET";

    /**
     * Sets a block in the world at the specified coordinates.
     *
     * @param world    The world in which to set the block.
     * @param x        The x-coordinate of the block.
     * @param y        The y-coordinate of the block.
     * @param z        The z-coordinate of the block.
     * @param material The material to set the block to.
     */
    void setBlock(World world, int x, int y, int z, Material material);

}
