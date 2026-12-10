package com.reliableplugins.genbucket.manager;

import com.google.common.reflect.TypeToken;
import com.google.gson.GsonBuilder;
import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.generator.data.GeneratorType;
import com.reliableplugins.genbucket.generator.impl.Horizontal;
import com.reliableplugins.genbucket.generator.impl.Vertical;
import com.reliableplugins.genbucket.util.Message;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class GenBucketManager implements Listener {

    public static boolean isPaused = false;
    private static Map<String, Generator> generatorMap = new HashMap<>();
    private static Map<String, Generator> generatorItemMap = new HashMap<>();
    private final Map<String, Map<String, Set<GeneratorData>>> pendingLocations = new HashMap<>();

    public static Map<String, Generator> loadGenBuckets(FileConfiguration config, GenBucket plugin) {
        generatorMap.clear();
        generatorItemMap.clear();

        if (!config.isConfigurationSection("genbuckets")) {
            plugin.getLogger().severe("config.yml has no 'genbuckets' section - no buckets will be available.");
            return generatorMap;
        }

        for (String section : config.getConfigurationSection("genbuckets").getKeys(false)) {
            String configPath = String.format("genbuckets.%s.", section);
            GeneratorType type;
            String typeName = config.getString(configPath + "bucket-type");
            try {
                type = GeneratorType.valueOf(typeName == null ? "" : typeName.toUpperCase());
            } catch (IllegalArgumentException invalidType) {
                plugin.getLogger().warning(String.format("%s is not using a valid generator type!", section));
                continue;
            }

            // Validate the items/blocks up front: a bad value used to throw out
            // of onEnable and take the whole plugin down.
            String bucketItemName = config.getString(configPath + "bucket-item");
            Material bucketItem = Util.material(bucketItemName);
            if (bucketItem == null || !bucketItem.isItem()) {
                plugin.getLogger().warning(String.format(
                        "Skipping GenBucket '%s': bucket-item '%s' is not a valid item.", section, bucketItemName));
                continue;
            }

            String materialName = config.getString(configPath + "material");
            Material material = Util.material(materialName);
            if (material == null || !material.isBlock()) {
                plugin.getLogger().warning(String.format(
                        "Skipping GenBucket '%s': material '%s' is not a valid block.", section, materialName));
                continue;
            }

            String bucketName = config.getString(configPath + "bucket-name");
            if (bucketName == null) {
                plugin.getLogger().warning(String.format("Skipping GenBucket '%s': bucket-name is missing.", section));
                continue;
            }

            int cost = Math.max(0, config.getInt(configPath + "bucket-cost"));

            try {
                switch (type) {
                    case VERTICAL:
                        Vertical vertical = new Vertical(plugin);
                        vertical.setBypassLavaWater(plugin.getConfig().getBoolean(configPath + "bypass-lava-water"));
                        vertical.setKey(section.toLowerCase());
                        vertical.setCost(cost);
                        vertical.setXMaterial(material);
                        vertical.setItemType(bucketItem);
                        vertical.setName(bucketName);
                        vertical.setGlow(config.getBoolean(configPath + "glow", false));
                        vertical.setGeneratorType(type);
                        vertical.setMaxBlocks(Math.max(1, config.getInt(configPath + "bucket-size", 500)));
                        vertical.setSlot(config.getInt(configPath + "menu-slot"));
                        vertical.setLore(Util.updateLore(config.getStringList(configPath + "bucket-lore"),
                                new AbstractMap.SimpleEntry<>("cost", String.valueOf(vertical.getCost())),
                                new AbstractMap.SimpleEntry<>("size", String.valueOf(vertical.getMaxBlocks())),
                                new AbstractMap.SimpleEntry<>("type", vertical.getGeneratorType().getName())));
                        vertical.setPatch(plugin.getConfig().getBoolean(configPath + "patch"));
                        generatorMap.put(section.toLowerCase(), vertical);
                        generatorItemMap.put(Util.color(bucketName), vertical);
                        break;

                    case HORIZONTAL:
                        Horizontal horizontal = new Horizontal(plugin);
                        horizontal.setBypassLavaWater(plugin.getConfig().getBoolean(configPath + "bypass-lava-water"));
                        horizontal.setKey(section.toLowerCase());
                        horizontal.setCost(cost);
                        horizontal.setXMaterial(material);
                        horizontal.setItemType(bucketItem);
                        horizontal.setName(bucketName);
                        horizontal.setGlow(config.getBoolean(configPath + "glow", false));
                        horizontal.setGeneratorType(type);
                        horizontal.setMaxBlocks(Math.max(1, config.getInt(configPath + "bucket-size", 500)));
                        horizontal.setSlot(config.getInt(configPath + "menu-slot"));
                        horizontal.setLore(Util.updateLore(config.getStringList(configPath + "bucket-lore"),
                                new AbstractMap.SimpleEntry<>("cost", String.valueOf(horizontal.getCost())),
                                new AbstractMap.SimpleEntry<>("size", String.valueOf(horizontal.getMaxBlocks())),
                                new AbstractMap.SimpleEntry<>("type", horizontal.getGeneratorType().getName())));
                        generatorMap.put(section.toLowerCase(), horizontal);
                        generatorItemMap.put(Util.color(bucketName), horizontal);
                        break;

                    default:
                        plugin.getLogger().warning(String.format("%s is not using a valid generator type!", section));
                }
            } catch (RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE, String.format("Could not load GenBucket '%s'", section), error);
            }
        }

        plugin.getGenBucketManager().loadSavedLocations(plugin);
        return generatorMap;
    }

    /** Restores generators that were running when the server stopped. */
    private void loadSavedLocations(GenBucket plugin) {
        File file = new File(plugin.getDataFolder(), "genbucket-data.json");
        if (!Files.isReadable(Paths.get(file.getPath()))) return;

        Map<String, Set<GeneratorData>> locations;
        try (Reader reader = new FileReader(file)) {
            locations = new GsonBuilder().create().fromJson(reader,
                    new TypeToken<Map<String, Set<GeneratorData>>>() {
                    }.getType());
        } catch (IOException | RuntimeException error) {
            plugin.getServer().getLogger().log(Level.SEVERE, "Failed to load genbucket data!", error);
            return;
        }
        if (locations == null) return;

        for (Map.Entry<String, Set<GeneratorData>> entry : locations.entrySet()) {
            if (!generatorMap.containsKey(entry.getKey()) || entry.getValue() == null) continue;
            for (GeneratorData generatorData : entry.getValue()) {
                if (generatorData == null || generatorData.getWorld() == null) continue;
                pendingLocations.computeIfAbsent(generatorData.getWorld().toLowerCase(Locale.ROOT),
                                world -> new HashMap<>())
                        .computeIfAbsent(entry.getKey(), key -> new HashSet<>()).add(generatorData);
            }
        }
        for (World world : plugin.getServer().getWorlds()) {
            activateWorld(world);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        activateWorld(event.getWorld());
    }

    private void activateWorld(World world) {
        String name = world.getName().toLowerCase(Locale.ROOT);
        Map<String, Set<GeneratorData>> pending = pendingLocations.get(name);
        if (pending == null) return;

        for (Map.Entry<String, Set<GeneratorData>> entry : pending.entrySet()) {
            Generator generator = generatorMap.get(entry.getKey());
            if (generator == null) continue;
            for (GeneratorData data : entry.getValue()) {
                // Use coordinates so restoration never loads a chunk.
                generator.addLocation(world, data.getX() >> 4, data.getZ() >> 4, data);
            }
        }
        pendingLocations.remove(name);
    }

    public void includePendingLocations(Map<String, Set<GeneratorData>> locations) {
        for (Map<String, Set<GeneratorData>> pending : pendingLocations.values()) {
            for (Map.Entry<String, Set<GeneratorData>> entry : pending.entrySet()) {
                locations.computeIfAbsent(entry.getKey(), key -> new HashSet<>()).addAll(entry.getValue());
            }
        }
    }

    public static void loadMessages(FileConfiguration config) {
        for (Message message : Message.values()) {
            String text = config.getString(String.format("messages.%s", message.getConfig()));
            if (text != null) message.setMessage(text);
        }
    }

    /** Resolves a bucket item by its persistent tag, falling back to display name. */
    public static Generator getGeneratorByItem(ItemStack itemStack) {
        if (itemStack == null) return null;
        String key = Util.readBucketKey(itemStack);
        if (key != null) {
            // A tag that no longer matches a configured bucket is retired, not
            // re-guessed from the display name.
            return generatorMap.get(key);
        }
        if (!itemStack.hasItemMeta() || itemStack.getItemMeta() == null) return null;
        return generatorItemMap.get(itemStack.getItemMeta().getDisplayName());
    }

    /** Legacy lookup used by config-driven tooling; prefer {@link #getGeneratorByItem}. */
    public static Generator getGeneratorByItemName(String itemName) {
        return generatorItemMap.get(itemName);
    }
}
