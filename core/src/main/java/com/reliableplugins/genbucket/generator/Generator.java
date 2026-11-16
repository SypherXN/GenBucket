package com.reliableplugins.genbucket.generator;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.generator.data.GeneratorType;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;

@Getter
@Setter
public abstract class Generator {

    private boolean bypassLavaWater;

    private Material xMaterial;
    private Material itemType;

    private String key;
    private String name;
    private boolean glow;
    private int slot;
    private int maxBlocks;
    private int cost;

    private Map<Chunk, Set<GeneratorData>> locations = new HashMap<>();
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

    public abstract void onTick(GeneratorData generatorData);

    public void addLocation(Chunk chunk, GeneratorData data) {
        locations.computeIfAbsent(chunk, k -> new HashSet<>()).add(data);
    }

}
