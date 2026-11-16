package com.reliableplugins.genbucket.util;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.lang.reflect.Method;

public class CompatUtils {

    private static boolean legacy = false;
    private static Method legacyGetMethod = null;
    private static Method legacySetMethod = null;
    private static boolean hasWorldMinHeight = false;


    static {
        try {
            // Modern method exists (1.9+)
            PlayerInventory.class.getMethod("getItemInMainHand");
            PlayerInventory.class.getMethod("setItemInMainHand", ItemStack.class);
            legacy = false;
        } catch (NoSuchMethodException e) {
            try {
                // Legacy methods (1.8)
                legacyGetMethod = PlayerInventory.class.getMethod("getItemInHand");
                legacySetMethod = PlayerInventory.class.getMethod("setItemInHand", ItemStack.class);
                legacy = true;
            } catch (NoSuchMethodException ex) {
                ex.printStackTrace();
            }
        }

        try {
            // Modern World method (1.17+)
            World.class.getMethod("getMinHeight");
            hasWorldMinHeight = true;
        } catch (NoSuchMethodException ignored) {}

    }

    public static ItemStack getItemInHand(Player player) {
        if (!legacy) {
            return player.getInventory().getItemInMainHand();
        } else {
            try {
                return (ItemStack) legacyGetMethod.invoke(player.getInventory());
            } catch (Exception e) {
                e.printStackTrace();
                return null;
            }
        }
    }

    /** Same as {@link #getItemInHand} but for the hand that fired an event. */
    public static ItemStack getItem(Player player, EquipmentSlot slot) {
        if (slot == null || slot == EquipmentSlot.HAND) return getItemInHand(player);
        return player.getInventory().getItem(slot);
    }

    public static void setItem(Player player, EquipmentSlot slot, ItemStack item) {
        if (slot == null || slot == EquipmentSlot.HAND) {
            setItemInHand(player, item);
            return;
        }
        player.getInventory().setItem(slot, item);
    }

    public static void setItemInHand(Player player, ItemStack item) {
        if (!legacy) {
            // Modern servers: direct call
            player.getInventory().setItemInMainHand(item);
        } else {
            try {
                legacySetMethod.invoke(player.getInventory(), item);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public static int getMinHeight(World world) {
        if (hasWorldMinHeight) {
            return world.getMinHeight();
        } else {
            return 0;
        }
    }

}