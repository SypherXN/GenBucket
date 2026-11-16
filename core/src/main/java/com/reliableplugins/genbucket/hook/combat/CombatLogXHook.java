package com.reliableplugins.genbucket.hook.combat;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.hook.PluginHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.lang.reflect.Method;

/**
 * CombatLogX adapter. Resolved reflectively so the build carries no
 * CombatLogX/BlueSlimeCore snapshot dependency; treated as "not in combat"
 * only when CombatLogX itself is absent.
 */
public class CombatLogXHook implements PluginHook {

    private Object combatManager;
    private Method isInCombat;
    private boolean combatCheck;

    @Override
    public CombatLogXHook setup(GenBucket plugin) {
        PluginManager pluginManager = Bukkit.getPluginManager();
        Plugin combatLogX = pluginManager.getPlugin("CombatLogX");
        combatCheck = plugin.getConfig().getBoolean("settings.disable-in-combat");

        if (combatLogX != null && combatCheck) {
            try {
                Method getCombatManager = combatLogX.getClass().getMethod("getCombatManager");
                combatManager = getCombatManager.invoke(combatLogX);
                isInCombat = combatManager.getClass().getMethod("isInCombat", Player.class);
            } catch (ReflectiveOperationException | RuntimeException error) {
                plugin.getLogger().warning("CombatLogX found but its combat manager could not be resolved: "
                        + error.getClass().getSimpleName());
                combatManager = null;
            }
        }
        return this;
    }

    public boolean isInCombat(Player player) {
        if (!combatCheck || combatManager == null || isInCombat == null) return false;
        if (player.hasPermission("genbucket.combat.bypass")) return false;

        try {
            return (boolean) isInCombat.invoke(combatManager, player);
        } catch (ReflectiveOperationException | RuntimeException error) {
            // Cannot prove the player is out of combat: refuse the placement.
            return true;
        }
    }

    @Override
    public String[] getPlugins() {
        return new String[]{"CombatLogX"};
    }

    @Override
    public String getName() {
        return "combat";
    }

}

