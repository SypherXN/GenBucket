package com.reliableplugins.genbucket.menu;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.manager.GenBucketManager;
import com.reliableplugins.genbucket.util.CompatUtils;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class MainMenu extends MenuBuilder {

    private GenBucket plugin;

    private ItemStack background;
    private Map<Integer, Generator> itemSlots = new HashMap<>();

    public MainMenu(GenBucket plugin) {
        super(plugin.getConfig().getString("menu-design.title"), plugin.getConfig().getInt("menu-design.rows"));
        this.plugin = plugin;
        Material backgroundMaterial = Util.material(plugin.getConfig().getString("menu-design.background"));
        if (backgroundMaterial == null || !backgroundMaterial.isItem()) {
            backgroundMaterial = Material.BLACK_STAINED_GLASS_PANE;
        }
        this.background = Util.setName(new ItemStack(backgroundMaterial), " ");
    }

    @Override
    public MainMenu init() {

        for (Generator generator : plugin.getGeneratorMap().values()) {
            int slot = generator.getSlot();
            if (slot < 0 || slot >= getInventory().getSize()) {
                plugin.getLogger().warning(String.format(
                        "GenBucket '%s' has menu-slot %d outside the %d-slot menu; not showing it.",
                        generator.getKey(), slot, getInventory().getSize()));
                continue;
            }
            itemSlots.put(slot, generator);

            ItemStack generatorItem = Util.setNameAndLore(
                    new ItemStack(generator.getItemType()),
                    generator.getName(), generator.getLore()
            );
            Util.tagBucket(generatorItem, generator.getKey());

            if (generator.isGlow() && generatorItem != null) {
                Util.addGlow(generatorItem);
            }

            getInventory().setItem(slot, generatorItem);
        }

        for (int i = 0; i < getInventory().getSize(); i++) {
            if (getInventory().getItem(i) == null) {
                getInventory().setItem(i, background);
            }
        }

        return this;
    }

    @Override
    public void onInventoryClick(InventoryClickEvent event) {
        ItemStack item = event.getCurrentItem();

        if (item == null || item.equals(background)) return;

        if (itemSlots.containsKey(event.getSlot())) {
            Player player = (Player) event.getWhoClicked();
            Generator generator = itemSlots.get(event.getSlot());

            // Always hand out a fresh tagged copy: the menu item must not be
            // moved into the inventory by reference.
            ItemStack itemStack = Util.setNameAndLore(
                    new ItemStack(generator.getItemType()), generator.getName(), generator.getLore());
            Util.tagBucket(itemStack, generator.getKey());
            if (generator.isGlow()) {
                Util.addGlow(itemStack);
            }

            ItemStack itemInHand = CompatUtils.getItemInHand(player);
            if (GenBucketManager.getGeneratorByItem(itemInHand) != null) {
                CompatUtils.setItemInHand(player, itemStack);
            } else {
                player.getInventory().addItem(itemStack);
            }
        }
    }

    @Override
    public void onInventoryClose(InventoryCloseEvent event) {
    }

    @Override
    public void onInventoryOpen(InventoryOpenEvent event) {
    }
}
