package com.reliableplugins.genbucket.manager;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.hook.BuildCheckHook;
import com.reliableplugins.genbucket.hook.PluginHook;
import com.reliableplugins.genbucket.hook.VaultHook;
import com.reliableplugins.genbucket.hook.combat.CombatLogXHook;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public class HookManager {

    private GenBucket plugin;
    private Map<String, PluginHook> pluginMap = new HashMap<>();

    public HookManager(GenBucket plugin) {
        this.plugin = plugin;
        pluginMap.put("buildcheck", new BuildCheckHook().setup(plugin));
        hookPlugin(new VaultHook());
        hookPlugin(new CombatLogXHook());
    }

    private void hookPlugin(PluginHook pluginHook) {
        String[] pluginNames = pluginHook.getPlugins();
        // Hooks that declare no plugin name are service based (economy) and
        // decide for themselves whether a provider exists.
        if (pluginNames.length > 0) {
            boolean present = false;
            for (String name : pluginNames) {
                if (plugin.getServer().getPluginManager().getPlugin(name) != null) {
                    present = true;
                    break;
                }
            }
            if (!present) return;
        }

        try {
            PluginHook hooked = (PluginHook) pluginHook.setup(plugin);
            if (hooked == null) return;
            pluginMap.put(pluginHook.getName().toLowerCase(), hooked);
            plugin.getLogger().log(Level.INFO, String.format("Successfully hooked into %s", pluginHook.getName()));
        } catch (LinkageError | RuntimeException error) {
            plugin.getLogger().log(Level.WARNING, String.format("Could not hook into %s", pluginHook.getName()), error);
        }
    }

    public BuildCheckHook getBuildChecks() {
        return (BuildCheckHook) pluginMap.get("buildcheck");
    }

    public VaultHook getVault() {
        return (VaultHook) pluginMap.get("vault");
    }

    public CombatLogXHook getCombat() {
        return (CombatLogXHook) pluginMap.get("combat");
    }
}
