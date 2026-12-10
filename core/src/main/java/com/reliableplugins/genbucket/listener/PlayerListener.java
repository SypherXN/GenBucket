package com.reliableplugins.genbucket.listener;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.manager.GenBucketManager;
import com.reliableplugins.genbucket.util.CompatUtils;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class PlayerListener implements Listener {

    private GenBucket plugin;

    public PlayerListener(GenBucket plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getItem() == null) return;

        Action action = event.getAction();
        Player player = event.getPlayer();

        // Identity comes from the item's persistent data tag, not its name:
        // names are player-editable and stacking plugins rewrite them.
        Generator generator = GenBucketManager.getGeneratorByItem(event.getItem());
        if (generator == null) return;

        if ((action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK)
                && plugin.getConfig().getBoolean("settings.click-menu", true)) {
            if (player.hasPermission("genbucket.menu")) {
                player.openInventory(plugin.getMainMenu().getInventory());
            }
            return;
        }

        if (action != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getClickedBlock() == null) return;
        if (event.isCancelled()) return;

        if (GenBucketManager.isPaused) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', "&c&l[!] &7Genbuckets have been temporarily disabled at this time!"));
            return;
        }

        BlockFace blockFace = event.getBlockFace();
        Location location = event.getClickedBlock().getRelative(blockFace).getLocation();
        Material initiatingType = event.getItem().getType();

        GeneratorData generatorData = new GeneratorData(location.getWorld().getName(), blockFace, player,
                location.getBlockX(), location.getBlockY(), location.getBlockZ());

        // Register only after the placement is accepted, so a refused bucket
        // never leaves a half-started generator behind.
        if (!generator.onPlace(generatorData, player, location)) {
            event.setCancelled(true);
            return;
        }

        generator.addLocation(location.getWorld(), generatorData.getX() >> 4, generatorData.getZ() >> 4, generatorData);
        event.setCancelled(true);

        if (plugin.getConfig().getBoolean("settings.replace-bucket", false)) {
            ItemStack itemInHand = CompatUtils.getItem(player, event.getHand());
            if (itemInHand == null || itemInHand.getType() != initiatingType
                    || GenBucketManager.getGeneratorByItem(itemInHand) != generator) return;

            if (itemInHand.getAmount() > 1) {
                itemInHand.setAmount(itemInHand.getAmount() - 1);
                CompatUtils.setItem(player, event.getHand(), itemInHand);
            } else if (itemInHand.getType() == Material.WATER_BUCKET || itemInHand.getType() == Material.LAVA_BUCKET) {
                CompatUtils.setItem(player, event.getHand(), new ItemStack(Material.BUCKET));
            } else {
                CompatUtils.setItem(player, event.getHand(), null);
            }
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!plugin.getConfig().getBoolean("settings.use-replace-command", true)) return;
        if (e.getPlayer().isOp()) return;

        String command = e.getMessage().strip();
        if (!command.equalsIgnoreCase("/gb") && !command.equalsIgnoreCase("/genbucket")) return;

        e.setCancelled(true);
        if (e.getPlayer().hasPermission("genbucket.menu")) {
            e.getPlayer().openInventory(plugin.getMainMenu().getInventory());
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack itemStack = event.getItemDrop().getItemStack();
        if (!plugin.getConfig().getBoolean("settings.clear-drops", true)) return;
        if (GenBucketManager.getGeneratorByItem(itemStack) != null) {
            event.getItemDrop().remove();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        ItemStack itemStack = CompatUtils.getItem(event.getPlayer(), event.getHand());
        if (itemStack != null && GenBucketManager.getGeneratorByItem(itemStack) != null) {
            event.setCancelled(true);
        }
    }
}
