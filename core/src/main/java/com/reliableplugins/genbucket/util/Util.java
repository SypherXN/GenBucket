package com.reliableplugins.genbucket.util;

import com.reliableplugins.genbucket.GenBucket;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class Util {

    private static final String BUCKET_TYPE = "bucket-type";
    private static NamespacedKey bucketKey;

    public static String color(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /** Config material lookup that also accepts legacy aliases (STATIONARY_WATER etc). */
    public static org.bukkit.Material material(String name) {
        if (name == null || name.isEmpty()) return null;
        return org.bukkit.Material.matchMaterial(name.trim().toUpperCase(java.util.Locale.ROOT));
    }

    public static List<String> color(List<String> string) {
        return string.stream().map(Util::color).collect(Collectors.toList());
    }

    @SafeVarargs
    public static List<String> updateLore(List<String> lore, Map.Entry<String, String>... placeholders) {
        List<String> newLore = new ArrayList<>();
        for (String line : lore) {
            for (Map.Entry<String, String> placeholder : placeholders) {
                if (line.toUpperCase().contains(placeholder.getKey().toUpperCase())) {
                    line = line.replace(String.format("[%s]", placeholder.getKey().toUpperCase()), placeholder.getValue());
                }
            }
            newLore.add(line);
        }
        return newLore;
    }

    public static ItemStack setName(ItemStack itemStack, String name) {
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setDisplayName(color(name));
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    public static void setLore(ItemStack itemStack, List<String> lore) {
        ItemMeta itemMeta = itemStack.getItemMeta();
        itemMeta.setLore(color(lore));
        itemStack.setItemMeta(itemMeta);
    }

    public static ItemStack setNameAndLore(ItemStack itemStack, String name, List<String> lore) {
        setName(itemStack, name);
        setLore(itemStack, lore);
        return itemStack;
    }

    /**
     * Marks an item as a GenBucket through the persistent data container.
     * Display names are player-editable and get rewritten by stacking plugins,
     * so they are only a legacy fallback (see GenBucketManager#getGeneratorByItem).
     */
    public static ItemStack tagBucket(ItemStack itemStack, String generatorKey) {
        NamespacedKey key = bucketKey();
        if (itemStack == null || key == null || generatorKey == null) return itemStack;
        ItemMeta itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) return itemStack;
        itemMeta.getPersistentDataContainer().set(key, PersistentDataType.STRING, generatorKey.toLowerCase());
        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    /** Generator key stored on this item, or null when it is not a tagged GenBucket. */
    public static String readBucketKey(ItemStack itemStack) {
        NamespacedKey key = bucketKey();
        if (itemStack == null || key == null || !itemStack.hasItemMeta()) return null;
        ItemMeta itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) return null;
        PersistentDataContainer container = itemMeta.getPersistentDataContainer();
        return container.get(key, PersistentDataType.STRING);
    }

    private static NamespacedKey bucketKey() {
        if (bucketKey == null && GenBucket.instance != null) {
            bucketKey = new NamespacedKey(GenBucket.instance, BUCKET_TYPE);
        }
        return bucketKey;
    }

    public static void addGlow(ItemStack generatorItem) {
        ItemMeta itemMeta = generatorItem.getItemMeta();
        if (itemMeta == null) return;
        try {
            // Paper 1.20.5+: no fake enchantment needed, so no LURE lookup to break.
            itemMeta.setEnchantmentGlintOverride(true);
        } catch (NoSuchMethodError legacyServer) {
            Enchantment lure = Enchantment.getByName("LURE");
            if (lure != null) {
                itemMeta.addEnchant(lure, 1, true);
                itemMeta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        }
        generatorItem.setItemMeta(itemMeta);
    }
}
