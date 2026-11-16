package com.reliableplugins.genbucket.manager;

import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.generator.data.GeneratorType;
import com.reliableplugins.genbucket.generator.impl.Horizontal;
import com.reliableplugins.genbucket.generator.impl.Vertical;
import com.reliableplugins.genbucket.util.Message;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public class GenBucketManager {

    public static boolean isPaused = false;
    private static Map<String, Generator> generatorMap = new HashMap<>();
    private static Map<String, Generator> generatorItemMap = new HashMap<>();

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
            try {
                type = GeneratorType.valueOf(config.getString(configPath + "bucket-type", "").toUpperCase());
            } catch (IllegalArgumentException invalidType) {
                plugin.getLogger().warning(String.format("%s is not using a valid generator type!", section));
                continue;
            }

            try {
                switch (type) {
                    case VERTICAL:
                        Vertical vertical = new Vertical(plugin);
                        vertical.setBypassLavaWater(plugin.getConfig().getBoolean(configPath + "bypass-lava-water"));
                        vertical.setKey(section.toLowerCase());
                        vertical.setCost(plugin.getConfig().getInt(configPath + "bucket-cost"));
                        vertical.setXMaterial(Util.material(config.getString(configPath + "material")));
                        vertical.setItemType(Util.material(config.getString(configPath + "bucket-item")));
                        vertical.setName(config.getString(configPath + "bucket-name"));
                        vertical.setGlow(config.getBoolean(configPath + "glow", false));
                        vertical.setGeneratorType(type);
                        vertical.setMaxBlocks(config.getInt(configPath + "bucket-size", 500));
                        vertical.setSlot(config.getInt(configPath + "menu-slot"));
                        vertical.setLore(Util.updateLore(config.getStringList(configPath + "bucket-lore"),
                                new AbstractMap.SimpleEntry<>("cost", String.valueOf(vertical.getCost())),
                                new AbstractMap.SimpleEntry<>("size", String.valueOf(vertical.getMaxBlocks())),
                                new AbstractMap.SimpleEntry<>("type", vertical.getGeneratorType().getName())));
                        vertical.setPatch(plugin.getConfig().getBoolean(configPath + "patch"));
                        generatorMap.put(section.toLowerCase(), vertical);
                        generatorItemMap.put(Util.color(config.getString(configPath + "bucket-name")), vertical);
                        break;

                    case HORIZONTAL:
                        Horizontal horizontal = new Horizontal(plugin);
                        horizontal.setBypassLavaWater(plugin.getConfig().getBoolean(configPath + "bypass-lava-water"));
                        horizontal.setKey(section.toLowerCase());
                        horizontal.setCost(plugin.getConfig().getInt(configPath + "bucket-cost"));
                        horizontal.setXMaterial(Util.material(config.getString(configPath + "material")));
                        horizontal.setItemType(Util.material(config.getString(configPath + "bucket-item")));
                        horizontal.setName(config.getString(configPath + "bucket-name"));
                        horizontal.setGlow(config.getBoolean(configPath + "glow", false));
                        horizontal.setGeneratorType(type);
                        horizontal.setMaxBlocks(config.getInt(configPath + "bucket-size"));
                        horizontal.setSlot(config.getInt(configPath + "menu-slot"));
                        horizontal.setLore(Util.updateLore(config.getStringList(configPath + "bucket-lore"),
                                new AbstractMap.SimpleEntry<>("cost", String.valueOf(horizontal.getCost())),
                                new AbstractMap.SimpleEntry<>("size", String.valueOf(horizontal.getMaxBlocks())),
                                new AbstractMap.SimpleEntry<>("type", horizontal.getGeneratorType().getName())));
                        generatorMap.put(section.toLowerCase(), horizontal);
                        generatorItemMap.put(Util.color(config.getString(configPath + "bucket-name")), horizontal);
                        break;

                    default:
                        plugin.getLogger().warning(String.format("%s is not using a valid generator type!", section));
                }
            } catch (RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE, String.format("Could not load GenBucket '%s'", section), error);
            }
        }

        loadSavedLocations(plugin);
        return generatorMap;
    }

    /** Restores generators that were running when the server stopped. */
    private static void loadSavedLocations(GenBucket plugin) {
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
            Generator generator = generatorMap.get(entry.getKey());
            if (generator == null || entry.getValue() == null) continue;
            for (GeneratorData generatorData : entry.getValue()) {
                if (generatorData == null || generatorData.getWorld() == null) continue;
                if (plugin.getServer().getWorld(generatorData.getWorld()) == null) continue;
                generator.addLocation(
                        plugin.getServer().getWorld(generatorData.getWorld())
                                .getChunkAt(generatorData.getX() >> 4, generatorData.getZ() >> 4),
                        generatorData);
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
