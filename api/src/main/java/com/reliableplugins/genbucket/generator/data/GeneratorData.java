package com.reliableplugins.genbucket.generator.data;

import com.google.gson.annotations.Expose;
import org.bukkit.Bukkit;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * One running GenBucket. Serialised to genbucket-data.json on shutdown so
 * generation survives a restart with its owner intact (owner used to be a
 * live {@link Player} reference and was lost, which made restarted buckets
 * run without permission or money checks).
 */
public class GeneratorData {

    @Expose
    private final String world;
    @Expose
    private final BlockFace blockFace;
    @Expose
    private final int x;
    @Expose
    private final int y;
    @Expose
    private final int z;
    @Expose
    private final UUID owner;

    private transient Player player;

    @Expose
    private int index = 0;

    public GeneratorData(String world, BlockFace blockFace, Player player, int x, int y, int z) {
        this.world = world;
        this.blockFace = blockFace == null ? BlockFace.NORTH : blockFace;
        this.player = player;
        this.owner = player == null ? null : player.getUniqueId();
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String getWorld() {
        return world;
    }

    public BlockFace getBlockFace() {
        return blockFace;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public UUID getOwner() {
        return owner;
    }

    public int getIndex() {
        return index;
    }

    public void setIndex(int index) {
        this.index = index;
    }

    /**
     * Owner of this generator, or null when they are offline.
     * Callers must treat null as "cannot verify permission" and pause.
     */
    public Player getPlayer() {
        if (player != null && player.isOnline()) return player;
        if (owner == null) return null;
        player = Bukkit.getPlayer(owner);
        return player != null && player.isOnline() ? player : null;
    }

    /** Used by the JSON loader, which cannot run comparator/setter logic. */
    void setPlayer(Player player) {
        this.player = player;
    }
}
