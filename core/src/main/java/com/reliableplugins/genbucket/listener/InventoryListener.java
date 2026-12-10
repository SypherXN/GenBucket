package com.reliableplugins.genbucket.listener;

import com.reliableplugins.genbucket.menu.MenuBuilder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;

public class InventoryListener implements Listener {

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuBuilder)) return;
        // getInventory() is the view's top inventory, so a click in the player's
        // own inventory still lands here. Its raw slot must not be dispatched
        // into the menu layout, but the click is still swallowed so items
        // cannot be shift-clicked out of the player's inventory into the menu.
        if (event.getClickedInventory() == event.getInventory()) {
            ((MenuBuilder) event.getInventory().getHolder()).onInventoryClick(event);
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuBuilder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof MenuBuilder) {
            MenuBuilder menuBuilder = (MenuBuilder) event.getInventory().getHolder();
            menuBuilder.onInventoryOpen(event);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof MenuBuilder) {
            MenuBuilder menuBuilder = (MenuBuilder) event.getInventory().getHolder();
            menuBuilder.onInventoryClose(event);
        }
    }

}