package com.reliableplugins.genbucket.generator;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.api.GenBucketGenerateEvent;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.generator.data.GeneratorType;
import com.reliableplugins.genbucket.hook.BuildCheckHook;
import com.reliableplugins.genbucket.hook.VaultHook;
import com.reliableplugins.genbucket.util.BlockUtil;
import com.reliableplugins.genbucket.util.Message;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.*;

@Getter
@Setter
public abstract class Generator {

    private Material xMaterial;
    private Material itemType;

    private String key;
    private String name;
    private boolean glow;
    private int slot;
    private int maxBlocks;
    private int cost;

    private Map<ChunkKey, Set<GeneratorData>> locations = new HashMap<>();
    private List<String> lore;

    private GenBucket plugin;
    private GeneratorType generatorType;

    public Generator(GenBucket plugin) {
        this.plugin = plugin;
    }

    /**
     * Attempts a placement.
     *
     * @return true when a generator was started and the cost was taken;
     *         false when the placement was refused (nothing charged or consumed).
     */
    public abstract boolean onPlace(GeneratorData data, Player player, Location location);

    /** Attempts the next block; unavailable owners or chunks leave the index unchanged. */
    public abstract void onTick(GeneratorData generatorData);

    protected boolean chargePlacement(Player player, VaultHook vault) {
        if (vault != null) return vault.charge(player, cost).charged();
        if (cost <= 0) return true;
        player.sendMessage(Message.ERROR_NO_ECONOMY.getMessage());
        return false;
    }

    protected void refund(Player player, VaultHook vault) {
        if (vault == null || getCost() <= 0) return;
        if (vault.refund(player, getCost())) {
            player.sendMessage(Message.GEN_REPAID.getMessage());
        } else {
            getPlugin().getLogger().severe(String.format(
                    "Could not refund %d to %s for an abandoned GenBucket - refund manually.",
                    getCost(), player.getName()));
            player.sendMessage(Message.GEN_REFUND_FAILED.getMessage());
        }
    }

    protected void generateBlock(GeneratorData data, Player player, Block block, int nextIndex) {
        Location location = block.getLocation();
        BuildCheckHook buildChecks = plugin.getHookManager().getBuildChecks();
        if (buildChecks.buildFailed(player, location)) {
            data.setIndex(maxBlocks);
            return;
        }

        GenBucketGenerateEvent event = new GenBucketGenerateEvent(player, xMaterial, nextIndex, generatorType);
        plugin.getServer().getPluginManager().callEvent(event);
        if (!plugin.isEnabled()) return;
        if (event.isCancelled() || !player.isOnline()) {
            data.setIndex(maxBlocks);
            return;
        }

        World world = block.getWorld();
        int x = block.getX();
        int z = block.getZ();
        if (buildChecks.buildFailed(player, location)) {
            data.setIndex(maxBlocks);
            return;
        }
        if (!isGenerationChunkLoaded(world, x, z)) return;

        BlockUtil.set(world, x, block.getY(), z, xMaterial);
        data.setIndex(nextIndex);
    }

    private boolean isGenerationChunkLoaded(World world, int x, int z) {
        return plugin.getServer().getWorld(world.getUID()) == world && world.isChunkLoaded(x >> 4, z >> 4);
    }

    public void addLocation(Chunk chunk, GeneratorData data) {
        addLocation(chunk.getWorld(), chunk.getX(), chunk.getZ(), data);
    }

    /** Same as {@link #addLocation(Chunk, GeneratorData)} without loading the chunk. */
    public void addLocation(World world, int chunkX, int chunkZ, GeneratorData data) {
        ChunkKey key = ChunkKey.of(world, chunkX, chunkZ);
        if (locations.computeIfAbsent(key, k -> new HashSet<>()).add(data)) {
            plugin.getGeneratorTask().enqueue(this, key, data);
        }
    }

    /** Identifies a chunk without keeping a {@link Chunk} (which pins it loaded). */
    public record ChunkKey(UUID worldId, int x, int z) {

        public static ChunkKey of(World world, int chunkX, int chunkZ) {
            return new ChunkKey(world.getUID(), chunkX, chunkZ);
        }
    }

}
